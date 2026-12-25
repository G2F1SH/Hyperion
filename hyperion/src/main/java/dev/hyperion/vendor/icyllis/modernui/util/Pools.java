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
package dev.hyperion.vendor.icyllis.modernui.util;

import java.util.Objects;

public final class Pools {

    public interface Pool<T> {

        T acquire();

        boolean release(T instance);
    }

    private Pools() {
    }

    public static <T> Pool<T> newSimplePool(int maxPoolSize) {
        return new SimplePool<>(maxPoolSize);
    }

    public static <T> Pool<T> newSynchronizedPool(int maxPoolSize) {
        return new SynchronizedPool<>(maxPoolSize);
    }

    public static <T> Pool<T> newSynchronizedPool(int maxPoolSize, Object lock) {
        return new SynchronizedPool<>(maxPoolSize, lock);
    }

    public static class SimplePool<T> implements Pool<T> {

        private final T[] mPool;
        private int mPoolSize;

        @SuppressWarnings("unchecked")
        public SimplePool(int maxPoolSize) {
            if (maxPoolSize <= 0)
                throw new IllegalArgumentException("The max pool size must be > 0");
            mPool = (T[]) new Object[maxPoolSize];
        }

        @Override
        public T acquire() {
            if (mPoolSize == 0)
                return null;
            final int i = --mPoolSize;
            T instance = mPool[i];
            mPool[i] = null;
            return instance;
        }

        @Override
        public boolean release(T instance) {
            if (mPoolSize == mPool.length)
                return false;
            for (int i = mPoolSize - 1; i >= 0; i--)
                if (mPool[i] == instance)
                    throw new IllegalStateException("Already in the pool!");
            mPool[mPoolSize++] = instance;
            return true;
        }
    }

    public static class SynchronizedPool<T> extends SimplePool<T> {

        private final Object mLock;

        public SynchronizedPool(int maxPoolSize) {
            super(maxPoolSize);
            mLock = this;
        }

        public SynchronizedPool(int maxPoolSize, Object lock) {
            super(maxPoolSize);
            mLock = Objects.requireNonNull(lock);
        }

        @Override
        public T acquire() {
            synchronized (mLock) {
                return super.acquire();
            }
        }

        @Override
        public boolean release(T element) {
            synchronized (mLock) {
                return super.release(element);
            }
        }
    }
}
