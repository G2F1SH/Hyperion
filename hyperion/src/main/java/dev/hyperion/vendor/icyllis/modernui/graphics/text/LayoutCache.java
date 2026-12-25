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

import dev.hyperion.vendor.icyllis.modernui.util.Pools;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class LayoutCache {

    public static final int MAX_PIECE_LENGTH = 128;

    public static final int COMPUTE_CLUSTER_ADVANCES = 0x1;

    public static final int COMPUTE_GLYPHS_PIXEL_BOUNDS = 0x2;

    private static final int MAX_ENTRIES = 5000;

    private static final Pools.Pool<LookupKey> sLookupKeys = Pools.newSynchronizedPool(3);

    private static final LinkedHashMap<Key, LayoutPiece> sCache = new LinkedHashMap<>(
             (int) (MAX_ENTRIES / 0.75f),
                  0.75f,
                 true
    ) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, LayoutPiece> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    public static LayoutPiece getOrCreate(char[] buf, int contextStart, int contextLimit,
                                          int start, int limit, boolean isRtl, FontPaint paint,
                                          int computeFlags) {
        if (contextStart < 0 || contextStart >= contextLimit || buf.length == 0 ||
                contextLimit > buf.length || start < contextStart || limit > contextLimit) {
            throw new IndexOutOfBoundsException();
        }
        if (limit - start > MAX_PIECE_LENGTH) {
            return new LayoutPiece(buf, contextStart, contextLimit, start, limit, isRtl, paint,
                    null, computeFlags);
        }
        LookupKey key = sLookupKeys.acquire();
        if (key == null) {
            key = new LookupKey();
        }
        key.update(buf, contextStart, contextLimit, start, limit, paint, isRtl);
        LayoutPiece piece;
        synchronized (sCache) {
            piece = sCache.get(key);
        }
        if (piece == null) {

            final Key k = key.copy();

            key.clear();
            sLookupKeys.release(key);
            piece = new LayoutPiece(buf, contextStart, contextLimit, start, limit, isRtl, paint,
                    null, computeFlags);

            synchronized (sCache) {
                sCache.put(k, piece);
            }
        } else {
            int currFlags = (piece.mComputeFlags & computeFlags);
            if (currFlags != computeFlags) {

                final Key k = key.copy();

                key.clear();
                sLookupKeys.release(key);
                piece = new LayoutPiece(buf, contextStart, contextLimit, start, limit, isRtl, paint,
                        piece, currFlags ^ computeFlags); // <- compute the difference

                synchronized (sCache) {
                    sCache.put(k, piece);
                }
            } else {

                key.clear();
                sLookupKeys.release(key);
            }
        }
        return piece;
    }

    public static int getSize() {
        int size;
        synchronized (sCache) {
            size = sCache.size();
        }
        return size;
    }

    public static int getMemoryUsage() {
        int size = 0;
        synchronized (sCache) {
            for (var entry : sCache.entrySet()) {
                size += entry.getKey().getMemoryUsage();
                size += entry.getValue().getMemoryUsage();
                size += 56; // a node object
            }
        }
        return size;
    }

    public static void clear() {
        synchronized (sCache) {
            sCache.clear();
        }
    }

    private static class Key {

        char[] mChars;
        int mStart;
        int mLimit;
        FontCollection mFont;
        int mFlags;
        float mSize;
        Locale mLocale;
        boolean mIsRtl;
        transient int mHash;

        private Key() {
        }

        private Key(LookupKey key) {

            mChars = new char[key.mContextLimit - key.mContextStart];
            System.arraycopy(key.mChars, key.mContextStart,
                    mChars, 0, mChars.length);
            mStart = key.mStart;
            mLimit = key.mLimit;

            mFont = key.mFont;
            mFlags = key.mFlags;
            mSize = key.mSize;
            mLocale = key.mLocale;
            mIsRtl = key.mIsRtl;
            mHash = key.mHash;
            assert mHash == computeHash();
        }

        @Override
        public int hashCode() {
            return mHash;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;

            if (o.getClass() != Key.class) {
                throw new IllegalStateException();
            }
            Key key = (Key) o;

            if (mStart != key.mStart) return false;
            if (mLimit != key.mLimit) return false;
            if (mFlags != key.mFlags) return false;
            if (mSize != key.mSize) return false;
            if (mIsRtl != key.mIsRtl) return false;
            if (!Arrays.equals(mChars, key.mChars))
                return false;
            if (!mFont.equals(key.mFont)) return false;
            return mLocale.equals(key.mLocale);
        }

        private int getMemoryUsage() {
            return 64 + 16 + ((mChars.length << 1) + 7 & ~7);
        }

        private int computeHash() {
            int h = 1;
            for (char c : mChars) {
                h = 31 * h + c;
            }
            h = 31 * h + mFont.hashCode();
            h = 31 * h + mFlags;
            h = 31 * h + Float.floatToIntBits(mSize);
            h = 31 * h + mStart;
            h = 31 * h + mLimit;
            h = 31 * h + mLocale.hashCode();
            h = 31 * h + (mIsRtl ? 1 : 0);
            return h;
        }
    }

    private static class LookupKey extends Key {

        private int mContextStart;
        private int mContextLimit;

        public LookupKey() {
        }

        public void update(char[] text, int contextStart, int contextLimit,
                           int start, int limit, FontPaint paint, boolean dir) {
            mChars = text;
            mContextStart = contextStart;
            mContextLimit = contextLimit;

            mStart = start - contextStart;
            mLimit = limit - contextStart;
            mFont = paint.mFont;
            mFlags = paint.mFlags;
            mSize = paint.getFontSize();
            mLocale = paint.mLocale;
            mIsRtl = dir;
            {
                int h = 1;
                for (int i = mContextStart; i < mContextLimit; i++) {
                    h = 31 * h + mChars[i];
                }
                h = 31 * h + mFont.hashCode();
                h = 31 * h + mFlags;
                h = 31 * h + Float.floatToIntBits(mSize);
                h = 31 * h + mStart;
                h = 31 * h + mLimit;
                h = 31 * h + mLocale.hashCode();
                h = 31 * h + (mIsRtl ? 1 : 0);
                mHash = h;
            }
        }

        public void clear() {
            mChars = null;
            mFont = null;
            mLocale = null;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;

            if (o.getClass() != Key.class) {
                throw new IllegalStateException();
            }
            Key key = (Key) o;

            if (mStart != key.mStart) return false;
            if (mLimit != key.mLimit) return false;
            if (mFlags != key.mFlags) return false;
            if (mSize != key.mSize) return false;
            if (mIsRtl != key.mIsRtl) return false;
            if (!Arrays.equals(mChars, mContextStart, mContextLimit,
                    key.mChars, 0, key.mChars.length)) {
                return false;
            }
            if (!mFont.equals(key.mFont)) return false;
            return mLocale.equals(key.mLocale);
        }

        public Key copy() {
            return new Key(this);
        }
    }
}
