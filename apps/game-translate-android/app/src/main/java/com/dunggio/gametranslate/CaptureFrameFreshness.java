package com.dunggio.gametranslate;

/** So sanh timestamp trong cung nguon ImageReader, khong so voi dong ho may. */
final class CaptureFrameFreshness {
    private CaptureFrameFreshness() {
    }

    static boolean isFresh(long oldTimestamp, long candidateTimestamp) {
        // Mot so nguon anh khong cung cap moc timestamp hop le.
        // Truong hop do phai dua vao buoc cho compositor sau khi an overlay.
        return oldTimestamp <= 0 || candidateTimestamp <= 0 ||
                candidateTimestamp > oldTimestamp;
    }
}
