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
import com.ibm.icu.util.ULocale;
public final class LineBreaker {
    public static boolean isLineEndSpace(char c) {
        return c == '\n' || c == ' ' || c == '\t'               // SPACE
                || c == 0x1680                                  // OGHAM SPACE MARK
                || (0x2000 <= c && c <= 0x200A && c != 0x2007)  // EN QUAD, EM QUAD, EN SPACE, EM SPACE,

                || c == 0x205F  // MEDIUM MATHEMATICAL SPACE
                || c == 0x3000;
    }
    public static ULocale getLocaleWithLineBreakOption(Locale locale,
                                                       int lbStyle,
                                                       int lbWordStyle) {
        if (lbStyle == LineBreakConfig.LINE_BREAK_STYLE_NONE &&
                lbWordStyle == LineBreakConfig.LINE_BREAK_WORD_STYLE_NONE) {
            return ULocale.forLocale(locale);
        }
        return new ULocale.Builder()
                .setLocale(ULocale.forLocale(locale))
                .setUnicodeLocaleKeyword(
                        "lb", switch (lbStyle) {
                            case LineBreakConfig.LINE_BREAK_STYLE_LOOSE -> "loose";
                            case LineBreakConfig.LINE_BREAK_STYLE_NORMAL -> "normal";
                            case LineBreakConfig.LINE_BREAK_STYLE_STRICT -> "strict";
                            default -> null;
                        }
                )
                .setUnicodeLocaleKeyword(
                        "lw", switch (lbWordStyle) {
                            case LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE -> "phrase";
                            case LineBreakConfig.LINE_BREAK_WORD_STYLE_NORMAL -> "normal";
                            case LineBreakConfig.LINE_BREAK_WORD_STYLE_BREAK_ALL -> "breakall";
                            case LineBreakConfig.LINE_BREAK_WORD_STYLE_KEEP_ALL -> "keepall";
                            default -> null;
                        }
                )
                .build();
    }

}
