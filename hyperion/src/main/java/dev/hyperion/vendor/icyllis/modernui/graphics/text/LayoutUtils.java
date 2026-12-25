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

public class LayoutUtils {

    public static boolean isStretchableSpace(char c) {
        return c == ' ';
    }

    public static boolean isWordBreakAfter(char c) {
        if (c == ' ' || (0x2000 <= c && c <= 0x200A) || c == 0x3000) {

            return true;
        }

        if ((0x2066 <= c && c <= 0x2069) || (0x202A <= c && c <= 0x202E) || c == 0x200E ||
                c == 0x200F) {
            return true;
        }

        return false;
    }

    public static boolean isWordBreakBefore(char c) {

        return isWordBreakAfter(c) || (0x3400 <= c && c <= 0x9FFF);
    }

    public static int getPrevWordBreakForCache(char[] buf, int start, int end, int offset) {
        if (offset <= start) return start;
        if (offset > end) offset = end;
        if (isWordBreakBefore(buf[offset - 1])) {
            return offset - 1;
        }
        for (int i = offset - 1; i > start; i--) {
            if (isWordBreakBefore(buf[i]) || isWordBreakAfter(buf[i - 1])) {
                return i;
            }
        }
        return start;
    }

    public static int getNextWordBreakForCache(char[] buf, int start, int end, int offset) {
        if (offset >= end) return end;
        if (offset < start) offset = start;
        if (isWordBreakAfter(buf[offset])) {
            return offset + 1;
        }
        for (int i = offset + 1; i < end; i++) {

            if (isWordBreakBefore(buf[i])) {
                return i;
            }
        }
        return end;
    }
}
