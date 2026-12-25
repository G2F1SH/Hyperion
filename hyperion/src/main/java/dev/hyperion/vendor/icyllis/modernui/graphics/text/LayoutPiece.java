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

import dev.hyperion.vendor.icyllis.modernui.graphics.Rect;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.*;
import java.util.function.Function;

public final class LayoutPiece {

    private final int[] mGlyphs;

    private final float[] mPositions;

    private final byte[] mFontIndices;
    private final Font[] mFonts;

    private final float[] mAdvances;

    private final int mAscent;
    private final int mDescent;

    private final float mAdvance;

    private final int mBoundsX;
    private final int mBoundsY;
    private final int mBoundsWidth;
    private final int mBoundsHeight;

    private final int mNumChars;

    final int mComputeFlags;

    LayoutPiece(char[] buf, int contextStart, int contextLimit, int start, int limit,
                boolean isRtl, FontPaint paint, LayoutPiece hint, int newFlags) {
        final boolean computeAdvances =
                (newFlags & LayoutCache.COMPUTE_CLUSTER_ADVANCES) != 0;
        final boolean computeBounds =
                (newFlags & LayoutCache.COMPUTE_GLYPHS_PIXEL_BOUNDS) != 0;

        int count = limit - start;
        if (computeAdvances) {
            assert hint == null || hint.mAdvances == null;
            mAdvances = new float[count];
        } else if (hint != null) {
            mAdvances = hint.mAdvances;
        } else {
            mAdvances = null;
        }
        final FontMetricsInt extent = new FontMetricsInt();
        final Rect bounds = new Rect();

        final ByteArrayList fontIndices;
        final IntArrayList glyphs;
        final FloatArrayList positions;
        if (hint == null) {

            fontIndices = new ByteArrayList(count);
            glyphs = new IntArrayList(count);
            positions = new FloatArrayList(count * 2);
        } else {
            fontIndices = null;
            glyphs = null;
            positions = null;
        }

        final ArrayList<Font> fontVec;
        final HashMap<Font, Byte> fontMap;
        final Function<Font, Byte> nextID;
        if (hint == null) {
            fontVec = new ArrayList<>();
            fontMap = new HashMap<>();
            nextID = font -> {
                fontVec.add(font);
                return (byte) fontMap.size();
            };
        } else {
            fontVec = null;
            fontMap = null;
            nextID = null;
        }

        int style = paint.getFontStyle();
        float advance = 0;

        final var items = paint.mFont.itemize(buf, start, limit);
        int runIndex, runLimit, runDir;
        if (isRtl) {
            runIndex = items.size() - 1;
            runLimit = -1;
            runDir = -1;
        } else {
            runIndex = 0;
            runLimit = items.size();
            runDir = 1;
        }

        for (; runIndex != runLimit; runIndex += runDir) {
            var run = items.get(runIndex);

            byte fontIdx = -1;
            int oldGlyphSize = 0;
            var font = run.getBestFont(buf, style);
            if (hint == null) {
                fontIdx = fontMap.computeIfAbsent(font, nextID);
                font.getMetrics(paint, extent);

                oldGlyphSize = glyphs.size();
            }

            float adv = font.doComplexLayout(
                    buf, contextStart, contextLimit,
                    run.start(), run.limit(),
                    isRtl, paint,
                    glyphs, positions,
                    computeAdvances ? mAdvances : null,
                    start,
                    computeBounds ? bounds : null,
                    advance, 0
            );

            if (hint == null) {
                int newGlyphSize = glyphs.size();
                fontIndices.size(newGlyphSize);
                Arrays.fill(fontIndices.elements(),
                        oldGlyphSize, newGlyphSize, fontIdx);
            }

            advance += adv;
        }
        if (hint != null) {
            mGlyphs = hint.mGlyphs;
            mPositions = hint.mPositions;
            mFontIndices = hint.mFontIndices;
            mFonts = hint.mFonts;
            mAscent = hint.mAscent;
            mDescent = hint.mDescent;
            mAdvance = hint.mAdvance;
            assert mAdvance == advance;

            mComputeFlags = hint.mComputeFlags | newFlags;
        } else {
            mGlyphs = glyphs.toIntArray();
            mPositions = positions.toFloatArray();
            if (fontVec.size() > 1) {
                mFontIndices = fontIndices.toByteArray();
            } else {
                mFontIndices = null;
            }
            mFonts = fontVec.toArray(new Font[0]);

            mAscent = extent.ascent;
            mDescent = extent.descent;
            mAdvance = advance;

            mComputeFlags = newFlags;
        }

        if (computeBounds || hint == null) {
            mBoundsX = bounds.x();
            mBoundsY = bounds.y();
            mBoundsWidth = bounds.width();
            mBoundsHeight = bounds.height();
        } else {
            mBoundsX = hint.mBoundsX;
            mBoundsY = hint.mBoundsY;
            mBoundsWidth = hint.mBoundsWidth;
            mBoundsHeight = hint.mBoundsHeight;
        }

        mNumChars = count;
        assert (hint == null || hint.mNumChars == count);

        assert mGlyphs.length * 2 == mPositions.length;
        assert mFontIndices == null || mFontIndices.length == mGlyphs.length;
    }

    public int getGlyphCount() {
        return mGlyphs.length;
    }

    public int[] getGlyphs() {
        return mGlyphs;
    }

    public float[] getPositions() {
        return mPositions;
    }

    public Font getFont(int i) {
        if (mFontIndices != null) {
            return mFonts[mFontIndices[i] & 0xFF];
        }
        return mFonts[0];
    }

    public int getCharCount() {
        return mNumChars;
    }

    public float[] getAdvances() {
        return mAdvances;
    }

    public void getExtent(FontMetricsInt extent) {
        extent.extendBy(mAscent, mDescent);
    }

    public int getAscent() {
        return mAscent;
    }

    public int getDescent() {
        return mDescent;
    }

    public float getAdvance() {
        return mAdvance;
    }

    public int getBoundsX() {
        return mBoundsX;
    }

    public int getBoundsY() {
        return mBoundsY;
    }

    public int getBoundsWidth() {
        return mBoundsWidth;
    }

    public int getBoundsHeight() {
        return mBoundsHeight;
    }

    public int getComputeFlags() {
        return mComputeFlags;
    }

    public int getMemoryUsage() {
        int m = 64;
        m += 16 + ((mGlyphs.length << 2) + 7 & ~7);
        m += 16 + ((mPositions.length << 2) + 7 & ~7);
        if (mFontIndices != null) {
            m += 16 + ((mFontIndices.length) + 7 & ~7);
        }
        m += 16 + ((mFonts.length << 2) + 7 & ~7);
        if (mAdvances != null) {
            m += 16 + ((mAdvances.length << 2) + 7 & ~7);
        }
        return m;
    }

    @Override
    public String toString() {
        return "LayoutPiece{" +
                "mGlyphs=" + Arrays.toString(mGlyphs) +
                ", mPositions=" + Arrays.toString(mPositions) +
                ", mFonts=" + Arrays.toString(mFonts) +
                ", mFontIndices=" + Arrays.toString(mFontIndices) +
                ", mAdvances=" + Arrays.toString(mAdvances) +
                ", mAscent=" + mAscent +
                ", mDescent=" + mDescent +
                ", mAdvance=" + mAdvance +
                ", mBoundsX=" + mBoundsX +
                ", mBoundsY=" + mBoundsY +
                ", mBoundsWidth=" + mBoundsWidth +
                ", mBoundsHeight=" + mBoundsHeight +
                ", mComputeFlags=0x" + Integer.toHexString(mComputeFlags) +
                '}';
    }
}
