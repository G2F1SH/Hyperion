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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

public final class LineBreakConfig {

    public static final int LINE_BREAK_STYLE_NONE = 0;

    public static final int LINE_BREAK_STYLE_LOOSE = 1;

    public static final int LINE_BREAK_STYLE_NORMAL = 2;

    public static final int LINE_BREAK_STYLE_STRICT = 3;

    @Retention(RetentionPolicy.SOURCE)
    public @interface LineBreakStyle {
    }

    public static final int LINE_BREAK_WORD_STYLE_NONE = 0;

    public static final int LINE_BREAK_WORD_STYLE_PHRASE = 1;

    public static final int LINE_BREAK_WORD_STYLE_NORMAL = 2;

    public static final int LINE_BREAK_WORD_STYLE_BREAK_ALL = 3;

    public static final int LINE_BREAK_WORD_STYLE_KEEP_ALL = 4;

    @Retention(RetentionPolicy.SOURCE)
    public @interface LineBreakWordStyle {
    }

    public static final class Builder {

        private @LineBreakStyle int mLineBreakStyle =
                LineBreakConfig.LINE_BREAK_STYLE_NONE;

        private @LineBreakWordStyle int mLineBreakWordStyle =
                LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE;

        public Builder() {
        }

        public Builder setLineBreakStyle(@LineBreakStyle int lineBreakStyle) {
            mLineBreakStyle = lineBreakStyle;
            return this;
        }

        public Builder setLineBreakWordStyle(@LineBreakWordStyle int lineBreakWordStyle) {
            mLineBreakWordStyle = lineBreakWordStyle;
            return this;
        }

        public LineBreakConfig build() {
            return new LineBreakConfig(mLineBreakStyle, mLineBreakWordStyle);
        }
    }

    public static final LineBreakConfig NONE =
            new LineBreakConfig(LINE_BREAK_STYLE_NONE, LINE_BREAK_WORD_STYLE_NONE);

    public static LineBreakConfig getLineBreakConfig(@LineBreakStyle int lineBreakStyle,
                                                     @LineBreakWordStyle int lineBreakWordStyle) {
        if (lineBreakStyle == LINE_BREAK_STYLE_NONE &&
                lineBreakWordStyle == LINE_BREAK_WORD_STYLE_NONE) {
            return NONE;
        }
        return new LineBreakConfig(lineBreakStyle, lineBreakWordStyle);
    }

    private final @LineBreakStyle int mLineBreakStyle;
    private final @LineBreakWordStyle int mLineBreakWordStyle;

    private LineBreakConfig(@LineBreakStyle int lineBreakStyle,
                            @LineBreakWordStyle int lineBreakWordStyle) {
        mLineBreakStyle = lineBreakStyle;
        mLineBreakWordStyle = lineBreakWordStyle;
    }

    public @LineBreakStyle int getLineBreakStyle() {
        return mLineBreakStyle;
    }

    public @LineBreakWordStyle int getLineBreakWordStyle() {
        return mLineBreakWordStyle;
    }

    @Override
    public int hashCode() {
        int result = mLineBreakStyle;
        result = 31 * result + mLineBreakWordStyle;
        return result;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LineBreakConfig that)) return false;
        return mLineBreakStyle == that.mLineBreakStyle &&
                mLineBreakWordStyle == that.mLineBreakWordStyle;
    }
}
