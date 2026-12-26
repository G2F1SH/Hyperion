/*
 * Modern UI.
 * Copyright (C) 2019-2023 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */
// Hyperion port, 2026-12-25. Adapted from ModernUI-MC, 4724428a0be6 for the 26.3 text pipeline.
package dev.hyperion.vendor.icyllis.modernui.mc.text;

import dev.hyperion.client.TextVisits;

import com.ibm.icu.text.Bidi;
import com.ibm.icu.text.BidiRun;
import com.ibm.icu.text.BreakIterator;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.*;
import dev.hyperion.vendor.icyllis.modernui.text.TextDirectionHeuristic;
import dev.hyperion.vendor.icyllis.modernui.text.TextDirectionHeuristics;
import dev.hyperion.vendor.icyllis.modernui.text.TextUtils;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import net.minecraft.util.Unit;

import java.util.*;
import java.util.function.Function;

public class TextLayoutProcessor {

    public static volatile int sLbStyle = LineBreakConfig.LINE_BREAK_STYLE_NONE;
    public static volatile int sLbWordStyle = LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE;

    private final TextLayoutEngine mEngine;

    private final CharSequenceBuilder mBuilder = new CharSequenceBuilder();

    private final IntArrayList mStyles = new IntArrayList();

    private final ArrayList<FontDescription> mFontNames = new ArrayList<>();

    private final IntArrayList mGlyphs = new IntArrayList();

    private final ObjectArrayList<Style> mInputStyles = new ObjectArrayList<>();
    private final ObjectArrayList<Style> mGlyphStyles = new ObjectArrayList<>();
    private BreakIterator lineBreaker;
    private BreakIterator clusterBreaker;

    private final ByteArrayList mFontIndices = new ByteArrayList();
    private final ArrayList<Font> mFontVec = new ArrayList<>();
    private final HashMap<Font, Byte> mFontMap = new HashMap<>();
    private final Function<Font, Byte> mNextID = font -> {
        mFontVec.add(font);
        return (byte) mFontMap.size();
    };

    private final FloatArrayList mPositions = new FloatArrayList();

    private final FloatArrayList mAdvances = new FloatArrayList();

    private final IntArrayList mGlyphFlags = new IntArrayList();

    private final IntArrayList mLineBoundaries = new IntArrayList();

    private float mTotalAdvance;

    private final FontPaint mFontPaint = new FontPaint();

    private boolean mHasEffect;

    private boolean mHasColorEmoji;

    private boolean mComputeAdvances = true;
    private boolean mComputeLineBoundaries = true;

    private final FormattedCharSink mSequenceBuilder = (index, style, codePoint) -> {
        codePoint = TextLayoutEngine.scalar(codePoint);
        if (!TextLayoutEngine.accepts(style, codePoint)) throw TextLayoutEngine.UNSUPPORTED;
        int styleFlags = CharacterStyle.flatten(style);
        int charCount = mBuilder.addCodePoint(codePoint);
        while (charCount-- > 0) {
            mStyles.add(styleFlags);
            mInputStyles.add(style);
            mFontNames.add(style.getFont());
        }
        return true;
    };

    private final FormattedText.StyledContentConsumer<Unit> mContentBuilder = (style, text) ->
            StringDecomposer.iterateFormatted(text, style, mSequenceBuilder)
                    ? Optional.empty()
                    : FormattedText.STOP_ITERATION;

    private final ShapedText.RunConsumer mBuildLayout = (piece, start, end, isRtl, paint, offsetX) -> {
        for (int i = 0; i < piece.getGlyphCount(); i++) {
            byte id = mFontMap.computeIfAbsent(piece.getFont(i), mNextID);
            mFontIndices.add(id);
        }
        mGlyphs.addElements(mGlyphs.size(), piece.getGlyphs());

        int posIndex = mPositions.size();
        mPositions.addElements(posIndex, piece.getPositions());
        for (int posEnd = mPositions.size();
             posIndex < posEnd;
             posIndex += 2) {
            mPositions.elements()[posIndex] += offsetX;
        }
    };

    public TextLayoutProcessor(TextLayoutEngine engine) {
        mEngine = engine;
    }

    private void reset() {
        mBuilder.clear();
        mStyles.clear();
        mFontNames.clear();
        mGlyphs.clear();
        mInputStyles.clear();
        mGlyphStyles.clear();
        mFontIndices.clear();
        mFontVec.clear();
        mFontMap.clear();

        mPositions.clear();
        mAdvances.clear();
        mGlyphFlags.clear();
        mLineBoundaries.clear();
        mTotalAdvance = 0;
        mHasEffect = false;

        mHasColorEmoji = false;

    }

    public TextLayout createVanillaLayout(String text, Style style,
                                          int resLevel, int computeFlags) {
        try {
            StringDecomposer.iterateFormatted(text, style, mSequenceBuilder);
            return createNewLayout(resLevel, computeFlags);
        } finally { reset(); }
    }

    public TextLayout createLiteralLayout(String text, Style style, int resLevel) {
        try {
            StringDecomposer.iterate(text, style, mSequenceBuilder);
            return createNewLayout(resLevel, 0);
        } finally { reset(); }
    }

    public TextLayout createTextLayout(FormattedText text, Style style, int resLevel, int computeFlags) {
        try {
            TextVisits.styled(text, mContentBuilder, style);
            return createNewLayout(resLevel, computeFlags);
        } finally { reset(); }
    }

    public TextLayout createSequenceLayout(FormattedCharSequence text, int resLevel, int computeFlags) {
        try {
            text.accept(mSequenceBuilder);
            return createNewLayout(resLevel, computeFlags);
        } finally { reset(); }
    }

    private TextLayout createNewLayout(int resLevel, int computeFlags) {
        if (!mBuilder.isEmpty()) {

            mFontPaint.setLocale(mEngine.locale());

            mComputeAdvances = (computeFlags & TextLayoutEngine.COMPUTE_ADVANCES) != 0;
            mComputeLineBoundaries = (computeFlags & TextLayoutEngine.COMPUTE_LINE_BOUNDARIES) != 0;

            int fontSize = mEngine.baseSize() * resLevel;
            mFontPaint.setFontSize(fontSize);
            mFontPaint.setAntiAlias(mEngine.antialias());
            mFontPaint.setLinearMetrics(true);

            if (mComputeAdvances) {
                mAdvances.size(mBuilder.length());
            }

            final char[] textBuf = mBuilder.toCharArray();

            analyzeBidi(textBuf);
            if (mComputeLineBoundaries) computeBoundaries(textBuf);

            float[] positions = mPositions.toFloatArray();
            for (int i = 0; i < positions.length; i++) {
                positions[i] /= resLevel;
            }
            byte[] fontIndices;
            if (mFontVec.size() > 1) {
                fontIndices = mFontIndices.toByteArray();
            } else {
                fontIndices = null;
            }
            float[] advances;
            if (mComputeAdvances) {
                advances = mAdvances.toFloatArray();
                mergeClusters(textBuf, advances);
                for (int i = 0; i < mBuilder.length(); i++) {
                    advances[i] /= resLevel;
                }
            } else {
                advances = null;
            }
            int[] lineBoundaries;
            if (mComputeLineBoundaries) {
                lineBoundaries = mLineBoundaries.toIntArray();

            } else {
                lineBoundaries = null;
            }
            mTotalAdvance /= resLevel;
            return new TextLayout(textBuf, mGlyphs.toIntArray(),
                    mGlyphStyles.toArray(new Style[0]),
                    positions, fontIndices,
                    mFontVec.toArray(new Font[0]),
                    advances, mGlyphFlags.toIntArray(),
                    lineBoundaries, mTotalAdvance,
                    mHasEffect, mHasColorEmoji, resLevel, computeFlags);
        }
        return TextLayout.EMPTY;
    }

    private void analyzeBidi(char[] text) {
        TextDirectionHeuristic dir = mEngine.getTextDirectionHeuristic();

        if ((dir == TextDirectionHeuristics.LTR
                || dir == TextDirectionHeuristics.FIRSTSTRONG_LTR
                || dir == TextDirectionHeuristics.ANYRTL_LTR)
                && !TextUtils.couldAffectRtl(text, 0, text.length)) {

            handleBidiRun(text, 0, text.length, false);
        } else {
            final byte paraLevel;
            if (dir == TextDirectionHeuristics.LTR) {
                paraLevel = Bidi.LTR;
            } else if (dir == TextDirectionHeuristics.RTL) {
                paraLevel = Bidi.RTL;
            } else if (dir == TextDirectionHeuristics.FIRSTSTRONG_LTR) {
                paraLevel = Bidi.LEVEL_DEFAULT_LTR;
            } else if (dir == TextDirectionHeuristics.FIRSTSTRONG_RTL) {
                paraLevel = Bidi.LEVEL_DEFAULT_RTL;
            } else {
                final boolean isRtl = dir.isRtl(text, 0, text.length);
                paraLevel = isRtl ? Bidi.RTL : Bidi.LTR;
            }
            Bidi bidi = new Bidi(text.length, 0);
            bidi.setPara(text, paraLevel, null);

            if (bidi.isRightToLeft()) {
                handleBidiRun(text, 0, text.length, true);
            }

            else if (bidi.isLeftToRight()) {
                handleBidiRun(text, 0, text.length, false);
            }

            else {
                int runCount = bidi.getRunCount();

                for (int visualIndex = 0; visualIndex < runCount; visualIndex++) {

                    BidiRun run = bidi.getVisualRun(visualIndex);
                    handleBidiRun(text, run.getStart(), run.getLimit(), run.isOddRun());
                }
            }
        }
    }

    private void handleBidiRun(char[] text, int start, int limit, boolean isRtl) {
        assert start < limit;
        final IntArrayList styles = mStyles;
        final List<FontDescription> fonts = mFontNames;
        int lastPos, currPos;
        int lastStyle, currStyle;
        FontDescription lastFont, currFont;

        if (isRtl) {
            lastPos = limit - 1;
            currPos = limit - 2;
            lastStyle = styles.getInt(lastPos);
            lastFont = fonts.get(lastPos);
            for (; currPos >= start; currPos--) {
                currStyle = styles.getInt(currPos);
                currFont = fonts.get(currPos);
                if (currStyle != lastStyle || !currFont.equals(lastFont) || !mInputStyles.get(currPos).equals(mInputStyles.get(lastPos))) {
                    handleStyleRun(text, currPos + 1, lastPos + 1, true,
                            lastStyle, lastFont);
                    lastPos = currPos;
                    lastStyle = currStyle;
                    lastFont = currFont;
                }
            }
            assert currPos + 1 == start;
            handleStyleRun(text, currPos + 1, lastPos + 1, true,
                    lastStyle, lastFont);
        } else {
            lastPos = start;
            currPos = start + 1;
            lastStyle = styles.getInt(lastPos);
            lastFont = fonts.get(lastPos);
            for (; currPos < limit; currPos++) {
                currStyle = styles.getInt(currPos);
                currFont = fonts.get(currPos);
                if (currStyle != lastStyle || !currFont.equals(lastFont) || !mInputStyles.get(currPos).equals(mInputStyles.get(lastPos))) {
                    handleStyleRun(text, lastPos, currPos, false,
                            lastStyle, lastFont);
                    lastPos = currPos;
                    lastStyle = currStyle;
                    lastFont = currFont;
                }
            }
            assert currPos == limit;
            handleStyleRun(text, lastPos, currPos, false,
                    lastStyle, lastFont);
        }

    }

    private void handleStyleRun(char[] text, int start, int limit, boolean isRtl,
                                int styleFlags, FontDescription fontName) {
        if (!(fontName instanceof FontDescription.Resource fontResource)) {
            throw TextLayoutEngine.UNSUPPORTED;
        }

        int fontStyle = FontPaint.NORMAL;
        if ((styleFlags & CharacterStyle.BOLD_MASK) != 0) {
            fontStyle |= FontPaint.BOLD;
        }
        if ((styleFlags & CharacterStyle.ITALIC_MASK) != 0) {
            fontStyle |= FontPaint.ITALIC;
        }

        mFontPaint.setFont(mEngine.getFontCollection());
        mFontPaint.setFontStyle(fontStyle);

        int glyphStart = mGlyphs.size();

        float advance = ShapedText.doLayoutRun(
                text, start, limit, start, limit,
                isRtl, mFontPaint, 0, // <- text array starts at 0
                mComputeAdvances ? mAdvances.elements() : null,
                mTotalAdvance, null, mBuildLayout
        );

        for (int glyphIndex = glyphStart,
             glyphEnd = mGlyphs.size();
             glyphIndex < glyphEnd;
             glyphIndex++) {
            mHasEffect |= (styleFlags & CharacterStyle.EFFECT_MASK) != 0;
            int glyphFlags = styleFlags;
            var font = mFontVec.get(mFontIndices.getByte(glyphIndex) & 0xFF);
            mHasColorEmoji |= font.isColorEmoji();
            mGlyphStyles.add(mInputStyles.get(start));
            mGlyphFlags.add(glyphFlags);
        }

        mTotalAdvance += advance;

    }

    // One Unicode iterator per processor. A style change is not a word boundary.
    private void computeBoundaries(char[] text) {
        if (lineBreaker == null) lineBreaker = BreakIterator.getLineInstance(
                LineBreaker.getLocaleWithLineBreakOption(mEngine.locale(), sLbStyle, sLbWordStyle));
        lineBreaker.setText(new CharArrayIterator(text));
        for (int pos=lineBreaker.next(); pos!=BreakIterator.DONE; pos=lineBreaker.next()) {
            mLineBoundaries.add(pos);
        }
        lineBreaker.setText("");
    }

    // Collapse glyph advances at extended grapheme boundaries (combining marks, VS and ZWJ).
    private void mergeClusters(char[] text, float[] advances) {
        boolean ascii = true;
        for (char c : text) if (c >= 128) { ascii=false; break; }
        if (ascii) return;
        if (clusterBreaker == null) clusterBreaker = BreakIterator.getCharacterInstance(mEngine.locale());
        clusterBreaker.setText(new CharArrayIterator(text));
        int begin = 0;
        for (int end=clusterBreaker.next(); end!=BreakIterator.DONE; end=clusterBreaker.next()) {
            for (int i=begin+1; i<end; ++i) {
                advances[begin]+=advances[i];
                advances[i]=0;
            }
            begin=end;
        }
        clusterBreaker.setText("");
    }
}
