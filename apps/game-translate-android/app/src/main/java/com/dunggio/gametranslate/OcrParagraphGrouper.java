package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Merge nearby OCR lines into paragraphs before translating. No Android dependencies. */
final class OcrParagraphGrouper {
    static final class Line {
        final String text;
        final int left;
        final int top;
        final int right;
        final int bottom;
        final int originalLineHeight;
        final int lineCount;

        Line(String text, int left, int top, int right, int bottom) {
            this(text, left, top, right, bottom, Math.max(1, bottom - top), 1);
        }

        private Line(String text, int left, int top, int right, int bottom,
                int originalLineHeight, int lineCount) {
            this.text = text;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.originalLineHeight = originalLineHeight;
            this.lineCount = lineCount;
        }

        Line append(Line next) {
            return new Line(text + " " + next.text,
                    Math.min(left, next.left), Math.min(top, next.top),
                    Math.max(right, next.right), Math.max(bottom, next.bottom),
                    originalLineHeight, lineCount + next.lineCount);
        }
    }

    private OcrParagraphGrouper() {}

    private static boolean startsGameDescription(String value) {
        String text = value.trim().toLowerCase(Locale.ROOT);
        // Mo ta hieu ung tren la bai thuong ngan, nhung khong phai ten the.
        return text.startsWith("deal ") || text.startsWith("draw ") ||
                text.startsWith("gain ") || text.startsWith("add ") ||
                text.equals("each") || text.equals("all") ||
                text.startsWith("each ") || text.startsWith("heal ") ||
                text.startsWith("restore ") || text.startsWith("when ") ||
                text.startsWith("after ") || text.startsWith("if ") ||
                text.startsWith("all ") || text.startsWith("target ") ||
                text.startsWith("your ") || text.startsWith("for ") ||
                text.startsWith("discard ") || text.startsWith("apply ");
    }

    // Tiêu đề dài như "Bloodthirst Slash of the Damned" vẫn phải tách
    // khỏi câu "Deal 12 damage" dù chúng nằm sát nhau.
    private static boolean laTieuDe(String text) {
        if (text.length() > 60 || text.contains(".") || text.contains("!") ||
                text.contains("?")) return false;
        int soTu = 0;
        int soTuVietHoa = 0;
        for (String tu : text.trim().split("\\s+")) {
            if (tu.isEmpty()) continue;
            soTu++;
            if (Character.isUpperCase(tu.charAt(0))) soTuVietHoa++;
        }
        return soTu == 1 ? soTuVietHoa == 1 : soTuVietHoa >= 2;
    }

    static List<Line> group(List<Line> lines, int maxHorizontalDrift, int maxVerticalGap) {
        List<Line> ordered = new ArrayList<>(lines);
        ordered.sort(Comparator.comparingInt((Line line) -> line.top)
                .thenComparingInt(line -> line.left));
        List<Line> grouped = new ArrayList<>();
        for (Line next : ordered) {
            int closest = -1;
            int closestGap = Integer.MAX_VALUE;
            for (int i = 0; i < grouped.size(); i++) {
                Line prior = grouped.get(i);
                int gap = next.top - prior.bottom;
                boolean continuation = !next.text.isEmpty() &&
                        (Character.isLowerCase(next.text.charAt(0)) ||
                        Character.isDigit(next.text.charAt(0)));
                int allowedGap = continuation
                        ? Math.max(maxVerticalGap, prior.originalLineHeight)
                        : Math.max(2, Math.min(maxVerticalGap,
                                Math.round(prior.originalLineHeight * 0.90f)));
                // Titles / badges followed by other titles must stay separate.
                boolean twoShortTitles = prior.lineCount == 1 &&
                        prior.text.length() <= 24 && next.text.length() <= 24 &&
                        !continuation && !(startsGameDescription(prior.text) &&
                                startsGameDescription(next.text));
                boolean tieuDeTruocMoTa = prior.lineCount == 1 &&
                        laTieuDe(prior.text) && !startsGameDescription(prior.text) &&
                        startsGameDescription(next.text);
                boolean nhanSauMoTa = startsGameDescription(prior.text) &&
                        laTieuDe(next.text) && !startsGameDescription(next.text);
                // Chữ căn giữa có lề trái thay đổi khi dòng cuối ngắn hơn.
                // Chỉ ghép nếu vùng chữ thực sự giao nhau và cùng một cột.
                int horizontalOverlap = Math.min(prior.right, next.right) -
                        Math.max(prior.left, next.left);
                int narrowerWidth = Math.min(prior.right - prior.left,
                        next.right - next.left);
                boolean aligned = Math.abs(next.left - prior.left) <= maxHorizontalDrift ||
                        Math.abs(next.right - prior.right) <= maxHorizontalDrift ||
                        Math.abs((next.left + next.right) / 2 -
                                (prior.left + prior.right) / 2) <= maxHorizontalDrift;
                if (twoShortTitles || tieuDeTruocMoTa || nhanSauMoTa ||
                        gap < -2 || gap > allowedGap ||
                        !aligned || horizontalOverlap < Math.max(1, narrowerWidth / 3) ||
                        prior.text.length() + next.text.length() > 800) continue;
                if (gap < closestGap) {
                    closest = i;
                    closestGap = gap;
                }
            }
            if (closest < 0) grouped.add(next);
            else grouped.set(closest, grouped.get(closest).append(next));
        }
        return grouped;
    }
}
