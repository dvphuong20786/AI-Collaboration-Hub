package com.dunggio.gametranslate;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public final class GeminiRequestPolicyTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        check(!GeminiRequestPolicy.duocGui(true, false, true, 0),
                "Starting service must never spend online quota automatically");
        check(!GeminiRequestPolicy.duocGui(false, true, true, 0),
                "Caption auto scans must not call Gemini");
        check(!GeminiRequestPolicy.duocGui(true, true, false, 0),
                "No API key means no online call");
        check(GeminiRequestPolicy.duocGui(true, true, true, 0),
                "Explicit manual refresh with key is eligible");
        check(GeminiRequestPolicy.duocGui(true, true, true, 19),
                "Last request within cap is eligible");
        check(!GeminiRequestPolicy.duocGui(true, true, true, 20),
                "Never exceed session request cap");

        List<String> chosen = GeminiRequestPolicy.chonDoanCanDich(
                Arrays.asList("Story", "Attack", "Story", "", "New line"),
                new HashSet<>(Collections.singletonList("Attack")));
        check(chosen.equals(Arrays.asList("Story", "New line")),
                "Send only untranslated unique OCR text");
        check(GeminiRequestPolicy.chonDoanCanDich(
                Arrays.asList("Attack", "Attack"),
                new HashSet<>(Collections.singletonList("Attack"))).isEmpty(),
                "Cached glossary strings need not be sent online");
        String[] many = new String[50];
        for (int i = 0; i < many.length; i++) many[i] = "Line " + i;
        check(GeminiRequestPolicy.chonDoanCanDich(
                Arrays.asList(many), Collections.emptySet()).size() == 12,
                "Bound request size for long game screens");
        System.out.println("Passed " + checks + " Gemini request assertions.");
    }
}
