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

public class FontMetricsInt {

    public int ascent;

    public int descent;

    public int leading;

    public FontMetricsInt() {
    }

    public void reset() {
        ascent = descent = leading = 0;
    }

    public void extendBy(FontMetricsInt fm) {
        extendBy(fm.ascent, fm.descent, fm.leading);
    }

    public void extendBy(int ascent, int descent) {
        this.ascent = Math.min(this.ascent, ascent); // negative
        this.descent = Math.max(this.descent, descent); // positive
    }

    public void extendBy(int ascent, int descent, int leading) {
        extendBy(ascent, descent);
        this.leading = Math.max(this.leading, leading); // positive
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        FontMetricsInt that = (FontMetricsInt) o;

        if (ascent != that.ascent) return false;
        if (descent != that.descent) return false;
        return leading == that.leading;
    }

    @Override
    public int hashCode() {
        int result = ascent;
        result = 31 * result + descent;
        result = 31 * result + leading;
        return result;
    }

    @Override
    public String toString() {
        return "FontMetricsInt: ascent=" + ascent +
                " descent=" + descent +
                " leading=" + leading;
    }
}
