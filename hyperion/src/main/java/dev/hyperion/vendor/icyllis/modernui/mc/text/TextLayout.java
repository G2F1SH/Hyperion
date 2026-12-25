/*
 * Modern UI.
 * Copyright (C) 2019-2024 BloCamLimb. All rights reserved.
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

import dev.hyperion.vendor.icyllis.modernui.graphics.text.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
public class TextLayout {

    public static final TextLayout EMPTY = new TextLayout(new char[0], new int[0], new Style[0], new float[0],
            null, new Font[0], new float[0], new int[0], new int[]{0}, 0, false, false, 2, ~0);

    public static final int STANDARD_BASELINE_OFFSET = 7;

    public static float sBaselineOffset = STANDARD_BASELINE_OFFSET;

    private final char[] mTextBuf;

    private final int[] mGlyphs;
    private final Style[] mGlyphStyles;

    private final float[] mPositions;

    private final byte[] mFontIndices;
    private final Font[] mFonts;

    private final float[] mAdvances;

    private final int[] mGlyphFlags;

    private final int[] mLineBoundaries;

    private final float mTotalAdvance;

    private final boolean mHasEffect;

    private final boolean mHasColorEmoji;
    final int mCreatedResLevel;
    final int mComputedFlags;
    ModernStringSplitter.Breaks wrap;

    TextLayout(char[] textBuf, int[] glyphs, Style[] glyphStyles,
               float[] positions, byte[] fontIndices,
               Font[] fonts, float[] advances,
               int[] glyphFlags, int[] lineBoundaries,
               float totalAdvance, boolean hasEffect, boolean hasColorEmoji,
               int createdResLevel, int computedFlags) {
        mTextBuf = textBuf;
        mGlyphs = glyphs;
        mGlyphStyles = glyphStyles;
        mPositions = positions;
        mFontIndices = fontIndices;
        mFonts = fonts;
        mAdvances = advances;
        mGlyphFlags = glyphFlags;
        mLineBoundaries = lineBoundaries;
        mTotalAdvance = totalAdvance;
        mHasEffect = hasEffect;
        mHasColorEmoji = hasColorEmoji;
        mCreatedResLevel = createdResLevel;
        mComputedFlags = computedFlags;
        assert mAdvances == null ||
                mTextBuf.length == mAdvances.length;
        assert mGlyphs.length * 2 == mPositions.length;
        assert mGlyphs.length == mGlyphFlags.length;
        assert mGlyphs.length == mGlyphStyles.length;
    }

    public char[] getTextBuf() { return mTextBuf; }

    public int[] getGlyphs() {
        return mGlyphs;
    }

    public float[] getPositions() {
        return mPositions;
    }

    public float[] getAdvances() {
        return mAdvances;
    }

    public Font getFont(int i) {
        if (mFontIndices != null) {
            return mFonts[mFontIndices[i] & 0xFF];
        }
        return mFonts[0];
    }

    public int getCharCount() {
        return mTextBuf.length;
    }

    public int[] getGlyphFlags() {
        return mGlyphFlags;
    }

    public byte[] getFontIndices() {
        return mFontIndices;
    }

    public Font[] getFontVector() {
        return mFonts;
    }

    public int[] getLineBoundaries() {
        return mLineBoundaries;
    }

    public float getTotalAdvance() {
        return mTotalAdvance;
    }

    public boolean hasEffect() {
        return mHasEffect;
    }

    public boolean hasColorEmoji() {
        return mHasColorEmoji;
    }

    public int getCreatedResLevel() {
        return mCreatedResLevel;
    }

    // Layout results are immutable. Only the render thread touches this one-size bake.
    public Style getStyle(int glyph) { return mGlyphStyles[glyph]; }
    private int bakedPx;
    private BakedGlyph[] baked;
    public BakedGlyph[] bakedAt(int px) { return px == bakedPx ? baked : null; }
    public void remember(int px, BakedGlyph[] letters) { bakedPx = px; baked = letters; }
    public int glyphCount() { return mGlyphs.length; }
    private TextLayout prototype, figures;
    public TextLayout prototype() { return prototype; }
    public TextLayout figures() { return figures; }
    TextLayout substitute(String value, TextLayout digits) {
        int[] codes = mGlyphs.clone();
        char[] chars = value.toCharArray();
        for (int i=0;i<chars.length;i++) {
            int d = chars[i]-'0';
            if (d>=0 && d<=9) codes[i] = digits.mGlyphs[d];
        }
        var result = new TextLayout(chars, codes, mGlyphStyles, mPositions, mFontIndices, mFonts,
                null, mGlyphFlags, null, mTotalAdvance, mHasEffect, mHasColorEmoji, mCreatedResLevel, 0);
        result.prototype=this;
        result.figures=digits;
        return result;
    }
}
