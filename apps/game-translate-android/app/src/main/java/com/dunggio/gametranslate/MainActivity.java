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
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_SCREEN_CAPTURE = 101;
    private static final String PREF_DA_CHON_GEMINI_MAC_DINH =
            "gemini_online_default_applied_v036";
    private TextView status;
    private SeekBar textSizeBar;
    private TextView textSizeLabel;
    private LinearLayout geminiProjectList;
    private RadioGroup providerOptions;
    private int offlineButtonId;
    private int flashButtonId;
    private int liteButtonId;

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
        // Một lần cho cả máy cài cũ: mặc định online khi APK có key.
        // Những lần mở sau giữ nguyên lựa chọn Offline/Flash của người dùng.
        if (!prefs.getBoolean(PREF_DA_CHON_GEMINI_MAC_DINH, false)) {
            boolean dangOnline = GameTranslateService.PROVIDER_GEMINI.equals(prefs.getString(
                    GameTranslateService.PREF_TRANSLATION_PROVIDER,
                    GameTranslateService.PROVIDER_OFFLINE));
            SharedPreferences.Editor caiDat = prefs.edit()
                    .putBoolean(PREF_DA_CHON_GEMINI_MAC_DINH, true)
                    .putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                            GameTranslateService.PROVIDER_GEMINI);
            if (!dangOnline) caiDat.putString(GeminiModelPolicy.PREF_MODEL,
                    GeminiModelPolicy.MODE_LITE);
            caiDat.apply();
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
                "• Lần đầu cần Internet để tải mô hình dịch.\n" +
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
        RadioButton flashOption = new RadioButton(this);
        flashOption.setId(View.generateViewId());
        flashOption.setText("Online — Gemini Flash 2.5");
        RadioButton liteOption = new RadioButton(this);
        liteOption.setId(View.generateViewId());
        liteOption.setText("Online — Gemini Flash-Lite 3.1");
        RadioButton offlineOption = new RadioButton(this);
        offlineOption.setId(View.generateViewId());
        offlineOption.setText("Offline — ML Kit (mặc định)");
        providerGroup.addView(flashOption);
        providerGroup.addView(liteOption);
        providerGroup.addView(offlineOption);
        providerOptions = providerGroup;
        offlineButtonId = offlineOption.getId();
        flashButtonId = flashOption.getId();
        liteButtonId = liteOption.getId();
        boolean savedOnline = GameTranslateService.PROVIDER_GEMINI.equals(
                prefs.getString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                        GameTranslateService.PROVIDER_OFFLINE));
        String savedModel = GeminiModelPolicy.normalize(prefs.getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        providerGroup.check(!savedOnline ? offlineOption.getId() :
                GeminiModelPolicy.MODE_FLASH.equals(savedModel) ?
                        flashOption.getId() : liteOption.getId());
        content.addView(providerGroup);
        geminiProjectList = new LinearLayout(this);
        geminiProjectList.setOrientation(LinearLayout.VERTICAL);
        content.addView(geminiProjectList);
        refreshGeminiProjects();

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
            boolean online = selectedId != offlineOption.getId();
            if (online && !hasGeminiKey()) {
                try {
                    GeminiKeyStore.napDanhSachDongGoi(this, true);
                    refreshGeminiProjects();
                } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
                    status.setText("Chưa nạp được key từ APK: " + error.getMessage());
                }
            }
            SharedPreferences.Editor changes = prefs.edit()
                    .putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                            online ? GameTranslateService.PROVIDER_GEMINI :
                                    GameTranslateService.PROVIDER_OFFLINE);
            if (online) changes.putString(GeminiModelPolicy.PREF_MODEL,
                    selectedId == flashOption.getId() ?
                            GeminiModelPolicy.MODE_FLASH : GeminiModelPolicy.MODE_LITE);
            changes.apply();
            refreshGeminiProjects();
            status.setText(!online ? "Đã chọn ML Kit Offline." :
                    hasGeminiKey() ? "Đã chọn Gemini; bấm ⟳ Dịch để sử dụng." :
                            "Đã chọn Gemini; APK chưa có key, hãy build lại bằng ▶ Run.");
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
        refreshGeminiProjects();
        // Nguồn dịch có thể vừa đổi trong bảng ⚙ trên game khi app ở nền.
        // Đồng bộ radio khi mở lại app để tránh hiển thị trạng thái cũ.
        if (providerOptions != null) {
            SharedPreferences prefs = getSharedPreferences(
                    GameTranslateService.PREFS_NAME, MODE_PRIVATE);
            boolean online = GameTranslateService.PROVIDER_GEMINI.equals(
                    prefs.getString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                            GameTranslateService.PROVIDER_OFFLINE));
            String model = GeminiModelPolicy.normalize(prefs.getString(
                    GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
            int correctId = !online ? offlineButtonId :
                    GeminiModelPolicy.MODE_FLASH.equals(model) ? flashButtonId : liteButtonId;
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

    private void refreshGeminiProjects() {
        if (geminiProjectList == null) return;
        geminiProjectList.removeAllViews();
        List<String> projects = GeminiKeyStore.danhSachDuAn(this);
        String chosen = GeminiKeyStore.tenDuAnDaChon(this);
        String model = GeminiModelPolicy.normalize(getSharedPreferences(
                GameTranslateService.PREFS_NAME, MODE_PRIVATE).getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        TextView title = new TextView(this);
        title.setText("PROJECT  ·  LƯỢT ĐÃ DÙNG / NGÀY (TRÊN MÁY)");
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(0, dp(10), 0, dp(4));
        geminiProjectList.addView(title);
        if (projects.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có project trong APK. Kiểm tra key.txt khi build.");
            empty.setTextSize(12);
            geminiProjectList.addView(empty);
        } else {
            for (String project : projects) {
                int[] stats = GeminiUsageStats.homNay(this, project, model);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4), dp(5), dp(4), dp(5));
                TextView projectName = new TextView(this);
                projectName.setText(project);
                projectName.setTextColor(project.equals(chosen) ?
                        Color.rgb(0, 117, 156) : Color.rgb(20, 34, 52));
                projectName.setTextSize(14);
                projectName.setSingleLine(true);
                projectName.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(projectName, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView usage = new TextView(this);
                usage.setText(stats[0] + "/" + GeminiModelPolicy.requestsPerDay(model) +
                        " lượt" + (GeminiUsageStats.conHanMuc(this, project, model) ? "" :
                                " · Chờ quota"));
                usage.setTextSize(12);
                usage.setTextColor(Color.rgb(72, 88, 102));
                row.addView(usage);
                row.setContentDescription("Project " + project + ", " + usage.getText());
                row.setOnClickListener(v -> {
                    GeminiKeyStore.chonDuAn(this, project);
                    geminiProjectList.post(this::refreshGeminiProjects);
                    status.setText("Đã chọn project " + project + ". Không tự gửi API; " +
                            "bấm Dịch trên game khi cần.");
                });
                geminiProjectList.addView(row);
            }
        }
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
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
            status.setText("Đang mở trình dịch. Hãy vào game; lần đầu cần Internet tải mô hình.");
        } catch (RuntimeException error) {
            status.setText("Không khởi động được trình dịch: " + error.getMessage());
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
