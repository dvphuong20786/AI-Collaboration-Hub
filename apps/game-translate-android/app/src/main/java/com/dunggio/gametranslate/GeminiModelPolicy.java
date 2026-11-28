package com.dunggio.gametranslate;

// Ngưỡng cục bộ theo mức người dùng chọn, KHÔNG phải quota Google truy vấn được.
final class GeminiModelPolicy {
    static final String MODE_LITE = "lite";
    static final String MODE_FLASH = "flash";
    static final String PREF_MODEL = "gemini_model_mode";

    private GeminiModelPolicy() {}

    static String normalize(String mode) {
        return MODE_FLASH.equals(mode) ? MODE_FLASH : MODE_LITE;
    }

    static String modelId(String mode) {
        return MODE_FLASH.equals(normalize(mode))
                ? "gemini-2.5-flash" : "gemini-3.1-flash-lite";
    }

    static int requestsPerMinute(String mode) {
        return MODE_FLASH.equals(normalize(mode)) ? 5 : 15;
    }

    static int requestsPerDay(String mode) {
        return MODE_FLASH.equals(normalize(mode)) ? 20 : 500;
    }

    static boolean duocGui(String mode, int daGuiHomNay, int daGuiPhutGanNhat) {
        return daGuiHomNay >= 0 && daGuiPhutGanNhat >= 0 &&
                daGuiHomNay < requestsPerDay(mode) &&
                daGuiPhutGanNhat < requestsPerMinute(mode);
    }
}
