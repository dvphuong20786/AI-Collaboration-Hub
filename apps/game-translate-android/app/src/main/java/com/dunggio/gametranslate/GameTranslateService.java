package com.dunggio.gametranslate;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Luồng dịch chạy có thông báo hệ thống. Ảnh chụp màn hình chỉ ở trong RAM,
 * ML Kit OCR và Translate đều xử lý local sau khi tải gói model lần đầu.
 */
public class GameTranslateService extends Service {
    public static final String ACTION_START = "com.dunggio.gametranslate.START";
    public static final String ACTION_STOP = "com.dunggio.gametranslate.STOP";
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";

    private static final String CHANNEL_ID = "game_translate_active";
    private static final int NOTIFICATION_ID = 31;
    private static final long SCAN_INTERVAL_MS = 1900;
    private static final Pattern HAS_ENGLISH = Pattern.compile(".*[A-Za-z]{2,}.*", Pattern.DOTALL);
    private static final int MAX_LINES = 12;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<View> translationWindows = new ArrayList<>();
    private final Map<String, String> translationCache = new HashMap<>();
    private WindowManager windowManager;
    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private TextRecognizer recognizer;
    private Translator translator;
    private boolean running;
    private boolean modelsReady;
    private int captureWidth;
    private int captureHeight;
    private int captureDpi;
    private int frameId;

    private final Runnable scanRunnable = this::beginScan;

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            handler.post(() -> {
                if (running) stopSelf();
            });
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        translator = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.VIETNAMESE)
                .build());
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        notificationManager.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, "Dịch chữ trong game", NotificationManager.IMPORTANCE_LOW));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction()) || running) return START_NOT_STICKY;
        running = true;
        startInForeground("Đang chuẩn bị dịch Anh → Việt...");

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent capturePermission;
        if (Build.VERSION.SDK_INT >= 33) {
            capturePermission = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        } else {
            capturePermission = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        }
        if (resultCode != Activity.RESULT_OK || capturePermission == null ||
                !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            MediaProjectionManager manager = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, capturePermission);
            projection.registerCallback(projectionCallback, handler);
            createCapture();
        } catch (RuntimeException error) {
            updateNotification("Không chụp được màn hình: " + error.getMessage());
            stopSelf();
            return START_NOT_STICKY;
        }

        updateNotification("Đang tải mô hình dịch Anh → Việt (cần Wi-Fi)...");
        // Mô hình dịch được ML Kit tải lần đầu; từ lần sau chạy không cần mạng.
        translator.downloadModelIfNeeded(new DownloadConditions.Builder().requireWifi().build())
                .addOnSuccessListener(ignored -> {
                    if (!running) return;
                    modelsReady = true;
                    updateNotification("Đang dịch chữ trong game — nhấn Dừng để tắt");
                    handler.post(scanRunnable);
                })
                .addOnFailureListener(error -> {
                    if (running) {
                        updateNotification("Không tải được mô hình dịch. Kiểm tra Wi-Fi rồi khởi động lại.");
                        stopSelf();
                    }
                });
        return START_NOT_STICKY;
    }

    private void startInForeground(String text) {
        Notification notification = notification(text);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification notification(String text) {
        Intent stop = new Intent(this, GameTranslateService.class).setAction(ACTION_STOP);
        PendingIntent stopAction = PendingIntent.getService(this, 0, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("GameTranslate VI")
                .setContentText(text)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dừng dịch", stopAction)
                .build();
    }

    private void updateNotification(String text) {
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(text));
    }

    @SuppressWarnings("deprecation")
    private DisplayMetrics screenMetrics() {
        DisplayMetrics metrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        return metrics;
    }

    private void createCapture() {
        DisplayMetrics metrics = screenMetrics();
        captureWidth = metrics.widthPixels;
        captureHeight = metrics.heightPixels;
        captureDpi = metrics.densityDpi;
        imageReader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, 2);
        virtualDisplay = projection.createVirtualDisplay("game-translate-capture",
                captureWidth, captureHeight, captureDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, handler);
    }

    /** Android 14+: không tạo VirtualDisplay lần 2 trên cùng projection. */
    private void resizeCaptureIfNeeded() {
        DisplayMetrics metrics = screenMetrics();
        if (captureWidth == metrics.widthPixels && captureHeight == metrics.heightPixels) return;
        ImageReader oldReader = imageReader;
        ImageReader newReader = ImageReader.newInstance(
                metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2);
        try {
            virtualDisplay.resize(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi);
            virtualDisplay.setSurface(newReader.getSurface());
            imageReader = newReader;
            captureWidth = metrics.widthPixels;
            captureHeight = metrics.heightPixels;
            captureDpi = metrics.densityDpi;
        } catch (RuntimeException error) {
            newReader.close();
            throw error;
        }
        if (oldReader != null) oldReader.close();
    }

    private void beginScan() {
        if (!running || !modelsReady) return;
        try {
            resizeCaptureIfNeeded();
        } catch (RuntimeException error) {
            stopSelf();
            return;
        }
        // Ẩn bản dịch trước khi lấy ảnh để OCR không đọc ngược lớp phủ.
        frameId++;
        clearTranslationWindows();
        final int currentFrame = frameId;
        handler.postDelayed(() -> readFrame(currentFrame), 180);
    }

    private void readFrame(int currentFrame) {
        if (!running || currentFrame != frameId || imageReader == null) return;
        Image image = null;
        Bitmap padded = null;
        Bitmap screenshot = null;
        try {
            image = imageReader.acquireLatestImage();
            if (image == null) {
                scheduleNextScan();
                return;
            }
            Image.Plane plane = image.getPlanes()[0];
            ByteBuffer buffer = plane.getBuffer();
            int stridePixels = plane.getRowStride() / plane.getPixelStride();
            padded = Bitmap.createBitmap(stridePixels, captureHeight, Bitmap.Config.ARGB_8888);
            buffer.rewind();
            padded.copyPixelsFromBuffer(buffer);
            screenshot = Bitmap.createBitmap(padded, 0, 0, captureWidth, captureHeight);
        } catch (RuntimeException | OutOfMemoryError error) {
            scheduleNextScan();
            return;
        } finally {
            if (image != null) image.close();
            if (padded != null) padded.recycle();
        }
        final Bitmap frameBitmap = screenshot;
        recognizer.process(InputImage.fromBitmap(frameBitmap, 0))
                .addOnSuccessListener(result -> {
                    if (running && currentFrame == frameId) translateLines(result, currentFrame);
                })
                .addOnCompleteListener(task -> {
                    frameBitmap.recycle();
                    scheduleNextScan();
                });
    }

    private void translateLines(Text text, int currentFrame) {
        int count = 0;
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                if (count >= MAX_LINES) return;
                String original = line.getText().trim();
                Rect box = line.getBoundingBox();
                if (box == null || original.length() < 3 || original.length() > 180 ||
                        !HAS_ENGLISH.matcher(original).matches()) continue;
                count++;
                String translated = translationCache.get(original);
                if (translated != null) {
                    showTranslatedLine(translated, box, currentFrame);
                } else {
                    Rect copiedBox = new Rect(box);
                    translator.translate(original)
                            .addOnSuccessListener(value -> {
                                if (value == null || value.trim().isEmpty()) return;
                                if (translationCache.size() > 400) translationCache.clear();
                                translationCache.put(original, value);
                                showTranslatedLine(value, copiedBox, currentFrame);
                            });
                }
            }
        }
    }

    private void showTranslatedLine(String translated, Rect sourceBox, int currentFrame) {
        if (!running || currentFrame != frameId || !android.provider.Settings.canDrawOverlays(this)) return;
        int x = Math.max(0, Math.min(captureWidth - dp(30), sourceBox.left));
        int y = Math.max(0, Math.min(captureHeight - dp(30), sourceBox.top));

        TextView label = new TextView(this);
        label.setText(translated);
        label.setTextColor(Color.WHITE);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setPadding(dp(5), dp(3), dp(5), dp(3));
        label.setMaxWidth(Math.max(dp(80),
                Math.min(captureWidth - x, Math.max(sourceBox.width() + dp(85), dp(160)))));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(22, 34, 54));
        background.setCornerRadius(dp(5));
        label.setBackground(background);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = x;
        params.y = y;
        // Android 12+ giới hạn độ mờ overlay không tin cậy khi chạm xuyên qua.
        params.alpha = 0.75f;
        try {
            windowManager.addView(label, params);
            translationWindows.add(label);
        } catch (RuntimeException ignored) {
            // Một số game/thiết bị không cho lớp phủ. Không làm crash game.
        }
    }

    private void clearTranslationWindows() {
        for (View window : translationWindows) {
            try {
                windowManager.removeView(window);
            } catch (RuntimeException ignored) {
                // Window có thể đã bị hệ thống xóa khi mất quyền.
            }
        }
        translationWindows.clear();
    }

    private void scheduleNextScan() {
        handler.removeCallbacks(scanRunnable);
        if (running && modelsReady) handler.postDelayed(scanRunnable, SCAN_INTERVAL_MS);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Service chạy qua thông báo, không tự dừng chỉ vì Activity bị đóng.
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        running = false;
        frameId++;
        handler.removeCallbacksAndMessages(null);
        clearTranslationWindows();
        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }
        if (imageReader != null) {
            imageReader.close();
            imageReader = null;
        }
        if (projection != null) {
            projection.unregisterCallback(projectionCallback);
            projection.stop();
            projection = null;
        }
        if (recognizer != null) recognizer.close();
        if (translator != null) translator.close();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
