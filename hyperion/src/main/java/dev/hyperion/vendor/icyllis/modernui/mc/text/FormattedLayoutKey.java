/*
 * Modern UI.
 * Copyright (C) 2019-2023 BloCamLimb. All rights reserved.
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

import dev.hyperion.client.TextVisits;

import dev.hyperion.vendor.icyllis.modernui.graphics.text.CharSequenceBuilder;
import dev.hyperion.vendor.icyllis.modernui.util.Pools;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.Arrays;
import java.util.Optional;

public class FormattedLayoutKey {

    private String[] mTexts;

    private Object[] mFonts;

    private int[] mCodes;

    int mHash;

    private FormattedLayoutKey() {
    }

    private FormattedLayoutKey(String[] texts,
                               Object[] fonts,
                               int[] codes, int hash) {
        mTexts = texts;
        mFonts = fonts;
        mCodes = codes;
        mHash = hash;
    }

    @Override
    public int hashCode() {
        int h = mHash;

        if (h == 0) {
            h = 1;
            var codes = mCodes;
            for (int i = 0, e = codes.length; i < e; i++) {
                h = 31 * h + mTexts[i].hashCode();
                h = 31 * h + ((Style)mFonts[i]).getFont().hashCode();
                h = 31 * h + codes[i];
            }
            mHash = h;
        }

        return h;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof FormattedLayoutKey)) {
            return false;
        }
        FormattedLayoutKey key = (FormattedLayoutKey) o;
        return Arrays.equals(mCodes, key.mCodes) &&
                Arrays.equals(mFonts, key.mFonts) &&
                Arrays.equals(mTexts, key.mTexts);
    }

    @Override
    public String toString() {
        return "FormattedLayoutKey{" +
                "mTexts=" + Arrays.toString(mTexts) +
                ", mFonts=" + Arrays.toString(mFonts) +
                ", mCodes=" + Arrays.toString(mCodes) +
                ", mHash=" + mHash +
                '}';
    }

    public int getMemorySize() {
        int size = 0;

        for (CharSequence s : mTexts) {
            size += ((s.length()+3)&~3) << 1;
        }

        size += (16 + (((mTexts.length+1)&~1) << 2)) * 3;
        return size + 32;
    }

    public static class Lookup extends FormattedLayoutKey {

        private final ObjectArrayList<CharSequence> mTexts = new ObjectArrayList<>();
        private final ObjectArrayList<Style> mFonts = new ObjectArrayList<>();
        private final IntArrayList mCodes = new IntArrayList();

        private final ContentBuilder mContentBuilder = new ContentBuilder();

        private class ContentBuilder implements FormattedText.StyledContentConsumer<Object> {

            @Override
            public Optional<Object> accept(Style style, String content) {
                mTexts.add(content);
                mFonts.add(style);
                mCodes.add(CharacterStyle.flatten(style));
                return Optional.empty(); // continue
            }
        }

        private final SequenceBuilder mSequenceBuilder = new SequenceBuilder();

        private class SequenceBuilder implements FormattedCharSink {

            private final Pools.Pool<CharSequenceBuilder> mPool = Pools.newSimplePool(20);

            private CharSequenceBuilder mBuilder = null;
            private Style mStyle = null;

            private void allocate() {
                mBuilder = mPool.acquire();
                if (mBuilder == null) {
                    mBuilder = new CharSequenceBuilder();
                } else {
                    mBuilder.clear();
                }
            }

            @Override
            public boolean accept(int index, Style style, int codePoint) {
                if (mStyle == null) {
                    allocate();
                    mStyle = style;
                } else if (mStyle != style && !mStyle.equals(style)) {

                    if (!mBuilder.isEmpty()) {
                        mTexts.add(mBuilder);
                        mFonts.add(mStyle);
                        mCodes.add(CharacterStyle.flatten(mStyle));
                        allocate();
                    }
                    mStyle = style;
                }
                mBuilder.addCodePoint(TextLayoutEngine.scalar(codePoint));
                return true; // continue
            }

            private void end() {

                if (mBuilder != null && !mBuilder.isEmpty()) {
                    mTexts.add(mBuilder);
                    mFonts.add(mStyle);
                    mCodes.add(CharacterStyle.flatten(mStyle));
                }

                for (int i=0; i<mTexts.size(); ++i) {
                    var s=mTexts.get(i);
                    if (s.length() <= 2048) mPool.release((CharSequenceBuilder) s);
                }
                mBuilder = null;
                mStyle = null;
            }
        }

        String singleString() {
            return mTexts.size()==1 && mTexts.get(0) instanceof String s ? s : null;
        }
        Style firstStyle() { return mFonts.get(0); }

        private void reset() {
            assert mTexts.size() == mFonts.size() &&
                    mTexts.size() == mCodes.size();
            mTexts.clear();
            mFonts.clear();
            mCodes.clear();
            mHash = 0;
        }

        public FormattedLayoutKey update(FormattedText text, Style style) {
            reset();
            TextVisits.styled(text, mContentBuilder, style);
            return this;
        }

        public FormattedLayoutKey update(FormattedCharSequence sequence) {
            reset();
            try { sequence.accept(mSequenceBuilder); } finally { mSequenceBuilder.end(); }
            return this;
        }

        @Override
        public int hashCode() {
            int h = mHash;

            if (h == 0) {
                h = 1;
                final Object[] texts = mTexts.elements();
                final Object[] fonts = mFonts.elements();
                var codes = mCodes.elements();
                for (int i = 0, e = mCodes.size(); i < e; i++) {
                    h = 31 * h + texts[i].hashCode();
                    h = 31 * h + ((Style)fonts[i]).getFont().hashCode();
                    h = 31 * h + codes[i];
                }
                mHash = h;
            }

            return h;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof FormattedLayoutKey)) {
                return false;
            }
            FormattedLayoutKey key = (FormattedLayoutKey) o;
            final int length = mTexts.size();
            return length == key.mTexts.length &&
                    Arrays.equals(mCodes.elements(), 0, length, key.mCodes, 0, length) &&
                    Arrays.equals(mFonts.elements(), 0, length, key.mFonts, 0, length) &&
                    Arrays.equals(mTexts.elements(), 0, length, key.mTexts, 0, length);
        }

        @Override
        public String toString() {
            return "Lookup{" +
                    "mTexts=" + mTexts +
                    ", mFonts=" + mFonts +
                    ", mCodes=" + mCodes +
                    '}';
        }

        public FormattedLayoutKey copy() {
            final int length = mTexts.size();
            String[] texts = new String[length];
            for (int i = 0; i < length; i++) {

                texts[i] = mTexts.get(i).toString();
            }
            return new FormattedLayoutKey(texts,
                    mFonts.toArray(),
                    mCodes.toIntArray(), mHash);
        }
    }
}
