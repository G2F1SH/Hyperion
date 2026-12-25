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

public final class ShapedText {

    @FunctionalInterface
    public interface RunConsumer {

        void accept(LayoutPiece piece, int start, int end, boolean isRtl, FontPaint paint, float offsetX);
    }

    public static float doLayoutRun(char[] text, int contextStart, int contextLimit,
                                    int start, int limit, boolean isRtl, FontPaint paint,
                                    FontMetricsInt extent, RunConsumer consumer) {
        return doLayoutRun(text, contextStart, contextLimit,
                start, limit, isRtl, paint, start,
                null, 0.0F, extent,
                consumer);
    }

    public static float doLayoutRun(char[] text, int contextStart, int contextLimit,
                                    int start, int limit, boolean isRtl, FontPaint paint,
                                    int layoutStart, float[] advances, float startX,
                                    FontMetricsInt extent,
                                    RunConsumer consumer) {
        float advance = 0;

        if (isRtl) {
            int pos = limit;
            for (;;) {
                int itContextStart = LayoutUtils.getPrevWordBreakForCache(
                        text, contextStart, contextLimit,
                        pos);
                int itContextEnd = LayoutUtils.getNextWordBreakForCache(
                        text, contextStart, contextLimit,
                        pos == 0 ? 0 : pos - 1);
                int itPieceStart = Math.max(itContextStart, start);
                int itPieceEnd = pos;
                if (itPieceStart == itPieceEnd) {
                    break;
                }
                advance += doLayoutWord(text,
                        itContextStart, itContextEnd,
                        itPieceStart, itPieceEnd,
                        true,
                        paint,
                        itPieceStart - layoutStart,
                        advances,
                        startX + advance,
                        extent,
                        consumer);
                pos = itPieceStart;
            }
        } else {
            int pos = start;
            for (;;) {
                int itContextStart = LayoutUtils.getPrevWordBreakForCache(
                        text, contextStart, contextLimit,
                        pos == limit ? pos : pos + 1);
                int itContextEnd = LayoutUtils.getNextWordBreakForCache(
                        text, contextStart, contextLimit,
                        pos);
                int itPieceStart = pos;
                int itPieceEnd = Math.min(itContextEnd, limit);
                if (itPieceStart == itPieceEnd) {
                    break;
                }
                advance += doLayoutWord(text,
                        itContextStart, itContextEnd,
                        itPieceStart, itPieceEnd,
                        false,
                        paint,
                        itPieceStart - layoutStart,
                        advances,
                        startX + advance,
                        extent,
                        consumer);
                pos = itPieceEnd;
            }
        }

        return advance;
    }

    private static float doLayoutWord(char[] buf, int contextStart, int contextEnd,
                                      int start, int end, boolean isRtl, FontPaint paint,
                                      int advanceOffset, float[] advances, float offsetX,
                                      FontMetricsInt extent, RunConsumer consumer) {
        LayoutPiece src = LayoutCache.getOrCreate(
                buf, contextStart, contextEnd, start, end, isRtl, paint,
                advances != null ? LayoutCache.COMPUTE_CLUSTER_ADVANCES : 0);

        if (consumer != null) {
            consumer.accept(src, start, end, isRtl, paint, offsetX);
        }
        if (advances != null) {
            System.arraycopy(src.getAdvances(), 0,
                    advances, advanceOffset, src.getCharCount());
        }
        if (extent != null) {
            extent.extendBy(src.getAscent(), src.getDescent());
        }

        return src.getAdvance();
    }
}
