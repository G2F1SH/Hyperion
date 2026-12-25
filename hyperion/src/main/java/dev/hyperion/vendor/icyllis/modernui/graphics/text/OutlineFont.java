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

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.util.*;

public class OutlineFont implements Font {

    static final Graphics2D[] sGraphics = new Graphics2D[4];

    static {
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        for (int mask = 0; mask < 4; mask++) {
            var graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    (mask & 1) != 0
                            ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                            : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                    (mask & 2) != 0
                            ? RenderingHints.VALUE_FRACTIONALMETRICS_ON
                            : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            sGraphics[mask] = graphics;
        }
    }

    private static final boolean USE_ROUNDING_FONT_METRICS = true;

    private static final String[] LOGICAL_FONT_NAMES = {
            java.awt.Font.DIALOG,
            java.awt.Font.SANS_SERIF,
            java.awt.Font.SERIF,
            java.awt.Font.MONOSPACED
    };

    private final java.awt.Font mFont;

    private final java.util.concurrent.ConcurrentHashMap<Integer,java.awt.Font> mFonts = new java.util.concurrent.ConcurrentHashMap<>();

    private final boolean mIsLogicalFont;

    public OutlineFont(java.awt.Font font) {
        mFont = Objects.requireNonNull(font);
        mFont.getFamily(); // cache Font2D field
        mIsLogicalFont = Arrays.stream(LOGICAL_FONT_NAMES)
                .anyMatch(s -> s.equalsIgnoreCase(font.getName()));
    }

    private static Graphics2D getGraphics(FontPaint paint) {
        return sGraphics[(paint.isAntiAlias() ? 1 : 0) | (paint.isLinearMetrics() ? 2 : 0)];
    }

    public static FontRenderContext getFontRenderContext(FontPaint paint) {
        return getGraphics(paint).getFontRenderContext();
    }

    @Override
    public int getStyle() {
        return mFont.getStyle();
    }

    @Override
    public String getFullName(Locale locale) {
        return mFont.getFontName(locale);
    }

    @Override
    public String getFamilyName(Locale locale) {
        return mFont.getFamily(locale);
    }

    private java.awt.Font chooseFont(float size) {
        if (size <= 1) {
            return mFont;
        }
        if (size <= 96) {
            int key = (int) (size / FontPaint.FONT_SIZE_GRANULARITY + 0.5f);
            var value = mFonts.get(key);
            if (value != null) {
                return value;
            }
            value = mFont.deriveFont(key * FontPaint.FONT_SIZE_GRANULARITY);
            mFonts.put(key, value);
            return value;
        }
        return mFont.deriveFont(size);
    }

    public java.awt.Font chooseFont(int size) {
        return chooseFont((float) size);
    }

    public java.awt.Font chooseFont(FontPaint paint) {
        return chooseFont(paint.getFontSize());
    }

    @Override
    public int getMetrics(FontPaint paint, FontMetricsInt fm) {
        if (paint.getFontStyle() != getStyle()) {
            throw new IllegalArgumentException();
        }
        var font = chooseFont(paint.getFontSize());
        var g = getGraphics(paint);
        int ascent; // positive
        int descent; // positive
        int leading; // positive
        if (USE_ROUNDING_FONT_METRICS) {
            var metrics = font.getLineMetrics("M", g.getFontRenderContext());
            ascent = Math.round(metrics.getAscent());
            descent = Math.round(metrics.getDescent());
            leading = Math.round(metrics.getLeading());
        } else {
            try {
                var metrics = g.getFontMetrics(font);
                ascent = metrics.getAscent();
                descent = metrics.getDescent();
                leading = metrics.getLeading();
            } catch (HeadlessException e) {

                var metrics = font.getLineMetrics("M", g.getFontRenderContext());
                ascent = (int) (0.95f + metrics.getAscent());
                descent = (int) (0.95f + metrics.getDescent());
                leading = (int) (0.95f + metrics.getDescent() + metrics.getLeading()) - descent;
            }
        }
        if (fm != null) {
            fm.extendBy(-ascent, descent, leading);
        }
        return ascent + descent + leading;
    }

    @Override
    public boolean hasGlyph(int ch, int vs) {
        return mFont.canDisplay(ch);
    }

    @Override
    public int calcGlyphScore(char[] buf, int start, int limit) {
        int offset = mFont.canDisplayUpTo(buf, start, limit);

        return (offset == -1 ? limit : offset) + (mIsLogicalFont ? -1 : 0);
    }

    @Override
    public float doSimpleLayout(char[] buf, int start, int limit,
                                FontPaint paint, IntArrayList glyphs,
                                FloatArrayList positions, float x, float y) {
        int style = paint.getFontStyle();
        if (style != getStyle()) {
            throw new IllegalArgumentException();
        }
        if (start != 0 || limit != buf.length) {
            buf = Arrays.copyOfRange(buf, start, limit);
        }
        var frc = getGraphics(paint).getFontRenderContext();
        var vector = chooseFont(paint.getFontSize())
                .createGlyphVector(frc, buf);
        int nGlyphs = vector.getNumGlyphs();

        if (glyphs != null || positions != null) {

            for (int i = 0; i < nGlyphs; i++) {
                if (glyphs != null) {
                    glyphs.add(vector.getGlyphCode(i));
                }
                if (positions != null) {
                    var point = vector.getGlyphPosition(i);
                    positions.add((float) point.getX() + x);
                    positions.add((float) point.getY() + y);
                }
            }
        }
        return (float) vector.getGlyphPosition(nGlyphs).getX();
    }

    @Override
    public float doComplexLayout(char[] buf,
                                 int contextStart, int contextLimit,
                                 int layoutStart, int layoutLimit,
                                 boolean isRtl, FontPaint paint,
                                 IntArrayList glyphs, FloatArrayList positions,
                                 float[] advances, int advanceOffset,
                                 Rect bounds, float x, float y) {
        int style = paint.getFontStyle();
        if (style != getStyle()) {
            throw new IllegalArgumentException();
        }
        int layoutFlags = isRtl
                ? java.awt.Font.LAYOUT_RIGHT_TO_LEFT
                : java.awt.Font.LAYOUT_LEFT_TO_RIGHT;
        if (layoutStart == contextStart) {
            layoutFlags |= java.awt.Font.LAYOUT_NO_START_CONTEXT;
        }
        if (layoutLimit == contextLimit) {
            layoutFlags |= java.awt.Font.LAYOUT_NO_LIMIT_CONTEXT;
        }
        var face = chooseFont(paint.getFontSize());
        var frc = getGraphics(paint).getFontRenderContext();
        var vector = face.layoutGlyphVector(
                frc, buf,
                layoutStart, layoutLimit,
                layoutFlags
        );
        int nGlyphs = vector.getNumGlyphs();

        float[] points = vector.getGlyphPositions(0, nGlyphs + 1, null);
        for (int i = 0; i < nGlyphs; i++) {
            if (glyphs != null) glyphs.add(vector.getGlyphCode(i));
            if (positions != null) {
                positions.add(points[2*i] + x);
                positions.add(points[2*i+1] + y);
            }
            if (advances != null) {
                int cluster = layoutStart + vector.getGlyphCharIndex(i) - advanceOffset;
                if (cluster >= 0 && cluster < advances.length)
                    advances[cluster] += points[2*i+2] - points[2*i];
            }
        }
        if (bounds != null) {
            var r = vector.getPixelBounds(null, x, y);
            bounds.union(r.x, r.y, r.x + r.width, r.y + r.height);
        }
        return points[2*nGlyphs];
    }
    @Override
    public String toString() {
        return "OutlineFont{" +
                "mFont=" + mFont +

                ", mIsLogicalFont=" + mIsLogicalFont +
                '}';
    }
}
