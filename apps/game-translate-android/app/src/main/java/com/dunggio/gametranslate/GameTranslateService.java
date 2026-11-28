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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.regex.Pattern;

/**
 * Chụp màn hình với sự đồng ý của người dùng, OCR rồi dịch Anh sang Việt tại máy.
 * Một cửa sổ phủ duy nhất tránh chặn thao tác chạm trên Android 12 trở lên.
 */
public class GameTranslateService extends Service {
    public static final String ACTION_START = "com.dunggio.gametranslate.START";
    public static final String ACTION_STOP = "com.dunggio.gametranslate.STOP";
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";
    public static final String PREFS_NAME = "game_translate_status";
    public static final String PREF_LAST_ERROR = "last_error";

    private static final String TAG = "GameTranslateVI";
    private static final String CHANNEL_ID = "game_translate_active";
    private static final int NOTIFICATION_ID = 31;
    private static final long SCAN_INTERVAL_MS = 1800;
    // Chi giu overlay an khoang 3 khung hinh, thay vi 110 ms.
    private static final long HIDE_BEFORE_CAPTURE_MS = 50;
    private static final int EMPTY_OCR_GRACE_SCANS = 1;
    private static final int LABEL_POSITION_TOLERANCE_DP = 8;
    private static final float OCR_SCALE = 0.82f;
    private static final int MAX_LINES = 12;
    private static final int MAX_IN_FLIGHT = 4;
    private static final int MAX_CACHED_LINES = 300;
    private static final long TRANSLATE_TIMEOUT_MS = 16000;
    private static final long TRANSLATE_RETRY_DELAY_MS = 12000;
    private static final Pattern HAS_ENGLISH =
            Pattern.compile(".*[A-Za-z]{2,}.*", Pattern.DOTALL);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService imageWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "game-translate-image");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private final Map<String, String> translationCache =
            new LinkedHashMap<String, String>(MAX_CACHED_LINES, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > MAX_CACHED_LINES;
                }
            };
    private final Set<String> inFlightTranslations = new HashSet<>();
    private final Map<String, Runnable> translationTimeouts = new HashMap<>();
    private final Map<String, Long> translationRetryAt =
            new LinkedHashMap<String, Long>(100, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Long> eldest) {
                    return size() > 100;
                }
            };
    private final List<RecognizedLine> currentLines = new ArrayList<>();
    private final Runnable scanRunnable = this::beginScan;

    private WindowManager windowManager;
    private FrameLayout overlayRoot;
    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private TextRecognizer recognizer;
    private Translator translator;
    private Runnable pendingCapture;
    private boolean running;
    private boolean modelsReady;
    private boolean scanInProgress;
    private int captureWidth;
    private int captureHeight;
    private int captureDpi;
    private int targetCaptureWidth;
    private int targetCaptureHeight;
    private int overlayWidth;
    private int overlayHeight;
    private int frameId;
    private int consecutiveOcrErrors;
    private int consecutiveTranslateErrors;
    private final Map<String, TextView> renderedLabels = new LinkedHashMap<>();
    private int consecutiveEmptyOcrScans;

    private static final class RecognizedLine {
        final String original;
        final Rect bounds;

        RecognizedLine(String original, Rect bounds) {
            this.original = original;
            this.bounds = bounds;
        }
    }

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            handler.post(() -> {
                if (running) stopSelf();
            });
        }

        @Override
        public void onCapturedContentResize(int width, int height) {
            if (width < 1 || height < 1) return;
            // Android 14+: thay đổi Surface trên lần quét kế tiếp, không tạo
            // VirtualDisplay thứ hai bằng cùng một quyền MediaProjection.
            handler.post(() -> {
                if (!running) return;
                targetCaptureWidth = width;
                targetCaptureHeight = height;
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
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, "Dịch chữ trong game", NotificationManager.IMPORTANCE_LOW));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction()) || running) return START_NOT_STICKY;

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent permission;
        if (Build.VERSION.SDK_INT >= 33) {
            permission = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        } else {
            permission = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        }
        if (resultCode != Activity.RESULT_OK || permission == null ||
                !android.provider.Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        running = true;
        try {
            startInForeground("Đang chuẩn bị dịch Anh → Việt...");
            MediaProjectionManager projectionManager = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = projectionManager.getMediaProjection(resultCode, permission);
            projection.registerCallback(projectionCallback, handler);
            createCapture();
            createOverlay();
        } catch (RuntimeException error) {
            Log.e(TAG, "Không khởi động được chụp màn hình/lớp phủ", error);
            rememberError("Không chụp được màn hình hoặc không mở được lớp phủ: " +
                    error.getClass().getSimpleName());
            stopSelf();
            return START_NOT_STICKY;
        }

        updateNotification("Đang chuẩn bị mô hình dịch (lần đầu cần Wi-Fi)...");
        try {
            translator.downloadModelIfNeeded(new DownloadConditions.Builder().requireWifi().build())
                    .addOnSuccessListener(ignored -> {
                        if (!running) return;
                        modelsReady = true;
                        updateNotification("Đang dịch chữ trong game — nhấn Dừng để tắt");
                        handler.post(scanRunnable);
                    })
                    .addOnFailureListener(error -> {
                        Log.e(TAG, "Không tải được mô hình dịch", error);
                        if (running) {
                            rememberError("Tải mô hình dịch thất bại. Kiểm tra Wi-Fi và thử lại.");
                            updateNotification("Lỗi tải mô hình dịch. Kiểm tra Wi-Fi rồi thử lại.");
                            stopSelf();
                        }
                    });
        } catch (RuntimeException error) {
            Log.e(TAG, "Không khởi tạo được lượt tải mô hình dịch", error);
            rememberError("Không khởi tạo được mô hình dịch trên thiết bị.");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void startInForeground(String text) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification(text),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification(text));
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

    private void rememberError(String text) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit().putString(PREF_LAST_ERROR, text).apply();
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
        targetCaptureWidth = captureWidth;
        targetCaptureHeight = captureHeight;
        imageReader = ImageReader.newInstance(
                captureWidth, captureHeight, PixelFormat.RGBA_8888, 2);
        virtualDisplay = projection.createVirtualDisplay("game-translate-capture",
                captureWidth, captureHeight, captureDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, handler);
        if (virtualDisplay == null) {
            throw new IllegalStateException("Không tạo được màn hình ảo để dịch");
        }
    }

    private WindowManager.LayoutParams overlayParams(int width, int height) {
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        // Chỉ có MỘT cửa sổ overlay, alpha < 0.8 để Android 12+ cho chạm xuyên.
        params.alpha = 0.70f;
        return params;
    }

    private void createOverlay() {
        DisplayMetrics metrics = screenMetrics();
        overlayWidth = metrics.widthPixels;
        overlayHeight = metrics.heightPixels;
        overlayRoot = new FrameLayout(this);
        overlayRoot.setClipChildren(false);
        overlayRoot.setClipToPadding(false);
        windowManager.addView(overlayRoot, overlayParams(overlayWidth, overlayHeight));
    }

    private void updateCaptureAndOverlaySize() {
        DisplayMetrics metrics = screenMetrics();
        if (overlayRoot != null &&
                (overlayWidth != metrics.widthPixels || overlayHeight != metrics.heightPixels)) {
            overlayWidth = metrics.widthPixels;
            overlayHeight = metrics.heightPixels;
            currentLines.clear();
            renderedLabels.clear();
            consecutiveEmptyOcrScans = 0;
            overlayRoot.removeAllViews();
            windowManager.updateViewLayout(
                    overlayRoot, overlayParams(overlayWidth, overlayHeight));
        }

        // Trước Android 14 không có callback kích thước nội dung được chụp.
        if (Build.VERSION.SDK_INT < 34) {
            targetCaptureWidth = metrics.widthPixels;
            targetCaptureHeight = metrics.heightPixels;
        }
        if (virtualDisplay == null || imageReader == null ||
                targetCaptureWidth < 1 || targetCaptureHeight < 1 ||
                (captureWidth == targetCaptureWidth && captureHeight == targetCaptureHeight)) {
            return;
        }

        ImageReader oldReader = imageReader;
        ImageReader newReader = ImageReader.newInstance(
                targetCaptureWidth, targetCaptureHeight, PixelFormat.RGBA_8888, 2);
        try {
            virtualDisplay.resize(targetCaptureWidth, targetCaptureHeight, metrics.densityDpi);
            virtualDisplay.setSurface(newReader.getSurface());
            imageReader = newReader;
            captureWidth = targetCaptureWidth;
            captureHeight = targetCaptureHeight;
            captureDpi = metrics.densityDpi;
        } catch (RuntimeException error) {
            newReader.close();
            throw error;
        }
        oldReader.close();
    }

    private void beginScan() {
        if (!running || !modelsReady || scanInProgress) return;
        try {
            updateCaptureAndOverlaySize();
        } catch (RuntimeException error) {
            Log.e(TAG, "Không đổi được kích thước chụp màn hình", error);
            rememberError("Lỗi thay đổi kích thước chụp màn hình. Hãy thử lại.");
            updateNotification("Lỗi kích thước ảnh chụp — hãy bắt đầu lại phiên dịch.");
            stopSelf();
            return;
        }
        scanInProgress = true;
        final int scanId = ++frameId;
        // Khong can an man hinh neu chua co nhan dich nao.
        // Co nhan: an ngan de khung hinh chup khong chua chinh ban dich.
        boolean hasVisibleLabels = overlayRoot != null && !renderedLabels.isEmpty();
        if (hasVisibleLabels) {
            overlayRoot.setVisibility(View.INVISIBLE);
            // Bo khung hinh cu (con nhan dich) khoi hang doi truoc khi cho anh sach.
            Image stale = null;
            try {
                if (imageReader != null) stale = imageReader.acquireLatestImage();
            } catch (RuntimeException error) {
                Log.w(TAG, "Khong bo duoc khung hinh cu truoc OCR", error);
            } finally {
                if (stale != null) {
                    try {
                        stale.close();
                    } catch (RuntimeException error) {
                        Log.w(TAG, "Khong dong duoc khung hinh cu", error);
                    }
                }
            }
        }
        pendingCapture = () -> captureFrame(scanId);
        handler.postDelayed(pendingCapture, hasVisibleLabels ? HIDE_BEFORE_CAPTURE_MS : 0);
    }

    private void captureFrame(int scanId) {
        if (!running || scanId != frameId || imageReader == null) {
            finishScan(scanId);
            return;
        }
        Image image = null;
        try {
            image = imageReader.acquireLatestImage();
        } catch (RuntimeException error) {
            reportOcrError(error);
        } finally {
            // Khôi phục lớp phủ ngay sau acquire, không chờ OCR/dịch.
            if (overlayRoot != null) overlayRoot.setVisibility(View.VISIBLE);
        }
        if (image == null) {
            finishScan(scanId);
            return;
        }
        final Image captured = image;
        final int sourceWidth = captureWidth;
        final int sourceHeight = captureHeight;
        try {
            imageWorker.execute(() ->
                    decodeFrameOnWorker(captured, sourceWidth, sourceHeight, scanId));
        } catch (RejectedExecutionException error) {
            captured.close();
            if (running) reportOcrError(error);
            finishScan(scanId);
        }
    }

    private Bitmap scaledBitmapFromImage(Image image, int width, int height) {
        Image.Plane plane = image.getPlanes()[0];
        int stride = plane.getRowStride();
        int pixelStride = plane.getPixelStride();
        if (pixelStride != 4 || stride < width * pixelStride) {
            throw new IllegalStateException("Định dạng buffer ảnh chụp không được hỗ trợ");
        }
        int paddedWidth = stride / pixelStride;
        Bitmap padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888);
        try {
            ByteBuffer buffer = plane.getBuffer();
            buffer.rewind();
            padded.copyPixelsFromBuffer(buffer);
            int outputWidth = Math.max(1, Math.round(width * OCR_SCALE));
            int outputHeight = Math.max(1, Math.round(height * OCR_SCALE));
            Bitmap small = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888);
            try {
                Paint filter = new Paint(Paint.FILTER_BITMAP_FLAG);
                new Canvas(small).drawBitmap(padded,
                        new Rect(0, 0, width, height),
                        new Rect(0, 0, outputWidth, outputHeight), filter);
                return small;
            } catch (RuntimeException | OutOfMemoryError error) {
                small.recycle();
                throw error;
            }
        } finally {
            padded.recycle();
        }
    }

    private void decodeFrameOnWorker(Image image, int width, int height, int scanId) {
        Bitmap bitmap = null;
        Throwable failure = null;
        try {
            bitmap = scaledBitmapFromImage(image, width, height);
        } catch (RuntimeException | OutOfMemoryError error) {
            failure = error;
        } finally {
            try {
                image.close();
            } catch (RuntimeException error) {
                Log.w(TAG, "Lỗi đóng khung hình", error);
            }
        }
        final Bitmap ocrBitmap = bitmap;
        final Throwable cause = failure;
        handler.post(() -> {
            if (!running || scanId != frameId) {
                if (ocrBitmap != null) ocrBitmap.recycle();
                return;
            }
            if (cause != null || ocrBitmap == null) {
                reportOcrError(cause);
                finishScan(scanId);
                return;
            }
            recognizeFrame(ocrBitmap, scanId);
        });
    }

    private void recognizeFrame(Bitmap bitmap, int scanId) {
        try {
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener(result -> {
                        if (!running || scanId != frameId) return;
                        consecutiveOcrErrors = 0;
                        processText(result, bitmap.getWidth(), bitmap.getHeight());
                    })
                    .addOnFailureListener(this::reportOcrError)
                    .addOnCompleteListener(task -> {
                        bitmap.recycle();
                        finishScan(scanId);
                    });
        } catch (RuntimeException | OutOfMemoryError error) {
            bitmap.recycle();
            reportOcrError(error);
            finishScan(scanId);
        }
    }

    private void reportOcrError(Throwable error) {
        Log.w(TAG, "Lỗi OCR/chụp màn hình", error);
        if (running && ++consecutiveOcrErrors == 3) {
            currentLines.clear();
            refreshOverlay();
            rememberError("OCR liên tục gặp lỗi. Khởi động lại và xem quyền chụp màn hình.");
            updateNotification("OCR gặp lỗi. Mở lại ứng dụng để xem log/khởi động lại.");
        }
    }

    private int lineScore(RecognizedLine line) {
        // Ưu tiên đoạn hội thoại gần nửa dưới và phần giữa màn hình hơn HUD.
        int dialogueBonus = line.bounds.centerY() >= overlayHeight * 0.42f ? 1000 : 0;
        int centerPenalty = Math.abs(line.bounds.centerX() - overlayWidth / 2) / dp(10);
        return dialogueBonus + Math.min(line.original.length(), 100) * 4 - centerPenalty;
    }

    private void processText(Text recognized, int ocrWidth, int ocrHeight) {
        List<RecognizedLine> candidates = new ArrayList<>();
        float scaleX = overlayWidth / (float) ocrWidth;
        float scaleY = overlayHeight / (float) ocrHeight;
        for (Text.TextBlock block : recognized.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                String original = line.getText().trim();
                Rect box = line.getBoundingBox();
                if (box == null || original.length() < 3 || original.length() > 180 ||
                        !HAS_ENGLISH.matcher(original).matches()) continue;
                Rect position = new Rect(
                        Math.round(box.left * scaleX), Math.round(box.top * scaleY),
                        Math.round(box.right * scaleX), Math.round(box.bottom * scaleY));
                candidates.add(new RecognizedLine(original, position));
            }
        }
        candidates.sort(Comparator.comparingInt(this::lineScore).reversed());
        // OCR doi khi bo sot toan bo chu o mot khung hinh. Khong nhap nhay
        // xoa overlay chi vi mot lan quet rong.
        if (candidates.isEmpty() && !currentLines.isEmpty() &&
                consecutiveEmptyOcrScans++ < EMPTY_OCR_GRACE_SCANS) {
            return;
        }
        consecutiveEmptyOcrScans = 0;
        currentLines.clear();
        currentLines.addAll(candidates.subList(0, Math.min(MAX_LINES, candidates.size())));
        refreshOverlay();

        for (RecognizedLine line : currentLines) {
            String original = line.original;
            Long retryAt = translationRetryAt.get(original);
            if (translationCache.containsKey(original) ||
                    inFlightTranslations.contains(original) ||
                    (retryAt != null && SystemClock.elapsedRealtime() < retryAt) ||
                    inFlightTranslations.size() >= MAX_IN_FLIGHT) continue;
            requestTranslation(original);
        }
    }

    private void requestTranslation(String original) {
        inFlightTranslations.add(original);
        Runnable timeout = new Runnable() {
            @Override
            public void run() {
                if (translationTimeouts.get(original) != this) return;
                releaseTranslationRequest(original, this);
                translationRetryAt.put(original,
                        SystemClock.elapsedRealtime() + TRANSLATE_RETRY_DELAY_MS);
                // Không ghi nội dung OCR thực tế vào log vì có thể là dữ liệu cá nhân.
                Log.w(TAG, "Dịch quá thời gian (độ dài " + original.length() + ")");
                if (running && ++consecutiveTranslateErrors == 3) {
                    rememberError("Mô hình dịch phản hồi quá chậm. Hãy thử khởi động lại.");
                    updateNotification("Dịch quá chậm; app tạm giảm số yêu cầu dịch.");
                }
            }
        };
        translationTimeouts.put(original, timeout);
        handler.postDelayed(timeout, TRANSLATE_TIMEOUT_MS);
        try {
            translator.translate(original)
                    .addOnSuccessListener(value -> {
                        if (!running || value == null || value.trim().isEmpty()) return;
                        consecutiveTranslateErrors = 0;
                        translationRetryAt.remove(original);
                        translationCache.put(original, value.trim());
                        if (containsCurrentLine(original)) refreshOverlay();
                    })
                    .addOnFailureListener(error -> {
                        Log.w(TAG, "Không dịch được một dòng (độ dài " +
                                original.length() + ")", error);
                        translationRetryAt.put(original,
                                SystemClock.elapsedRealtime() + TRANSLATE_RETRY_DELAY_MS);
                        if (running && ++consecutiveTranslateErrors == 3) {
                            rememberError("Mô hình dịch liên tục báo lỗi. Hãy thử khởi động lại.");
                            updateNotification("Dịch gặp lỗi. Kiểm tra mô hình và thử khởi động lại.");
                        }
                    })
                    .addOnCompleteListener(task -> releaseTranslationRequest(original, timeout));
        } catch (RuntimeException error) {
            releaseTranslationRequest(original, timeout);
            translationRetryAt.put(original,
                    SystemClock.elapsedRealtime() + TRANSLATE_RETRY_DELAY_MS);
            Log.w(TAG, "Lỗi gọi ML Kit Translation", error);
        }
    }

    private void releaseTranslationRequest(String original, Runnable timeout) {
        // Task cũ về muộn không được xóa trạng thái Task mới cùng nội dung.
        if (translationTimeouts.get(original) != timeout) return;
        handler.removeCallbacks(timeout);
        translationTimeouts.remove(original);
        inFlightTranslations.remove(original);
    }

    private boolean containsCurrentLine(String original) {
        for (RecognizedLine line : currentLines) {
            if (original.equals(line.original)) return true;
        }
        return false;
    }

    private void refreshOverlay() {
        if (overlayRoot == null) return;
        List<Rect> occupied = new ArrayList<>();
        Set<String> activeKeys = new HashSet<>();
        Map<String, Integer> repeated = new HashMap<>();

        for (RecognizedLine line : currentLines) {
            String translated = translationCache.get(line.original);
            if (translated == null || translated.isEmpty()) continue;
            int occurrence = repeated.containsKey(line.original) ?
                    repeated.get(line.original) : 0;
            repeated.put(line.original, occurrence + 1);
            String key = line.original.length() + ":" + line.original + ":" + occurrence;
            activeKeys.add(key);

            TextView label = renderedLabels.get(key);
            boolean newLabel = label == null;
            if (newLabel) {
                label = new TextView(this);
                label.setTextColor(Color.WHITE);
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                label.setMaxLines(4);
                label.setPadding(dp(5), dp(3), dp(5), dp(3));
                GradientDrawable background = new GradientDrawable();
                background.setColor(Color.rgb(22, 34, 54));
                background.setCornerRadius(dp(5));
                label.setBackground(background);
            }
            if (!translated.contentEquals(label.getText())) label.setText(translated);

            int x = Math.max(0, Math.min(overlayWidth - dp(84), line.bounds.left));
            int availableWidth = Math.max(1, overlayWidth - x - dp(4));
            int wantedWidth = Math.max(dp(160), line.bounds.width() + dp(80));
            int width = Math.min(availableWidth, wantedWidth);
            label.setMaxWidth(width);
            label.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int labelWidth = label.getMeasuredWidth();
            int labelHeight = label.getMeasuredHeight();
            int y = Math.max(0, Math.min(overlayHeight - labelHeight, line.bounds.top));

            for (int attempt = 0; attempt < occupied.size() + 1; attempt++) {
                Rect next = new Rect(x, y, x + labelWidth, y + labelHeight);
                Rect collision = null;
                for (Rect placed : occupied) {
                    if (Rect.intersects(next, placed)) {
                        collision = placed;
                        break;
                    }
                }
                if (collision == null) break;
                int below = collision.bottom + dp(2);
                int above = collision.top - labelHeight - dp(2);
                if (below + labelHeight <= overlayHeight) y = below;
                else if (above >= 0) y = above;
                else break;
            }

            FrameLayout.LayoutParams childParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
            if (!newLabel) {
                FrameLayout.LayoutParams previous =
                        (FrameLayout.LayoutParams) label.getLayoutParams();
                int tolerance = dp(LABEL_POSITION_TOLERANCE_DP);
                // Gia tri OCR giao dong vai pixel: giu nguyen toa do cu.
                if (previous != null &&
                        Math.abs(previous.leftMargin - x) < tolerance &&
                        Math.abs(previous.topMargin - y) < tolerance) {
                    x = previous.leftMargin;
                    y = previous.topMargin;
                }
            }
            childParams.leftMargin = x;
            childParams.topMargin = y;
            occupied.add(new Rect(x, y, x + labelWidth, y + labelHeight));

            if (newLabel) {
                renderedLabels.put(key, label);
                overlayRoot.addView(label, childParams);
            } else {
                FrameLayout.LayoutParams previous =
                        (FrameLayout.LayoutParams) label.getLayoutParams();
                if (previous == null || previous.leftMargin != x || previous.topMargin != y) {
                    label.setLayoutParams(childParams);
                }
            }
        }

        // Chi bo nhan khong con phu hop; khong removeAllViews moi lan OCR.
        Iterator<Map.Entry<String, TextView>> iterator = renderedLabels.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, TextView> entry = iterator.next();
            if (!activeKeys.contains(entry.getKey())) {
                overlayRoot.removeView(entry.getValue());
                iterator.remove();
            }
        }
    }

    private void finishScan(int scanId) {
        if (scanId != frameId) return;
        scanInProgress = false;
        if (!running || !modelsReady) return;
        handler.removeCallbacks(scanRunnable);
        long waitMs = consecutiveOcrErrors >= 3 ? 6000 : SCAN_INTERVAL_MS;
        handler.postDelayed(scanRunnable, waitMs);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        running = false;
        frameId++;
        handler.removeCallbacks(scanRunnable);
        if (pendingCapture != null) handler.removeCallbacks(pendingCapture);
        imageWorker.shutdownNow();
        for (Runnable timeout : translationTimeouts.values()) {
            handler.removeCallbacks(timeout);
        }
        translationTimeouts.clear();
        inFlightTranslations.clear();
        if (overlayRoot != null) {
            try {
                windowManager.removeView(overlayRoot);
            } catch (RuntimeException error) {
                Log.w(TAG, "Không tháo được lớp phủ", error);
            }
            overlayRoot = null;
        }
        renderedLabels.clear();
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
}
