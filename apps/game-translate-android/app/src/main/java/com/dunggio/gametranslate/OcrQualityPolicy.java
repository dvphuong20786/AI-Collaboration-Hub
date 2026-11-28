package com.dunggio.gametranslate;

import java.util.regex.Pattern;

// Lọc kết quả OCR lỗi từ hình nền game trước khi gửi sang mô hình dịch.
// Không dùng API mạng và không thu thập nội dung đã nhận dạng.
final class OcrQualityPolicy {
    private static final Pattern CO_CHU_ANH =
            Pattern.compile(".*[A-Za-z]{2,}.*", Pattern.DOTALL);

    private OcrQualityPolicy() {}

    static boolean chapNhanDong(String text, float confidence) {
        if (text == null) return false;
        String source = text.trim();
        if (source.length() < 3 || source.length() > 180 ||
                !CO_CHU_ANH.matcher(source).matches()) return false;

        int soChuLatin = 0;
        int soKyTuKhongTrang = 0;
        for (int i = 0; i < source.length(); i++) {
            char ch = source.charAt(i);
            if ((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z')) soChuLatin++;
            if (!Character.isWhitespace(ch)) soKyTuKhongTrang++;
        }
        if (soChuLatin * 100 < soKyTuKhongTrang * 55) return false;

        // Mẫu luật đã biết vẫn dịch được khi font trang trí có confidence thấp.
        if (GameTranslationRules.tryTranslate(source) != null) return true;
        float nguong = source.length() >= 24 ? 0.45f : 0.30f;
        if (!Float.isFinite(confidence) || confidence <= 0) {
            // Ảnh game dễ tạo văn bản dài ảo khi OCR không có độ tin cậy.
            return source.length() <= 18;
        }
        return confidence >= nguong;
    }

    static boolean chapNhanBanDich(String source, String translated) {
        if (source == null || translated == null || translated.trim().isEmpty()) return false;
        // Bản dịch dài gấp nhiều lần nguồn thường là kết quả OCR/ML Kit lỗi,
        // tránh phủ đoạn rác lớn che game. Đoạn truyện dài vẫn được giữ lại.
        return translated.trim().length() <= Math.max(150, source.trim().length() * 2);
    }

    static boolean giuNhanCuSauQuetRong(boolean cheDoTuDong, boolean coNhanCu,
            int soLanQuetRongLienTiep, int soLanChoPhep) {
        // Dịch thủ công chỉ quét một lượt: giữ nhãn cũ sẽ khiến chữ ma tồn tại
        // mãi trên trang game mới không có văn bản.
        return cheDoTuDong && coNhanCu && soLanQuetRongLienTiep < soLanChoPhep;
    }
}
