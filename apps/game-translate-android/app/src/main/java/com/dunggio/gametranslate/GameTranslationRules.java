package com.dunggio.gametranslate;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bo quy tac dich offline cho cau lenh game. Chi xu ly cau khop ro rang;
 * van ban khac giu nguyen pipeline ML Kit Anh -> Viet.
 */
final class GameTranslationRules {
    private static final Map<String, String> KNOWN_TERMS;
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern DEAL_REPEAT_DRAW = Pattern.compile(
            "^Deal\\s+(\\d+)\\s+damage\\s+(\\d+)\\s+times?\\.?\\s*Draw\\s+(\\d+)\\s+cards?\\.?$", FLAGS);
    private static final Pattern DEAL_ADD_STAB = Pattern.compile(
            "^Deal\\s+(\\d+)\\s+damage\\.?\\s*Add\\s+(\\d+)\\s+Stabs?\\s+to\\s+your\\s+hand\\.?$", FLAGS);
    private static final Pattern DEAL_REPEAT = Pattern.compile(
            "^Deal\\s+(\\d+)\\s+damage\\s+(\\d+)\\s+times?\\.?$", FLAGS);
    private static final Pattern DEAL_DAMAGE = Pattern.compile(
            "^Deal\\s+(\\d+)\\s+damage\\.?$", FLAGS);
    private static final Pattern DRAW_CARDS = Pattern.compile(
            "^Draw\\s+(\\d+)\\s+cards?\\.?$", FLAGS);
    private static final Pattern ADD_STAB = Pattern.compile(
            "^Add\\s+(\\d+)\\s+Stabs?\\s+to\\s+your\\s+hand\\.?$", FLAGS);

    static {
        Map<String, String> terms = new HashMap<>();
        terms.put("outfits", "Trang phục");
        terms.put("exclusive", "Độc quyền");
        terms.put("secret", "Bí mật");
        terms.put("attack", "Tấn công");
        terms.put("unlock", "Mở khóa");
        terms.put("sharp will", "Ý chí sắc bén");
        terms.put("jumping shot", "Phát bắn nhảy");
        terms.put("ashes of sorrow", "Tàn tro bi thương");
        terms.put("in dlc ashes of sorrow", "Có trong DLC Tàn tro bi thương");
        terms.put("g.h. keely", "G.H. Keely");
        KNOWN_TERMS = Collections.unmodifiableMap(terms);
    }

    private GameTranslationRules() {}

    static String tryTranslate(String source) {
        if (source == null) return null;
        String input = source.replaceAll("\\s+", " ").trim();
        if (input.isEmpty()) return null;

        String known = KNOWN_TERMS.get(input.toLowerCase(Locale.ROOT));
        if (known != null) return known;

        Matcher match = DEAL_REPEAT_DRAW.matcher(input);
        if (match.matches()) {
            return "Gây " + match.group(1) + " sát thương " + match.group(2) +
                    " lần. Rút " + match.group(3) + " lá bài.";
        }
        match = DEAL_ADD_STAB.matcher(input);
        if (match.matches()) {
            return "Gây " + match.group(1) + " sát thương. Thêm " +
                    match.group(2) + " lá Stab vào tay.";
        }
        match = DEAL_REPEAT.matcher(input);
        if (match.matches()) {
            return "Gây " + match.group(1) + " sát thương " + match.group(2) + " lần.";
        }
        match = DEAL_DAMAGE.matcher(input);
        if (match.matches()) return "Gây " + match.group(1) + " sát thương.";
        match = DRAW_CARDS.matcher(input);
        if (match.matches()) return "Rút " + match.group(1) + " lá bài.";
        match = ADD_STAB.matcher(input);
        if (match.matches()) return "Thêm " + match.group(1) + " lá Stab vào tay.";

        return null;
    }
}
