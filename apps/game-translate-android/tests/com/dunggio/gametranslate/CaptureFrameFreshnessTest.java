package com.dunggio.gametranslate;

public class CaptureFrameFreshnessTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        check(!CaptureFrameFreshness.isFresh(100, 100),
                "Same timestamp means the old frame was returned");
        check(!CaptureFrameFreshness.isFresh(100, 99),
                "Earlier timestamp must never be OCRed");
        check(CaptureFrameFreshness.isFresh(100, 101),
                "Later timestamp may be accepted after compositor wait");
        check(CaptureFrameFreshness.isFresh(0, 101),
                "Missing old timestamp must fall back to compositor wait");
        check(CaptureFrameFreshness.isFresh(100, 0),
                "Missing new timestamp must fall back to compositor wait");
        check(CaptureFrameFreshness.isFresh(0, 0),
                "No timestamps must not block every capture");
        System.out.println("Passed " + checks + " frame freshness assertions.");
    }
}
