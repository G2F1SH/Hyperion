package dev.hyperion.client;
import dev.hyperion.vendor.icyllis.modernui.mc.text.*;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.LayoutCache;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import java.util.*;
import java.util.concurrent.*;
import static dev.hyperion.client.Detail.*;

public final class NovaMte implements ClientModInitializer {
    static final String[] mixed={"组合文字 e\u0301, 2026!","abc العربية שלום 2026","हिन्दी বাংলা தமிழ் ไทย","a👩‍💻b🇨🇳c",
        "§6§l§nColor§r value","☀️ + 🏳️‍🌈 + 👨‍👩‍👧‍👦","abc\uD800x\uDC00","ffi + fi + AV","ABC\n\nXYZ\n", "a\r\nb", "§c", "\n","","  a    b ", "▲▲\u200B😀"};
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("MTE_CHECK "+name);}
    Minecraft mc;
    int tick;
    TextLayoutEngine e;
    long sent,full;
    CompletableFuture<Void> reload;
    class Chart extends Screen {
        Chart(){super(Component.literal("Modern Text Engine"));}
        public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
            g.fill(0,0,width,height,0xff19191c);
            Canvas c=new Canvas(g,font);ModernText.beginFrame();
            try{
                c.text("Modern Text Engine",17,23,17,true,0xf0f0f9);
                for(int i=0;i<6;i++)g.text(font,mixed[i],17,45+17*i,-1,true);
                c.text("Hyperion · 世界 · FFmpeg",17,174,13,false,0x82d2eb);
                c.text("XYZ "+(tick+100)+" / 73 / "+(tick+251),17,196,12,true,0xf5c893);
                if(tick>29&&tick<40)c.text("Batch "+(char)('A'+tick-30),17,219,13,false,0xffddec);
            }finally{ModernText.flush();}
        }
    }
    void snap(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void test()throws Exception{
        var font=mc.font;
        var splitter=font.getSplitter();
        check(MteBridge.active()&&ModernText.active()&&splitter instanceof MteBridge.Splitter,"actual MTE splitter");
        e=MteBridge.engine();
        long hit=e.hits();var r=e.lookupVanillaLayout("世界文字 αβ");
        check(r==e.lookupVanillaLayout("世界文字 αβ")&&e.hits()>hit,"layout cache identity");
        long count=e.digitHits();
        for(int i=100;i<210;i++){
            String s="XY "+i+" / "+(i+52);
            TextLayout layout=e.lookupVanillaLayout(s);
            var expected=e.layoutLabel(s,Style.EMPTY);
            if(!new String(layout.getTextBuf()).equals(s)||!Arrays.equals(layout.getGlyphs(),expected.getGlyphs())||
                    !Arrays.equals(layout.getPositions(),expected.getPositions()))throw new AssertionError("digit substitution "+s);
            var glyphs=MteBridge.bake(layout,36);var original=MteBridge.bake(expected,36);
            if(glyphs.length!=original.length)throw new AssertionError("digit length");
            for(int j=0;j<original.length;j++)
                if(((Typesetter.Letter)glyphs[j]).tile!=((Typesetter.Letter)original[j]).tile)throw new AssertionError("digit atlas index "+s);
        }
        check(e.digitHits()-count>=100,"template digits retain distinct glyphs");
        var click1=new ClickEvent.SuggestCommand("/one");var click2=new ClickEvent.SuggestCommand("/two");
        var one=Component.literal("同文字 22").withStyle(Style.EMPTY.withClickEvent(click1).withColor(0xaaccff));
        var two=Component.literal("同文字 22").withStyle(Style.EMPTY.withClickEvent(click2).withColor(0xaaccff));
        check(e.lookupFormattedLayout(one).getStyle(0).getClickEvent().equals(click1)&&e.lookupFormattedLayout(two).getStyle(0).getClickEvent().equals(click2),"distinct click events");
        boolean unsupported=false;
        try{e.lookupFormattedLayout(Component.literal("alt").withStyle(Style.EMPTY.withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("alt")))));}
        catch(TextLayoutEngine.UnsupportedRun expected){unsupported=true;}
        check(unsupported&&MteBridge.active()&&font.width("regular")>0,"special font falls back per run");
        for(String s:mixed){
            for(int w:new int[]{0,1,7,21,80,900}){
                String a=splitter.plainHeadByWidth(s,w,Style.EMPTY);
                String b=splitter.plainTailByWidth(s,w,Style.EMPTY);
                int p=splitter.findLineBreak(s,w,Style.EMPTY);
                var rows=splitter.splitLines(s,w,Style.EMPTY);
                var rich=splitter.splitLines(Component.literal(s),w,Style.EMPTY);
                var trimmed=splitter.headByWidth(Component.literal(s),w,Style.EMPTY);
                if(!s.startsWith(a)||!s.endsWith(b)||p<0||p>s.length()||rows.size()>s.length()+2||rich.size()>s.length()+2||trimmed==null)
                    throw new AssertionError("index/wrap "+s+" "+w);
            }
        }
        check(MteBridge.active(),"zero width, whitespace, codes, malformed UTF-16 and line breaks");
        check(e.lookupVanillaLayout("bad\uD800x\uDC00").getTextBuf()[3]=='\ufffd',"repair invalid surrogate");
        var text="A👩‍💻B";
        int fit=font.width("A")+1;
        check(splitter.plainHeadByWidth(text,fit,Style.EMPTY).equals("A")&&splitter.plainTailByWidth(text,font.width("B")+1,Style.EMPTY).equals("B"),"ZWJ head and tail");
        check(splitter.headByWidth(Component.literal("§aA").append(Component.literal("B").withColor(0x336699)),font.width("A"),Style.EMPTY).getString().endsWith("A"),"rich legacy format prefix");
        check(splitter.findLineBreak("abc\ndef",500,Style.EMPTY)==3,"force line break");
        check(splitter.plainTailByWidth("negative",-1,Style.EMPTY).isEmpty(),"empty tail when no space");
        var lines=splitter.splitLines(Component.literal("line\n\nagain\n"),500,Style.EMPTY);
        check(lines.size()==4&&lines.get(1).getString().isBlank()&&lines.get(3).getString().isBlank(),"retain empty paragraphs");
        var longText="跨语言 abc אבג 👩‍💻 हिन्दी ".repeat(170);
        check(splitter.splitLines(longText,81,Style.EMPTY).size()>100,"uncached long text");
        for(int i=0;i<3500;i++)font.width("evict "+(char)('a'+i%26)+(char)('a'+(i/26)%26)+(char)('a'+(i/676)%26));
        check(e.entries()<=5120&&LayoutCache.getSize()<=5000,"bounded per-thread and shared caches "+e.entries()+" "+LayoutCache.getSize());
        int before=GameText.cached();
        int[] widths=Arrays.stream(mixed).mapToInt(font::width).toArray();
        try(var pool=Executors.newFixedThreadPool(6)){
            var tasks=new ArrayList<Future<Boolean>>();
            for(int t=0;t<12;t++)tasks.add(pool.submit(()->{
                for(int n=0;n<100;n++){
                    int i=n%mixed.length;
                    if(font.width(mixed[i])!=widths[i])return false;
                    if(!Float.isFinite(ModernText.width(mixed[i],13,false)))return false;
                    font.width("unique async "+(char)(0x4e00+n));
                }
                return MteBridge.engine()!=e&&MteBridge.engine().entries()<=128;
            }));
            for(var job:tasks)if(!job.get(20,TimeUnit.SECONDS))throw new AssertionError("parallel metrics");
        }
        check(before==GameText.cached()&&MteBridge.active(),"concurrent CPU layout without GPU writes");
        System.out.println("MTE_CACHE hits="+e.hits()+" misses="+e.misses()+" digits="+e.digitHits());
    }
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 12->{test();mc.gui.setScreen(new Chart());}
            case 28->{snap("normal");sent=ModernText.uploadedBytes();full=ModernText.equivalentFullBytes();}
            case 43->{
                long actual=ModernText.uploadedBytes()-sent,all=ModernText.equivalentFullBytes()-full;
                check(actual>0&&actual<all/2,"small dirty uploads");System.out.println("MTE_UPLOAD actual="+actual+" full="+all);
                SDF.set(1);MIPS.set(1);GameText.invalidate();
            }
            case 54->{snap("sdf");check(MteBridge.engine()!=e&&TypeAtlas.pageCount()>0,"SDF refresh");e=MteBridge.engine();SDF.set(0);MIPS.set(0);GameText.invalidate();}
            case 67->{check(MteBridge.engine()!=e&&MteBridge.active(),"disable mipmaps");BITMAP.set(1);GameText.invalidate();}
            case 75->{check(!MteBridge.active(),"bitmap fallback");BITMAP.set(0);MIPS.set(1);GameText.invalidate();}
            case 87->{check(MteBridge.active(),"back to MTE");e=MteBridge.engine();reload=mc.reloadResourcePacks();}
            case 100->{reload.join();snap("reload");check(MteBridge.engine()!=e&&MteBridge.active()&&TypeAtlas.pageCount()>0,"fresh engine after reload");}
            case 109->{System.out.println("HYPERION_MTE_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();tick=500;mc.stop();}});
    }
}
