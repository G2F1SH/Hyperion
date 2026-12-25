/*
 * Modern UI.
 * Copyright (C) 2019-2021 BloCamLimb. All rights reserved.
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

import dev.hyperion.vendor.icyllis.modernui.graphics.text.LineBreaker;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.ChatFormatting;
import net.minecraft.client.ComponentCollector;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.*;
import net.minecraft.util.*;
import org.apache.commons.lang3.mutable.MutableObject;

import java.util.Optional;
import java.util.function.BiConsumer;

public final class ModernStringSplitter {

    private final TextLayoutEngine mEngine;

    public ModernStringSplitter(TextLayoutEngine engine) {
        mEngine = engine;
    }

    public float stringWidth(String text) {
        return measureText(text);
    }

    public float stringWidth(FormattedText text) {
        return measureText(text);
    }

    public float stringWidth(FormattedCharSequence text) {
        return measureText(text);
    }

    public float measureText(String text) {
        if (text == null) {
            return 0;
        }
        return mEngine.measureVanilla(text);
    }

    public float measureText(FormattedText text) {
        return mEngine.lookupFormattedLayout(text).getTotalAdvance();
    }

    public float measureText(FormattedCharSequence text) {
        return mEngine.lookupFormattedLayout(text).getTotalAdvance();
    }

    public int plainIndexAtWidth(String text, int width, Style style) {
        return indexByWidth(text, (float) width, style);
    }

    public String plainHeadByWidth(String text, int width, Style style) {
        return headByWidth(text, (float) width, style);
    }

    public String plainTailByWidth(String text, int width, Style style) {
        return tailByWidth(text, (float) width, style);
    }

    public int formattedIndexByWidth(String text, int width, Style style) {
        return indexByWidth(text, (float) width, style);
    }

    public Style componentStyleAtWidth(FormattedText text, int width) {
        return styleAtWidth(text, (float) width);
    }

    public Style componentStyleAtWidth(FormattedCharSequence text, int width) {
        return styleAtWidth(text, (float) width);
    }

    public String formattedHeadByWidth(String text, int width, Style style) {
        return headByWidth(text, (float) width, style);
    }

    public FormattedText headByWidth(FormattedText text, int width, Style style) {

        return headByWidth(text, (float) width, style);
    }

    public static int breakText(TextLayout layout, boolean forwards, float width) {
        final int limit = layout.getCharCount();
        if (forwards) {

            int i = 0;
            while (i < limit) {
                width -= layout.getAdvances()[i];
                if (width < 0.0f) break;
                i++;
            }
            return i;
        } else {

            int i = limit - 1;
            while (i >= 0) {
                width -= layout.getAdvances()[i];
                if (width < 0.0f) break;
                i--;
            }
            while (i < limit - 1 && layout.getAdvances()[i + 1] == 0.0f) {
                i++;
            }
            return i + 1;
        }
    }

    public int breakText(String text, float width, Style style, boolean forwards) {
        if (text.isEmpty() || width < 0) {
            return forwards ? 0 : text.length();
        }

        final TextLayout layout = mEngine.lookupVanillaLayout(text, style,
                TextLayoutEngine.COMPUTE_ADVANCES);
        if (width >= layout.getTotalAdvance()) {
            return forwards ? text.length() : 0;
        }

        int breakIndex = breakText(layout, forwards, width);

        final int length = text.length();
        for (int j = 0; j < length; j++) {
            if (j == breakIndex) {
                break;
            }
            if (text.charAt(j) == ChatFormatting.PREFIX_CODE) {
                j++;
                breakIndex = Math.min(length, breakIndex + 2);
            }
        }
        return breakIndex;
    }

    public int indexByWidth(String text, float width, Style style) {
        return breakText(text, width, style, true);
    }

    public String headByWidth(String text, float width, Style style) {
        return text.substring(0, indexByWidth(text, width, style));
    }

    public String tailByWidth(String text, float width, Style style) {
        return text.substring(breakText(text, width, style, false));
    }

    public Style styleAtWidth(FormattedText text, float width) {
        if (text == CommonComponents.EMPTY || text == FormattedText.EMPTY || width < 0) {
            return null;
        }

        final TextLayout layout = mEngine.lookupFormattedLayout(text,
                Style.EMPTY, TextLayoutEngine.COMPUTE_ADVANCES);
        if (width >= layout.getTotalAdvance()) {
            return null;
        }

        final int breakIndex = breakText(layout, true, width);

        return text.visit(new FormattedText.StyledContentConsumer<Style>() {
            private int mStripIndex;

            @Override
            public Optional<Style> accept(Style style, String string) {
                final int length = string.length();
                for (int i = 0; i < length; i++) {
                    if (string.charAt(i) == ChatFormatting.PREFIX_CODE) {
                        i++;
                        continue;
                    }
                    if (++mStripIndex > breakIndex) {
                        return Optional.of(style); // stop iteration
                    }
                }
                return Optional.empty(); // continue
            }
        }, Style.EMPTY).orElse(null); // null should not happen
    }

    public Style styleAtWidth(FormattedCharSequence text, float width) {
        if (text == FormattedCharSequence.EMPTY || width < 0) {
            return null;
        }

        if (text instanceof FormattedTextWrapper) {

            return styleAtWidth(((FormattedTextWrapper) text).mText, width);
        }

        final TextLayout layout = mEngine.lookupFormattedLayout(text,
                TextLayoutEngine.COMPUTE_ADVANCES);
        if (width >= layout.getTotalAdvance()) {
            return null;
        }

        final int breakIndex = breakText(layout, true, width);

        final MutableObject<Style> result = new MutableObject<>();
        text.accept(new FormattedCharSink() {
            private int mStripIndex;

            @Override
            public boolean accept(int index, Style style, int codePoint) {
                if ((mStripIndex += Character.charCount(codePoint)) > breakIndex) {
                    result.setValue(style);
                    return false; // stop iteration
                }
                return true; // continue
            }
        });
        return result.get();
    }

    public FormattedText headByWidth(FormattedText text, float width, Style style) {
        if (text == CommonComponents.EMPTY || text == FormattedText.EMPTY || width < 0) {
            return FormattedText.EMPTY;
        }

        final TextLayout layout = mEngine.lookupFormattedLayout(text, style,
                TextLayoutEngine.COMPUTE_ADVANCES);
        if (width >= layout.getTotalAdvance()) {
            return text;
        }

        final int breakIndex = breakText(layout, true, width);

        return text.visit(new FormattedText.StyledContentConsumer<FormattedText>() {
            private final ComponentCollector mCollector = new ComponentCollector();
            private int mSegmentIndex;

            @Override
            public Optional<FormattedText> accept(Style sty, String string) {
                final int length = string.length();
                int stripIndex = 0;
                for (int i = 0; i < length; i++) {
                    if (string.charAt(i) == ChatFormatting.PREFIX_CODE) {
                        i++;
                        continue;
                    }
                    if (mSegmentIndex + ++stripIndex > breakIndex) {
                        String substring = string.substring(0, i);
                        if (!substring.isEmpty()) {
                            mCollector.append(FormattedText.of(substring, sty));
                        }
                        return Optional.of(mCollector.getResultOrEmpty()); // stop iteration
                    }
                }
                if (length > 0) {
                    mCollector.append(FormattedText.of(string, sty));
                }
                mSegmentIndex += stripIndex;
                return Optional.empty(); // continue
            }
        }, style).orElse(text); // else the original text
    }

    public void splitLines(String text, int width, Style style, boolean withEndSpace,
                           StringSplitter.LinePosConsumer linePos) {
        if(withEndSpace)computeLineBreaks(text, (float)width, style, linePos);
        else computeLineBreaks(text, (float)width, style, (s,start,end)->
                linePos.accept(s,start,visibleEnd(text,start,end)));
    }

    private static int visibleEnd(String text,int start,int end){
        if(end<=start)return end;
        char last=text.charAt(end-1);
        if(last=='\n'||(last==' ' && end<text.length()))return end-1;
        return end;
    }

    public int findLineBreak(String text,int width,Style style){
        if(text.isEmpty())return 0;
        TextLayout layout=mEngine.lookupVanillaLayout(text,style,
                TextLayoutEngine.COMPUTE_ADVANCES|TextLayoutEngine.COMPUTE_LINE_BOUNDARIES);
        char[] chars=layout.getTextBuf();
        if(chars.length==0)return text.length();
        int end=0;
        while(end<chars.length && chars[end++]!='\n'){}
        if(end==chars.length && width>=layout.getTotalAdvance())
            return visibleEnd(text,0,text.length());
        var breaker=new LineProcessor(Math.max(0,width));
        breaker.process(layout,chars,0,end,0);
        int count=breaker.mBreakPoints.getInt(0);
        int index=0;
        while(index<text.length() && count>0){
            if(text.charAt(index++)==ChatFormatting.PREFIX_CODE){if(index<text.length())++index;}
            else --count;
        }
        return visibleEnd(text,0,index);
    }

    public void splitLines(FormattedText text, int width, Style style,
                           BiConsumer<FormattedText, Boolean> consumer) {
        computeLineBreaks(text, (float) width, style, consumer);
    }

    private static final int NOWHERE = 0xFFFFFFFF;

    public void computeLineBreaks(String text, float width, Style base,
                                  StringSplitter.LinePosConsumer consumer) {
        if (text.isEmpty()) {
            return;
        }
        width = Math.max(width, 0.0f);

        final TextLayout layout = mEngine.lookupVanillaLayout(text, base,
                TextLayoutEngine.COMPUTE_ADVANCES | TextLayoutEngine.COMPUTE_LINE_BOUNDARIES);
        final char[] buf = layout.getTextBuf();
        if (width >= layout.getTotalAdvance()) {
            boolean hasLineFeed = false;
            for (int i = 0, e = layout.getCharCount(); i < e; i++) {
                if (buf[i] == '\n') {
                    hasLineFeed = true;
                    break;
                }
            }
            if (!hasLineFeed) {
                consumer.accept(base, 0, text.length());
                return;
            }
        }

        final IntList result=breaks(layout,width);

        int mStripIndex = 0;

        int mBreakOffsetIndex = 0;
        int mBreakPointOffset = result.getInt(mBreakOffsetIndex++);

        Style currStyle = base;
        Style lastStyle = base;
        int lastSubPos = 0;
        for (int i = 0, e = text.length(); i < e; i++) {
            char c = text.charAt(i);
            if (c == ChatFormatting.PREFIX_CODE) {
                i++;
                if (i < e) {
                    ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i));
                    if (formatting != null) {
                        currStyle = formatting == ChatFormatting.RESET ? base :
                                currStyle.applyLegacyFormat(formatting);
                    }
                }
                continue;
            }

            if (++mStripIndex >= mBreakPointOffset) {
                consumer.accept(lastStyle, lastSubPos, i + 1);
                lastSubPos = i + 1;
                lastStyle = currStyle;
                if (mBreakOffsetIndex >= result.size()) {
                    break;
                }
                mBreakPointOffset = result.getInt(mBreakOffsetIndex++);
            }
        }
        String remainder = text.substring(lastSubPos);
        if (!remainder.isEmpty()) {
            consumer.accept(lastStyle, lastSubPos, text.length());
        }
    }

    public void computeLineBreaks(FormattedText text, float width, Style base,
                                  BiConsumer<FormattedText, Boolean> consumer) {
        if (text == CommonComponents.EMPTY || text == FormattedText.EMPTY) {
            return;
        }
        width = Math.max(width, 0.0f);

        final TextLayout layout = mEngine.lookupFormattedLayout(text, base,
                TextLayoutEngine.COMPUTE_ADVANCES | TextLayoutEngine.COMPUTE_LINE_BOUNDARIES);
        final char[] buf = layout.getTextBuf();
        if (buf.length == 0) {
            return;
        }
        if (width >= layout.getTotalAdvance()) {
            boolean hasLineFeed = false;
            for (int i = 0, e = layout.getCharCount(); i < e; i++) {
                if (buf[i] == '\n') {
                    hasLineFeed = true;
                    break;
                }
            }
            if (!hasLineFeed) {
                consumer.accept(text, Boolean.FALSE);
                return;
            }
        }

        final IntList result=breaks(layout,width);

        class LineBreakVisitor implements FormattedText.StyledContentConsumer<Unit> {
            private ComponentCollector mCollector = new ComponentCollector();
            private int mStripIndex = 0;

            private int mBreakOffsetIndex = 0;
            private int mBreakPointOffset = result.getInt(mBreakOffsetIndex++);

            private boolean mNonNewPara = false;

            @Override
            public Optional<Unit> accept(Style aStyle, String aText) {
                Style currStyle = aStyle;
                Style lastStyle = aStyle;
                int lastSubPos = 0;
                for (int i = 0, e = aText.length(); i < e; i++) {
                    char c = aText.charAt(i);
                    if (c == ChatFormatting.PREFIX_CODE) {
                        i++;
                        if (i < e) {
                            ChatFormatting formatting = ChatFormatting.getByCode(aText.charAt(i));
                            if (formatting != null) {
                                currStyle = formatting == ChatFormatting.RESET ? aStyle :
                                        currStyle.applyLegacyFormat(formatting);
                            }
                        }
                        continue;
                    }

                    if (++mStripIndex >= mBreakPointOffset) {
                        String substring = aText.substring(lastSubPos, i + 1);
                        if (!substring.isEmpty()) {

                            int visibleEnd = substring.length();
                            while (visibleEnd > 0 &&
                                    LineBreaker.isLineEndSpace(substring.charAt(visibleEnd - 1))) {
                                visibleEnd--;
                            }
                            if (visibleEnd > 0) {
                                mCollector.append(FormattedText.of(substring.substring(0, visibleEnd), lastStyle));
                            }
                        }
                        consumer.accept(mCollector.getResultOrEmpty(), mNonNewPara);
                        lastSubPos = i + 1;
                        lastStyle = currStyle;
                        mCollector = new ComponentCollector();
                        mBreakPointOffset = mBreakOffsetIndex >= result.size()
                                ? Integer.MAX_VALUE
                                : result.getInt(mBreakOffsetIndex++);
                        mNonNewPara = c != '\n';
                    }
                }
                String substring = aText.substring(lastSubPos);
                if (!substring.isEmpty()) {
                    mCollector.append(FormattedText.of(substring, lastStyle));
                }
                return Optional.empty(); // continue
            }
        }
        var visitor = new LineBreakVisitor();
        text.visit(visitor, base);
        var remainder = visitor.mBreakPointOffset == Integer.MAX_VALUE
                ? visitor.mCollector.getResult()
                : visitor.mCollector.getResultOrEmpty();
        if (remainder != null) {
            consumer.accept(remainder, visitor.mNonNewPara);
        } else if (!visitor.mNonNewPara) {
            consumer.accept(FormattedText.EMPTY, Boolean.FALSE);
        }
    }

    // Cache only indices, never a component or its caller's mutable click/hover metadata.
    // TextLayout instances belong to a single thread's capped cache.
    record Breaks(float width, IntList indices) {}
    private static IntList breaks(TextLayout layout,float width){
        Breaks recent=layout.wrap;
        if(recent!=null && recent.width()==width)return recent.indices();
        char[] chars=layout.getTextBuf();
        var processor=new LineProcessor(width);
        int nextBoundary=0;
        for(int start=0,end;start<chars.length;start=end){
            end=start;
            while(end<chars.length && chars[end++]!='\n'){}
            nextBoundary=processor.process(layout,chars,start,end,nextBoundary);
        }
        IntList indices=processor.mBreakPoints;
        if(chars.length>0&&chars.length<=2048)layout.wrap=new Breaks(width,indices);
        return indices;
    }

    public static class LineProcessor {

        private float mLineWidth;
        private float mCharsAdvance;
        private final float mLineWidthLimit;

        private int mPrevBoundaryOffset;
        private float mCharsAdvanceAtPrevBoundary;

        private final IntList mBreakPoints = new IntArrayList();

        public LineProcessor(float lineWidthLimit) {
            mLineWidthLimit = lineWidthLimit;
        }

        public int process(TextLayout layout, char[] buf,
                           int start, int end, int nextBoundaryIndex) {
            mLineWidth = 0;
            mCharsAdvance = 0;
            mPrevBoundaryOffset = NOWHERE;
            mCharsAdvanceAtPrevBoundary = 0;

            final float[] advances = layout.getAdvances();
            final int[] lineBoundaries = layout.getLineBoundaries();
            int nextLineBoundary = lineBoundaries[nextBoundaryIndex++];

            for (int i = start; i < end; i++) {
                updateLineWidth(buf[i], advances[i]);

                if (i + 1 == nextLineBoundary) {
                    processLineBreak(advances, i + 1);

                    if (nextLineBoundary < end) {
                        nextLineBoundary = lineBoundaries[nextBoundaryIndex++];
                    }
                    if (nextLineBoundary > end) {
                        nextLineBoundary = end;
                    }
                }
            }

            if (getPrevLineBreakOffset() != end && mPrevBoundaryOffset != NOWHERE) {

                breakLineAt(mPrevBoundaryOffset, 0, 0);
            }

            return nextBoundaryIndex;
        }

        private void processLineBreak(float[] advances, int offset) {
            while (mLineWidth > mLineWidthLimit) {
                int start = getPrevLineBreakOffset();

                if (!tryLineBreak() && doLineBreakWithGraphemeBounds(advances, start, offset)) {
                    return;
                }
            }

            mPrevBoundaryOffset = offset;
            mCharsAdvanceAtPrevBoundary = mCharsAdvance;
        }

        private boolean tryLineBreak() {
            if (mPrevBoundaryOffset == NOWHERE) {
                return false;
            }

            breakLineAt(mPrevBoundaryOffset,
                    mLineWidth - mCharsAdvanceAtPrevBoundary,
                    mCharsAdvance - mCharsAdvanceAtPrevBoundary);
            return true;
        }

        private boolean doLineBreakWithGraphemeBounds(float[] advances, int start, int end) {
            float width = advances[start];

            for (int i = start + 1; i < end; i++) {
                final float w = advances[i];
                if (w == 0) {

                    continue;
                }
                if (width + w > mLineWidthLimit) {

                    breakLineAt(i, mLineWidth - width, mCharsAdvance - width);

                    return false;
                } else {
                    width += w;
                }
            }

            breakLineAt(end, 0, 0);
            return true;
        }

        private void breakLineAt(int offset, float remainingNextLineWidth, float remainingNextCharsAdvance) {
            mBreakPoints.add(offset);

            mLineWidth = remainingNextLineWidth;
            mCharsAdvance = remainingNextCharsAdvance;
            mPrevBoundaryOffset = NOWHERE;
            mCharsAdvanceAtPrevBoundary = 0;
        }

        private void updateLineWidth(char c, float adv) {
            mCharsAdvance += adv;
            if (!LineBreaker.isLineEndSpace(c)) {
                mLineWidth = mCharsAdvance;
            }
        }

        private int getPrevLineBreakOffset() {
            return mBreakPoints.isEmpty() ? 0 : mBreakPoints.getInt(mBreakPoints.size() - 1);
        }
    }

    public record LineComponent(String text, Style style) implements FormattedText {

        @Override
        public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
            return consumer.accept(text);
        }

        @Override
        public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style base) {
            return consumer.accept(style.applyTo(base), this.text);
        }
    }
}
