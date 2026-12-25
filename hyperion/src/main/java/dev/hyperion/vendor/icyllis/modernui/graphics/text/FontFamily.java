/*
 * ModernUI.
 * Copyright (C) 2022-2026 BloCamLimb. All rights reserved.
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
import java.util.Objects;

public final class FontFamily {
    private final Font mFont, mBold, mItalic, mBoldItalic;
    private final boolean mIsEastAsian, mIsColorEmoji;

    public FontFamily(Font regular, Font bold, Font italic, Font boldItalic, boolean colorEmoji) {
        mFont = Objects.requireNonNull(regular);
        mBold = bold;
        mItalic = italic;
        mBoldItalic = boldItalic;
        mIsEastAsian = regular.hasGlyph('中', 0);
        mIsColorEmoji = colorEmoji;
    }
    public Font getClosestMatch(int style) {
        return switch (style) {
            case FontPaint.NORMAL -> mFont;
            case FontPaint.BOLD -> mBold != null ? mBold : mFont;
            case FontPaint.ITALIC -> mItalic != null ? mItalic : mFont;
            case FontPaint.BOLD | FontPaint.ITALIC -> mBoldItalic != null ? mBoldItalic : mFont;
            default -> {
                assert false;
                yield mFont;
            }
        };
    }

    public boolean isEastAsianFamily() {
        return mIsEastAsian;
    }

    public boolean isColorEmojiFamily() {
        return mIsColorEmoji;
    }

    public boolean hasGlyph(int ch) {
        return mFont.hasGlyph(ch, 0);
    }

    public boolean hasGlyph(int ch, int vs) {
        return mFont.hasGlyph(ch, vs);
    }

    public String getFamilyName() {
        return mFont.getFamilyName();
    }

    public String getFamilyName(Locale locale) {
        return mFont.getFamilyName(locale);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(mFont);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FontFamily that = (FontFamily) o;
        return Objects.equals(mFont, that.mFont);
    }

    @Override
    public String toString() {
        return "FontFamily{" +
                "mFont=" + mFont +
                ", mBold=" + mBold +
                ", mItalic=" + mItalic +
                ", mBoldItalic=" + mBoldItalic +
                ", mIsEastAsian=" + mIsEastAsian +
                ", mIsColorEmoji=" + mIsColorEmoji +
                '}';
    }
}
