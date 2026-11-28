package com.dunggio.gametranslate;

public final class GeminiModelPolicyTest {
    private GeminiModelPolicyTest() {}

    public static void main(String[] args) {
        if (!GeminiModelPolicy.MODE_LITE.equals(GeminiModelPolicy.normalize(null)) ||
                !GeminiModelPolicy.MODE_LITE.equals(GeminiModelPolicy.normalize("invalid")) ||
                !"gemini-3.1-flash-lite".equals(GeminiModelPolicy.modelId(null)) ||
                !"gemini-2.5-flash".equals(GeminiModelPolicy.modelId("flash")) ||
                GeminiModelPolicy.requestsPerMinute("flash") != 5 ||
                GeminiModelPolicy.requestsPerMinute("lite") != 15 ||
                GeminiModelPolicy.requestsPerDay("flash") != 20 ||
                GeminiModelPolicy.requestsPerDay("lite") != 500 ||
                !GeminiModelPolicy.duocGui("lite", 499, 14) ||
                GeminiModelPolicy.duocGui("lite", 500, 0) ||
                GeminiModelPolicy.duocGui("lite", 0, 15) ||
                !GeminiModelPolicy.duocGui("flash", 19, 4) ||
                GeminiModelPolicy.duocGui("flash", 20, 0) ||
                GeminiModelPolicy.duocGui("flash", 0, 5)) {
            throw new AssertionError("Gemini model/limits policy");
        }
        System.out.println("Passed 14 Gemini model policy assertions.");
    }
}
