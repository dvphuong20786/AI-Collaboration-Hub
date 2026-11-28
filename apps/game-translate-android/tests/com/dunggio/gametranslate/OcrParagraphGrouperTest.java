package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class OcrParagraphGrouperTest {
    private static int checks;

    private static void check(boolean yes, String message) {
        if (!yes) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) {
        // Story text in the user's Samsung A04s landscape screenshot.
        List<OcrParagraphGrouper.Line> story = Arrays.asList(
                new OcrParagraphGrouper.Line("Albert could feel his body changing - He",855,153,1161,172),
                new OcrParagraphGrouper.Line("could feel that excruciating fire burning",855,174,1151,192),
                new OcrParagraphGrouper.Line("inside.",855,194,903,210),
                new OcrParagraphGrouper.Line("He knew that the Nightmare is not fully",855,213,1151,232),
                new OcrParagraphGrouper.Line("removed from his body, only restrained.",855,235,1149,251),
                new OcrParagraphGrouper.Line("He used to focus on how to treat the",855,273,1120,292));
        List<OcrParagraphGrouper.Line> joined =
                OcrParagraphGrouper.group(story, 40, 12);
        check(joined.size() == 2, "Paragraph gap must split a new paragraph");
        check(joined.get(0).lineCount == 5,
                "Five consecutive story lines should be translated as a paragraph");
        check(joined.get(0).text.contains("He knew that the Nightmare"),
                "Mixed uppercase/lowercase sentence starts should join");
        check(joined.get(0).left == 855 && joined.get(0).top == 153,
                "Paragraph anchor must remain at original source position");

        List<OcrParagraphGrouper.Line> cards = Arrays.asList(
                new OcrParagraphGrouper.Line("Sharp Will",770,277,860,295),
                new OcrParagraphGrouper.Line("Deal 6 damage 2",766,314,875,331),
                new OcrParagraphGrouper.Line("times. Draw 2 cards",747,333,886,351),
                new OcrParagraphGrouper.Line("Jumping Shot",975,278,1086,295),
                new OcrParagraphGrouper.Line("Deal 10 damage. Add",970,315,1107,331),
                new OcrParagraphGrouper.Line("2 Stab to your hand",969,333,1111,350));
        List<OcrParagraphGrouper.Line> joinedCards =
                OcrParagraphGrouper.group(cards, 45, 12);
        check(joinedCards.size() == 4, "Two titles and two card descriptions");
        check(joinedCards.stream().anyMatch(x ->
                x.text.equals("Deal 6 damage 2 times. Draw 2 cards")),
                "Merge wrapped damage/draw card effect");
        check(joinedCards.stream().anyMatch(x ->
                x.text.equals("Deal 10 damage. Add 2 Stab to your hand")),
                "Merge wrapped stab card effect");

        List<OcrParagraphGrouper.Line> badges = Arrays.asList(
                new OcrParagraphGrouper.Line("Secret",955,77,1030,95),
                new OcrParagraphGrouper.Line("Attack",1000,107,1067,123),
                new OcrParagraphGrouper.Line("Exclusive",728,78,815,97));
        check(OcrParagraphGrouper.group(badges, 80, 12).size() == 3,
                "Separate short UI headings and badges");

        // Left and right columns may have equal vertical coordinates.
        List<OcrParagraphGrouper.Line> columns = new ArrayList<>();
        columns.add(new OcrParagraphGrouper.Line("Left paragraph starts here",100,100,280,120));
        columns.add(new OcrParagraphGrouper.Line("Right paragraph starts here",450,100,650,120));
        columns.add(new OcrParagraphGrouper.Line("left continuation",100,122,230,140));
        columns.add(new OcrParagraphGrouper.Line("right continuation",450,123,620,140));
        List<OcrParagraphGrouper.Line> groupedCols =
                OcrParagraphGrouper.group(columns, 45, 12);
        check(groupedCols.size() == 2, "Never merge two OCR columns");
        check(groupedCols.get(0).lineCount == 2 && groupedCols.get(1).lineCount == 2,
                "Both columns should retain their own lines");

        // Hồi quy: OCR font nhỏ có khoảng hở 9 px dù dòng bắt đầu bằng chữ hoa.
        List<OcrParagraphGrouper.Line> spacedUppercase = Arrays.asList(
                new OcrParagraphGrouper.Line("Albert could feel the change.", 100, 100, 420, 112),
                new OcrParagraphGrouper.Line("He knew what caused it.", 100, 121, 385, 133));
        check(OcrParagraphGrouper.group(spacedUppercase, 40, 12).size() == 1,
                "Keep consecutive uppercase story sentences in one paragraph");

        // Hồi quy: dòng ngắn căn giữa làm thay đổi lề trái tới 75 px.
        List<OcrParagraphGrouper.Line> centered = Arrays.asList(
                new OcrParagraphGrouper.Line("The mysterious stranger", 100, 200, 460, 220),
                new OcrParagraphGrouper.Line("appeared overnight.", 175, 222, 385, 242));
        check(OcrParagraphGrouper.group(centered, 40, 12).size() == 1,
                "Centered wrapped text must remain a single paragraph");

        // Không ghép hai nhãn căn giữa riêng biệt nếu cả hai là tiêu đề ngắn.
        List<OcrParagraphGrouper.Line> separateHeadings = Arrays.asList(
                new OcrParagraphGrouper.Line("Exclusive", 100, 300, 210, 320),
                new OcrParagraphGrouper.Line("Attack", 120, 324, 190, 344));
        check(OcrParagraphGrouper.group(separateHeadings, 40, 12).size() == 2,
                "Two short centered headings must remain separate");

        // Anh phan hoi: card Secret/Attack co nhieu cau tac dung ngan,
        // khong tach moi dong thanh mot hop dich qua thap va bi cat chu.
        List<OcrParagraphGrouper.Line> smallCard = Arrays.asList(
                new OcrParagraphGrouper.Line("Bloodthirst Slash", 100, 100, 244, 117),
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 124, 230, 141),
                new OcrParagraphGrouper.Line("Each Heretic heals.", 100, 144, 244, 161),
                new OcrParagraphGrouper.Line("Restore 12 HP.", 100, 164, 205, 181));
        List<OcrParagraphGrouper.Line> groupedSmallCard =
                OcrParagraphGrouper.group(smallCard, 40, 12);
        check(groupedSmallCard.size() == 2,
                "Keep card title separate while grouping short effect sentences");
        check(groupedSmallCard.get(1).lineCount == 3,
                "Three consecutive effect lines must be translated in one box");
        check(groupedSmallCard.get(1).text.contains("Each Heretic heals."),
                "Sentence beginning with uppercase Each should remain in description");
        List<OcrParagraphGrouper.Line> effectThenBadge = Arrays.asList(
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 200, 230, 217),
                new OcrParagraphGrouper.Line("Attack", 100, 220, 164, 237));
        check(OcrParagraphGrouper.group(effectThenBadge, 40, 12).size() == 2,
                "Effect followed by short UI badge must remain separate");
        List<OcrParagraphGrouper.Line> splitEffect = Arrays.asList(
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 240, 230, 257),
                new OcrParagraphGrouper.Line("Each", 100, 260, 139, 277),
                new OcrParagraphGrouper.Line("Heretic restores 12 HP.", 100, 280, 260, 297));
        check(OcrParagraphGrouper.group(splitEffect, 40, 12).size() == 1,
                "OCR splitting Each into one word must not split card description");

        List<OcrParagraphGrouper.Line> longTitle = Arrays.asList(
                new OcrParagraphGrouper.Line("Bloodthirst Slash of the Damned", 100, 320, 365, 339),
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 342, 230, 359));
        check(OcrParagraphGrouper.group(longTitle, 40, 12).size() == 2,
                "Long card title must not be merged into its effect text");

        List<OcrParagraphGrouper.Line> descriptionThenBadge = Arrays.asList(
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 370, 230, 387),
                new OcrParagraphGrouper.Line("Each Heretic heals.", 100, 390, 240, 407),
                new OcrParagraphGrouper.Line("Secret", 100, 410, 160, 427));
        check(OcrParagraphGrouper.group(descriptionThenBadge, 40, 12).size() == 2,
                "Short UI badge must not be swallowed by a nearby effect paragraph");

        List<OcrParagraphGrouper.Line> colonTitle = Arrays.asList(
                new OcrParagraphGrouper.Line("Bloodthirst: Slash of the Damned", 100, 440, 370, 459),
                new OcrParagraphGrouper.Line("Deal 12 damage.", 100, 462, 230, 479));
        check(OcrParagraphGrouper.group(colonTitle, 40, 12).size() == 2,
                "Card titles with a colon must remain separate from effects");

        List<OcrParagraphGrouper.Line> proseWithWhen = Arrays.asList(
                new OcrParagraphGrouper.Line("Albert could feel his body changing", 100, 490, 390, 509),
                new OcrParagraphGrouper.Line("When he woke, he felt better.", 100, 512, 370, 530));
        check(OcrParagraphGrouper.group(proseWithWhen, 40, 12).size() == 1,
                "A narrative sentence beginning When must still join its paragraph");
        System.out.println("Passed " + checks + " OCR paragraph assertions.");
    }
}
