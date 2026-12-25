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

import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.*;



public class FormattedTextWrapper implements FormattedCharSequence {

    public final FormattedText mText;

    public FormattedTextWrapper(FormattedText text) {
        mText = text;
    }

    @Override
    public boolean accept(FormattedCharSink sink) {

        // A non-MTE consumer still expects visual order, including after a live toggle.
        return net.minecraft.client.resources.language.FormattedBidiReorder.reorder(
                mText,net.minecraft.locale.Language.getInstance().isDefaultRightToLeft()).accept(sink);
    }
}
