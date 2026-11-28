package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Selects untranslated OCR lines for the available ML Kit translation slots.
 * Pure Java, so the queue can be regression-tested without an Android device.
 */
final class TranslationQueuePolicy {
    private TranslationQueuePolicy() {}

    static List<String> selectPending(List<String> visible, Set<String> cached,
            Set<String> inFlight, Map<String, Long> retryAt,
            long nowMs, int maxInFlight) {
        int capacity = Math.max(0, maxInFlight - inFlight.size());
        List<String> ready = new ArrayList<>(capacity);
        if (capacity == 0) return ready;

        Set<String> alreadySelected = new HashSet<>();
        for (String original : visible) {
            if (original == null || original.trim().isEmpty() ||
                    cached.contains(original) || inFlight.contains(original) ||
                    !alreadySelected.add(original)) continue;
            Long retryTime = retryAt.get(original);
            if (retryTime != null && nowMs < retryTime) continue;
            ready.add(original);
            if (ready.size() >= capacity) break;
        }
        return ready;
    }

    // Trả về -1 nếu không còn đoạn lỗi nào chờ được thử lại.
    static long tinhThoiGianChoThuLai(List<String> visible, Set<String> cached,
            Set<String> inFlight, Map<String, Long> retryAt, long nowMs) {
        long thoiDiemSomNhat = Long.MAX_VALUE;
        for (String original : visible) {
            if (original == null || cached.contains(original) ||
                    inFlight.contains(original)) continue;
            Long thoiDiemThuLai = retryAt.get(original);
            if (thoiDiemThuLai != null && thoiDiemThuLai > nowMs &&
                    thoiDiemThuLai < thoiDiemSomNhat) thoiDiemSomNhat = thoiDiemThuLai;
        }
        return thoiDiemSomNhat == Long.MAX_VALUE ? -1 :
                Math.max(1, thoiDiemSomNhat - nowMs);
    }
}
