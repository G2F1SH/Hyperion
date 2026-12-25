package dev.hyperion.vendor.icyllis.modernui.mc.text;

import dev.hyperion.vendor.icyllis.modernui.text.TextDirectionHeuristics;
import net.minecraft.network.chat.Style;

/**
 * Fast digits for Hyperion Sans. Both supplied faces use tabular figures and have
 * no digit kerning pairs. Never apply this to user fonts or context-sensitive runs.
 * A normalized hash only selects a slot; the full run and style must match too.
 */
final class DigitLayouts {
    private static final String DIGITS="0123456789";
    private static final int SLOTS=128;
    private final TextLayoutEngine engine;
    private final Sample[] cache=new Sample[SLOTS];
    private final TextLayout[] digits=new TextLayout[2];
    private final boolean enabled;
    private int slot;
    private Sample previous;
    private record Sample(String text,Style style,TextLayout layout,TextLayout figures) {}
    private long hits;

    DigitLayouts(TextLayoutEngine engine,boolean eligible){
        this.engine=engine;
        enabled=eligible && engine.getTextDirectionHeuristic()!=TextDirectionHeuristics.RTL;
    }
    long hits(){return hits;}

    private static boolean digit(char c){return c>='0'&&c<='9';}
    private static boolean matches(String a,String b){
        if(a==b)return true;
        if(a.length()!=b.length())return false;
        for(int i=0;i<a.length();i++){
            char x=a.charAt(i),y=b.charAt(i);
            if(x!=y && !(digit(x)&&digit(y)))return false;
        }
        return true;
    }
    TextLayout recentWidth(String text,Style style){
        Sample prior=previous;
        if(prior!=null && prior.style==style && matches(text,prior.text)){
            ++hits;
            return prior.layout;
        }
        return null;
    }

    TextLayout find(String text,Style style,boolean widthOnly){
        slot=-1;
        if(!enabled || text.isEmpty() || text.length()>128 || style.isItalic() || style.isObfuscated())return null;
        int hash=style.isBold()?1:0;
        boolean number=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(digit(c)){number=true;c='0';}
            else if(c<32 || (c>126 && (c<0x3400 || c>0x9fff)))return null;
            hash=31*hash+c;
        }
        if(!number)return null;
        slot=(hash^(hash>>>16)) & (SLOTS-1);
        Sample s=cache[slot];
        if(s==null || !matches(text,s.text) || (style!=s.style&&!style.equals(s.style)))return null;
        previous=s;
        hits++;
        return widthOnly||s.text.equals(text)?s.layout:s.layout.substitute(text,s.figures);
    }

    void learn(String text,Style style,TextLayout layout) {
        if(slot<0 || layout.glyphCount()!=text.length() || layout.getCharCount()!=text.length())return;
        int idx=style.isBold()?1:0;
        var figures=digits[idx];
        if(figures==null) {
            figures=engine.layoutLabel(DIGITS,idx==0?Style.EMPTY:Style.EMPTY.withBold(true));
            if(figures.glyphCount()!=10)return;
            float w=figures.getTotalAdvance()/10;
            for(int i=0;i<10;i++)if(Math.abs(figures.getPositions()[i*2]-w*i)>.001f)return;
            digits[idx]=figures;
        }
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(digit(c) && (figures.getGlyphs()[c-'0']!=layout.getGlyphs()[i]
                    || figures.getFont(c-'0')!=layout.getFont(i)))return;
        }
        previous=cache[slot]=new Sample(text,style,layout,figures);
    }
}
