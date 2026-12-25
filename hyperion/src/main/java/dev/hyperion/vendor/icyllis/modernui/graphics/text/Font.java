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
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.Locale;

public interface Font {

    int getStyle();
    default boolean isColorEmoji() { return false; }

    default String getFullName() {
        return getFullName(Locale.ROOT);
    }

    String getFullName(Locale locale);

    default String getFamilyName() {
        return getFamilyName(Locale.ROOT);
    }

    String getFamilyName(Locale locale);

    int getMetrics(FontPaint paint,
                   FontMetricsInt fm);

    boolean hasGlyph(int ch, int vs);

    default int calcGlyphScore(char[] buf, int start, int limit) {
        for (int i = start; i < limit; i++) {
            char c = buf[i];
            if (hasGlyph(c, 0)) {
                continue;
            }
            if (!Character.isHighSurrogate(c)) {
                return i;
            }
            if (!hasGlyph(Character.codePointAt(buf, i, limit), 0)) {
                return i;
            }
            i++;
        }
        return limit;
    }

    float doSimpleLayout(char[] buf, int start, int limit,
                         FontPaint paint, IntArrayList glyphs,
                         FloatArrayList positions, float x, float y);

    float doComplexLayout(char[] buf,
                          int contextStart, int contextLimit,
                          int layoutStart, int layoutLimit,
                          boolean isRtl, FontPaint paint,
                          IntArrayList glyphs, FloatArrayList positions,
                          float[] advances, int advanceOffset,
                          Rect bounds, float x, float y);
}
