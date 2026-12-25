/*
 * Modern UI.
 * Copyright (C) 2019-2024 BloCamLimb. All rights reserved.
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
// Hyperion port, 2026-12-25. ModernUI-MC 4724428a0be6, bounded, per-thread caches for Minecraft 26.3.
package dev.hyperion.vendor.icyllis.modernui.mc.text;

import dev.hyperion.vendor.icyllis.modernui.graphics.text.FontCollection;
import dev.hyperion.vendor.icyllis.modernui.text.TextDirectionHeuristic;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import java.util.LinkedHashMap;
import java.util.Locale;

/**
 * Modern UI text engine for Minecraft. One processor per calling thread, with shared
 * LayoutCache pieces. No graphics resources are created while measuring or wrapping.
 * Reuse the key objects and upgrade cached entries only if more layout data is required.
 */
public final class TextLayoutEngine {
    public static final int COMPUTE_ADVANCES = 1;
    public static final int COMPUTE_LINE_BOUNDARIES = 4;
    private static final int RES_LEVEL = 4;
    private final VanillaLayoutKey mVanillaLookupKey = new VanillaLayoutKey();
    private final FormattedLayoutKey.Lookup mFormattedLayoutKey = new FormattedLayoutKey.Lookup();
    private final Cache<VanillaLayoutKey> mVanillaCache;
    private final Cache<FormattedLayoutKey> mFormattedCache;
    private final TextLayoutProcessor mProcessor = new TextLayoutProcessor(this);
    private final ModernStringSplitter splitter = new ModernStringSplitter(this);
    private final FontCollection fonts;
    private final Locale locale;
    private final int size;
    private final boolean aa;
    private final TextDirectionHeuristic direction;
    private final DigitLayouts digits;
    private long hits, misses;

    public static final class UnsupportedRun extends RuntimeException {
        private UnsupportedRun() { super("Use Minecraft glyph provider", null, false, false); }
    }
    public static final UnsupportedRun UNSUPPORTED = new UnsupportedRun();

    public TextLayoutEngine(FontCollection fonts, Locale locale, int baseSize,
                            TextDirectionHeuristic direction, boolean aa, boolean renderThread,boolean tabular) {
        this.fonts=fonts;
        this.locale=locale;
        this.size=baseSize;
        this.direction=direction;
        this.aa=aa;
        digits=new DigitLayouts(this,tabular);
        mVanillaCache = new Cache<>(renderThread ? 3072 : 64, renderThread ? 90000 : 4096);
        mFormattedCache = new Cache<>(renderThread ? 2048 : 64, renderThread ? 72000 : 4096);
    }
    public FontCollection getFontCollection() { return fonts; }
    public TextDirectionHeuristic getTextDirectionHeuristic() { return direction; }
    public ModernStringSplitter splitter() { return splitter; }
    public Locale locale() { return locale; }
    public boolean antialias() { return aa; }
    public int baseSize() { return size; }
    public long hits() { return hits; }
    public long digitHits() { return digits.hits(); }
    public long misses() { return misses; }
    public int entries() { return mVanillaCache.size()+mFormattedCache.size(); }

    static int scalar(int cp) {
        return !Character.isValidCodePoint(cp) || cp >= 0xd800 && cp <= 0xdfff ? 0xfffd : cp;
    }
    static boolean accepts(Style style, int cp) {
        if (style.isObfuscated() || cp >= 0xe000 && Character.getType(cp)==Character.PRIVATE_USE) return false;
        FontDescription font = style.getFont();
        return FontDescription.DEFAULT.equals(font) || font instanceof FontDescription.Resource res
                && "minecraft".equals(res.id().getNamespace()) && "uniform".equals(res.id().getPath());
    }

    private static final class Cache<K> extends LinkedHashMap<K,TextLayout> {
        final int maxEntries, maxUnits;
        int units;
        Cache(int maxEntries, int maxUnits) {
            super(64, 0.75f, true);
            this.maxEntries=maxEntries;
            this.maxUnits=maxUnits;
        }
        void remember(K key, TextLayout value) {
            int length=value.getCharCount();
            if (length==0 || length>2048) return;
            TextLayout old=put(key, value);
            units+=length-(old==null ? 0 : old.getCharCount());
            while (size()>maxEntries || units>maxUnits) units-=pollFirstEntry().getValue().getCharCount();
        }
    }

    /** Literal labels keep section signs and do not inherit chat formatting. */
    public TextLayout layoutLabel(String text, Style style) {
        return mProcessor.createLiteralLayout(text, style, RES_LEVEL);
    }
    public TextLayout label(String text, Style style,boolean widthOnly) {
        if(widthOnly){
            var last=digits.recentWidth(text,style);
            if(last!=null)return last;
        }
        TextLayout cached=digits.find(text,style,widthOnly);
        if(cached!=null)return cached;
        var layout=layoutLabel(text,style);
        digits.learn(text,style,layout);
        return layout;
    }

    public TextLayout lookupVanillaLayout(String text) {
        return lookupVanillaLayout(text, Style.EMPTY, 0);
    }
    public TextLayout lookupVanillaLayout(String text, Style style, int computeFlags) {
        return lookupVanillaLayout(text,style,computeFlags,false);
    }
    public float measureVanilla(String text){
        var last=digits.recentWidth(text,Style.EMPTY);
        if(last!=null)return last.getTotalAdvance();
        return lookupVanillaLayout(text,Style.EMPTY,0,true).getTotalAdvance();
    }
    private TextLayout lookupVanillaLayout(String text, Style style, int computeFlags,boolean widthOnly) {
        if (text.isEmpty()) return TextLayout.EMPTY;
        TextLayout layout=mVanillaCache.get(mVanillaLookupKey.update(text,style));
        int nowFlags=0;
        if (layout==null || ((nowFlags=layout.mComputedFlags)&computeFlags)!=computeFlags) {
            if(computeFlags==0){
                var match=digits.find(text,style,widthOnly);
                if(match!=null)return match;
            }
            ++misses;
            layout=mProcessor.createVanillaLayout(text,style,RES_LEVEL,nowFlags|computeFlags);
            if(computeFlags==0)digits.learn(text,style,layout);
            mVanillaCache.remember(mVanillaLookupKey.copy(),layout);
        } else ++hits;
        return layout;
    }

    public TextLayout lookupFormattedLayout(FormattedText text) {
        return lookupFormattedLayout(text, Style.EMPTY, 0);
    }
    public TextLayout lookupFormattedLayout(FormattedText text, Style style, int computeFlags) {
        if (text==FormattedText.EMPTY) return TextLayout.EMPTY;
        TextLayout layout=mFormattedCache.get(mFormattedLayoutKey.update(text,style));
        int nowFlags=0;
        if (layout==null || ((nowFlags=layout.mComputedFlags)&computeFlags)!=computeFlags) {
            String single=computeFlags==0?mFormattedLayoutKey.singleString():null;
            if(single!=null){
                var match=digits.find(single,mFormattedLayoutKey.firstStyle(),false);
                if(match!=null)return match;
            }
            ++misses;
            layout=mProcessor.createTextLayout(text,style,RES_LEVEL,nowFlags|computeFlags);
            if(single!=null)digits.learn(single,mFormattedLayoutKey.firstStyle(),layout);
            mFormattedCache.remember(mFormattedLayoutKey.copy(),layout);
        } else ++hits;
        return layout;
    }

    public TextLayout lookupFormattedLayout(FormattedCharSequence text) {
        return lookupFormattedLayout(text, 0);
    }
    public TextLayout lookupFormattedLayout(FormattedCharSequence text, int computeFlags) {
        if (text==FormattedCharSequence.EMPTY) return TextLayout.EMPTY;
        if (text instanceof FormattedTextWrapper wrapper) {
            return lookupFormattedLayout(wrapper.mText, Style.EMPTY, computeFlags);
        }
        TextLayout layout=mFormattedCache.get(mFormattedLayoutKey.update(text));
        int nowFlags=0;
        if (layout==null || ((nowFlags=layout.mComputedFlags)&computeFlags)!=computeFlags) {
            ++misses;
            layout=mProcessor.createSequenceLayout(text,RES_LEVEL,nowFlags|computeFlags);
            mFormattedCache.remember(mFormattedLayoutKey.copy(),layout);
        } else ++hits;
        return layout;
    }
}
