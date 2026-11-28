package com.dunggio.gametranslate;

import android.content.Context;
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
import android.widget.TextView;

/**
 * Cua so noi nho, chi nhan cham trong dien tich panel (khong chan game ben ngoai).
 * Caption co the keo; o che do dich theo vi tri, bong bong co the keo/nhan lam moi.
 */
final class FloatingOverlayView {
    private final WindowManager windowManager;
    private final View root;
    private final TextView captionText;
    private final TextView toggleButton;
    private final WindowManager.LayoutParams params;
    private final Runnable onRefresh;
    private final Runnable onToggle;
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

    FloatingOverlayView(Context context, WindowManager manager, boolean showCaption,
                        Runnable refreshAction, Runnable toggleAction) {
        windowManager = manager;
        onRefresh = refreshAction;
        onToggle = toggleAction;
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
        } else {
            LinearLayout controls = new LinearLayout(context);
            controls.setOrientation(LinearLayout.VERTICAL);
            TextView refresh = new TextView(context);
            refresh.setText("⟳ Dịch");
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
            toggle.setTextColor(Color.WHITE);
            toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            toggle.setGravity(Gravity.CENTER);
            toggle.setMinWidth(dp(context, 54));
            toggle.setPadding(dp(context, 6), dp(context, 4),
                    dp(context, 6), dp(context, 4));
            GradientDrawable toggleBackground = new GradientDrawable();
            toggleBackground.setColor(Color.argb(232, 44, 65, 86));
            toggleBackground.setCornerRadius(dp(context, 10));
            toggle.setBackground(toggleBackground);
            toggle.setOnTouchListener(this::handleTouch);
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            toggleParams.topMargin = dp(context, 2);
            controls.addView(toggle, toggleParams);

            toggleButton = toggle;
            root = controls;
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

    void show() {
        if (attached) return;
        windowManager.addView(root, params);
        attached = true;
        root.post(this::ensureInDisplay);
    }

    void updateTranslationVisibility(boolean visible) {
        if (toggleButton != null) {
            toggleButton.setText(visible ? "Ẩn" : "Hiện");
        }
    }

    void updateTextScale(float scale) {
        if (captionText != null) {
            captionText.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                    Math.max(10f, Math.min(18f, 14f * scale)));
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
                if (!dragged && !captionMode) {
                    if (view == toggleButton && onToggle != null) {
                        onToggle.run();
                    } else if (view != toggleButton && onRefresh != null) {
                        onRefresh.run();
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
        int width = Math.max(root.getWidth(), Math.max(params.width, 1));
        int height = Math.max(root.getHeight(), 1);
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
}
