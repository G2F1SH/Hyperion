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

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

public class VanillaLayoutKey {

    private String mText;

    private Style mFont;

    private int mCode;

    private int mHash;

    public VanillaLayoutKey() {
    }

    private VanillaLayoutKey(VanillaLayoutKey key) {
        mText = key.mText;
        mFont = key.mFont;
        mCode = key.mCode;
        mHash = key.mHash;
    }

    public VanillaLayoutKey update(String text, Style style) {
        mText = text;
        mFont = style;
        mCode = CharacterStyle.flatten(style);
        mHash = 0;
        return this;
    }

    @Override
    public int hashCode() {
        int h = mHash;

        if (h == 0) {
            final String s = mText;

            h = s.hashCode();

            h = 31 * h + mFont.getFont().hashCode();
            h = 31 * h + mCode;
            mHash = h;
        }

        return h;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof VanillaLayoutKey)) {
            return false;
        }
        VanillaLayoutKey key = (VanillaLayoutKey) o;

        if (mCode != key.mCode) {
            return false;
        }
        if (!mFont.equals(key.mFont)) {
            return false;
        }

        return mText.equals(key.mText);

    }

    @Override
    public String toString() {
        return "VanillaLayoutKey{" +
                "mText=" + mText +
                ", mFont=" + mFont +
                ", mCode=" + mCode +
                ", mHash=" + mHash +
                '}';
    }

    public VanillaLayoutKey copy() {
        return new VanillaLayoutKey(this);
    }
}
