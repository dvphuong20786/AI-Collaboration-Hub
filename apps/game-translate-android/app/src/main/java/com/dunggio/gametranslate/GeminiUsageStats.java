package com.dunggio.gametranslate;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZoneOffset;

// Thống kê do ứng dụng này ghi nhận, KHÔNG phải quota tổng của Google project.
final class GeminiUsageStats {
    private static final String PREFIX = "gemini_local_usage_";
    private GeminiUsageStats() {}

    private static String dateUtc() {
        return LocalDate.now(ZoneOffset.UTC).toString();
    }

    private static String key(String project, String model) {
        String projectKey = project == null || project.isEmpty() ? "adhoc" : "project_" + project;
        return PREFIX + projectKey + "_" + GeminiModelPolicy.normalize(model);
    }

    static int[] homNay(Context context, String project, String model) {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        try {
            JSONObject stats = new JSONObject(prefs.getString(key(project, model), "{}"));
            if (dateUtc().equals(stats.optString("date"))) {
                return new int[]{stats.optInt("requests", 0), stats.optInt("tokens", 0)};
            }
        } catch (JSONException ignored) {
            // Dữ liệu thống kê lỗi không bao giờ được ảnh hưởng tới dịch game.
        }
        return new int[]{0, 0};
    }

    private static JSONObject hienTai(SharedPreferences prefs, String project, String model) {
        try {
            JSONObject stats = new JSONObject(prefs.getString(key(project, model), "{}"));
            if (dateUtc().equals(stats.optString("date"))) return stats;
        } catch (JSONException ignored) {
            // Khởi tạo số liệu mới nếu file thống kê hỏng.
        }
        return new JSONObject();
    }

    private static JSONArray cacLuotTrongPhut(JSONObject current, long now) {
        JSONArray recent = current.optJSONArray("recent");
        JSONArray updated = new JSONArray();
        if (recent != null) {
            for (int i = 0; i < recent.length(); i++) {
                long before = recent.optLong(i, 0L);
                if (before <= now && now - before < 60000L) updated.put(before);
            }
        }
        return updated;
    }

    static synchronized boolean conHanMuc(Context context, String project, String model) {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject current = hienTai(prefs, project, model);
        long now = System.currentTimeMillis();
        return now >= current.optLong("blockedUntil", 0L) &&
                GeminiModelPolicy.duocGui(model, current.optInt("requests", 0),
                        cacLuotTrongPhut(current, now).length());
    }

    // 429 có thể do RPM hoặc RPD; tạm tránh key này 60 giây, không đoán
    // chính xác khi nào quota của Google được đặt lại.
    static synchronized void ghi429(Context context, String project, String model) {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject current = hienTai(prefs, project, model);
        try {
            current.put("date", dateUtc())
                    .put("blockedUntil", System.currentTimeMillis() + 60000L);
            prefs.edit().putString(key(project, model), current.toString()).apply();
        } catch (JSONException ignored) {
            // Lỗi thống kê không làm dừng dịch offline.
        }
    }

    static synchronized boolean thuGhiLuotGui(Context context, String project, String model) {
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject current = hienTai(prefs, project, model);
        int calls = current.optInt("requests", 0);
        long now = System.currentTimeMillis();
        JSONArray updated = cacLuotTrongPhut(current, now);
        if (now < current.optLong("blockedUntil", 0L) ||
                !GeminiModelPolicy.duocGui(model, calls, updated.length())) return false;
        updated.put(now);
        try {
            current.put("date", dateUtc()).put("requests", calls + 1)
                    .put("recent", updated);
            prefs.edit().putString(key(project, model), current.toString()).apply();
            return true;
        } catch (JSONException error) {
            return false;
        }
    }

    static synchronized void ghiToken(Context context, String project, String model, int count) {
        if (count <= 0) return;
        SharedPreferences prefs = context.getSharedPreferences(
                GameTranslateService.PREFS_NAME, Context.MODE_PRIVATE);
        JSONObject current = hienTai(prefs, project, model);
        try {
            current.put("date", dateUtc()).put("tokens",
                    Math.max(0, current.optInt("tokens", 0) + count));
            prefs.edit().putString(key(project, model), current.toString()).apply();
        } catch (JSONException ignored) {
            // Không làm gián đoạn game vì lỗi thống kê.
        }
    }
}
