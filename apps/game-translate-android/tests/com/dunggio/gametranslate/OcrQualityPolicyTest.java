package com.dunggio.gametranslate;

public class OcrQualityPolicyTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        check(OcrQualityPolicy.chapNhanDong("Albert could feel his body changing.", 0.84f),
                "English story with confident OCR should pass");
        check(OcrQualityPolicy.chapNhanDong("Deal 6 damage 2 times. Draw 2 cards.", 0.28f),
                "Known game pattern may pass despite decorated font");
        check(OcrQualityPolicy.chapNhanDong("Outfits", 0.0f),
                "Known game title may pass even when confidence is unavailable");
        check(!OcrQualityPolicy.chapNhanDong("Imaginary text produced by game artwork", 0.18f),
                "Low-confidence long OCR from artwork must be excluded");
        check(!OcrQualityPolicy.chapNhanDong("Imaginary text produced by game artwork", 0.0f),
                "Long OCR with unavailable confidence must be excluded");
        check(!OcrQualityPolicy.chapNhanDong(":::: ## 123 :::", 0.95f),
                "Pure decorative symbols must not reach translation");
        check(OcrQualityPolicy.chapNhanDong("Sharp Will", 0.40f),
                "Short card title with credible confidence should pass");
        check(OcrQualityPolicy.chapNhanBanDich("Deal 6 damage.", "Gây 6 sát thương."),
                "Normal translation should pass");
        check(!OcrQualityPolicy.chapNhanBanDich("Attack",
                "Đây là một câu văn hoàn toàn không liên quan với độ dài không hợp lý " +
                "và được hệ thống tạo ra nhầm khi chữ trên màn hình không được nhận dạng. " +
                "Người dùng đang chơi game và phần chữ này không có thật trong nội dung game."),
                "Very long hallucination from short source must be suppressed");
        check(OcrQualityPolicy.chapNhanBanDich("A longer story paragraph about the hero",
                "Một đoạn truyện dài hơn nói về người anh hùng và cuộc phiêu lưu."),
                "Real paragraphs must not be dropped merely because Vietnamese is longer");
        check(!OcrQualityPolicy.giuNhanCuSauQuetRong(false, true, 0, 1),
                "Manual refresh without OCR text must clear stale translated labels");
        check(OcrQualityPolicy.giuNhanCuSauQuetRong(true, true, 0, 1),
                "Automatic caption mode may tolerate one empty OCR frame");
        check(!OcrQualityPolicy.giuNhanCuSauQuetRong(true, true, 1, 1),
                "Automatic caption mode must clear labels after its grace period");
        check(!OcrQualityPolicy.giuNhanCuSauQuetRong(true, false, 0, 1),
                "No previous labels means there is nothing to retain");
        System.out.println("Passed " + checks + " OCR quality assertions.");
    }
}
