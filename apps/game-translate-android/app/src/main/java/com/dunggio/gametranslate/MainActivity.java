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

public class MainActivity extends Activity {
    private static final int REQUEST_SCREEN_CAPTURE = 101;
    private TextView status;
    private SeekBar textSizeBar;
    private TextView textSizeLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Mot lan khi nang cap ban cu: chuyen ve che do thu cong theo yeu cau
        // moi. Lua chon do nguoi dung doi sau do van duoc ghi nho.
        SharedPreferences prefs = getSharedPreferences(
                GameTranslateService.PREFS_NAME, MODE_PRIVATE);
        if (!prefs.getBoolean("manual_default_v3_applied", false)) {
            prefs.edit().putString(GameTranslateService.PREF_MODE,
                    GameTranslateService.MODE_MANUAL)
                    .putBoolean("manual_default_v3_applied", true).apply();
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
                "• Chế độ Phụ đề nổi không nháy, kéo tiêu đề để di chuyển.\n" +
                "• Đúng vị trí: nhấn ⟳ Dịch; Ẩn / Hiện để chơi tiếp; ⚙ để chỉnh ngay trên game.\n" +
                "• Có thể dừng ở thanh thông báo.\n\n" +
                "Tác giả: phuongdv · Liên hệ: 0855550200");
        description.setTextSize(16);
        description.setTextColor(Color.rgb(58, 68, 78));
        description.setPadding(0, dp(18), 0, dp(24));
        content.addView(description);

        TextView modeTitle = new TextView(this);
        modeTitle.setText("CHỌN CÁCH HIỂN THỊ BẢN DỊCH");
        modeTitle.setTextColor(Color.rgb(20, 34, 52));
        modeTitle.setTextSize(15);
        modeTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(modeTitle);

        RadioGroup modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton captionOption = new RadioButton(this);
        captionOption.setId(View.generateViewId());
        captionOption.setText("Phụ đề nổi — tự dịch liên tục, không nháy");
        RadioButton manualOption = new RadioButton(this);
        manualOption.setId(View.generateViewId());
        manualOption.setText("Đúng vị trí — bấm ⟳ Dịch để làm mới (mặc định)");
        modeGroup.addView(manualOption);
        modeGroup.addView(captionOption);
        String selectedMode = prefs.getString(GameTranslateService.PREF_MODE,
                GameTranslateService.MODE_MANUAL);
        modeGroup.check(GameTranslateService.MODE_CAPTION.equals(selectedMode)
                ? captionOption.getId() : manualOption.getId());
        content.addView(modeGroup);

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
        modeGroup.setOnCheckedChangeListener((group, selectedId) -> {
            String mode = selectedId == manualOption.getId()
                    ? GameTranslateService.MODE_MANUAL : GameTranslateService.MODE_CAPTION;
            getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                    .edit().putString(GameTranslateService.PREF_MODE, mode).apply();
            status.setText("Đã chọn chế độ mới. Nếu đang dịch, hãy Dừng rồi Bắt đầu lại.");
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
                getSharedPreferences(GameTranslateService.PREFS_NAME, MODE_PRIVATE)
                        .getString(GameTranslateService.PREF_MODE,
                                GameTranslateService.MODE_MANUAL));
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
