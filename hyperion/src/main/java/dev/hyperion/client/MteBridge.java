package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.hyperion.client.mixin.BuilderAccess;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.FontCollection;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.LayoutCache;
import dev.hyperion.vendor.icyllis.modernui.mc.text.*;
import dev.hyperion.vendor.icyllis.modernui.text.TextDirectionHeuristics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import java.util.Locale;
import java.util.function.BiConsumer;

/**
 * Adapter between the Modern UI text engine and Minecraft's PreparedTextBuilder.
 * Keep Minecraft's own effects, background, hover and click geometry. A renderer using
 * the public Font interface sees the very same layout as the measuring path.
 */
public final class MteBridge {
    private static volatile Session session;
    private static volatile boolean failed;
    private static volatile boolean announced;
    private static Language language;

    private static final class Session {
        final FontCollection fonts=EngineFace.load();
        final int size=Detail.SIZE.get();
        final boolean aa=Detail.AA.on();
        final boolean tabular=FontLibrary.current()==null;
        final int direction=Detail.RTL.get();
        final boolean rtl=Language.getInstance().isDefaultRightToLeft();
        final Locale locale=selectedLocale();
        final ThreadLocal<TextLayoutEngine> engines=ThreadLocal.withInitial(()->new TextLayoutEngine(
            fonts,locale,size,switch(direction){
                case 1->TextDirectionHeuristics.LTR;
                case 2->TextDirectionHeuristics.RTL;
                case 3->TextDirectionHeuristics.FIRSTSTRONG_LTR;
                default->rtl?TextDirectionHeuristics.FIRSTSTRONG_RTL:TextDirectionHeuristics.FIRSTSTRONG_LTR;
            },aa,RenderSystem.isOnRenderThread(),tabular));
        static Locale selectedLocale(){
            var game=Minecraft.getInstance();
            if(game==null||game.getLanguageManager()==null)return Locale.getDefault();
            return Locale.forLanguageTag(game.getLanguageManager().getSelected().replace('_','-'));
        }
    }

    private static synchronized Session init(){
        if(session==null){
            session=new Session();
            if(!announced){
                System.getLogger("Hyperion").log(System.Logger.Level.INFO,
                    "Modern Text Engine | ModernUI-MC 4724428a0be6 + Core 3.13.0 | Hyperion "+HyperionClient.GAME_VERSION+" adapter");
                announced=true;
            }
        }
        return session;
    }
    static TextLayoutEngine engine(){
        Session current=session;
        return (current==null?init():current).engines.get();
    }
    static synchronized void reset(){
        session=null;
        failed=false;
        LayoutCache.clear();
    }
    static boolean languageChanged(){
        Language next=Language.getInstance();
        if(next==language)return false;
        boolean reload=language!=null;
        language=next;
        return reload;
    }
    public static boolean active(){
        return !failed && GameText.handles(FontDescription.DEFAULT);
    }
    static boolean available(){return !failed;}
    static void report(Throwable error){
        if(error instanceof TextLayoutEngine.UnsupportedRun)return;
        if(!failed)HyperionClient.report(error);
        failed=true;
    }

    /** Return false only before the first glyph is submitted. */
    public static boolean draw(FormattedCharSequence text,FormattedCharSink sink){
        if(!active() || !(sink instanceof BuilderAccess builder) || !RenderSystem.isOnRenderThread())return false;
        TextLayout layout;
        BakedGlyph[] prepared;
        try{
            layout=engine().lookupFormattedLayout(text);
            prepared=bake(layout);
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);return false;}
        return submit(builder,layout,prepared);
    }
    public static boolean draw(String text,Style style,FormattedCharSink sink){
        if(!active() || !(sink instanceof BuilderAccess builder) || !RenderSystem.isOnRenderThread())return false;
        TextLayout layout;
        BakedGlyph[] prepared;
        try{
            layout=engine().lookupVanillaLayout(text,style,0);
            prepared=bake(layout);
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);return false;}
        return submit(builder,layout,prepared);
    }
    private static boolean submit(BuilderAccess builder,TextLayout layout,BakedGlyph[] glyphs) {
        for(int i=0;i<glyphs.length;i++){
            if(!builder.hyperion$accept(i,layout.getStyle(i),glyphs[i]))break;
        }
        return true;
    }
    private static BakedGlyph[] bake(TextLayout layout) { return bake(layout,GameText.resolution()); }
    static BakedGlyph[] bake(TextLayout layout,int px) {
        BakedGlyph[] ready=layout.bakedAt(px);
        if(ready!=null)return ready;
        if(layout.prototype()!=null){
            var letters=bake(layout.prototype(),px).clone();
            var digits=bake(layout.figures(),px);
            char[] text=layout.getTextBuf();
            for(int i=0;i<text.length;i++){
                int d=text[i]-'0';
                if(d>=0&&d<=9)letters[i]=digits[d];
            }
            return letters;
        }
        int n=layout.glyphCount();
        BakedGlyph[] letters=new BakedGlyph[n];
        float[] pos=layout.getPositions();
        int[] codes=layout.getGlyphs();
        float total=layout.getTotalAdvance(), pen=0;
        for(int i=0;i<n;i++){
            if(codes[i]==0)throw TextLayoutEngine.UNSUPPORTED;
            float next=i+1==n?total:Math.clamp(pos[2*i+2],pen,total);
            var face=(EngineFace)layout.getFont(i);
            var tile=face.tile(codes[i],px);
            if(tile==null && TypeAtlas.exhausted())throw TextLayoutEngine.UNSUPPORTED;
            letters[i]=new Typesetter.Letter(tile,next-pen,pos[2*i]-pen,pos[2*i+1]);
            pen=next;
        }
        layout.remember(px,letters);
        return letters;
    }

    /** Only replace the splitter owned by Font. Other mods may supply their own WidthProvider. */
    public static final class Splitter extends StringSplitter {
        public Splitter(WidthProvider provider){super(provider);}
        @Override public float stringWidth(String text){
            if(active())try{return engine().splitter().measureText(text);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.stringWidth(text);
        }
        @Override public float stringWidth(FormattedText text){
            if(active())try{return engine().splitter().measureText(text);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.stringWidth(text);
        }
        @Override public float stringWidth(FormattedCharSequence text){
            if(active())try{return engine().splitter().measureText(text);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.stringWidth(text);
        }
        @Override public int plainIndexAtWidth(String text,int width,Style style){
            if(active())try{return engine().splitter().plainIndexAtWidth(text,width,style);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.plainIndexAtWidth(text,width,style);
        }
        @Override public int findLineBreak(String text,int width,Style style){
            if(active())try{return engine().splitter().findLineBreak(text,width,style);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.findLineBreak(text,width,style);
        }
        @Override public String plainHeadByWidth(String text,int width,Style style){
            if(active())try{return engine().splitter().plainHeadByWidth(text,width,style);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.plainHeadByWidth(text,width,style);
        }
        @Override public String plainTailByWidth(String text,int width,Style style){
            if(active())try{return engine().splitter().plainTailByWidth(text,width,style);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.plainTailByWidth(text,width,style);
        }
        @Override public FormattedText headByWidth(FormattedText text,int width,Style style){
            if(active())try{return engine().splitter().headByWidth(text,width,style);}
            catch(RuntimeException|LinkageError|java.awt.AWTError e){report(e);}
            return super.headByWidth(text,width,style);
        }
        @Override public void splitLines(String text,int width,Style style,boolean endSpace,LinePosConsumer lines){
            if(active())try{
                engine().splitter().splitLines(text,width,style,endSpace,lines);
                return;
            }catch(TextLayoutEngine.UnsupportedRun ignored){}
            super.splitLines(text,width,style,endSpace,lines);
        }
        @Override public void splitLines(FormattedText text,int width,Style style,BiConsumer<FormattedText,Boolean> lines){
            if(active())try{
                engine().splitter().splitLines(text,width,style,lines);
                return;
            }catch(TextLayoutEngine.UnsupportedRun ignored){}
            super.splitLines(text,width,style,lines);
        }
    }
    private MteBridge(){}
}
