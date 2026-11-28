package com.dunggio.gametranslate;

import java.util.Map;

public final class GeminiProjectFileParserTest {
    private static int checks;
    private GeminiProjectFileParserTest() {}

    private static void check(boolean result) {
        if (!result) throw new AssertionError("Gemini file parser check " + checks);
        checks++;
    }

    private static void reject(String input) {
        try {
            GeminiProjectFileParser.parse(input);
            throw new AssertionError("Expected invalid Gemini key file");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    public static void main(String[] args) {
        String key = "AQ.abcd1234567890ABCDEfghijklmnop";
        Map<String, String> map = GeminiProjectFileParser.parse(
                "\uFEFF# projects\n296197027462=" + key + "\r\nmy-project=" + key + "\n");
        check(map.size() == 2);
        check(key.equals(map.get("296197027462")));
        check(key.equals(map.get("my-project")));
        check("45b724a1ec2f2472".equals(GeminiProjectFileParser.fingerprint(map)));
        check(GeminiProjectFileParser.fingerprint(map).equals(
                GeminiProjectFileParser.fingerprint(GeminiProjectFileParser.parse(
                        "296197027462=" + key + "\nmy-project=" + key + "\n"))));
        check(!GeminiProjectFileParser.fingerprint(map).equals(
                GeminiProjectFileParser.fingerprint(GeminiProjectFileParser.parse(
                        "296197027462=" + key + "\nmy-project=" + key + "2\n"))));
        reject("");
        reject("projectonly");
        reject("=notakey");
        reject("bad name=" + key);
        reject("id=short");
        reject("id=" + key + "\nid=" + key);
        reject("id=" + key + " wrong");
        StringBuilder tooMany = new StringBuilder();
        for (int i = 0; i < 31; i++) tooMany.append(i).append('=').append(key).append('\n');
        reject(tooMany.toString());
        reject("x".repeat(65537));
        System.out.println("Passed " + checks + " Gemini project file assertions.");
    }
}
