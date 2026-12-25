/*
 * ModernUI.
 * Copyright (C) 2019-2026 BloCamLimb. All rights reserved.
 *
 * ModernUI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * ModernUI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with ModernUI. If not, see <https://www.gnu.org/licenses/>.
 */
// Hyperion port, 2026-12-25. Adapted from ModernUI Core 3.13.0 for the 26.3 text pipeline.
package dev.hyperion.vendor.icyllis.modernui.graphics.text;

import com.ibm.icu.impl.UCharacterProperty;
import com.ibm.icu.lang.*;

import java.util.*;

public class FontCollection {

    public static final int GC_M_MASK =
            UCharacterProperty.getMask(UCharacterCategory.COMBINING_SPACING_MARK) |
                    UCharacterProperty.getMask(UCharacterCategory.ENCLOSING_MARK) |
                    UCharacterProperty.getMask(UCharacterCategory.NON_SPACING_MARK);

    public static boolean doesNotNeedFontSupport(int c) {
        return c == 0x00AD                       // SOFT HYPHEN
                || c == 0x034F                   // COMBINING GRAPHEME JOINER
                || c == 0x061C                   // ARABIC LETTER MARK
                || (0x200C <= c && c <= 0x200F)  // ZERO WIDTH NON-JOINER..RIGHT-TO-LEFT MARK
                || (0x202A <= c && c <= 0x202E)  // LEFT-TO-RIGHT EMBEDDING..RIGHT-TO-LEFT OVERRIDE
                || (0x2066 <= c && c <= 0x2069)  // LEFT-TO-RIGHT ISOLATE..POP DIRECTIONAL ISOLATE
                || c == 0xFEFF                   // BYTE ORDER MARK
                || isVariationSelector(c);
    }

    public static final int REPLACEMENT_CHARACTER = 0xFFFD;

    public static boolean isStickyWhitelisted(int c) {
        return switch (c) {
            case '!', ',', '-', '.', ':', ';', '?',
                    0x00A0,  // NBSP
                    0x2010,  // HYPHEN
                    0x2011,  // NB_HYPHEN
                    0x202F,  // NNBSP
                    0x2640,  // FEMALE_SIGN,
                    0x2642,  // MALE_SIGN,
                    0x2695   // STAFF_OF_AESCULAPIUS
                    -> true;
            default -> false;
        };
    }

    public static boolean isCombining(int c) {
        return (UCharacterProperty.getMask(UCharacter.getType(c)) & GC_M_MASK) != 0;
    }

    public static boolean isVariationSelector(int c) {
        return UCharacter.hasBinaryProperty(c, UProperty.VARIATION_SELECTOR);
    }

    public static boolean isEmojiBreak(int prevCh, int ch) {
        return !(Emoji.isEmojiModifier(ch) ||
                (Emoji.isRegionalIndicatorSymbol(prevCh) && Emoji.isRegionalIndicatorSymbol(ch)) ||
                ch == Emoji.COMBINING_ENCLOSING_KEYCAP ||
                Emoji.isTagSpecChar(ch) ||
                ch == Emoji.ZERO_WIDTH_JOINER ||
                prevCh == Emoji.ZERO_WIDTH_JOINER);
    }

    private final List<FontFamily> mFamilies;
    private final BitSet mExclusiveEastAsianBits;
    private final List<List<FontFamily>> singletons;
    private final int stableHash;

    public FontCollection(FontFamily... families) {
        this(families, null);
    }

    public FontCollection(FontFamily[] families, BitSet exclusiveEastAsianBits) {
        if (families.length == 0) {
            throw new IllegalArgumentException("families cannot be empty");
        }
        mFamilies = List.of(families); // array copy and null-check
        mExclusiveEastAsianBits = exclusiveEastAsianBits;
        singletons = mFamilies.stream().map(List::of).toList();
        stableHash = mFamilies.hashCode();
    }

    public List<Run> itemize(char[] text, int offset, int limit) {
        return itemize(text, offset, limit, limit - offset);
    }

    public List<Run> itemize(char[] text, int offset, int limit, int runLimit) {
        if (offset < 0 || offset > limit || limit > text.length || runLimit < 0) {
            throw new IllegalArgumentException();
        }
        if (offset == limit) {
            return Collections.emptyList();
        }

        final List<Run> result = new ArrayList<>();

        Run lastRun = null;
        List<FontFamily> lastFamilies = null;

        int nextCh;
        int prevCh = 0;
        int next = offset;
        int index = offset;

        char _c1 = text[index];
        char _c2;
        if (Character.isHighSurrogate(_c1) && index + 1 < limit) {
            _c2 = text[index + 1];
            if (Character.isLowSurrogate(_c2)) {
                nextCh = Character.toCodePoint(_c1, _c2);
                ++index;
            } else {
                nextCh = REPLACEMENT_CHARACTER;
            }
        } else if (Character.isSurrogate(_c1)) {
            nextCh = REPLACEMENT_CHARACTER;
        } else {
            nextCh = _c1;
        }
        ++index;

        boolean running = true;
        do {
            int ch = nextCh;
            int pos = next;
            next = index;

            if (index < limit) {
                _c1 = text[index];
                if (Character.isHighSurrogate(_c1) && index + 1 < limit) {
                    _c2 = text[index + 1];
                    if (Character.isLowSurrogate(_c2)) {
                        nextCh = Character.toCodePoint(_c1, _c2);
                        ++index;
                    } else {
                        nextCh = REPLACEMENT_CHARACTER;
                    }
                } else if (Character.isSurrogate(_c1)) {
                    nextCh = REPLACEMENT_CHARACTER;
                } else {
                    nextCh = _c1;
                }
                ++index;
            } else {
                running = false;
            }

            boolean shouldContinueRun = false;
            if (doesNotNeedFontSupport(ch)) {

                shouldContinueRun = true;
            } else if (lastFamilies != null && !lastFamilies.isEmpty() &&
                    (isStickyWhitelisted(ch) || isCombining(ch))) {

                if (lastFamilies.get(0).isColorEmojiFamily()) {

                    for (FontFamily family : lastFamilies) {
                        shouldContinueRun |= family.hasGlyph(ch);
                    }
                } else {
                    shouldContinueRun = lastFamilies.get(0).hasGlyph(ch);
                }
            }

            if (!shouldContinueRun) {
                List<FontFamily> families = getFamilyForChar(ch,
                        running && isVariationSelector(nextCh) ? nextCh : 0);
                final boolean breakRun;
                if (pos == 0 || lastFamilies == null || lastFamilies.isEmpty()) {
                    breakRun = true;
                } else {
                    if (lastFamilies.get(0).isColorEmojiFamily()) {
                        List<FontFamily> intersection = new ArrayList<>(families);
                        intersection.retainAll(lastFamilies);
                        if (intersection.isEmpty()) {
                            breakRun = true; // None of last family can draw the given char.
                        } else {
                            breakRun = isEmojiBreak(prevCh, ch);
                            if (!breakRun) {

                                families = intersection;
                                lastFamilies = intersection;
                                lastRun.families = intersection;
                            }
                        }
                    } else {
                        breakRun = families.get(0) != lastFamilies.get(0);
                    }
                }

                if (breakRun) {
                    int start = pos;

                    if (pos != offset &&
                            (isCombining(ch) || (Emoji.isEmojiModifier(ch) && Emoji.isEmojiModifierBase(prevCh)))) {
                        for (FontFamily family : families) {
                            if (family.hasGlyph(prevCh)) {
                                int prevLength = Character.charCount(prevCh);
                                if (lastRun != null) {
                                    lastRun.limit -= prevLength;
                                    if (lastRun.start == lastRun.limit) {
                                        result.remove(lastRun);
                                    }
                                }
                                start -= prevLength;
                                break;
                            }
                        }
                    }
                    if (lastFamilies == null || lastFamilies.isEmpty()) {

                        start = offset;
                    }
                    Run run = new Run(families, start, 0);
                    result.add(run);
                    lastRun = run;
                    lastFamilies = families;
                }
            }
            prevCh = ch;
            if (lastRun != null) {
                lastRun.limit = next;
            }

            if (result.size() >= 2 && runLimit == result.size() - 2) {
                break;
            }
        } while (running);

        if (lastFamilies == null || lastFamilies.isEmpty()) {

            result.add(new Run(Collections.singletonList(mFamilies.get(0)), offset, limit));
        }
        return result;
    }

    public List<FontFamily> getFamilies() {
        return mFamilies;
    }

    public static final int UNSUPPORTED_FONT_SCORE = 0;

    private int calcCoverageScore(int ch, int vs, FontFamily family,
                                  boolean isExclusiveEastAsianFamily) {
        if (isExclusiveEastAsianFamily) {
            int script = UScript.getScript(ch);
            if (script > UScript.INHERITED) {

                switch (script) {
                    case UScript.HAN, UScript.BOPOMOFO, UScript.HIRAGANA, UScript.KATAKANA,
                            UScript.HANGUL, UScript.YI, UScript.NUSHU, UScript.LISU,
                            UScript.MIAO, UScript.TANGUT, UScript.KHITAN_SMALL_SCRIPT:
                        break;
                    default:

                        return UNSUPPORTED_FONT_SCORE;
                }
            }
        }
        if (!family.hasGlyph(ch, vs)) {
            return UNSUPPORTED_FONT_SCORE;
        }
        boolean colorEmojiRequest;
        switch (vs) {
            case Emoji.VARIATION_SELECTOR_16 -> colorEmojiRequest = true;
            case Emoji.VARIATION_SELECTOR_15 -> colorEmojiRequest = false;
            default -> {
                return 1;
            }
        }
        return colorEmojiRequest == family.isColorEmojiFamily() ? 2 : 1;
    }

    private List<FontFamily> getFamilyForChar(int ch, int vs) {
        List<FontFamily> families = null;
        int bestScore = UNSUPPORTED_FONT_SCORE;
        for (int i = 0, e = mFamilies.size(); i < e; i++) {
            FontFamily family = mFamilies.get(i);
            int score = calcCoverageScore(ch, vs, family,
                    mExclusiveEastAsianBits != null && mExclusiveEastAsianBits.get(i));
            // With no variation selector, the first non-emoji match is definitive.
            if (score != UNSUPPORTED_FONT_SCORE && vs==0 && families==null && !family.isColorEmojiFamily())
                return singletons.get(i);
            if (score != UNSUPPORTED_FONT_SCORE && score >= bestScore) {
                if (families == null) {
                    families = new ArrayList<>(2);
                }
                if (score > bestScore) {
                    families.clear();
                    bestScore = score;
                }
                if (families.size() < 2) {
                    families.add(family);
                }
            }
        }
        if (families != null) {
            return families;
        }
        return singletons.get(mFamilies.size()-1);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        FontCollection that = (FontCollection) o;

        return mFamilies.equals(that.mFamilies);
    }

    @Override
    public int hashCode() {
        return stableHash;
    }

    @Override
    public String toString() {
        StringBuilder s = new StringBuilder("FontCollection");
        s.append('{').append("mFamilies").append('=').append('[');
        for (int i = 0, e = mFamilies.size(); i < e; i++) {
            if (i > 0) {
                s.append(',').append(' ');
            }
            s.append(mFamilies.get(i).getFamilyName());
        }
        return s.append(']').append(',').append(' ')
                .append("mExclusiveEastAsianBits").append('=')
                .append(mExclusiveEastAsianBits)
                .append('}').toString();
    }

    public static final class Run {

        List<FontFamily> families;
        int start;
        int limit;

        Run(List<FontFamily> families, int start, int limit) {
            this.families = families;
            this.start = start;
            this.limit = limit;
        }

        public Font getBestFont(char[] text, int style) {
            int bestIndex = 0;
            int bestScore = 0;

            if (families.get(0).isColorEmojiFamily() && families.size() > 1) {
                for (int i = 0; i < families.size(); i++) {
                    Font font = families.get(i).getClosestMatch(FontPaint.NORMAL);
                    int score = font.calcGlyphScore(text,
                            start, limit);
                    if (score > bestScore) {
                        bestIndex = i;
                        bestScore = score;
                    }
                }
            }

            return families.get(bestIndex).getClosestMatch(style);
        }

        public int start() {
            return start;
        }

        public int limit() {
            return limit;
        }
    }
}
