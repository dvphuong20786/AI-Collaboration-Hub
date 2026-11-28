package com.dunggio.gametranslate;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

/**
 * Cua so noi nho, chi nhan cham trong dien tich panel (khong chan game ben ngoai).
 * Caption co the keo; o che do dich theo vi tri, bong bong co the keo/nhan lam moi.
 */
final class FloatingOverlayView {
    private final WindowManager windowManager;
    private final View root;
    private final TextView captionText;
    private final TextView toggleButton;
    private final TextView settingsButton;
    private final ScrollView settingsPanel;
    private final TextView providerButton;
    private final RadioGroup quickProviderOptions;
    private final RadioButton quickOffline;
    private final RadioButton quickFlash;
    private final RadioButton quickLite;
    private final LinearLayout geminiProjectList;
    private boolean syncingProviderOptions;
    private final WindowManager.LayoutParams params;
    private final Runnable onRefresh;
    private final Runnable onToggle;
    private final Runnable onClose;
    private final boolean captionMode;
    private final int padding;
    private final int preferredWidth;
    private int displayWidth;
    private int displayHeight;
    private boolean attached;
    private float downRawX;
    private float downRawY;
    private int downX;
    private int downY;
    private boolean dragged;
    private int settingsAnchorX;
    private int settingsAnchorY;

    FloatingOverlayView(Context context, WindowManager manager, boolean showCaption,
                        Runnable refreshAction, Runnable toggleAction, Runnable closeAction) {
        windowManager = manager;
        onRefresh = refreshAction;
        onToggle = toggleAction;
        onClose = closeAction;
        captionMode = showCaption;
        padding = dp(context, 8);
        preferredWidth = dp(context, 300);

        DisplayMetrics metrics = new DisplayMetrics();
        manager.getDefaultDisplay().getRealMetrics(metrics);
        displayWidth = metrics.widthPixels;
        displayHeight = metrics.heightPixels;

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.argb(232, 22, 34, 54));
        background.setCornerRadius(dp(context, 10));

        if (showCaption) {
            LinearLayout container = new LinearLayout(context);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(padding, padding, padding, padding);
            container.setBackground(background);

            TextView heading = new TextView(context);
            heading.setText("DỊCH ANH → VIỆT  ·  KÉO ĐỂ DI CHUYỂN");
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            heading.setTextColor(Color.rgb(154, 218, 255));
            heading.setPadding(dp(context, 3), 0, dp(context, 3), dp(context, 6));
            heading.setOnTouchListener(this::handleTouch);
            container.addView(heading);

            captionText = new TextView(context);
            captionText.setText("Đang nhận dạng chữ tiếng Anh...");
            captionText.setTextColor(Color.WHITE);
            captionText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            captionText.setMaxLines(7);
            captionText.setEllipsize(TextUtils.TruncateAt.END);
            captionText.setPadding(dp(context, 3), 0, dp(context, 3), 0);
            container.addView(captionText);
            root = container;
            toggleButton = null;
            settingsButton = null;
            settingsPanel = null;
            providerButton = null;
            quickProviderOptions = null;
            quickOffline = null;
            quickFlash = null;
            quickLite = null;
            geminiProjectList = null;
        } else {
            SharedPreferences prefs = context.getSharedPreferences(
                    GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
            int transparency = Math.max(0, Math.min(85,
                    prefs.getInt(GameTranslateService.PREF_CONTROL_TRANSPARENCY, 40)));
            int currentSize = Math.max(70, Math.min(110,
                    prefs.getInt(GameTranslateService.PREF_TEXT_SIZE_PERCENT, 90)));

            LinearLayout manualRoot = new LinearLayout(context);
            manualRoot.setOrientation(LinearLayout.VERTICAL);
            LinearLayout controls = new LinearLayout(context);
            controls.setOrientation(LinearLayout.VERTICAL);
            controls.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView refresh = new TextView(context);
            refresh.setText("⟳ Dịch");
            refresh.setContentDescription("Dịch lại màn hình game");
            refresh.setTextColor(Color.WHITE);
            refresh.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            refresh.setGravity(Gravity.CENTER);
            refresh.setPadding(dp(context, 6), dp(context, 4),
                    dp(context, 6), dp(context, 4));
            refresh.setBackground(background);
            refresh.setMinWidth(dp(context, 54));
            refresh.setOnTouchListener(this::handleTouch);
            controls.addView(refresh);

            TextView toggle = new TextView(context);
            toggle.setText("Ẩn");
            toggle.setContentDescription("Ẩn hoặc hiện chữ đã dịch");
            toggle.setTextColor(Color.WHITE);
            toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            toggle.setGravity(Gravity.CENTER);
            toggle.setMinWidth(dp(context, 54));
            toggle.setPadding(dp(context, 6), dp(context, 4),
                    dp(context, 6), dp(context, 4));
            GradientDrawable toggleBackground = new GradientDrawable();
            toggleBackground.setCornerRadius(dp(context, 10));
            toggle.setBackground(toggleBackground);
            toggle.setOnTouchListener(this::handleTouch);
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            toggleParams.topMargin = dp(context, 2);
            controls.addView(toggle, toggleParams);
            TextView settings = new TextView(context);
            settings.setText("⚙");
            settings.setContentDescription("Mở hoặc đóng cài đặt trực tiếp trên game");
            settings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            settings.setTextColor(Color.WHITE);
            settings.setGravity(Gravity.CENTER);
            settings.setMinWidth(dp(context, 27));
            settings.setPadding(dp(context, 4), dp(context, 3),
                    dp(context, 4), dp(context, 3));
            GradientDrawable gearBackground = new GradientDrawable();
            gearBackground.setCornerRadius(dp(context, 8));
            settings.setBackground(gearBackground);
            settings.setOnTouchListener(this::handleTouch);
            LinearLayout.LayoutParams gearParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            gearParams.bottomMargin = dp(context, 2);
            controls.addView(settings, 0, gearParams);
            manualRoot.addView(controls, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            LinearLayout options = new LinearLayout(context);
            options.setOrientation(LinearLayout.VERTICAL);
            options.setPadding(dp(context, 10), dp(context, 8),
                    dp(context, 10), dp(context, 8));
            options.setMinimumWidth(dp(context, 265));
            GradientDrawable optionsBackground = new GradientDrawable();
            optionsBackground.setColor(Color.argb(240, 19, 31, 49));
            optionsBackground.setCornerRadius(dp(context, 8));
            options.setBackground(optionsBackground);
            // Nội dung cài đặt có thể dài hơn chiều cao màn hình ngang.
            // Cho cuộn trong cửa sổ giới hạn chiều cao, giữ nguyên 3 nút phía trên.
            ScrollView optionsScroll = new ScrollView(context);
            optionsScroll.setFillViewport(false);
            optionsScroll.setVerticalScrollBarEnabled(true);
            optionsScroll.setVisibility(View.GONE);
            optionsScroll.addView(options);
            LinearLayout.LayoutParams optionsParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    settingsHeight(context, displayHeight));
            optionsParams.topMargin = dp(context, 4);
            manualRoot.addView(optionsScroll, optionsParams);

            // Đóng hẳn phiên dịch, không chỉ thu gọn bảng cài đặt.
            // Đặt ở đầu bảng để không phải cuộn qua danh sách project.
            LinearLayout closeRow = new LinearLayout(context);
            closeRow.setGravity(Gravity.END);
            TextView closeButton = new TextView(context);
            closeButton.setText("✕ Đóng hẳn");
            closeButton.setContentDescription("Dừng dịch, tắt toàn bộ nút nổi và chữ dịch");
            closeButton.setTextColor(Color.WHITE);
            closeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            closeButton.setGravity(Gravity.CENTER);
            closeButton.setPadding(dp(context, 9), dp(context, 5),
                    dp(context, 9), dp(context, 5));
            GradientDrawable closeBackground = new GradientDrawable();
            closeBackground.setColor(Color.argb(180, 127, 43, 43));
            closeBackground.setCornerRadius(dp(context, 6));
            closeButton.setBackground(closeBackground);
            closeButton.setOnClickListener(v -> onClose.run());
            closeRow.addView(closeButton);
            options.addView(closeRow);

            TextView opacityLabel = new TextView(context);
            opacityLabel.setTextColor(Color.WHITE);
            opacityLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            opacityLabel.setText("Nền nút trong suốt: " + transparency + "%");
            options.addView(opacityLabel);
            SeekBar opacityBar = new SeekBar(context);
            opacityBar.setMin(0);
            opacityBar.setMax(85);
            opacityBar.setProgress(transparency);
            options.addView(opacityBar);

            TextView sizeLabel = new TextView(context);
            sizeLabel.setTextColor(Color.WHITE);
            sizeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            sizeLabel.setText("Cỡ chữ dịch: " + currentSize + "%");
            options.addView(sizeLabel);
            SeekBar sizeBar = new SeekBar(context);
            sizeBar.setMin(70);
            sizeBar.setMax(110);
            sizeBar.setProgress(currentSize);
            options.addView(sizeBar);

            TextView source = new TextView(context);
            source.setTextColor(Color.rgb(159, 218, 255));
            source.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            source.setPadding(0, dp(context, 7), 0, dp(context, 4));
            options.addView(source);
            RadioGroup choices = new RadioGroup(context);
            choices.setOrientation(RadioGroup.VERTICAL);
            RadioButton offlineChoice = new RadioButton(context);
            offlineChoice.setId(View.generateViewId());
            offlineChoice.setText("Offline — ML Kit");
            offlineChoice.setTextColor(Color.WHITE);
            offlineChoice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            RadioButton flashChoice = new RadioButton(context);
            flashChoice.setId(View.generateViewId());
            flashChoice.setText("Online — Gemini Flash 2.5");
            flashChoice.setTextColor(Color.WHITE);
            flashChoice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            choices.addView(flashChoice);
            RadioButton liteChoice = new RadioButton(context);
            liteChoice.setId(View.generateViewId());
            liteChoice.setText("Online — Gemini Flash-Lite 3.1");
            liteChoice.setTextColor(Color.WHITE);
            liteChoice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            choices.addView(liteChoice);
            choices.addView(offlineChoice);
            options.addView(choices);
            TextView projectTitle = new TextView(context);
            projectTitle.setText("PROJECT  ·  ĐÃ DÙNG / NGÀY (TRÊN MÁY)");
            projectTitle.setTextColor(Color.rgb(159, 218, 255));
            projectTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            projectTitle.setPadding(0, dp(context, 9), 0, dp(context, 3));
            options.addView(projectTitle);
            LinearLayout projects = new LinearLayout(context);
            projects.setOrientation(LinearLayout.VERTICAL);
            options.addView(projects);
            choices.setOnCheckedChangeListener((group, selectedId) -> {
                if (syncingProviderOptions) return;
                boolean offline = selectedId == offlineChoice.getId();
                String model = offline ? GeminiModelPolicy.normalize(prefs.getString(
                        GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE))
                        : selectedId == flashChoice.getId()
                        ? GeminiModelPolicy.MODE_FLASH : GeminiModelPolicy.MODE_LITE;
                if (!offline) {
                    try {
                        if (GeminiKeyStore.doc(context) == null) {
                            GeminiKeyStore.napDanhSachDongGoi(context, true);
                        }
                    } catch (IOException | GeneralSecurityException | IllegalArgumentException error) {
                        Toast.makeText(context, "Chưa đọc được key Gemini trong APK",
                                Toast.LENGTH_SHORT).show();
                    }
                }
                prefs.edit().putString(GeminiModelPolicy.PREF_MODEL, model)
                        .putString(GameTranslateService.PREF_TRANSLATION_PROVIDER,
                                offline ? GameTranslateService.PROVIDER_OFFLINE :
                                        GameTranslateService.PROVIDER_GEMINI)
                        .putString(GameTranslateService.PREF_GEMINI_STATUS,
                                offline ? "Đã chọn Offline" :
                                        "Đã chọn " + GeminiModelPolicy.modelId(model) +
                                        " — bấm Dịch mới gửi API").apply();
                capNhatNguonDich(offline ? GameTranslateService.PROVIDER_OFFLINE :
                        GameTranslateService.PROVIDER_GEMINI);
            });

            // Chỉ đổi độ trong suốt nền của cả ba nút; chữ/icon vẫn sắc nét.
            int opacity = Math.round(255f * (100 - transparency) / 100f);
            background.setColor(Color.argb(opacity, 22, 34, 54));
            toggleBackground.setColor(Color.argb(opacity, 44, 65, 86));
            gearBackground.setColor(Color.argb(opacity, 25, 40, 61));
            opacityBar.setOnSeekBarChangeListener(seekListener(progress -> {
                int adjusted = Math.max(0, Math.min(85, progress));
                int alpha = Math.round(255f * (100 - adjusted) / 100f);
                background.setColor(Color.argb(alpha, 22, 34, 54));
                toggleBackground.setColor(Color.argb(alpha, 44, 65, 86));
                gearBackground.setColor(Color.argb(alpha, 25, 40, 61));
                opacityLabel.setText("Nền nút trong suốt: " + adjusted + "%");
                prefs.edit().putInt(
                        GameTranslateService.PREF_CONTROL_TRANSPARENCY, adjusted).apply();
            }));
            sizeBar.setOnSeekBarChangeListener(seekListener(progress -> {
                int adjusted = Math.max(70, Math.min(110,
                        Math.round(progress / 5f) * 5));
                sizeLabel.setText("Cỡ chữ dịch: " + adjusted + "%");
                prefs.edit().putInt(
                        GameTranslateService.PREF_TEXT_SIZE_PERCENT, adjusted).apply();
            }));

            toggleButton = toggle;
            settingsButton = settings;
            settingsPanel = optionsScroll;
            providerButton = source;
            quickProviderOptions = choices;
            quickOffline = offlineChoice;
            quickFlash = flashChoice;
            quickLite = liteChoice;
            geminiProjectList = projects;
            capNhatNguonDich(prefs.getString(
                    GameTranslateService.PREF_TRANSLATION_PROVIDER,
                    GameTranslateService.PROVIDER_OFFLINE));
            root = manualRoot;
            captionText = null;
        }

        params = new WindowManager.LayoutParams(
                showCaption ? Math.min(preferredWidth, Math.max(1, displayWidth - padding * 3))
                        : WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = dp(context, 7);
        params.y = dp(context, 72);
        params.alpha = 1.0f;
    }

    void capNhatNguonDich(String provider) {
        if (providerButton != null) {
            providerButton.setText("CHẾ ĐỘ DỊCH");
        }
        if (quickProviderOptions != null) {
            SharedPreferences prefs = quickProviderOptions.getContext().getSharedPreferences(
                    GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
            String model = GeminiModelPolicy.normalize(prefs.getString(
                    GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
            int id = !GameTranslateService.PROVIDER_GEMINI.equals(provider)
                    ? quickOffline.getId()
                    : GeminiModelPolicy.MODE_FLASH.equals(model)
                    ? quickFlash.getId() : quickLite.getId();
            syncingProviderOptions = true;
            try {
                quickProviderOptions.check(id);
            } finally {
                syncingProviderOptions = false;
            }
        }
        capNhatDanhSachDuAn();
    }

    void capNhatDanhSachDuAn() {
        if (geminiProjectList == null) return;
        Context context = geminiProjectList.getContext();
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        String model = GeminiModelPolicy.normalize(prefs.getString(
                GeminiModelPolicy.PREF_MODEL, GeminiModelPolicy.MODE_LITE));
        List<String> projects = GeminiKeyStore.danhSachDuAn(context);
        String selected = GeminiKeyStore.tenDuAnDaChon(context);
        geminiProjectList.removeAllViews();
        if (projects.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText("APK chưa có danh sách project");
            empty.setTextColor(Color.WHITE);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            geminiProjectList.addView(empty);
            return;
        }
        for (String project : projects) {
            int[] usage = GeminiUsageStats.homNay(context, project, model);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(context, 5), 0, dp(context, 5));
            TextView name = new TextView(context);
            name.setText(project);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            name.setTextColor(project.equals(selected) ?
                    Color.rgb(139, 225, 255) : Color.WHITE);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView count = new TextView(context);
            count.setText(usage[0] + "/" + GeminiModelPolicy.requestsPerDay(model) +
                    " lượt" + (GeminiUsageStats.conHanMuc(context, project, model) ? "" :
                            " · Chờ quota"));
            count.setTextColor(Color.WHITE);
            count.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            row.addView(count);
            row.setContentDescription("Project " + project + ", " + count.getText());
            row.setOnClickListener(v -> {
                if (!project.equals(GeminiKeyStore.tenDuAnDaChon(context))) {
                    GeminiKeyStore.chonDuAn(context, project);
                }
            });
            geminiProjectList.addView(row);
        }
    }

    void show() {
        if (attached) return;
        windowManager.addView(root, params);
        attached = true;
        root.post(this::ensureInDisplay);
    }

    private interface SliderChange {
        void changed(int progress);
    }

    private static SeekBar.OnSeekBarChangeListener seekListener(SliderChange callback) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) callback.changed(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        };
    }

    private void toggleSettings() {
        if (settingsPanel == null || settingsButton == null) return;
        boolean opening = settingsPanel.getVisibility() != View.VISIBLE;
        if (opening) {
            settingsAnchorX = params.x;
            settingsAnchorY = params.y;
        }
        settingsPanel.setVisibility(opening ? View.VISIBLE : View.GONE);
        settingsButton.setText(opening ? "×" : "⚙");
        if (opening) {
            root.post(this::ensureInDisplay);
        } else {
            // Bảng ⚙ mở rộng kích thước cửa sổ có thể bị ép khỏi mép màn.
            // Đo cụm nút, không đo root cũ: root chưa kịp thu nhỏ khi post().
            View controls = (View) toggleButton.getParent();
            params.x = clamp(settingsAnchorX, 0,
                    Math.max(0, displayWidth - controls.getWidth()));
            params.y = clamp(settingsAnchorY, 0,
                    Math.max(0, displayHeight - controls.getHeight()));
            if (attached) windowManager.updateViewLayout(root, params);
        }
    }

    void updateTranslationVisibility(boolean visible) {
        if (!visible && settingsPanel != null) {
            if (settingsPanel.getVisibility() == View.VISIBLE) toggleSettings();
        }
        // INVISIBLE giữ nguyên chỗ của ⚙ trong LinearLayout: bấm Ẩn/Hiện
        // không thay đổi chiều cao cụm nút hay tọa độ X/Y của Dịch và toggle.
        if (settingsButton != null) {
            settingsButton.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
        }
        if (toggleButton != null) {
            toggleButton.setText(visible ? "Ẩn" : "Hiện");
        }
        if (attached) root.post(this::ensureInDisplay);
    }

    void updateTextScale(float scale) {
        if (captionText != null) {
            captionText.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                    Math.max(10f, Math.min(18f, 14f * scale)));
            if (attached) root.post(this::ensureInDisplay);
        }
    }

    void updateCaption(String text) {
        if (captionText == null || !attached || text.contentEquals(captionText.getText())) return;
        captionText.setText(text);
        root.post(this::ensureInDisplay);
    }

    Rect getBounds() {
        if (!attached || root.getWidth() <= 0 || root.getHeight() <= 0) return null;
        int[] position = new int[2];
        root.getLocationOnScreen(position);
        return new Rect(position[0], position[1],
                position[0] + root.getWidth(), position[1] + root.getHeight());
    }

    void resizeDisplay(int width, int height) {
        displayWidth = Math.max(1, width);
        displayHeight = Math.max(1, height);
        if (settingsPanel != null) {
            android.view.ViewGroup.LayoutParams layout = settingsPanel.getLayoutParams();
            if (layout != null) {
                layout.height = settingsHeight(settingsPanel.getContext(), displayHeight);
                settingsPanel.setLayoutParams(layout);
            }
        }
        if (captionMode) {
            params.width = Math.min(preferredWidth, Math.max(1, displayWidth - padding * 3));
        }
        if (attached) {
            windowManager.updateViewLayout(root, params);
            root.post(this::ensureInDisplay);
        }
    }

    void remove() {
        if (!attached) return;
        attached = false;
        windowManager.removeView(root);
    }

    private boolean handleTouch(View view, MotionEvent event) {
        if (!attached) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                downX = params.x;
                downY = params.y;
                dragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                int dx = Math.round(event.getRawX() - downRawX);
                int dy = Math.round(event.getRawY() - downRawY);
                if (Math.abs(dx) > padding || Math.abs(dy) > padding) dragged = true;
                if (dragged) {
                    params.x = clamp(downX + dx, 0,
                            Math.max(0, displayWidth - root.getWidth()));
                    params.y = clamp(downY + dy, 0,
                            Math.max(0, displayHeight - root.getHeight()));
                    windowManager.updateViewLayout(root, params);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragged && settingsPanel != null &&
                        settingsPanel.getVisibility() == View.VISIBLE) {
                    // Kéo chủ ý lúc đang mở ⚙ tạo vị trí neo mới.
                    settingsAnchorX = params.x;
                    settingsAnchorY = params.y;
                }
                if (!dragged && !captionMode) {
                    if (view == settingsButton) {
                        toggleSettings();
                    } else if (view == toggleButton && onToggle != null) {
                        if (settingsPanel != null &&
                                settingsPanel.getVisibility() == View.VISIBLE) {
                            toggleSettings();
                        }
                        onToggle.run();
                    } else if (onRefresh != null) {
                        if (settingsPanel != null &&
                                settingsPanel.getVisibility() == View.VISIBLE) {
                            toggleSettings();
                            // Cho panel thu gon layout xong truoc khi bat OCR.
                            root.post(() -> {
                                if (attached) onRefresh.run();
                            });
                        } else {
                            onRefresh.run();
                        }
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return false;
        }
    }

    private void ensureInDisplay() {
        if (!attached) return;
        // Sau khi đóng ⚙, root có thể còn giữ kích thước bảng ở frame cũ.
        // Dùng kích thước cụm nút để không ép lại vị trí neo vừa khôi phục.
        boolean settingsClosed = settingsPanel != null &&
                settingsPanel.getVisibility() != View.VISIBLE;
        View measured = settingsClosed ? (View) toggleButton.getParent() : root;
        int width = Math.max(measured.getWidth(), Math.max(params.width, 1));
        int height = Math.max(measured.getHeight(), 1);
        int x = clamp(params.x, 0, Math.max(0, displayWidth - width));
        int y = clamp(params.y, 0, Math.max(0, displayHeight - height));
        if (x != params.x || y != params.y) {
            params.x = x;
            params.y = y;
            windowManager.updateViewLayout(root, params);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    private static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static int settingsHeight(Context context, int heightPx) {
        // Trừ không gian cho 3 nút nổi và mép status/navigation khi nằm ngang.
        return Math.max(dp(context, 90),
                Math.min(dp(context, 300), heightPx - dp(context, 155)));
    }
}
