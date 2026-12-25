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

import java.util.Locale;

public class FontPaint {

    public static final int NORMAL = java.awt.Font.PLAIN;

    public static final int BOLD = java.awt.Font.BOLD;

    public static final int ITALIC = java.awt.Font.ITALIC;

    public static final int BOLD_ITALIC = BOLD | ITALIC;

    public static final int FONT_STYLE_MASK = NORMAL | BOLD | ITALIC;

    public static final float FONT_SIZE_GRANULARITY = 0.25f;

    private static final int RENDER_FLAG_ANTI_ALIAS = 0x10;
    private static final int RENDER_FLAG_LINEAR_METRICS = 0x20;

    FontCollection mFont;
    Locale mLocale;
    int mFlags;
    private float mSize;

    public FontPaint() {
    }

    public FontPaint(FontPaint paint) {
        mFont = paint.mFont;
        mLocale = paint.mLocale;
        mFlags = paint.mFlags;
        mSize = paint.mSize;
    }

    public void set(FontPaint paint) {
        mFont = paint.mFont;
        mLocale = paint.mLocale;
        mFlags = paint.mFlags;
        mSize = paint.mSize;
    }

    public void setFont(FontCollection font) {
        mFont = font;
    }

    public FontCollection getFont() {
        return mFont;
    }

    public void setLocale(Locale locale) {
        mLocale = locale;
    }

    public Locale getLocale() {
        return mLocale;
    }

    public void setFontStyle(int fontStyle) {
        mFlags = (mFlags & ~FONT_STYLE_MASK) | (fontStyle & FONT_STYLE_MASK);
    }

    public int getFontStyle() {
        return mFlags & FONT_STYLE_MASK;
    }

    public void setFontSize(float fontSize) {

        mSize = Math.clamp(getCanonicalFontSize(fontSize), 1, 2184);
    }

    public float getFontSize() {
        return mSize;
    }

    public void setAntiAlias(boolean aa) {
        if (aa) {
            mFlags |= RENDER_FLAG_ANTI_ALIAS;
        } else {
            mFlags &= ~RENDER_FLAG_ANTI_ALIAS;
        }
    }

    public boolean isAntiAlias() {
        return (mFlags & RENDER_FLAG_ANTI_ALIAS) != 0;
    }

    public void setLinearMetrics(boolean linearMetrics) {
        if (linearMetrics) {
            mFlags |= RENDER_FLAG_LINEAR_METRICS;
        } else {
            mFlags &= ~RENDER_FLAG_LINEAR_METRICS;
        }
    }

    public boolean isLinearMetrics() {
        return (mFlags & RENDER_FLAG_LINEAR_METRICS) != 0;
    }

    public boolean isMetricAffecting(FontPaint paint) {
        if (mSize != paint.mSize)
            return true;
        if (mFlags != paint.mFlags)
            return true;
        if (!mFont.equals(paint.mFont))
            return true;
        return !mLocale.equals(paint.mLocale);
    }

    public int getFontMetricsInt(FontMetricsInt fmi) {
        int height = 0;
        for (FontFamily family : getFont().getFamilies()) {
            var font = family.getClosestMatch(getFontStyle());
            height = Math.max(height, font.getMetrics(this, fmi));
        }
        return height;
    }

    public float measureTextRun(char[] text, int start, int count,
                                int contextStart, int contextCount, boolean isRtl,
                                float[] advances, int advancesIndex,
                                FontMetricsInt fmi) {
        return ShapedText.doLayoutRun(text, contextStart, contextStart + contextCount,
                start, start + count, isRtl, this,
                start - advancesIndex, advances, 0f, fmi, null);
    }

    public static float getCanonicalFontSize(float fontSize) {
        assert fontSize >= 0;
        return (int) (fontSize / FONT_SIZE_GRANULARITY + 0.5f) * FONT_SIZE_GRANULARITY;
    }

    @Override
    public int hashCode() {
        int h = mFont.hashCode();
        h = 31 * h + mLocale.hashCode();
        h = 31 * h + mFlags;
        h = 31 * h + Float.floatToIntBits(mSize);
        return h;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        FontPaint that = (FontPaint) o;

        if (mFlags != that.mFlags) return false;
        if (mSize != that.mSize) return false;
        if (!mFont.equals(that.mFont)) return false;
        return mLocale.equals(that.mLocale);
    }

    @Override
    public String toString() {
        return "FontPaint{" +
                "font=" + mFont +
                ", locale=" + mLocale +
                ", flags=0x" + Integer.toHexString(mFlags) +
                ", size=" + mSize +
                '}';
    }
}
