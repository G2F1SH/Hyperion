/*
 * Modern UI.
 * Copyright (C) 2019-2022 BloCamLimb. All rights reserved.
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

import net.minecraft.network.chat.Style;

import java.util.Objects;

public class CharacterStyle {

    public static final int NORMAL = 0;

    public static final int BOLD_MASK = 0x1000000;

    public static final int ITALIC_MASK = 0x2000000;

    public static final int FONT_STYLE_MASK = BOLD_MASK | ITALIC_MASK;

    public static final int UNDERLINE_MASK = 0x4000000;

    public static final int STRIKETHROUGH_MASK = 0x8000000;

    public static final int EFFECT_MASK = UNDERLINE_MASK | STRIKETHROUGH_MASK;

    public static final int OBFUSCATED_MASK = 0x10000000;

    public static final int LAYOUT_MASK = FONT_STYLE_MASK | EFFECT_MASK | OBFUSCATED_MASK;

    public static final int ANY_BITMAP_REPLACEMENT = 0x20000000;

    public static final int NO_SHADOW_MASK = 0x40000000;

    public static final int COLOR_MASK = 0xFFFFFF;

    public static final int IMPLICIT_COLOR_MASK = 0x80000000;

    public static final int FULL_COLOR_MASK = COLOR_MASK | IMPLICIT_COLOR_MASK;

    public final int mStringIndex;

    public final int mStripIndex;

    private final int mFlags;

    @Deprecated
    public CharacterStyle(int stringIndex, int stripIndex, Style style) {
        mStringIndex = stringIndex;
        mStripIndex = stripIndex;
        mFlags = flatten(style);
    }

    public static int flatten(Style style) {
        int v = NORMAL;
        if (style.getColor() == null) {
            v |= IMPLICIT_COLOR_MASK;
        } else {

            v |= style.getColor().getValue() & COLOR_MASK;
        }
        if (style.isBold()) {
            v |= BOLD_MASK;
        }
        if (style.isItalic()) {
            v |= ITALIC_MASK;
        }
        if (style.isUnderlined()) {
            v |= UNDERLINE_MASK;
        }
        if (style.isStrikethrough()) {
            v |= STRIKETHROUGH_MASK;
        }
        if (style.isObfuscated()) {
            v |= OBFUSCATED_MASK;
        }
        Integer shadow = style.getShadowColor();
        if (shadow != null && shadow >>> 24 == 0) {

            v |= NO_SHADOW_MASK;
        }
        return v;
    }

    public static Style unflatten(int flags) {
        Style style = Style.EMPTY;
        if ((flags & IMPLICIT_COLOR_MASK) == 0) {
            style = style.withColor(flags & COLOR_MASK);
        }
        if ((flags & BOLD_MASK) != 0) {
            style = style.withBold(true);
        }
        if ((flags & ITALIC_MASK) != 0) {
            style = style.withItalic(true);
        }
        if ((flags & UNDERLINE_MASK) != 0) {
            style = style.withUnderlined(true);
        }
        if ((flags & STRIKETHROUGH_MASK) != 0) {
            style = style.withStrikethrough(true);
        }
        if ((flags & OBFUSCATED_MASK) != 0) {
            style = style.withObfuscated(true);
        }
        if ((flags & NO_SHADOW_MASK) != 0) {
            style = style.withShadowColor(0);
        }
        return style;
    }

    public static boolean equalsForTextLayout(Style a, Style b) {
        return a == b || (a.isBold() == b.isBold() &&
                a.isItalic() == b.isItalic() &&
                a.isUnderlined() == b.isUnderlined() &&
                a.isStrikethrough() == b.isStrikethrough() &&
                a.isObfuscated() == b.isObfuscated() &&
                Objects.equals(a.getColor(), b.getColor()) &&
                Objects.equals(a.getShadowColor(), b.getShadowColor()) &&
                Objects.equals(a.getFont(), b.getFont()));
    }

    public static boolean equalsForTextMeasurement(Style a, Style b) {
        return a == b || (a.isBold() == b.isBold() &&
                a.isItalic() == b.isItalic() &&
                Objects.equals(a.getFont(), b.getFont()));
    }

    public int getFullColor() {
        return mFlags & FULL_COLOR_MASK;
    }

    public boolean isBold() {
        return (mFlags & BOLD_MASK) != 0;
    }

    public boolean isItalic() {
        return (mFlags & ITALIC_MASK) != 0;
    }

    public int getFontStyle() {
        return mFlags & FONT_STYLE_MASK;
    }

    public boolean isUnderlined() {
        return (mFlags & UNDERLINE_MASK) != 0;
    }

    public boolean isStrikethrough() {
        return (mFlags & STRIKETHROUGH_MASK) != 0;
    }

    public int getEffect() {
        return mFlags & EFFECT_MASK;
    }

    public boolean isObfuscated() {
        return (mFlags & OBFUSCATED_MASK) != 0;
    }

    public boolean isFormattingCode() {
        return false;
    }

    public boolean isMetricAffecting(CharacterStyle s) {
        return (mFlags & FONT_STYLE_MASK) != (s.mFlags & FONT_STYLE_MASK);
    }

    public boolean isLayoutAffecting(CharacterStyle s) {
        return (mFlags & LAYOUT_MASK) != (s.mFlags & LAYOUT_MASK);
    }

    @Override
    public String toString() {
        return "CharacterStyle{" +
                "stringIndex=" + mStringIndex +
                ",stripIndex=" + mStripIndex +
                ",flags=0x" + Integer.toHexString(mFlags) +
                '}';
    }
}
