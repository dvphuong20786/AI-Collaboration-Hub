package com.dunggio.gametranslate;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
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
import android.text.Layout;
import android.text.TextUtils;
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
import java.util.concurrent.Future;
import java.security.GeneralSecurityException;

/**
 * Chụp màn hình với sự đồng ý của người dùng, OCR rồi dịch Anh sang Việt tại máy.
 * Một cửa sổ phủ duy nhất tránh chặn thao tác chạm trên Android 12 trở lên.
 */
public class GameTranslateService extends Service {
    public static final String ACTION_START = "com.dunggio.gametranslate.START";
    public static final String ACTION_STOP = "com.dunggio.gametranslate.STOP";
    public static final String ACTION_REFRESH = "com.dunggio.gametranslate.REFRESH";
    public static final String EXTRA_MODE = "translation_mode";
    public static final String PREF_MODE = "translation_mode";
    public static final String PREF_TEXT_SIZE_PERCENT = "text_size_percent";
    public static final String PREF_CONTROL_TRANSPARENCY = "control_transparency";
    public static final String PREF_TRANSLATION_PROVIDER = "translation_provider";
    public static final String PREF_GEMINI_STATUS = "gemini_last_status";
    public static final String PROVIDER_OFFLINE = "offline";
    public static final String PROVIDER_GEMINI = "gemini";
    public static final String MODE_CAPTION = "caption";
    public static final String MODE_MANUAL = "manual";
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";
    public static final String PREFS_NAME = "game_translate_status";
    public static final String PREF_LAST_ERROR = "last_error";

    private static final String TAG = "GameTranslateVI";
    private static final String CHANNEL_ID = "game_translate_active";
    private static final int NOTIFICATION_ID = 31;
    private static final long SCAN_INTERVAL_MS = 1800;
    // Cho bo ghep hinh ve it nhat vai khung sau khi an nhan, tranh OCR lai chu cu.
    private static final long HIDE_BEFORE_CAPTURE_MS = 110;
    private static final long WAIT_FOR_NEW_FRAME_MS = 65;
    private static final int MAX_CAPTURE_ATTEMPTS = 4;
    private static final int EMPTY_OCR_GRACE_SCANS = 1;
    private static final float AUTO_OCR_SCALE = 0.82f;
    private static final int MAX_LINES = 12;
    private static final int MAX_CAPTION_LINES = 3;
    private static final int MAX_IN_FLIGHT = 4;
    private static final int MAX_CACHED_LINES = 300;
    private static final long TRANSLATE_TIMEOUT_MS = 16000;
    private static final long TRANSLATE_RETRY_DELAY_MS = 12000;
    private static final int SO_LAN_DICH_TOI_DA = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService imageWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "game-translate-image");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private final ExecutorService onlineWorker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "game-translate-gemini");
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
    // Chỉ bản dịch thực sự đến từ Gemini mới được bỏ qua trong lượt online sau.
    // Cache ML Kit có thể tồn tại từ trước lúc người dùng chuyển nguồn dịch.
    private final Set<String> onlineConfirmedKeys = new HashSet<>();
    private String onlineCacheScope = "";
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
    private final Runnable lichThuLaiDich = this::requestPendingTranslations;
    private final Map<String, Integer> soLanDaThuDich =
            new LinkedHashMap<String, Integer>(100, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
                    return size() > 100;
                }
            };

    private WindowManager windowManager;
    private FrameLayout overlayRoot;
    private FloatingOverlayView floatingView;
    private String translationMode = MODE_MANUAL;
    private String translationProvider = PROVIDER_OFFLINE;
    private boolean onlineRefreshRequested;
    private boolean onlineFallbackForScan;
    private int onlineScanId = -1;
    private int onlineReadyScanId = -1;
    private int onlineSubmittedScanId = -1;
    private int onlineRequestsSent;
    private Future<?> onlineTask;
    private boolean labelsVisible = true;
    private float translationTextScale = 0.90f;
    private SharedPreferences translationPreferences;
    private SharedPreferences.OnSharedPreferenceChangeListener settingsListener;
    private boolean manualRefreshQueued;
    private boolean revealAfterManualRefresh;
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
        final int sourceLineHeight;
        final int sourceLineCount;

        RecognizedLine(String original, Rect bounds, int sourceLineHeight,
                int sourceLineCount) {
            this.original = original;
            this.bounds = bounds;
            this.sourceLineHeight = sourceLineHeight;
            this.sourceLineCount = sourceLineCount;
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
                capNhatKichThuocLopPhu();
            });
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        translationPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        translationTextScale = readTextScale(translationPreferences);
        settingsListener = (prefs, key) -> {
            if (PREF_GEMINI_STATUS.equals(key)) {
                handler.post(() -> {
                    if (floatingView != null) floatingView.capNhatTrangThaiGemini(
                            translationPreferences.getString(PREF_GEMINI_STATUS,
                                    "Chưa dùng Gemini Online"));
                });
                return;
            }
            if (GeminiModelPolicy.PREF_MODEL.equals(key)) {
                handler.post(() -> {
                    if (floatingView != null) floatingView.capNhatNguonDich(
                            translationProvider);
                });
                return;
            }
            if (GeminiKeyStore.PREF_SELECTED.equals(key)) {
                handler.post(() -> {
                    if (floatingView != null) floatingView.capNhatNguonDich(
                            translationProvider);
                });
                return;
            }
            if (PREF_TRANSLATION_PROVIDER.equals(key)) {
                handler.post(() -> {
                    if (!running || isCaptionMode()) return;
                    String chosen = translationPreferences.getString(
                            PREF_TRANSLATION_PROVIDER, PROVIDER_OFFLINE);
                    String next = PROVIDER_GEMINI.equals(chosen)
                            ? PROVIDER_GEMINI : PROVIDER_OFFLINE;
                    if (next.equals(translationProvider)) return;
                    // Chuyển nguồn không tự gửi Gemini: chờ lần bấm Dịch mới.
                    translationProvider = next;
                    if (onlineTask != null) onlineTask.cancel(true);
                    onlineScanId = -1;
                    onlineReadyScanId = -1;
                    onlineRefreshRequested = false;
                    onlineFallbackForScan = false;
                    if (floatingView != null) floatingView.capNhatNguonDich(next);
                    if (PROVIDER_OFFLINE.equals(next)) requestPendingTranslations();
                    updateNotification(PROVIDER_GEMINI.equals(next)
                            ? "Gemini đã chọn — bấm ⟳ Dịch để gửi chữ OCR"
                            : "ML Kit Offline — bấm ⟳ Dịch để làm mới");
                });
                return;
            }
            if (!PREF_TEXT_SIZE_PERCENT.equals(key)) return;
            handler.post(() -> {
                translationTextScale = readTextScale(translationPreferences);
                if (floatingView != null) floatingView.updateTextScale(translationTextScale);
                if (running && !isCaptionMode()) refreshOverlay();
            });
        };
        translationPreferences.registerOnSharedPreferenceChangeListener(settingsListener);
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
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // Dù chưa bấm Dịch, nút nổi phải nằm trong màn hình mới sau khi xoay máy.
        handler.post(() -> {
            if (running) capNhatKichThuocLopPhu();
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_REFRESH.equals(intent.getAction())) {
            // PendingIntent cũ có thể chạy sau khi phiên MediaProjection đã dừng.
            // Không giữ một Service mới tạo mà không có quyền chụp/foreground.
            if (!running) {
                stopSelf(startId);
                return START_NOT_STICKY;
            }
            requestManualRefresh();
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        if (!ACTION_START.equals(intent.getAction())) {
            // Không giữ service mới tạo khi nhận Intent không hợp lệ.
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        translationMode = MODE_CAPTION.equals(intent.getStringExtra(EXTRA_MODE))
                ? MODE_CAPTION : MODE_MANUAL;
        // Online chỉ được dùng khi tự bấm Dịch ở chế độ thủ công.
        translationProvider = !isCaptionMode() && PROVIDER_GEMINI.equals(
                translationPreferences.getString(PREF_TRANSLATION_PROVIDER, PROVIDER_OFFLINE))
                ? PROVIDER_GEMINI : PROVIDER_OFFLINE;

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
                        updateNotification(isCaptionMode()
                                ? "Phụ đề nổi tự động — kéo khung dịch để di chuyển"
                                : PROVIDER_GEMINI.equals(translationProvider)
                                ? "Gemini tùy chọn — bấm ⟳ Dịch để gửi chữ OCR"
                                : "Dịch offline đúng vị trí — bấm ⟳ Dịch để làm mới");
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
        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("GameTranslate VI — " +
                        (isCaptionMode() ? "Phụ đề nổi" : "Dịch đúng vị trí"))
                .setContentText(text)
                .setOngoing(true);
        if (!isCaptionMode()) {
            Intent refresh = new Intent(this, GameTranslateService.class)
                    .setAction(ACTION_REFRESH);
            PendingIntent refreshAction = PendingIntent.getService(this, 1, refresh,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(android.R.drawable.ic_menu_search, "Làm mới", refreshAction);
        }
        return builder.addAction(android.R.drawable.ic_menu_close_clear_cancel,
                "Dừng dịch", stopAction).build();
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
        // Lớp nhãn xuyên chạm; cụm nút là cửa sổ riêng chỉ nhận chạm tại nút.
        // Alpha < 0.8 để Android 12+ cho chạm xuyên qua lớp nhãn.
        params.alpha = 0.75f;
        return params;
    }

    private float readTextScale(SharedPreferences prefs) {
        int percent = prefs.getInt(PREF_TEXT_SIZE_PERCENT, 90);
        return Math.max(70, Math.min(110, percent)) / 100f;
    }

    private boolean isCaptionMode() {
        return MODE_CAPTION.equals(translationMode);
    }

    private void requestManualRefresh() {
        if (!running || !modelsReady || isCaptionMode()) return;
        if (PROVIDER_GEMINI.equals(translationProvider)) onlineRefreshRequested = true;
        // Người dùng bấm Dịch lại thì cho phép thử lại cả đoạn từng lỗi quá số lần.
        handler.removeCallbacks(lichThuLaiDich);
        translationRetryAt.clear();
        soLanDaThuDich.clear();
        // Dang an: van chup anh sach truoc, chi hien ban dich sau OCR moi.
        if (!labelsVisible) revealAfterManualRefresh = true;
        if (scanInProgress) {
            manualRefreshQueued = true;
            return;
        }
        handler.removeCallbacks(scanRunnable);
        handler.post(scanRunnable);
    }

    private void toggleLabelsVisibility() {
        if (!running || isCaptionMode()) return;
        // Lua chon truc tiep cua nguoi dung uu tien hon y dinh tu hien sau quet.
        revealAfterManualRefresh = false;
        setLabelsVisible(!labelsVisible);
    }

    private void setLabelsVisible(boolean visible) {
        labelsVisible = visible;
        if (overlayRoot != null) {
            // Giữ nhãn ẩn cho đến khi OCR hoàn tất; không nháy lại chữ cũ
            // trong lúc đang giải mã ảnh hoặc nhận dạng văn bản.
            overlayRoot.setVisibility(visible && !scanInProgress ?
                    View.VISIBLE : View.INVISIBLE);
        }
        if (floatingView != null) floatingView.updateTranslationVisibility(visible);
    }

    private void createOverlay() {
        DisplayMetrics metrics = screenMetrics();
        overlayWidth = metrics.widthPixels;
        overlayHeight = metrics.heightPixels;
        if (!isCaptionMode()) {
            // Chi che do thu cong moi dung nhan dich theo toa do tren toan man hinh.
            overlayRoot = new FrameLayout(this);
            overlayRoot.setClipChildren(false);
            overlayRoot.setClipToPadding(false);
            windowManager.addView(overlayRoot, overlayParams(overlayWidth, overlayHeight));
        }
        // Cua so nho co the keo: caption tu dong hoac nut lam moi thu cong.
        floatingView = new FloatingOverlayView(this, windowManager,
                isCaptionMode(), this::requestManualRefresh, this::toggleLabelsVisibility);
        floatingView.updateTextScale(translationTextScale);
        floatingView.show();
    }

    private void capNhatKichThuocLopPhu() {
        DisplayMetrics metrics = screenMetrics();
        if (overlayWidth != metrics.widthPixels || overlayHeight != metrics.heightPixels) {
            // Bỏ khung OCR cũ để không đưa tọa độ hướng cũ lên màn hình mới.
            frameId++;
            onlineScanId = -1;
            onlineReadyScanId = -1;
            onlineRefreshRequested = false;
            if (onlineTask != null) onlineTask.cancel(true);
            scanInProgress = false;
            manualRefreshQueued = false;
            revealAfterManualRefresh = false;
            if (pendingCapture != null) handler.removeCallbacks(pendingCapture);
            pendingCapture = null;
            overlayWidth = metrics.widthPixels;
            overlayHeight = metrics.heightPixels;
            currentLines.clear();
            renderedLabels.clear();
            consecutiveEmptyOcrScans = 0;
            if (overlayRoot != null) {
                overlayRoot.removeAllViews();
                windowManager.updateViewLayout(
                        overlayRoot, overlayParams(overlayWidth, overlayHeight));
                // Quét cũ có thể đang ẩn lớp chữ; không để INVISIBLE vĩnh viễn.
                overlayRoot.setVisibility(labelsVisible ? View.VISIBLE : View.INVISIBLE);
            }
            if (floatingView != null) floatingView.resizeDisplay(overlayWidth, overlayHeight);
            if (isCaptionMode() && floatingView != null) {
                floatingView.updateCaption("Đang nhận dạng chữ tiếng Anh...");
            }
            if (modelsReady && isCaptionMode()) {
                handler.removeCallbacks(scanRunnable);
                handler.post(scanRunnable);
            }
        }
    }

    private void updateCaptureAndOverlaySize() {
        capNhatKichThuocLopPhu();
        DisplayMetrics metrics = screenMetrics();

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
        if (PROVIDER_GEMINI.equals(translationProvider)) {
            if (onlineTask != null) onlineTask.cancel(true);
            onlineScanId = onlineRefreshRequested ? scanId : -1;
            onlineReadyScanId = -1;
            onlineRefreshRequested = false;
            onlineFallbackForScan = false;
        }
        // Quet thu cong: an toan bo lop nhan truoc khi chup (ke ca dang an),
        // bo hang doi cu de doc dung trang game hien tai.
        boolean manualCapture = overlayRoot != null;
        long previousTimestamp = 0L;
        if (manualCapture) {
            overlayRoot.setVisibility(View.INVISIBLE);
            // Rut het hang doi va nho moc timestamp cua nguon anh. Timestamp
            // MediaProjection khong nhat thiet cung he quy chieu voi SystemClock.
            Image stale = null;
            try {
                if (imageReader != null) stale = imageReader.acquireLatestImage();
                if (stale != null) previousTimestamp = stale.getTimestamp();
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
        final long oldTimestamp = previousTimestamp;
        pendingCapture = () -> captureFrame(scanId, 0, oldTimestamp);
        handler.postDelayed(pendingCapture, manualCapture ? HIDE_BEFORE_CAPTURE_MS : 0);
    }

    private void captureFrame(int scanId, int attempt, long oldTimestamp) {
        pendingCapture = null;
        if (!running || scanId != frameId || imageReader == null) {
            finishScan(scanId);
            return;
        }
        Image image = null;
        boolean failed = false;
        boolean staleFrame = false;
        try {
            image = imageReader.acquireLatestImage();
            if (image != null && !CaptureFrameFreshness.isFresh(
                    oldTimestamp, image.getTimestamp())) {
                image.close();
                image = null;
                staleFrame = true;
            }
        } catch (RuntimeException error) {
            if (image != null) {
                try {
                    image.close();
                } catch (RuntimeException closeError) {
                    Log.w(TAG, "Khong dong duoc khung hinh loi", closeError);
                }
                image = null;
            }
            failed = true;
            reportOcrError(error);
        }
        if (image == null && !failed && attempt + 1 < MAX_CAPTURE_ATTEMPTS) {
            // Khong OCR khung cu: doi anh moi sau khi nhan da an.
            // Sau khi xoay may/doi Surface, khung dau tien co the chua toi.
            pendingCapture = () -> captureFrame(scanId, attempt + 1, oldTimestamp);
            handler.postDelayed(pendingCapture, WAIT_FOR_NEW_FRAME_MS);
            return;
        }
        // Không hiện nhãn cũ trong lúc giải mã/OCR ảnh mới.
        // finishScan() sẽ khôi phục lớp phủ sau khi nhãn đã được cập nhật.
        if (image == null) {
            if (!failed) reportOcrError(new IllegalStateException(
                    staleFrame ? "Chưa có khung hình mới sau khi ẩn lớp dịch"
                            : "Chưa nhận được khung hình từ MediaProjection"));
            finishScan(scanId);
            return;
        }
        final Image captured = image;
        final int sourceWidth = captureWidth;
        final int sourceHeight = captureHeight;
        final int displayWidth = overlayWidth;
        final int displayHeight = overlayHeight;
        // Bo ca khung phu de va nut Lam moi khoi OCR de khong tu dich chinh minh.
        final Rect excluded = floatingView != null ? floatingView.getBounds() : null;
        try {
            imageWorker.execute(() -> decodeFrameOnWorker(captured, sourceWidth,
                    sourceHeight, scanId, excluded, displayWidth, displayHeight));
        } catch (RejectedExecutionException error) {
            captured.close();
            if (running) reportOcrError(error);
            finishScan(scanId);
        }
    }

    private Bitmap scaledBitmapFromImage(Image image, int width, int height,
                                         Rect excluded, int displayWidth, int displayHeight) {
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
            // Che do thu cong: giu nguyen do phan giai cho font game nho.
            // Phu de tu dong van thu nho de giam tai CPU/RAM.
            float scale = isCaptionMode() ? AUTO_OCR_SCALE : 1.0f;
            int outputWidth = Math.max(1, Math.round(width * scale));
            int outputHeight = Math.max(1, Math.round(height * scale));
            Bitmap small = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888);
            try {
                Paint filter = new Paint(Paint.FILTER_BITMAP_FLAG);
                Canvas canvas = new Canvas(small);
                canvas.drawBitmap(padded, new Rect(0, 0, width, height),
                        new Rect(0, 0, outputWidth, outputHeight), filter);
                // Panel phu de van hien tren man hinh, nhung vung pixel nay
                // khong duoc OCR. Khong can an/hien panel de lay anh sach.
                if (excluded != null && displayWidth > 0 && displayHeight > 0) {
                    float sx = outputWidth / (float) displayWidth;
                    float sy = outputHeight / (float) displayHeight;
                    Paint mask = new Paint();
                    mask.setColor(Color.BLACK);
                    canvas.drawRect(Math.max(0, excluded.left * sx - 4),
                            Math.max(0, excluded.top * sy - 4),
                            Math.min(outputWidth, excluded.right * sx + 4),
                            Math.min(outputHeight, excluded.bottom * sy + 4), mask);
                }
                return small;
            } catch (RuntimeException | OutOfMemoryError error) {
                small.recycle();
                throw error;
            }
        } finally {
            padded.recycle();
        }
    }

    private void decodeFrameOnWorker(Image image, int width, int height, int scanId,
                                     Rect excluded, int displayWidth, int displayHeight) {
        Bitmap bitmap = null;
        Throwable failure = null;
        try {
            bitmap = scaledBitmapFromImage(image, width, height,
                    excluded, displayWidth, displayHeight);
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
                    .addOnFailureListener(error -> {
                        if (running && scanId == frameId) reportOcrError(error);
                    })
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
        List<OcrParagraphGrouper.Line> raw = new ArrayList<>();
        float scaleX = overlayWidth / (float) ocrWidth;
        float scaleY = overlayHeight / (float) ocrHeight;
        Rect panelBounds = floatingView != null ? floatingView.getBounds() : null;
        for (Text.TextBlock block : recognized.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                String original = line.getText().trim();
                Rect box = line.getBoundingBox();
                if (box == null || !OcrQualityPolicy.chapNhanDong(
                        original, line.getConfidence())) continue;
                Rect position = new Rect(
                        Math.round(box.left * scaleX), Math.round(box.top * scaleY),
                        Math.round(box.right * scaleX), Math.round(box.bottom * scaleY));
                if (panelBounds != null && Rect.intersects(panelBounds, position)) continue;
                raw.add(new OcrParagraphGrouper.Line(original,
                        position.left, position.top, position.right, position.bottom));
            }
        }
        // Dich ca doan van (ca khi dong sau bat dau bang chu hoa) giup
        // ML Kit co ngu canh va tranh nhieu nhan nho de len nhau.
        List<RecognizedLine> candidates = new ArrayList<>();
        for (OcrParagraphGrouper.Line paragraph :
                OcrParagraphGrouper.group(raw, dp(40), dp(12))) {
            candidates.add(new RecognizedLine(paragraph.text,
                    new Rect(paragraph.left, paragraph.top,
                            paragraph.right, paragraph.bottom),
                    paragraph.originalLineHeight, paragraph.lineCount));
        }
        candidates.sort(Comparator.comparingInt(this::lineScore).reversed());
        // OCR doi khi bo sot toan bo chu o mot khung hinh. Khong nhap nhay
        // xoa overlay chi vi mot lan quet rong.
        if (candidates.isEmpty() && OcrQualityPolicy.giuNhanCuSauQuetRong(
                isCaptionMode(), !currentLines.isEmpty(),
                consecutiveEmptyOcrScans, EMPTY_OCR_GRACE_SCANS)) {
            consecutiveEmptyOcrScans++;
            return;
        }
        consecutiveEmptyOcrScans = 0;
        currentLines.clear();
        currentLines.addAll(candidates.subList(0, Math.min(MAX_LINES, candidates.size())));
        // Mau cau lenh game ro rang duoc dich bang tu dien nho, offline.
        // Cac cau khac tiep tuc dung mo hinh ML Kit Anh -> Viet.
        for (RecognizedLine line : currentLines) {
            String reliable = GameTranslationRules.tryTranslate(line.original);
            if (reliable != null) translationCache.put(line.original, reliable);
        }
        refreshOverlay();

        // Chỉ sau khi OCR của đúng lượt quét này cập nhật currentLines
        // mới được gửi Gemini; callback dịch offline cũ có thể về sớm hơn.
        if (PROVIDER_GEMINI.equals(translationProvider)) onlineReadyScanId = frameId;

        // Khi bam Dich luc dang An, khong hien nhan cu truoc capture.
        // OCR da cap nhat vi tri moi xong thi bat nhan va doi nut thanh An.
        if (revealAfterManualRefresh && !manualRefreshQueued && !currentLines.isEmpty()) {
            revealAfterManualRefresh = false;
            setLabelsVisible(true);
        }

        requestPendingTranslations();
    }

    private void requestPendingTranslations() {
        handler.removeCallbacks(lichThuLaiDich);
        if (!running || !modelsReady || currentLines.isEmpty()) return;
        if (PROVIDER_GEMINI.equals(translationProvider) && !onlineFallbackForScan) {
            // Mở service/đổi màn không tự gọi API. Chỉ scan bắt nguồn từ
            // nút Dịch mới gửi một batch; lượt quét bị thay thế không gửi.
            if (onlineScanId == frameId && onlineReadyScanId == frameId &&
                    !manualRefreshQueued) {
                requestGeminiBatch();
            }
            return;
        }
        List<String> visible = new ArrayList<>(currentLines.size());
        for (RecognizedLine line : currentLines) visible.add(line.original);
        long nowMs = SystemClock.elapsedRealtime();
        List<String> ready = TranslationQueuePolicy.selectPending(
                visible, translationCache.keySet(), inFlightTranslations,
                translationRetryAt, nowMs, MAX_IN_FLIGHT);
        for (String original : ready) requestTranslation(original);
        long delayMs = TranslationQueuePolicy.tinhThoiGianChoThuLai(visible,
                translationCache.keySet(), inFlightTranslations, translationRetryAt, nowMs);
        if (delayMs > 0) handler.postDelayed(lichThuLaiDich, delayMs);
    }

    private void chuyenOfflineViHetHanMuc(String reason) {
        // Chuyển thực sự sang Offline, không chỉ fallback riêng lượt quét.
        translationProvider = PROVIDER_OFFLINE;
        onlineRefreshRequested = false;
        onlineFallbackForScan = true;
        onlineScanId = -1;
        onlineReadyScanId = -1;
        translationPreferences.edit()
                .putString(PREF_TRANSLATION_PROVIDER, PROVIDER_OFFLINE)
                .putString(PREF_GEMINI_STATUS, reason).apply();
        if (floatingView != null) floatingView.capNhatNguonDich(PROVIDER_OFFLINE);
        updateNotification(reason);
    }

    private void chuyenKeyKeTiepHoacOffline(String oldProject, String model, String reason) {
        // Mỗi tên project trong file được hiểu là một quota độc lập.
        // Không tự thử nhiều API trong một lần bấm Dịch: câu thiếu được
        // ML Kit xử lý, lần bấm sau mới dùng key vừa chuyển.
        List<String> projects = GeminiKeyStore.danhSachDuAn(this);
        int start = projects.indexOf(oldProject);
        for (int offset = 1; offset <= projects.size(); offset++) {
            int index = (start + offset) % projects.size();
            String next = projects.get(index);
            if (next.equals(oldProject) || !GeminiUsageStats.conHanMuc(this, next, model)) {
                continue;
            }
            GeminiKeyStore.chonDuAn(this, next);
            onlineFallbackForScan = true;
            if (floatingView != null) floatingView.capNhatNguonDich(translationProvider);
            String message = reason + " — đã chuyển sang project " + next +
                    "; bấm Dịch lần sau để dùng key mới";
            translationPreferences.edit().putString(PREF_GEMINI_STATUS, message).apply();
            updateNotification(message);
            return;
        }
        chuyenOfflineViHetHanMuc(reason + " — không còn project khả dụng, đã chọn Offline");
    }

    private void requestGeminiBatch() {
        if (onlineSubmittedScanId == frameId) return;
        onlineSubmittedScanId = frameId;
        final String project = GeminiKeyStore.tenDuAnDaChon(this);
        final String model = GeminiModelPolicy.normalize(translationPreferences.getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        // Bản dịch cache của project/model cũ không được chặn việc thử
        // project/model mới khi người dùng chủ động bấm Dịch.
        String scope = project + "|" + model;
        if (!scope.equals(onlineCacheScope)) {
            onlineConfirmedKeys.clear();
            onlineCacheScope = scope;
        }
        List<String> visible = new ArrayList<>(currentLines.size());
        for (RecognizedLine line : currentLines) visible.add(line.original);
        // Cache có giới hạn LRU: không giữ mãi trạng thái "đã dịch online"
        // khi chính bản dịch đã bị đẩy khỏi cache, tránh bỏ trống chữ sau này.
        onlineConfirmedKeys.retainAll(translationCache.keySet());
        Set<String> alreadyOnline = new HashSet<>(onlineConfirmedKeys);
        // Cache offline (kể cả từ trước khi chuyển nguồn) không được ngăn
        // người dùng chủ động thử lại bằng Gemini trên cùng màn hình.
        List<String> needTranslation = GeminiRequestPolicy.chonDoanCanDich(
                visible, alreadyOnline);
        if (needTranslation.isEmpty()) return;

        String apiKey;
        try {
            apiKey = GeminiKeyStore.doc(this);
        } catch (GeneralSecurityException error) {
            apiKey = null;
            rememberError("Không đọc được khóa Gemini. Hãy nhập lại trong ứng dụng.");
        }
        if (!GeminiRequestPolicy.duocGui(isCaptionMode() == false,
                onlineScanId == frameId, apiKey != null, onlineRequestsSent)) {
            chuyenOfflineViHetHanMuc(apiKey == null
                    ? "Gemini thiếu khóa — đã chọn Offline"
                    : "Gemini đạt 20 lượt/phiên — đã chọn Offline");
            requestPendingTranslations();
            return;
        }
        final int requestedScan = frameId;
        final String secret = apiKey;
        // Giới hạn cục bộ theo project/model; nếu key hiện tại đạt ngưỡng,
        // chỉ chuyển đến project khác do người dùng nhập, không đổi billing.
        if (!GeminiUsageStats.thuGhiLuotGui(this, project, model)) {
            chuyenKeyKeTiepHoacOffline(project, model,
                    "Gemini đạt ngưỡng lượt/phút hoặc ngày của app");
            requestPendingTranslations();
            return;
        }
        onlineRequestsSent++;
        try {
            onlineTask = onlineWorker.submit(() -> {
                GeminiTranslationClient.Result translated = null;
                String failure = null;
                try {
                    translated = GeminiTranslationClient.dichCacDoan(
                            needTranslation, secret, model);
                    GeminiUsageStats.ghiToken(this, project, model, translated.totalTokens);
                } catch (Exception error) {
                    // Không đưa văn bản OCR hoặc khóa vào log.
                    failure = error instanceof java.io.IOException ? error.getMessage()
                            : "Lỗi dịch online";
                }
                final GeminiTranslationClient.Result result = translated;
                final String errorText = failure;
                handler.post(() -> {
                    if (!running || requestedScan != frameId ||
                            !PROVIDER_GEMINI.equals(translationProvider)) return;
                    if (result != null) {
                        for (Map.Entry<String, String> entry : result.lines.entrySet()) {
                            if (containsCurrentLine(entry.getKey())) {
                                translationCache.put(entry.getKey(), entry.getValue());
                                onlineConfirmedKeys.add(entry.getKey());
                            }
                        }
                        refreshOverlay();
                        translationPreferences.edit().putString(PREF_GEMINI_STATUS,
                                "Gemini " + GeminiModelPolicy.modelId(model) +
                                " đã dịch · " + result.totalTokens + " tokens phản hồi").apply();
                    } else {
                        rememberError("Gemini online không khả dụng: " + errorText);
                        if (errorText != null && errorText.contains("HTTP 429")) {
                            GeminiUsageStats.ghi429(this, project, model);
                            chuyenKeyKeTiepHoacOffline(project, model,
                                    "Google trả 429 cho project " + project);
                        } else {
                            String detail = errorText != null && errorText.contains("HTTP 404")
                                    && GeminiModelPolicy.MODE_FLASH.equals(model)
                                    ? "Flash 2.5 không khả dụng với project này (404); " +
                                            "hãy thử Flash-Lite 3.1"
                                    : errorText;
                            translationPreferences.edit().putString(PREF_GEMINI_STATUS,
                                    "Gemini lỗi: " + detail +
                                    " — đang dùng ML Kit dự phòng").apply();
                            updateNotification("Gemini lỗi; tiếp tục dịch offline trên điện thoại.");
                        }
                    }
                    // Một batch thiếu vài câu không được bỏ trắng: dịch tiếp
                    // phần còn thiếu bằng ML Kit, không tự gửi lại API online.
                    onlineFallbackForScan = true;
                    requestPendingTranslations();
                });
            });
        } catch (RejectedExecutionException error) {
            onlineFallbackForScan = true;
            requestPendingTranslations();
        }
    }

    private void requestTranslation(String original) {
        inFlightTranslations.add(original);
        soLanDaThuDich.put(original, soLanDaThuDich.getOrDefault(original, 0) + 1);
        Runnable timeout = new Runnable() {
            @Override
            public void run() {
                if (translationTimeouts.get(original) != this) return;
                releaseTranslationRequest(original, this);
                datLichThuLaiNeuCan(original);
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
                    .addOnCompleteListener(task -> {
                        // Một callback duy nhất xử lý cả success/failure/cancel/empty.
                        // Tránh vòng lặp dịch vô hạn khi ML Kit trả chuỗi rỗng.
                        if (!running || translationTimeouts.get(original) != timeout) return;
                        try {
                            String value = task.isSuccessful() ? task.getResult() : null;
                            if (task.isSuccessful() &&
                                    OcrQualityPolicy.chapNhanBanDich(original, value)) {
                                consecutiveTranslateErrors = 0;
                                translationRetryAt.remove(original);
                                soLanDaThuDich.remove(original);
                                // Callback ML Kit cũ không được ghi đè một
                                // bản dịch online đã nhận cho cùng đoạn chữ.
                                if (!PROVIDER_GEMINI.equals(translationProvider) ||
                                        !onlineConfirmedKeys.contains(original)) {
                                    translationCache.put(original, value.trim());
                                }
                                if (containsCurrentLine(original)) refreshOverlay();
                            } else if (task.isSuccessful() && value != null &&
                                    !value.trim().isEmpty()) {
                                // Kết quả bất thường: đừng vẽ đoạn rác lên game
                                // và đừng gửi lại cùng đầu vào liên tục.
                                translationRetryAt.put(original, Long.MAX_VALUE);
                                Log.w(TAG, "Bỏ bản dịch dài bất thường (" +
                                        original.length() + " -> " + value.length() + ")");
                            } else {
                                datLichThuLaiNeuCan(original);
                                if (task.isCanceled()) {
                                    Log.w(TAG, "Yêu cầu dịch bị hủy");
                                } else if (task.getException() != null) {
                                    Log.w(TAG, "Không dịch được đoạn (độ dài " +
                                            original.length() + ")", task.getException());
                                } else {
                                    Log.w(TAG, "ML Kit trả bản dịch trống");
                                }
                                if (++consecutiveTranslateErrors == 3) {
                                    rememberError("Mô hình dịch liên tục báo lỗi. Hãy thử khởi động lại.");
                                    updateNotification("Dịch gặp lỗi. Kiểm tra mô hình và thử khởi động lại.");
                                }
                            }
                        } finally {
                            releaseTranslationRequest(original, timeout);
                        }
                    });
        } catch (RuntimeException error) {
            releaseTranslationRequest(original, timeout);
            datLichThuLaiNeuCan(original);
            Log.w(TAG, "Lỗi gọi ML Kit Translation", error);
        }
    }

    private void datLichThuLaiNeuCan(String original) {
        // Giới hạn hai lần xử lý để không gửi lại vô hạn khi model gặp lỗi cố định.
        int attempts = soLanDaThuDich.getOrDefault(original, 0);
        long when = attempts >= SO_LAN_DICH_TOI_DA
                ? Long.MAX_VALUE : SystemClock.elapsedRealtime() + TRANSLATE_RETRY_DELAY_MS;
        translationRetryAt.put(original, when);
    }

    private void releaseTranslationRequest(String original, Runnable timeout) {
        // Task cũ về muộn không được xóa trạng thái Task mới cùng nội dung.
        if (translationTimeouts.get(original) != timeout) return;
        handler.removeCallbacks(timeout);
        translationTimeouts.remove(original);
        inFlightTranslations.remove(original);
        // Hoan thanh 1 slot -> cap slot cho dong OCR con lai, ke ca khi
        // nguoi dung chon che do thu cong va khong quet tiep.
        if (running) handler.post(this::requestPendingTranslations);
    }

    private boolean containsCurrentLine(String original) {
        for (RecognizedLine line : currentLines) {
            if (original.equals(line.original)) return true;
        }
        return false;
    }

    private void refreshOverlay() {
        if (isCaptionMode()) {
            refreshCaption();
            return;
        }
        if (overlayRoot == null) return;
        Set<String> activeKeys = new HashSet<>();
        Map<String, Integer> repeated = new HashMap<>();
        List<Rect> occupied = new ArrayList<>();
        // Bo cuc xuong theo thu tu doc, nhung hang doi dich van uu tien
        // cau thoai theo diem so. Tranh doan duoi che doan phia tren.
        List<RecognizedLine> placementOrder = new ArrayList<>(currentLines);
        placementOrder.sort((a, b) -> {
            int order = Integer.compare(a.bounds.top, b.bounds.top);
            return order != 0 ? order : Integer.compare(a.bounds.left, b.bounds.left);
        });
        // BoundingBox OCR la toa do man hinh. Toa do trong FrameLayout
        // lai tinh tu goc cua window overlay, co the lech tren Samsung
        // landscape do inset/cutout. Chuyen dung he toa do moi lan ve.
        int[] windowOrigin = new int[2];
        overlayRoot.getLocationOnScreen(windowOrigin);
        int contentWidth = overlayRoot.getWidth() > 0 ? overlayRoot.getWidth() : overlayWidth;
        int contentHeight = overlayRoot.getHeight() > 0 ? overlayRoot.getHeight() : overlayHeight;

        for (RecognizedLine line : placementOrder) {
            String translated = translationCache.get(line.original);
            if (translated == null || translated.isEmpty() ||
                    translated.equalsIgnoreCase(line.original)) continue;
            int occurrence = repeated.containsKey(line.original) ?
                    repeated.get(line.original) : 0;
            repeated.put(line.original, occurrence + 1);
            String key = line.original.length() + ":" + line.original + ":" + occurrence;

            TextView label = renderedLabels.get(key);
            boolean newLabel = label == null;
            if (newLabel) {
                label = new TextView(this);
                label.setTextColor(Color.WHITE);
                label.setPadding(dp(2), dp(1), dp(2), dp(1));
                GradientDrawable background = new GradientDrawable();
                background.setColor(Color.rgb(8, 13, 22));
                background.setCornerRadius(dp(3));
                label.setBackground(background);
            }
            // Khong rut gon giua cau: chi hien nhan khi tat ca dong du cho.
            label.setMaxLines(Integer.MAX_VALUE);
            label.setEllipsize(null);
            if (!translated.contentEquals(label.getText())) label.setText(translated);
            float sourceSp = line.sourceLineHeight /
                    getResources().getDisplayMetrics().scaledDensity * 0.86f;
            float preferredSp = Math.max(8f, Math.min(16f,
                    sourceSp * translationTextScale));

            // Trung goc toa do voi dong chu tieng Anh goc.
            int x = Math.max(0, Math.min(contentWidth - 1,
                    line.bounds.left - windowOrigin[0]));
            int y = Math.max(0, Math.min(contentHeight - 1,
                    line.bounds.top - windowOrigin[1]));
            int maxHeight = Math.max(1, contentHeight - y);
            // Khong keo hop doan van xuong de mat doan goc phia duoi.
            for (RecognizedLine other : currentLines) {
                if (other == line || other.bounds.top <= line.bounds.top ||
                        Math.abs(other.bounds.left - line.bounds.left) > dp(40)) continue;
                maxHeight = Math.min(maxHeight,
                        Math.max(1, other.bounds.top - line.bounds.top - dp(2)));
            }
            label.setMaxHeight(maxHeight);
            int availableWidth = Math.max(1, contentWidth - x - dp(2));
            int wantedWidth = Math.max(dp(72),
                    Math.round(line.bounds.width() *
                            (line.sourceLineCount > 1 ? 1.45f : 1.25f)) + dp(6));
            // Khong de van ban mot la bai tran sang cot la bai ke ben.
            for (RecognizedLine other : currentLines) {
                if (other == line) continue;
                int otherX = other.bounds.left - windowOrigin[0];
                boolean similarRow = other.bounds.top <= line.bounds.bottom + dp(12) &&
                        other.bounds.bottom >= line.bounds.top - dp(12);
                if (similarRow && otherX > x + dp(24)) {
                    wantedWidth = Math.min(wantedWidth, otherX - x - dp(6));
                }
            }
            int maxWidth = Math.max(1, Math.min(availableWidth, wantedWidth));
            label.setMaxWidth(maxWidth);

            // Giữ neo tại chữ gốc; thử giảm cỡ font trước nếu nhãn va nhau.
            // Chỉ chấp nhận phần giao nhau tối đa 3dp mỗi chiều.
            boolean canShow = false;
            for (int attempt = 0; attempt < 3; attempt++) {
                float sizeSp = attempt == 0 ? preferredSp :
                        attempt == 1 ? Math.max(8f, preferredSp - 1.5f) : 8f;
                label.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
                label.measure(
                        View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
                        View.MeasureSpec.makeMeasureSpec(
                                maxHeight, View.MeasureSpec.AT_MOST));
                Layout layout = label.getLayout();
                if (layout == null || layout.getLineCount() == 0 ||
                        layout.getLineEnd(layout.getLineCount() - 1) < translated.length() ||
                        layout.getHeight() + label.getCompoundPaddingTop() +
                                label.getCompoundPaddingBottom() > maxHeight) {
                    // Neu khong the doc tron cau thi khong ve phan bi cat.
                    // Ban dich day du van co trong bang ⚙.
                    continue;
                }
                Rect proposed = new Rect(x, y,
                        x + label.getMeasuredWidth(), y + label.getMeasuredHeight());
                boolean crowded = false;
                for (Rect previous : occupied) {
                    int overlapX = Math.min(previous.right, proposed.right) -
                            Math.max(previous.left, proposed.left);
                    int overlapY = Math.min(previous.bottom, proposed.bottom) -
                            Math.max(previous.top, proposed.top);
                    if (overlapX > dp(3) && overlapY > dp(3)) {
                        crowded = true;
                        break;
                    }
                }
                if (!crowded) {
                    occupied.add(proposed);
                    canShow = true;
                    break;
                }
            }
            // Neu khong du cho: bo nhan uu tien thap, khong che mat nhan khac.
            if (!canShow) continue;
            activeKeys.add(key);

            FrameLayout.LayoutParams childParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT);
            childParams.leftMargin = x;
            childParams.topMargin = y;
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

        Iterator<Map.Entry<String, TextView>> iterator = renderedLabels.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, TextView> entry = iterator.next();
            if (!activeKeys.contains(entry.getKey())) {
                overlayRoot.removeView(entry.getValue());
                iterator.remove();
            }
        }
        capNhatNoiDungDayDu();
    }

    private void capNhatNoiDungDayDu() {
        if (floatingView == null || isCaptionMode()) return;
        List<RecognizedLine> cacDoanTheoViTri = new ArrayList<>(currentLines);
        cacDoanTheoViTri.sort((a, b) -> {
            int order = Integer.compare(a.bounds.top, b.bounds.top);
            return order != 0 ? order : Integer.compare(a.bounds.left, b.bounds.left);
        });
        StringBuilder noiDungDayDu = new StringBuilder();
        for (RecognizedLine line : cacDoanTheoViTri) {
            String translated = translationCache.get(line.original);
            if (translated == null || translated.trim().isEmpty() ||
                    translated.equalsIgnoreCase(line.original)) continue;
            if (noiDungDayDu.length() > 0) noiDungDayDu.append("\n\n");
            noiDungDayDu.append("• ").append(translated.trim());
        }
        floatingView.capNhatBanDichDayDu(noiDungDayDu.length() == 0
                ? "Chưa có bản dịch. Hãy bấm ⟳ Dịch." : noiDungDayDu.toString());
    }

    private void refreshCaption() {
        if (floatingView == null) return;
        List<RecognizedLine> ready = new ArrayList<>();
        for (RecognizedLine line : currentLines) {
            String translated = translationCache.get(line.original);
            if (translated == null || translated.trim().isEmpty()) continue;
            ready.add(line);
            if (ready.size() >= MAX_CAPTION_LINES) break;
        }
        if (ready.isEmpty()) {
            floatingView.updateCaption(currentLines.isEmpty()
                    ? "Chưa thấy chữ tiếng Anh."
                    : "Đang dịch chữ tiếng Anh...");
            return;
        }
        // Chon theo do uu tien, nhung hien thi theo thu tu doc tren man hinh.
        ready.sort((a, b) -> {
            int vertical = Integer.compare(a.bounds.top, b.bounds.top);
            return vertical != 0 ? vertical : Integer.compare(a.bounds.left, b.bounds.left);
        });
        StringBuilder caption = new StringBuilder();
        for (RecognizedLine line : ready) {
            String translated = translationCache.get(line.original);
            if (translated == null) continue;
            String clean = translated.replace('\n', ' ').replace('\r', ' ').trim();
            if (clean.isEmpty()) continue;
            if (caption.length() > 0) caption.append("\n");
            caption.append("• ").append(clean);
        }
        floatingView.updateCaption(caption.length() == 0
                ? "Đang dịch chữ tiếng Anh..." : caption.toString());
    }

    private void finishScan(int scanId) {
        if (scanId != frameId) return;
        scanInProgress = false;
        if (!running || !modelsReady) return;
        handler.removeCallbacks(scanRunnable);
        if (!isCaptionMode()) {
            // Khong lap tu dong: giu nguyen nhan dich den khi nguoi dung bam Lam moi.
            if (manualRefreshQueued) {
                manualRefreshQueued = false;
                handler.post(scanRunnable);
            } else {
                // Quet loi/rong khong duoc tu bat chu cu o lan quet khac.
                revealAfterManualRefresh = false;
                if (overlayRoot != null) {
                    overlayRoot.setVisibility(labelsVisible ? View.VISIBLE : View.INVISIBLE);
                }
            }
            return;
        }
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
        if (translationPreferences != null && settingsListener != null) {
            translationPreferences.unregisterOnSharedPreferenceChangeListener(settingsListener);
        }
        running = false;
        frameId++;
        handler.removeCallbacks(scanRunnable);
        handler.removeCallbacks(lichThuLaiDich);
        if (pendingCapture != null) handler.removeCallbacks(pendingCapture);
        imageWorker.shutdownNow();
        if (onlineTask != null) onlineTask.cancel(true);
        onlineWorker.shutdownNow();
        for (Runnable timeout : translationTimeouts.values()) {
            handler.removeCallbacks(timeout);
        }
        translationTimeouts.clear();
        inFlightTranslations.clear();
        if (floatingView != null) {
            try {
                floatingView.remove();
            } catch (RuntimeException error) {
                Log.w(TAG, "Khong thao duoc khung noi", error);
            }
            floatingView = null;
        }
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
