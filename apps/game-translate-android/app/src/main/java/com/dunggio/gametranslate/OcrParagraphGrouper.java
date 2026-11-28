package com.dunggio.gametranslate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Merge nearby OCR lines into paragraphs before translating. No Android dependencies. */
final class OcrParagraphGrouper {
    static final class Line {
        final String text;
        final int left;
        final int top;
        final int right;
        final int bottom;
        final int originalLineHeight;
        final int lineCount;

        Line(String text, int left, int top, int right, int bottom) {
            this(text, left, top, right, bottom, Math.max(1, bottom - top), 1);
        }

        private Line(String text, int left, int top, int right, int bottom,
                int originalLineHeight, int lineCount) {
            this.text = text;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.originalLineHeight = originalLineHeight;
            this.lineCount = lineCount;
        }

        Line append(Line next) {
            return new Line(text + " " + next.text,
                    Math.min(left, next.left), Math.min(top, next.top),
                    Math.max(right, next.right), Math.max(bottom, next.bottom),
                    originalLineHeight, lineCount + next.lineCount);
        }
    }

    private OcrParagraphGrouper() {}

    static List<Line> group(List<Line> lines, int maxHorizontalDrift, int maxVerticalGap) {
        List<Line> ordered = new ArrayList<>(lines);
        ordered.sort(Comparator.comparingInt((Line line) -> line.top)
                .thenComparingInt(line -> line.left));
        List<Line> grouped = new ArrayList<>();
        for (Line next : ordered) {
            int closest = -1;
            int closestGap = Integer.MAX_VALUE;
            for (int i = 0; i < grouped.size(); i++) {
                Line prior = grouped.get(i);
                int gap = next.top - prior.bottom;
                boolean continuation = !next.text.isEmpty() &&
                        (Character.isLowerCase(next.text.charAt(0)) ||
                        Character.isDigit(next.text.charAt(0)));
                int allowedGap = continuation
                        ? Math.max(maxVerticalGap, prior.originalLineHeight)
                        : Math.max(2, Math.min(maxVerticalGap,
                                Math.round(prior.originalLineHeight * 0.65f)));
                // Titles / badges followed by other titles must stay separate.
                boolean twoShortTitles = prior.lineCount == 1 &&
                        prior.text.length() <= 24 && next.text.length() <= 24 &&
                        !continuation;
                if (twoShortTitles || gap < -2 || gap > allowedGap ||
                        Math.abs(next.left - prior.left) > maxHorizontalDrift ||
                        prior.text.length() + next.text.length() > 800) continue;
                if (gap < closestGap) {
                    closest = i;
                    closestGap = gap;
                }
            }
            if (closest < 0) grouped.add(next);
            else grouped.set(closest, grouped.get(closest).append(next));
        }
        return grouped;
    }
}
