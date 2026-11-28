package com.dunggio.gametranslate;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_SCREEN_CAPTURE = 101;
    private static final int REQUEST_IMPORT_GEMINI_KEYS = 109;
    private TextView status;
    private SeekBar textSizeBar;
    private TextView textSizeLabel;
    private TextView geminiKeyStatus;
    private LinearLayout geminiProjectList;
    private RadioGroup providerOptions;
    private int offlineButtonId;
    private int onlineButtonId;
    private RadioGroup modelOptions;
    private int flashModelButtonId;
    private int liteModelButtonId;
    private boolean pendingOnlineSelection;
    private boolean hienGeminiKeys;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Bản hiện tại chỉ hỗ trợ bấm Dịch thủ công đúng vị trí.
        // Ghi đè tùy chọn phụ đề cũ khi nâng cấp từ bản trước.
        SharedPreferences prefs = getSharedPreferences(
                GameTranslateService.PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putString(GameTranslateService.PREF_MODE,
                GameTranslateService.MODE_MANUAL).apply();
        try {
            int imported = GeminiKeyStore.napDanhSachDongGoi(this, false);
            if (imported > 0) {
                prefs.edit().putString(GameTranslateService.PREF_GEMINI_STATUS,
                        "Đã nạp " + imported + " project từ APK; chưa gọi API").apply();
            }
        } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
            prefs.edit().putString(GameTranslateService.PREF_GEMINI_STATUS,
                    "Không nạp được key đóng gói: " + error.getMessage()).apply();
        }
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(35), dp(22), dp(22));
        content.setBackgroundColor(Color.rgb(249, 250, 252));

        ImageView anhDuAn = new ImageView(this);
        anhDuAn.setImageResource(R.drawable.project_avatar);
        anhDuAn.setContentDescription("Ảnh đại diện dự án GameTranslate VI");
        anhDuAn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams kichThuocAnh =
                new LinearLayout.LayoutParams(dp(96), dp(96));
        kichThuocAnh.gravity = Gravity.CENTER_HORIZONTAL;
        kichThuocAnh.bottomMargin = dp(12);
        content.addView(anhDuAn, kichThuocAnh);

        TextView title = new TextView(this);
        title.setText("GameTranslate VI");
        title.setTextSize(25);
        title.setTextColor(Color.rgb(20, 34, 52));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(title);

        TextView description = new TextView(this);
        description.setText("Dịch chữ tiếng Anh trong game sang tiếng Việt, hiện trực tiếp trên màn hình game.\n\n" +
                "• Không cần root và không sửa game.\n" +
                "• Lần đầu cần Wi-Fi để tải mô hình dịch.\n" +
                "• Cần cho phép hiển thị đè và chụp toàn màn hình.\n" +
                "• Đúng vị trí: nhấn ⟳ Dịch; Ẩn / Hiện để chơi tiếp; ⚙ để chỉnh ngay trên game.\n" +
                "• Có thể dừng ở thanh thông báo.\n\n" +
                "Tác giả: phuongdv · Liên hệ: 0855550200");
        description.setTextSize(16);
        description.setTextColor(Color.rgb(58, 68, 78));
        description.setPadding(0, dp(18), 0, dp(24));
        content.addView(description);

        TextView providerTitle = new TextView(this);
        providerTitle.setText("PHƯƠNG THỨC DỊCH");
        providerTitle.setTextSize(15);
        providerTitle.setTextColor(Color.rgb(20, 34, 52));
        providerTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        providerTitle.setPadding(0, dp(18), 0, 0);
        content.addView(providerTitle);
        RadioGroup providerGroup = new RadioGroup(this);
        providerGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton offlineOption = new RadioButton(this);
        offlineOption.setId(View.generateViewId());
        offlineOption.setText("ML Kit Offline — mặc định, không gửi chữ qua Internet");
        RadioButton onlineOption = new RadioButton(this);
        onlineOption.setId(View.generateViewId());
        onlineOption.setText("Gemini Online — chỉ khi bấm Dịch thủ công");
        providerGroup.addView(offlineOption);
        providerGroup.addView(onlineOption);
        providerOptions = providerGroup;
        offlineButtonId = offlineOption.getId();
        onlineButtonId = onlineOption.getId();
        boolean savedOnline = hasGeminiKey() && GameTranslateService.PROVIDER_GEMINI.equals(
                prefs.getString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                        GameTranslateService.PROVIDER_OFFLINE));
        if (!savedOnline) {
            prefs.edit().putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                    GameTranslateService.PROVIDER_OFFLINE).apply();
        }
        providerGroup.check(savedOnline ? onlineOption.getId() : offlineOption.getId());
        content.addView(providerGroup);

        Button configureGemini = new Button(this);
        configureGemini.setText("⚙ Cấu hình khóa Gemini Online");
        content.addView(configureGemini);
        LinearLayout geminiConfig = new LinearLayout(this);
        geminiConfig.setOrientation(LinearLayout.VERTICAL);
        geminiConfig.setVisibility(View.GONE);
        configureGemini.setOnClickListener(v -> geminiConfig.setVisibility(
                geminiConfig.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        content.addView(geminiConfig);

        TextView onlineWarning = new TextView(this);
        onlineWarning.setText("Online chỉ gửi chữ OCR tiếng Anh (không gửi ảnh). " +
                "Cần khóa Gemini riêng của bạn. App không đăng ký trả phí, " +
                "nhưng nếu dự án API của bạn có bật thanh toán thì Google vẫn có thể tính phí. " +
                "Hãy dùng dự án không liên kết billing, xem hạn mức miễn phí trong AI Studio. " +
                "Tối đa 20 lần gửi mỗi phiên; lỗi mạng tự dịch offline. " +
                "Dữ liệu gửi qua gói miễn phí có thể được Google dùng để cải thiện sản phẩm.");
        onlineWarning.setTextColor(Color.rgb(108, 68, 25));
        onlineWarning.setTextSize(12);
        onlineWarning.setPadding(0, dp(5), 0, dp(8));
        geminiConfig.addView(onlineWarning);

        TextView modelTitle = new TextView(this);
        modelTitle.setText("MODEL GEMINI ONLINE (KHÔNG ẢNH HƯỞNG OFFLINE)");
        modelTitle.setTextSize(13);
        modelTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        geminiConfig.addView(modelTitle);
        RadioGroup modelGroup = new RadioGroup(this);
        RadioButton liteModel = new RadioButton(this);
        liteModel.setId(View.generateViewId());
        liteModel.setText("Flash-Lite 3.1 — mặc định, 15 lượt/phút · 500 lượt/ngày*");
        RadioButton flashModel = new RadioButton(this);
        flashModel.setId(View.generateViewId());
        flashModel.setText("Flash 2.5 — 5 lượt/phút · 20 lượt/ngày*");
        modelGroup.addView(liteModel);
        modelGroup.addView(flashModel);
        modelOptions = modelGroup;
        liteModelButtonId = liteModel.getId();
        flashModelButtonId = flashModel.getId();
        String savedModel = GeminiModelPolicy.normalize(prefs.getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        modelGroup.check(GeminiModelPolicy.MODE_FLASH.equals(savedModel)
                ? flashModel.getId() : liteModel.getId());
        geminiConfig.addView(modelGroup);
        TextView modelNote = new TextView(this);
        modelNote.setText("* Ngưỡng an toàn bạn cung cấp, app tự giới hạn thêm 20 lần/phiên. " +
                "Quota Google thực tế phụ thuộc project/model, có thể khác.");
        modelNote.setTextSize(12);
        geminiConfig.addView(modelNote);

        geminiKeyStatus = new TextView(this);
        geminiKeyStatus.setTextSize(13);
        geminiKeyStatus.setTextColor(Color.rgb(42, 79, 63));
        geminiConfig.addView(geminiKeyStatus);

        Button importKeys = new Button(this);
        importKeys.setText("Thay danh sách bằng file gemini-key khác");
        importKeys.setOnClickListener(v -> openGeminiKeyPicker());
        geminiConfig.addView(importKeys);
        Button reloadBundledKeys = new Button(this);
        reloadBundledKeys.setText("Nạp lại danh sách key có sẵn trong APK");
        reloadBundledKeys.setOnClickListener(v -> {
            try {
                int count = GeminiKeyStore.napDanhSachDongGoi(this, true);
                if (count > 0) {
                    prefs.edit().putString(GameTranslateService.PREF_GEMINI_STATUS,
                            "Đã nạp lại " + count + " project từ APK; chưa gọi API").apply();
                }
                updateGeminiKeyStatus();
                if (count > 0 && pendingOnlineSelection) {
                    pendingOnlineSelection = false;
                    providerGroup.check(onlineOption.getId());
                }
                status.setText(count > 0
                        ? "Đã nạp lại " + count + " project từ APK."
                        : "APK này không có file gemini-key đóng gói.");
            } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
                status.setText("Không nạp được key từ APK: " + error.getMessage());
            }
        });
        geminiConfig.addView(reloadBundledKeys);
        Button showKeys = new Button(this);
        showKeys.setText("Hiện key của từng project");
        showKeys.setOnClickListener(v -> {
            hienGeminiKeys = !hienGeminiKeys;
            showKeys.setText(hienGeminiKeys ? "Ẩn key của từng project"
                    : "Hiện key của từng project");
            updateGeminiKeyStatus();
        });
        geminiConfig.addView(showKeys);
        geminiProjectList = new LinearLayout(this);
        geminiProjectList.setOrientation(LinearLayout.VERTICAL);
        geminiConfig.addView(geminiProjectList);
        EditText keyInput = new EditText(this);
        keyInput.setHint("Dán Gemini API key (chỉ lưu trên máy)");
        keyInput.setSingleLine(true);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD);
        geminiConfig.addView(keyInput);

        Button saveKey = new Button(this);
        saveKey.setText("Lưu khóa Gemini trên điện thoại");
        saveKey.setOnClickListener(v -> {
            try {
                GeminiKeyStore.luu(this, keyInput.getText().toString());
                keyInput.setText("");
                updateGeminiKeyStatus();
                if (pendingOnlineSelection) {
                    pendingOnlineSelection = false;
                    providerGroup.check(onlineOption.getId());
                }
                status.setText("Đã lưu khóa Gemini mã hóa. Online chỉ gửi khi bấm Dịch.");
            } catch (GeneralSecurityException error) {
                status.setText("Không lưu được khóa Gemini: " + error.getMessage());
            }
        });
        geminiConfig.addView(saveKey);

        Button deleteKey = new Button(this);
        deleteKey.setText("Xóa tất cả khóa Gemini / trở về Offline");
        deleteKey.setOnClickListener(v -> {
            pendingOnlineSelection = false;
            GeminiKeyStore.xoa(this);
            keyInput.setText("");
            providerGroup.check(offlineOption.getId());
            prefs.edit().putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                    GameTranslateService.PROVIDER_OFFLINE).apply();
            updateGeminiKeyStatus();
            status.setText("Đã xóa khóa Gemini và chọn ML Kit Offline.");
        });
        geminiConfig.addView(deleteKey);

        Button getKey = new Button(this);
        getKey.setText("Mở Google AI Studio để tạo khóa miễn phí");
        getKey.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://aistudio.google.com/app/apikey")));
            } catch (RuntimeException error) {
                status.setText("Không mở được trình duyệt: " + error.getMessage());
            }
        });
        geminiConfig.addView(getKey);
        Button viewRealUsage = new Button(this);
        viewRealUsage.setText("Mở Google AI Studio → Usage/Rate limits thực tế");
        viewRealUsage.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://aistudio.google.com/usage")));
            } catch (RuntimeException error) {
                status.setText("Không mở được AI Studio: " + error.getMessage());
            }
        });
        geminiConfig.addView(viewRealUsage);
        updateGeminiKeyStatus();
        modelGroup.setOnCheckedChangeListener((group, selectedId) -> {
            String mode = selectedId == flashModel.getId()
                    ? GeminiModelPolicy.MODE_FLASH : GeminiModelPolicy.MODE_LITE;
            prefs.edit().putString(GeminiModelPolicy.PREF_MODEL, mode).apply();
            refreshGeminiProjects();
            status.setText("Đã chọn " + GeminiModelPolicy.modelId(mode) +
                    ". Chỉ dùng ở lần chủ động bấm Dịch tiếp theo.");
        });

        int savedPercent = Math.max(70, Math.min(110,
                prefs.getInt(GameTranslateService.PREF_TEXT_SIZE_PERCENT, 90)));
        textSizeLabel = new TextView(this);
        textSizeLabel.setText("CỠ CHỮ DỊCH: " + savedPercent + "%");
        textSizeLabel.setTextSize(14);
        textSizeLabel.setTextColor(Color.rgb(20, 34, 52));
        textSizeLabel.setPadding(0, dp(16), 0, 0);
        content.addView(textSizeLabel);
        textSizeBar = new SeekBar(this);
        textSizeBar.setMin(70);
        textSizeBar.setMax(110);
        textSizeBar.setProgress(savedPercent);
        textSizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int rounded = Math.max(70, Math.min(110,
                        Math.round(progress / 5f) * 5));
                textSizeLabel.setText("CỠ CHỮ DỊCH: " + rounded + "%");
                if (fromUser) {
                    prefs.edit().putInt(
                            GameTranslateService.PREF_TEXT_SIZE_PERCENT, rounded).apply();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                bar.setProgress(Math.round(bar.getProgress() / 5f) * 5);
            }
        });
        content.addView(textSizeBar);
        TextView textSizeHint = new TextView(this);
        textSizeHint.setText("70% nhỏ · 90% mặc định · 110% lớn. Áp dụng ngay khi đổi.");
        textSizeHint.setTextSize(12);
        textSizeHint.setTextColor(Color.rgb(91, 107, 124));
        content.addView(textSizeHint);

        Button start = new Button(this);
        start.setText("Bắt đầu dịch Anh → Việt");
        start.setOnClickListener(v -> requestScreenCapture());
        content.addView(start);

        Button stop = new Button(this);
        stop.setText("Dừng dịch");
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, GameTranslateService.class));
            status.setText("Đã yêu cầu dừng dịch.");
        });
        content.addView(stop);

        status = new TextView(this);
        status.setGravity(Gravity.START);
        status.setTextSize(14);
        status.setTextColor(Color.rgb(91, 107, 124));
        status.setPadding(0, dp(18), 0, 0);
        content.addView(status);
        providerGroup.setOnCheckedChangeListener((group, selectedId) -> {
            boolean online = selectedId == onlineOption.getId();
            if (online && !hasGeminiKey()) {
                pendingOnlineSelection = true;
                geminiConfig.setVisibility(View.VISIBLE);
                group.check(offlineOption.getId());
                status.setText("Chưa có key. Hãy nạp lại danh sách từ APK, " +
                        "nhập file gemini-key khác hoặc dán key ở phần cấu hình.");
                return;
            }
            prefs.edit().putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                    online ? GameTranslateService.PROVIDER_GEMINI :
                            GameTranslateService.PROVIDER_OFFLINE).apply();
            status.setText(online
                    ? "Đã chọn Gemini. Chỉ khi dùng Đúng vị trí và bấm Dịch mới gửi chữ OCR. " +
                            "Áp dụng ngay khi dịch thủ công đang chạy."
                    : "Đã chọn ML Kit Offline, áp dụng ngay cho chế độ thủ công.");
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content);
        setContentView(scroll);
        updateOverlayStatus();

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 102);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (status != null) updateOverlayStatus();
        if (textSizeBar != null) {
            int percent = Math.max(70, Math.min(110,
                    getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                            .getInt(GameTranslateService.PREF_TEXT_SIZE_PERCENT, 90)));
            if (textSizeBar.getProgress() != percent) textSizeBar.setProgress(percent);
            textSizeLabel.setText("CỠ CHỮ DỊCH: " + percent + "%");
        }
        updateGeminiKeyStatus();
        if (modelOptions != null) {
            SharedPreferences prefs = getSharedPreferences(
                    GameTranslateService.PREFS_NAME, MODE_PRIVATE);
            String mode = GeminiModelPolicy.normalize(prefs.getString(
                    GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
            int correctModel = GeminiModelPolicy.MODE_FLASH.equals(mode)
                    ? flashModelButtonId : liteModelButtonId;
            if (modelOptions.getCheckedRadioButtonId() != correctModel) {
                modelOptions.check(correctModel);
            }
        }
        // Nguồn dịch có thể vừa đổi trong bảng ⚙ trên game khi app ở nền.
        // Đồng bộ radio khi mở lại app để tránh hiển thị trạng thái cũ.
        if (providerOptions != null) {
            SharedPreferences prefs = getSharedPreferences(
                    GameTranslateService.PREFS_NAME, MODE_PRIVATE);
            boolean online = hasGeminiKey() && GameTranslateService.PROVIDER_GEMINI.equals(
                    prefs.getString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                            GameTranslateService.PROVIDER_OFFLINE));
            int correctId = online ? onlineButtonId : offlineButtonId;
            if (providerOptions.getCheckedRadioButtonId() != correctId) {
                providerOptions.check(correctId);
            }
        }
    }

    private boolean hasGeminiKey() {
        try {
            return GeminiKeyStore.doc(this) != null;
        } catch (GeneralSecurityException error) {
            return false;
        }
    }

    private void updateGeminiKeyStatus() {
        if (geminiKeyStatus == null) return;
        String selected = GeminiKeyStore.tenDuAnDaChon(this);
        String keyState = hasGeminiKey()
                ? "✓ Đã lưu khóa mã hóa. Đang chọn: " +
                        (selected.isEmpty() ? "khóa nhập tay" : selected) +
                        (hienGeminiKeys ? " (đang hiện API key bên dưới)." :
                                " (key đang được che).")
                : "Chưa có khóa Gemini. ML Kit Offline vẫn hoạt động bình thường.";
        String usageState = getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                .getString(GameTranslateService.PREF_GEMINI_STATUS,
                        "Chưa dùng Gemini Online");
        geminiKeyStatus.setText(keyState + "\nTrạng thái: " + usageState);
        refreshGeminiProjects();
    }

    private void refreshGeminiProjects() {
        if (geminiProjectList == null) return;
        geminiProjectList.removeAllViews();
        List<String> projects = GeminiKeyStore.danhSachDuAn(this);
        String chosen = GeminiKeyStore.tenDuAnDaChon(this);
        String model = GeminiModelPolicy.normalize(getSharedPreferences(
                GameTranslateService.PREFS_NAME, MODE_PRIVATE).getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        TextView title = new TextView(this);
        title.setText("PROJECT ĐÃ NHẬP (sử dụng do app ghi nhận, ngày UTC)");
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(0, dp(10), 0, dp(4));
        geminiProjectList.addView(title);
        if (projects.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có key. Có thể nạp từ APK hoặc nhập file riêng.");
            empty.setTextSize(12);
            geminiProjectList.addView(empty);
        } else {
            RadioGroup group = new RadioGroup(this);
            group.setOrientation(RadioGroup.VERTICAL);
            for (String project : projects) {
                int[] stats = GeminiUsageStats.homNay(this, project, model);
                RadioButton option = new RadioButton(this);
                option.setId(View.generateViewId());
                option.setText(project + " — " + stats[0] + " / " +
                        GeminiModelPolicy.requestsPerDay(model) + " lượt · " +
                        stats[1] + " tokens (app này)" +
                        (GeminiUsageStats.conHanMuc(this, project, model) ? "" :
                                " · Tạm hết lượt/đang chờ quota"));
                if (hienGeminiKeys) {
                    try {
                        String key = GeminiKeyStore.docDuAn(this, project);
                        option.append("\nAPI key: " + (key == null ? "Không tìm thấy" : key));
                    } catch (GeneralSecurityException error) {
                        option.append("\nAPI key: Không giải mã được");
                    }
                }
                group.addView(option);
                if (project.equals(chosen)) group.check(option.getId());
                option.setOnClickListener(v -> {
                    GeminiKeyStore.chonDuAn(this, project);
                    geminiProjectList.post(this::updateGeminiKeyStatus);
                    status.setText("Đã chọn project " + project + ". Không tự gửi API; " +
                            "bấm Dịch trên game khi cần.");
                });
            }
            geminiProjectList.addView(group);
        }
        TextView note = new TextView(this);
        note.setText("Không bao gồm các lượt từ app khác. Hạn mức tổng, RPM/RPD " +
                "và billing thực tế xem trong Google AI Studio.");
        note.setTextSize(12);
        geminiProjectList.addView(note);
    }

    private void updateOverlayStatus() {
        String message = Settings.canDrawOverlays(this)
                ? "Đã có quyền hiển thị đè. Bạn có thể bắt đầu."
                : "Chưa có quyền hiển thị đè. Bấm Bắt đầu để cấp quyền.";
        String error = getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                .getString(GameTranslateService.PREF_LAST_ERROR, "");
        if (!error.isEmpty()) message += "\nLỗi gần nhất: " + error;
        status.setText(message);
    }

    private void requestScreenCapture() {
        if (!Settings.canDrawOverlays(this)) {
            Intent permissionIntent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(permissionIntent);
            status.setText("Hãy bật quyền hiển thị đè, sau đó quay lại bấm Bắt đầu.");
            return;
        }
        MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        try {
            Intent captureIntent;
            if (Build.VERSION.SDK_INT >= 34) {
                // Dịch đè cần tọa độ toàn màn hình, tránh chọn riêng một app
                // khiến tọa độ OCR không khớp vị trí trên màn hình game.
                try {
                    captureIntent = manager.createScreenCaptureIntent(
                            MediaProjectionConfig.createConfigForDefaultDisplay());
                } catch (RuntimeException unsupported) {
                    // Một số ROM tuỳ biến có thể không hỗ trợ cấu hình này.
                    captureIntent = manager.createScreenCaptureIntent();
                }
            } else {
                captureIntent = manager.createScreenCaptureIntent();
            }
            startActivityForResult(captureIntent, REQUEST_SCREEN_CAPTURE);
        } catch (RuntimeException error) {
            status.setText("Không thể yêu cầu chụp màn hình: " + error.getMessage());
        }
    }

    private void openGeminiKeyPicker() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("*/*");
        try {
            startActivityForResult(picker, REQUEST_IMPORT_GEMINI_KEYS);
        } catch (RuntimeException error) {
            pendingOnlineSelection = false;
            status.setText("Không mở được trình chọn file: " + error.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_GEMINI_KEYS) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) {
                pendingOnlineSelection = false;
                return;
            }
            try (InputStream stream = getContentResolver().openInputStream(data.getData())) {
                if (stream == null) throw new IOException("Không đọc được file");
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    if (output.size() + read > 65536) {
                        throw new IOException("File gemini-key vượt quá 64 KB");
                    }
                    output.write(buffer, 0, read);
                }
                String text = new String(output.toByteArray(), StandardCharsets.UTF_8);
                int count = GeminiKeyStore.nhapDanhSach(this, text);
                updateGeminiKeyStatus();
                if (pendingOnlineSelection) {
                    pendingOnlineSelection = false;
                    providerOptions.check(onlineButtonId);
                }
                status.setText("Đã nhập và mã hóa " + count + " project. " +
                        "Đã chọn Gemini nếu bạn vừa yêu cầu bật Online. " +
                        "Danh sách riêng đã thay thế các project đang dùng.");
            } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
                pendingOnlineSelection = false;
                status.setText("Không nhập được gemini-key: " + error.getMessage());
            }
            return;
        }
        if (requestCode != REQUEST_SCREEN_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            status.setText("Bạn chưa cho phép chụp màn hình nên chưa bắt đầu dịch.");
            return;
        }
        Intent service = new Intent(this, GameTranslateService.class);
        service.setAction(GameTranslateService.ACTION_START);
        service.putExtra(GameTranslateService.EXTRA_RESULT_CODE, resultCode);
        service.putExtra(GameTranslateService.EXTRA_RESULT_DATA, data);
        service.putExtra(GameTranslateService.EXTRA_MODE,
                GameTranslateService.MODE_MANUAL);
        try {
            getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                    .edit().remove(GameTranslateService.PREF_LAST_ERROR).apply();
            startForegroundService(service);
            status.setText("Đang mở trình dịch. Hãy vào game; lần đầu cần tải mô hình bằng Wi-Fi.");
        } catch (RuntimeException error) {
            status.setText("Không khởi động được trình dịch: " + error.getMessage());
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
