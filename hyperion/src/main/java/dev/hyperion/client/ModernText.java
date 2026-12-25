package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.*;
import java.text.AttributedString;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.nio.ByteBuffer;
import dev.hyperion.vendor.icyllis.modernui.mc.text.TextLayout;
import dev.hyperion.vendor.icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.network.chat.Style;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Shaped text runs shared by the UI and HUD. All atlas operations run on the client thread. */
final class ModernText {
    private static final FontRenderContext FRC=new FontRenderContext(null,true,true);
    private static final int SIZE=1024, LIMIT=4;
    private static final int EM=36;
    private static final Font[] faces=new Font[2], fallback=new Font[2], builtin=new Font[2];
    private static final Style BOLD=Style.EMPTY.withBold(true);
    private static final class Runs extends LinkedHashMap<String,Run> {
        final int limit;
        private final String[] names=new String[128];
        private final Run[] recent=new Run[128];
        Runs(int limit){super(128,.75f,true);this.limit=limit;}
        private int index(String s){int h=s.hashCode();return (h^(h>>>16))&127;}
        Run lookup(String text){
            int slot=index(text);
            if(text.equals(names[slot]))return recent[slot];
            Run run=get(text);
            if(run!=null){names[slot]=text;recent[slot]=run;}
            return run;
        }
        protected boolean removeEldestEntry(Map.Entry<String,Run> e){
            if(size()<=limit)return false;
            int slot=index(e.getKey());
            if(recent[slot]==e.getValue()){names[slot]=null;recent[slot]=null;}
            return true;
        }
        @Override public void clear(){
            super.clear();Arrays.fill(names,null);Arrays.fill(recent,null);
        }
    }
    private static final Runs regular=new Runs(1152), strong=new Runs(640);
    private static final ArrayList<Page> pages=new ArrayList<>();
    private static boolean failed;
    private static long frame,uploaded,fullPageBytes;
    private static ByteBuffer scratch;
    private static final class Run {
        final TextLayout layout;
        final java.awt.font.TextLayout fallback;
        final float advance;
        final Tile[] tiles;
        Run(TextLayout layout,float em){
            this.layout=layout;fallback=null;
            advance=layout.getTotalAdvance()/em;
            tiles=layout.prototype()==null&&!layout.hasColorEmoji()?new Tile[3]:null;
        }
        Run(java.awt.font.TextLayout legacy){
            layout=null;fallback=legacy;
            advance=legacy.getAdvance()/EM;
            tiles=new Tile[3];
        }
    }
    private record Tile(Page page,int generation,int x,int y,int w,int h,int dx,int dy){}
    private static class Sheet extends DynamicTexture {
        Sheet(){
            super("Hyperion text",SIZE,SIZE,true);
            sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
    private static final class Page {
        final Identifier id;
        final Sheet texture=new Sheet();
        int x=1,y=1,line,generation;
        long used;
        int minX=SIZE,minY=SIZE,maxX,maxY;
        void uploadDirty(){
            if(maxY==0)return;
            int w=maxX-minX,h=maxY-minY,bytes=w*h*4;
            fullPageBytes+=SIZE*SIZE*4L;
            if(bytes>=SIZE*SIZE*2){
                texture.upload();
                uploaded+=SIZE*SIZE*4L;
            }else{
                if(scratch==null||scratch.capacity()<bytes)
                    scratch=ByteBuffer.allocateDirect(Math.max(65536,Integer.highestOneBit(bytes-1)<<1));
                scratch.clear().limit(bytes);
                var src=texture.getPixels().getPixelBytes();
                for(int row=0;row<h;row++)
                    scratch.put(row*w*4,src,((minY+row)*SIZE+minX)*4,w*4);
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(
                        texture.getTexture(),scratch,0,0,minX,minY,w,h);
                uploaded+=bytes;
            }
            minX=minY=SIZE;maxX=maxY=0;
        }
        Page(int number){
            id=Identifier.fromNamespaceAndPath("hyperion","dynamic/text_"+number);
            Minecraft.getInstance().getTextureManager().register(id,texture);
        }
        boolean fits(int w,int h){
            int top=x+w+1>SIZE?y+line+2:y;
            return top+h+1<=SIZE;
        }
        void clear(){
            generation++;
            x=y=1;line=0;
            texture.getPixels().fillRect(0,0,SIZE,SIZE,0);
        }
        Tile put(BufferedImage image,int dx,int dy){
            int w=image.getWidth(),h=image.getHeight();
            if(x+w+1>SIZE){x=1;y+=line+2;line=0;}
            byte[] mask=((DataBufferByte)image.getRaster().getDataBuffer()).getData();
            var dst=texture.getPixels();
            for(int j=0,n=0;j<h;j++)for(int i=0;i<w;i++)
                dst.setPixelABGR(x+i,y+j,0xffffff|(mask[n++]<<24));
            var tile=new Tile(this,generation,x,y,w,h,dx,dy);
            // Upload the transparent gutter too, including the first time a recycled page is used.
            minX=Math.min(minX,x-1);maxX=Math.max(maxX,x+w+1);
            minY=Math.min(minY,y-1);maxY=Math.max(maxY,y+h+1);
            x+=w+2;line=Math.max(line,h);used=frame;
            return tile;
        }
    }
    static synchronized void reset(){
        regular.clear();strong.clear();Arrays.fill(faces,null);Arrays.fill(fallback,null);
        SlotDigits.invalidate();
        failed=false;
    }
    static boolean active(){
        return !failed&&HyperionClient.preferences!=null&&HyperionClient.preferences.enabled("modern_text");
    }
    static void beginFrame(){frame++;}
    static void flush(){
        for(int i=0;i<pages.size();++i)pages.get(i).uploadDirty();
    }
    static long uploadedBytes(){return uploaded;}
    static long equivalentFullBytes(){return fullPageBytes;}
    static void close(){
        reset();
        var manager=Minecraft.getInstance().getTextureManager();
        for(var page:pages)manager.release(page.id);
        pages.clear();
        scratch=null;
    }
    static void disable(Throwable t){
        if(!failed)HyperionClient.report(t);
        failed=true;
    }
    static synchronized Font bundled(boolean bold){
        int i=bold?1:0;
        if(builtin[i]!=null)return builtin[i];
        String name=bold?"semibold":"book";
        try(var in=ModernText.class.getResourceAsStream("/assets/hyperion/ui/"+name+".ttf")){
            var ft=Font.createFont(Font.TRUETYPE_FONT,Objects.requireNonNull(in)).deriveFont((float)EM);
            return builtin[i]=ft.deriveFont(Map.of(TextAttribute.KERNING,TextAttribute.KERNING_ON,
                TextAttribute.LIGATURES,TextAttribute.LIGATURES_ON));
        }catch(Exception ex){throw new IllegalStateException("Hyperion typeface",ex);}
    }
    static synchronized Font face(boolean bold){
        int i=bold?1:0;
        if(faces[i]!=null)return faces[i];
        var ft=FontLibrary.current();
        fallback[i]=new Font(Font.DIALOG,bold?Font.BOLD:Font.PLAIN,EM);
        return faces[i]=ft==null?bundled(bold):ft.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)EM)
                .deriveFont(Map.of(TextAttribute.KERNING,TextAttribute.KERNING_ON,
                        TextAttribute.LIGATURES,TextAttribute.LIGATURES_ON));
    }
    private static Run legacy(String text,boolean bold){
        Font font=face(bold);
        java.awt.font.TextLayout layout;
        int index=font.canDisplayUpTo(text);
        if(index<0)layout=new java.awt.font.TextLayout(text,font,FRC);
        else{
            AttributedString s=new AttributedString(text);
            s.addAttribute(TextAttribute.FONT,font);
            for(int i=index;i<text.length();){
                int cp=text.codePointAt(i),end=i+Character.charCount(cp);
                if(!font.canDisplay(cp))s.addAttribute(TextAttribute.FONT,fallback[bold?1:0],i,end);
                i=end;
            }
            layout=new java.awt.font.TextLayout(s.getIterator(),FRC);
        }
        return new Run(layout);
    }
    private static Run create(String text,boolean bold){
        if(MteBridge.available())try{
            var engine=MteBridge.engine();
            return new Run(engine.label(text,bold?BOLD:Style.EMPTY,false),engine.baseSize());
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){MteBridge.report(e);}
        return legacy(text,bold);
    }
    private static Run layout(String text,boolean bold){
        var cache=bold?strong:regular;
        var found=cache.lookup(text);
        if(found!=null)return found;
        Run run=create(text,bold);
        if(text.length()<=1024 && (run.layout==null||run.layout.prototype()==null))cache.put(text,run);
        return run;
    }
    private static Page allocate(int w,int h){
        if(w+2>SIZE||h+2>SIZE)return null;
        for(var p:pages)if(p.fits(w,h))return p;
        if(pages.size()<LIMIT){
            Page p=new Page(pages.size());
            pages.add(p);return p;
        }
        Page oldest=pages.stream().min(Comparator.comparingLong(p->p.used)).orElseThrow();
        if(oldest.used==frame)return null;
        oldest.clear();return oldest;
    }
    private static Tile bake(Run run,int resolution){
        double factor=resolution/(double)EM;
        java.awt.geom.Rectangle2D r;
        GlyphVector[] vectors=null;
        if(run.layout==null)r=run.fallback.getBounds();
        else{
            var layout=run.layout;
            int[] ids=layout.getGlyphs();
            float[] positions=layout.getPositions();
            float ratio=resolution/(float)MteBridge.engine().baseSize();
            Rectangle bounds=null;
            int count=1;
            for(int i=1;i<ids.length;i++)if(layout.getFont(i)!=layout.getFont(i-1))count++;
            vectors=new GlyphVector[count];
            int group=0;
            var point=new Point2D.Float();
            for(int i=0;i<ids.length;){
                var font=(EngineFace)layout.getFont(i);
                int end=i+1;
                while(end<ids.length&&layout.getFont(end)==font)end++;
                int[] glyphs=(i==0&&end==ids.length)?ids:Arrays.copyOfRange(ids,i,end);
                var vector=font.chooseFont(resolution).createGlyphVector(FRC,glyphs);
                for(int k=i;k<end;k++){
                    point.setLocation(positions[2*k]*ratio,positions[2*k+1]*ratio);
                    vector.setGlyphPosition(k-i,point);
                }
                var span=vector.getPixelBounds(FRC,0,0);
                if(bounds==null)bounds=span;else if(!span.isEmpty())bounds.add(span);
                vectors[group++]=vector;
                i=end;
            }
            if(bounds==null)return null;
            r=bounds;
            factor=1;
        }
        int left=(int)Math.floor(r.getMinX()*factor)-2,top=(int)Math.floor(r.getMinY()*factor)-2;
        int w=(int)Math.ceil(r.getMaxX()*factor)-left+2,h=(int)Math.ceil(r.getMaxY()*factor)-top+2;
        var page=allocate(w,h);
        if(page==null)return null;
        var image=new BufferedImage(w,h,BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g=image.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(Color.WHITE);g.translate(-left,-top);g.scale(factor,factor);
            if(vectors==null)run.fallback.draw(g,0,0);
            else for(var vector:vectors)g.drawGlyphVector(vector,0,0);
        }finally{g.dispose();}
        return page.put(image,left,top);
    }
    static float width(String s,float size,boolean bold){
        if(s.isEmpty())return 0;
        boolean render=RenderSystem.isOnRenderThread();
        var cache=bold?strong:regular;
        var run=render?cache.lookup(s):null;
        if(run!=null)return run.advance*size;
        if(MteBridge.available())try{
            var engine=MteBridge.engine();
            var value=engine.label(s,bold?BOLD:Style.EMPTY,true);
            if(render && s.length()<=1024 && matches(value.getTextBuf(),s))
                cache.put(s,new Run(value,engine.baseSize()));
            return value.getTotalAdvance()/engine.baseSize()*size;
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){MteBridge.report(e);}
        return (render?layout(s,bold):legacy(s,bold)).advance*size;
    }
    private static boolean matches(char[] data,String text){
        if(data.length!=text.length())return false;
        for(int i=0;i<data.length;i++)if(data[i]!=text.charAt(i))return false;
        return true;
    }

    /** Reuse already-baked digits and colour glyphs. No per-value raster or sheet upload. */
    private static boolean drawGlyphs(GuiGraphicsExtractor g,TextLayout value,float x,float y,
                                      float size,int resolution,int tint){
        net.minecraft.client.gui.font.glyphs.BakedGlyph[] prepared;
        try{prepared=MteBridge.bake(value,resolution);}
        catch(TextLayoutEngine.UnsupportedRun unsupported){return false;}
        var mat=g.pose();
        float k=size/resolution;
        float unit=resolution/(float)MteBridge.engine().baseSize();
        var offsets=value.getPositions();
        mat.pushMatrix();
        try{
            mat.translate(x,y+size*.375f).scale(k);
            float lastX=0,lastY=0;
            for(int i=0;i<prepared.length;++i){
                var t=((Typesetter.Letter)prepared[i]).tile;
                if(t==null)continue;
                float px=offsets[i*2]*unit+t.left(),py=offsets[i*2+1]*unit+t.top();
                mat.translate(px-lastX,py-lastY);
                lastX=px;lastY=py;
                t.blit(g,t.color()?tint|0xffffff:tint);
            }
        }finally{mat.popMatrix();}
        return true;
    }
    static float draw(GuiGraphicsExtractor g,String s,float x,float y,float size,boolean bold,int tint){
        if(s.isEmpty())return x;
        var run=layout(s,bold);
        float advance=run.advance*size;
        if(s.isBlank())return x+advance;
        var pose=g.pose();
        float px=Math.abs(pose.m00())*Minecraft.getInstance().getWindow().getGuiScale()*size;
        int level=px<21?0:px<34?1:2;
        int resolution=level==0?24:level==1?36:54;
        if(run.layout!=null&&(run.tiles==null||run.advance*resolution>SIZE-12)){
            if(drawGlyphs(g,run.layout,x,y,size,resolution,tint))return x+advance;
            if(run.tiles==null)run=legacy(s,bold);
        }
        Tile t=run.tiles[level];
        if(t==null||t.generation!=t.page.generation){
            t=bake(run,resolution);
            if(t==null&&run.layout!=null&&drawGlyphs(g,run.layout,x,y,size,resolution,tint))return x+advance;
            if(t==null&&s.codePointCount(0,s.length())>1&&run.advance*resolution>SIZE-12){
                int split=s.offsetByCodePoints(0,s.codePointCount(0,s.length())/2);
                float mid=draw(g,s.substring(0,split),x,y,size,bold,tint);
                return draw(g,s.substring(split),mid,y,size,bold,tint);
            }
            if(t==null)return Float.NaN;
            run.tiles[level]=t;
        }
        t.page.used=frame;
        float k=size/resolution;
        pose.pushMatrix();
        try{
            pose.translate(x+t.dx*k,y+size*.375f+t.dy*k).scale(k);
            g.blit(RenderPipelines.GUI_TEXTURED,t.page.id,0,0,(float)t.x,(float)t.y,t.w,t.h,SIZE,SIZE,tint);
        }finally{pose.popMatrix();}
        return x+advance;
    }
}
