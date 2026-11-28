package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Giới hạn dữ liệu gửi online: bỏ những đoạn đã có bản dịch Gemini trong cache.
final class GeminiRequestPolicy {
    static final int MAX_REQUESTS_PER_SESSION = 20;
    static final int MAX_LINES_PER_REQUEST = 12;

    private GeminiRequestPolicy() {}

    static boolean duocGui(boolean cheDoThuCong, boolean nguoiDungDaBamDich,
            boolean coKhoaApi, int soLuotDaGui) {
        return cheDoThuCong && nguoiDungDaBamDich && coKhoaApi &&
                soLuotDaGui < MAX_REQUESTS_PER_SESSION;
    }

    static List<String> chonDoanCanDich(List<String> cacDoanOcr, Set<String> daDich) {
        List<String> cacDoanGui = new ArrayList<>();
        Set<String> daChon = new HashSet<>();
        for (String doan : cacDoanOcr) {
            if (doan == null || doan.trim().isEmpty() ||
                    daDich.contains(doan) || !daChon.add(doan)) continue;
            cacDoanGui.add(doan);
            if (cacDoanGui.size() >= MAX_LINES_PER_REQUEST) break;
        }
        return cacDoanGui;
    }
}
