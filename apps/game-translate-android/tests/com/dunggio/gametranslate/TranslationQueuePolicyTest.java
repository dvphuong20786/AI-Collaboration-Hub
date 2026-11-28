package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TranslationQueuePolicyTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        List<String> twelve = new ArrayList<>();
        for (int i = 1; i <= 12; i++) twelve.add("Line " + i);
        Set<String> cached = new HashSet<>();
        Set<String> inFlight = new LinkedHashSet<>();
        Map<String, Long> retry = new HashMap<>();
        long now = 1000L;

        List<String> first = TranslationQueuePolicy.selectPending(
                twelve, cached, inFlight, retry, now, 4);
        check(first.equals(Arrays.asList("Line 1", "Line 2", "Line 3", "Line 4")),
                "First batch must preserve priority and respect capacity");
        inFlight.addAll(first);
        check(TranslationQueuePolicy.selectPending(
                twelve, cached, inFlight, retry, now, 4).isEmpty(),
                "No slot when four translations are running");

        // Simulate asynchronous completions. In manual mode OCR is not
        // rescanned; each freed slot must be allocated to the next line.
        int completed = 0;
        while (!inFlight.isEmpty()) {
            String finished = inFlight.iterator().next();
            inFlight.remove(finished);
            cached.add(finished);
            completed++;
            inFlight.addAll(TranslationQueuePolicy.selectPending(
                    twelve, cached, inFlight, retry, now, 4));
            check(inFlight.size() <= 4, "Never exceed max concurrent translations");
            check(completed <= twelve.size(), "Queue must terminate");
        }
        check(completed == 12, "Every OCR line should eventually be translated");

        retry.put("Line 2", now + 2000L);
        List<String> eligible = TranslationQueuePolicy.selectPending(
                Arrays.asList("Line 2", "Line 3", "Line 3", "Line 4"),
                new HashSet<>(), new HashSet<>(), retry, now, 4);
        check(eligible.equals(Arrays.asList("Line 3", "Line 4")),
                "Skip retry cooldown and de-duplicate");
        check(TranslationQueuePolicy.selectPending(
                Arrays.asList("Line 2"), new HashSet<>(), new HashSet<>(),
                retry, now + 2000L, 4).equals(Arrays.asList("Line 2")),
                "Retry is eligible at expiration");
        check(TranslationQueuePolicy.selectPending(
                Arrays.asList("Line 1"), new HashSet<>(), new HashSet<>(),
                new HashMap<>(), now, 0).isEmpty(),
                "Zero capacity must not launch tasks");

        check(TranslationQueuePolicy.tinhThoiGianChoThuLai(
                Arrays.asList("Line 2", "Line 1"), new HashSet<>(), new HashSet<>(),
                retry, now) == 2000L,
                "Manual mode must schedule a retry without another OCR scan");
        retry.put("Line 1", Long.MAX_VALUE);
        check(TranslationQueuePolicy.tinhThoiGianChoThuLai(
                Arrays.asList("Line 1"), new HashSet<>(), new HashSet<>(),
                retry, now) == -1,
                "Do not repeatedly retry exhausted translations");
        check(TranslationQueuePolicy.tinhThoiGianChoThuLai(
                Arrays.asList("Line 2"), new HashSet<>(), new HashSet<>(),
                retry, now + 2000L) == -1,
                "An expired deadline is already eligible for immediate selection");
        check(TranslationQueuePolicy.tinhThoiGianChoThuLai(
                Arrays.asList("Line 2"), new HashSet<>(),
                new HashSet<>(Arrays.asList("Line 2")), retry, now) == -1,
                "Do not schedule an unnecessary timer for an active task");
        System.out.println("Passed " + checks + " translation queue assertions.");
    }
}
