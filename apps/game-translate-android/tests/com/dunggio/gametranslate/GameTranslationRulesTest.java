package com.dunggio.gametranslate;

public class GameTranslationRulesTest {
    private static int assertions;

    private static void check(String input, String expected) {
        String actual = GameTranslationRules.tryTranslate(input);
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Input: " + input + "; expected: " + expected +
                    "; actual: " + actual);
        }
        assertions++;
    }

    public static void main(String[] args) {
        check("Sharp Will", "Ý chí sắc bén");
        check("Jumping Shot", "Phát bắn nhảy");
        check("Outfits", "Trang phục");
        check("Exclusive", "Độc quyền");
        check("in DLC Ashes of Sorrow", "Có trong DLC Tàn tro bi thương");
        check("G.H. Keely", "G.H. Keely");
        check("Deal 6 damage 2 times. Draw 2 cards",
                "Gây 6 sát thương 2 lần. Rút 2 lá bài.");
        check("Deal 10 damage. Add 2 Stab to your hand",
                "Gây 10 sát thương. Thêm 2 lá Stab vào tay.");
        check("  DEAL   5 damage 7 TIMES.  ", "Gây 5 sát thương 7 lần.");
        check("Draw 1 card.", "Rút 1 lá bài.");
        check("Add 2 Stab to your hand", "Thêm 2 lá Stab vào tay.");
        check("The hero enters an unknown place", null);
        check("", null);
        System.out.println("Passed " + assertions + " glossary assertions.");
    }
}
