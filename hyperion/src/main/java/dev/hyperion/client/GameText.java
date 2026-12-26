package dev.hyperion.client;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Retains the game's rich text layout, glyph effects, bidi order and interaction metadata. */
public final class GameText implements GlyphSource {
    private static final FontRenderContext FRC=new FontRenderContext(null,true,true);
    private static final ConcurrentHashMap<Integer,Letter> letters=new ConcurrentHashMap<>();
    private static final float SAMPLE=4;
    private static final int MAX_RASTERS=12288;
    private static final Font fallback=new Font(Font.DIALOG,Font.PLAIN,36);
    private static final Letter UNSUPPORTED=new Letter(null,0,0);
    private static final List<Sheet> pages=new ArrayList<>();
    private static final Set<GpuTextureView> views=Collections.newSetFromMap(new IdentityHashMap<>());
    private static volatile int rasters;
    private static boolean lastActive;
    private static volatile boolean failed;
    private static final ThreadLocal<org.joml.Matrix3x2fc> matrix=new ThreadLocal<>();
    public static org.joml.Matrix3x2fc transform(org.joml.Matrix3x2fc pose){
        var last=matrix.get();if(pose==null)matrix.remove();else matrix.set(pose);return last;
    }
    static int resolution(){
        var m=matrix.get();
        if(m==null)return 48;
        float zoom=Minecraft.getInstance().getWindow().getGuiScale();
        double pixels=Math.hypot(m.m10(),m.m11())*zoom*Detail.SIZE.get();
        return pixels<=13?18:pixels<=19?24:pixels<=32?36:pixels<=45?48:pixels<=70?72:96;
    }
    static float pixel(float value,boolean alongX){
        var m=matrix.get();
        if(!Detail.GRID.on()||m==null||m.m01()!=0||m.m10()!=0)return value;
        float zoom=Minecraft.getInstance().getWindow().getGuiScale();
        float scale=(alongX?m.m00():m.m11())*zoom,offset=(alongX?m.m20():m.m21())*zoom;
        if(scale<.5f)return value;
        return (Math.round(value*scale+offset)-offset)/scale;
    }
    private final GlyphSource original;
    public GameText(GlyphSource original){this.original=original;}
    public GlyphSource original(){return original;}
    public static boolean shadows(){
        var options=HyperionClient.preferences;
        return options==null||options.enabled("font_shadow");
    }
    public static boolean handles(FontDescription font){
        return !Detail.BITMAP.on()&&!failed&&ModernText.active()&&HyperionClient.preferences.enabled("game_text")&&
            (FontDescription.DEFAULT.equals(font)||font instanceof FontDescription.Resource r
              &&r.id().getNamespace().equals("minecraft")&&r.id().getPath().equals("uniform"));
    }
    static void tick(Minecraft mc){
        if(MteBridge.languageChanged()||refresh){
            refresh=false;
            close();ModernText.reset();NativeType.releasePreviousFont();
            if(mc.level!=null)mc.gui.hud.getChat().rescaleChat();
        }
        boolean active=handles(FontDescription.DEFAULT);
        if(active!=lastActive){
            lastActive=active;
            if(mc.level!=null)mc.gui.hud.getChat().rescaleChat();
        }
    }
    private static boolean refresh;
    static void invalidate(){refresh=true;}
    public static void close(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(var page:pages)manager.release(page.id);
        pages.clear();views.clear();TypeAtlas.clear();
        letters.clear();rasters=0;Typesetter.clear();MteBridge.reset();
    }
    public static boolean owns(GpuTextureView view){return views.contains(view)||TypeAtlas.owns(view);}
    public static GpuSampler sampler(GpuTextureView view){
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR,TypeAtlas.owns(view)&&Detail.MIPS.on());
    }
    private static final class Sheet extends FontTexture {
        final Identifier id;
        Sheet(Identifier id){
            super(id::toString,GlyphRenderTypes.createForColorTexture(id),true);
            this.id=id;
            // Bilinear filtering can sample the gaps left between glyphs by FontTexture.
            try(var clear=new NativeImage(getTexture().getWidth(0),getTexture().getHeight(0),true)){
                clear.fillRect(0,0,clear.getWidth(),clear.getHeight(),0x00ffffff);
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(getTexture(),clear,0,0,0,0);
            }
            sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
    private static BakedGlyph stitch(Letter letter,Mask mask){
        // Search recent pages only. A long chat history must not make new glyphs progressively slower.
        for(int i=pages.size()-1;i>=Math.max(0,pages.size()-4);i--){
            var glyph=pages.get(i).add(letter,mask);
            if(glyph!=null)return glyph;
        }
        var id=Identifier.fromNamespaceAndPath("hyperion","dynamic/glyph_"+pages.size());
        var page=new Sheet(id);
        Minecraft.getInstance().getTextureManager().register(id,page);
        pages.add(page);views.add(page.getTextureView());
        return Objects.requireNonNull(page.add(letter,mask));
    }
    private static void fail(Throwable ex){
        if(!failed)HyperionClient.report(ex);
        failed=true;
    }
    private static Letter measure(int cp){
        Font font=ModernText.face(false);
        if(!font.canDisplay(cp))font=fallback;
        if(!font.canDisplay(cp))return UNSUPPORTED;
        String text=Character.toString(cp);
        float width=(float)font.getStringBounds(text,FRC).getWidth()*Detail.SIZE.get()/36f;
        if(!Float.isFinite(width)||width<0||width>24)return UNSUPPORTED;
        return new Letter(font,cp,width);
    }
    @Override public BakedGlyph getGlyph(int cp){
        if(!failed&&cp>=32&&cp<=Character.MAX_CODE_POINT&&Character.getType(cp)!=Character.PRIVATE_USE
            &&!Character.isISOControl(cp)&&Character.getType(cp)!=Character.FORMAT){
            try{
                Letter ch=letters.get(cp);
                if(ch==null&&letters.size()<32768)ch=letters.computeIfAbsent(cp,GameText::measure);
                if(ch!=null&&ch!=UNSUPPORTED&&(ch.glyph!=null||rasters<MAX_RASTERS||ch.blank))return ch;
            }catch(RuntimeException|LinkageError|java.awt.AWTError ex){fail(ex);}
        }
        return original.getGlyph(cp);
    }
    @Override public BakedGlyph getRandomGlyph(RandomSource random,int width){
        return original.getRandomGlyph(random,width);
    }
    static int cached(){return rasters+TypeAtlas.count();}

    private static final class Letter implements BakedGlyph,GlyphInfo {
        private final Font font;
        private final int code;
        private final float advance;
        private volatile boolean blank;
        private volatile BakedGlyph glyph;
        Letter(Font font,int code,float advance){
            this.font=font;this.code=code;this.advance=advance;
            blank=Character.isSpaceChar(code);
        }
        @Override public GlyphInfo info(){return this;}
        @Override public float getAdvance(){return advance;}
        @Override public float getShadowOffset(){return .65f;}
        @Override public float getBoldOffset(){return .35f;}
        @Override public TextRenderable.Styled createGlyph(float x,float y,int color,int shadow,Style style,float weight,float offset){
            if(blank)return null;
            x=pixel(x,true);y=pixel(y+Detail.BASELINE.get()*.25f,false);
            if(RenderSystem.isOnRenderThread()){
                var glyph=Typesetter.direct(code,style,getAdvance(style.isBold()));
                if(glyph!=null)return glyph.paint(x,y,color,shadow,style,weight,offset);
            }
            // Width probes on worker threads never allocate textures.
            try{
                if(glyph==null){
                    if(!RenderSystem.isOnRenderThread())return null;
                    GlyphVector vector=font.createGlyphVector(FRC,Character.toChars(code));
                    var rect=vector.getPixelBounds(FRC,0,0);
                    if(rect.isEmpty()){blank=true;return null;}
                    glyph=stitch(this,new Mask(vector,rect.x-2,rect.y-2,rect.width+4,rect.height+4));
                    rasters++;
                }
                return glyph.createGlyph(x,y,color,shadow,style,weight,offset);
            }catch(RuntimeException|LinkageError|java.awt.AWTError ex){fail(ex);return null;}
        }
    }

    private record Mask(GlyphVector vector,int left,int top,int width,int height) implements GlyphBitmap {
        @Override public boolean isColored(){return true;}
        @Override public int getPixelWidth(){return width;}
        @Override public int getPixelHeight(){return height;}
        @Override public float getOversample(){return 36f/Detail.SIZE.get();}
        @Override public float getBearingLeft(){return left/getOversample();}
        @Override public float getBearingTop(){return -top/getOversample();}
        @Override public void upload(int x,int y,GpuTexture texture){
            var image=new BufferedImage(width,height,BufferedImage.TYPE_BYTE_GRAY);
            var g=image.createGraphics();
            try{
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                g.setColor(Color.WHITE);
                g.drawGlyphVector(vector,-left,-top);
            }finally{g.dispose();}
            byte[] pixels=((DataBufferByte)image.getRaster().getDataBuffer()).getData();
            try(var mask=new NativeImage(width,height,false)){
                for(int j=0,n=0;j<height;j++)for(int i=0;i<width;i++)
                    mask.setPixelABGR(i,j,0xffffff|(pixels[n++]<<24));
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture,mask,0,0,x,y);
            }
        }
    }
}
