package dev.hyperion.client;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Device-independent interface. The Minecraft batch renderer owns the textures.
 * Geometry is expressed in design pixels, then transformed once into GUI space.
 * All coordinates, including text and the slider thumb, support subpixel motion.
 */
final class Canvas {
    static final int WHITE=0xffffff;
    static final int BODY=0xfafaf9;
    static final int SUB=0xbebebe;
    static final int MINT=0x69e2bc;
    static final int WARM=0xffaba4;
    private static final String MOD="hyperion";
    private static final int ATLAS=2048;
    private record Region(Identifier id,int u,int v,int w,int h,float advance,int pageHeight) {}
    private static final Map<String,Region> sprites=new HashMap<>();
    private static final Region[][] glyph=new Region[2][65536];
    static final Identifier BASE=Identifier.fromNamespaceAndPath(MOD,"textures/panel.png");
    static final Identifier GLAZE=Identifier.fromNamespaceAndPath(MOD,"textures/glaze.png");
    private static final Identifier WORDMARK=Identifier.fromNamespaceAndPath(MOD,"textures/wordmark.png");
    private static final Identifier VOX_LOGO=Identifier.fromNamespaceAndPath(MOD,"textures/voxlumen.png");
    void wordmark(float x,float y,float width){
        var pose=g.pose();
        pose.pushMatrix();
        try{
            pose.translate(x,y).scale(width/1050f);
            g.blit(GuiDraw.TEXTURED,WORDMARK,0,0,0f,0f,1050,216,1050,216,argb(WHITE,1));
        }finally{pose.popMatrix();}
    }
    static final List<Identifier> pages=new ArrayList<>();
    static {
        try(var raw=Canvas.class.getResourceAsStream("/assets/"+MOD+"/ui/atlas.txt");
            var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(raw),StandardCharsets.UTF_8))){
            for(String line;(line=r.readLine())!=null;){
                String[] c=line.split(" ");
                int page=Integer.parseInt(c[1]);
                while(pages.size()<=page)pages.add(Identifier.fromNamespaceAndPath(MOD,"textures/ui"+pages.size()+".png"));
                Region a=new Region(pages.get(page),Integer.parseInt(c[2]),Integer.parseInt(c[3]),
                    Integer.parseInt(c[4]),Integer.parseInt(c[5]),Integer.parseInt(c[6])/200f,Integer.parseInt(c[7]));
                if(c[0].matches("[bm][0-9]+"))
                    glyph[c[0].startsWith("b")?1:0][Integer.parseInt(c[0].substring(1))]=a;
                else sprites.put(c[0],a);
            }
        } catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    final GuiGraphicsExtractor g;
    final Font fallback;
    float alpha=1;
    Canvas(GuiGraphicsExtractor graphics,Font fallback){
        this.g=graphics;
        this.fallback=fallback;
    }
    static float clamp(float x){return Math.clamp(x,0f,1f);}
    static int blend(int a,int b,float f){
        float v=clamp(f);
        int r=Math.round((a>>16&255)*(1-v)+(b>>16&255)*v);
        int g=Math.round((a>>8&255)*(1-v)+(b>>8&255)*v);
        int k=Math.round((a&255)*(1-v)+(b&255)*v);
        return (r<<16)|(g<<8)|k;
    }
    private int argb(int rgb,float opacity){
        return (rgb&0xffffff)|(Math.round(255*clamp(opacity*alpha))<<24);
    }
    void panel(Identifier texture,float opacity){
        if(opacity*alpha>.001f)g.blit(GuiDraw.TEXTURED,texture,0,0,0f,0f,
            1000,596,2000,1192,2000,1192,argb(WHITE,opacity));
    }
    void draw(String name,float x,float y,float w,float h){
        draw(name,x,y,w,h,WHITE,1);
    }
    void draw(String name,float x,float y,float w,float h,int color,float opacity){
        if(opacity*alpha<=.001f ||w<=0 ||h<=0)return;
        var r=sprites.get(name);
        if(r!=null)quad(r,x,y,w,h,argb(color,opacity));
    }
    private void quad(Region r,float x,float y,float w,float h,int tint){
        quad(r,x,y,w,h,tint,0,0,r.w,r.h);
    }
    private void quad(Region r,float x,float y,float w,float h,int tint,int u,int v,int sw,int sh){
        var mat=g.pose();
        mat.pushMatrix();
        mat.translate(x,y);
        mat.scale(w/sw,h/sh);
        g.blit(GuiDraw.TEXTURED,r.id,0,0,(float)(r.u+u),(float)(r.v+v),sw,sh,ATLAS,r.pageHeight,tint);
        mat.popMatrix();
    }
    /** Keep 2x atlas corners round and outline thickness constant as the box resizes. */
    void sliced(String name,float x,float y,float w,float h,int edge,int color,float opacity){
        Region r=sprites.get(name);
        if(r==null||w<=0||h<=0||opacity*alpha<=.001f)return;
        int tint=argb(color,opacity),s=edge*2;
        float d=Math.min(edge,Math.min(w,h)*.5f);
        boolean sameHeight=h*2==r.h&&d==edge;
        for(int row=0;row<(sameHeight?1:3);row++){
            int v=row==0?0:row==1?s:r.h-s,sh=sameHeight?r.h:row==1?r.h-2*s:s;
            float top=y+(row==0?0:row==1?d:h-d),dh=sameHeight?h:row==1?h-2*d:d;
            if(dh<=0)continue;
            quad(r,x,top,d,dh,tint,0,v,s,sh);
            if(w>2*d)quad(r,x+d,top,w-2*d,dh,tint,s,v,r.w-2*s,sh);
            quad(r,x+w-d,top,d,dh,tint,r.w-s,v,s,sh);
        }
    }
    void icon(String name,float x,float y,float sz,int color){icon(name,x,y,sz,color,1);}
    void icon(String name,float x,float y,float sz,int color,float opacity){
        if(Catalog.VOX.equals(name)){
            translate(x-sz/2,y-sz/2);
            g.pose().scale(sz/128);
            g.blit(GuiDraw.TEXTURED,VOX_LOGO,0,0,0f,0f,128,128,128,128,argb(WHITE,opacity));
            restore();
            return;
        }
        draw(name,x-sz/2,y-sz/2,sz,sz,color,opacity);
    }
    void save(float centerX,float centerY,float scale){
        var m=g.pose();
        m.pushMatrix();
        m.translate(centerX,centerY).scale(scale).translate(-centerX,-centerY);
    }
    void translate(float x,float y){
        g.pose().pushMatrix();
        g.pose().translate(x,y);
    }
    void restore(){g.pose().popMatrix();}
    void clip(int left,int top,int right,int bottom){g.enableScissor(left,top,right,bottom);}
    void unclip(){g.disableScissor();}
    void line(float x,float y,float w,float h,int rgb,float opacity){
        if(w<=0||h<=0||opacity*alpha<.002f)return;
        var m=g.pose();
        m.pushMatrix();
        m.translate(x,y).scale(w,h);
        g.fill(0,0,1,1,argb(rgb,opacity));
        m.popMatrix();
    }
    void rail(float x,float y,float width,float height,int rgb,float opacity){
        if(width<=0 || height<=0)return;
        float d=Math.min(width,height);
        draw("rail",x,y,d,height,rgb,opacity);
        if(width>d){
            line(x+d*.5f,y,width-d,height,rgb,opacity);
            draw("rail",x+width-d,y,d,height,rgb,opacity);
        }
    }
    void verticalRail(float x,float y,float w,float h,int color,float opacity){
        Region r=sprites.get("bar");
        if(r==null||w<=0||h<=0||opacity*alpha<=.001f)return;
        int tint=argb(color,opacity),cap=r.w/2;
        float d=Math.min(h,w)/2;
        quad(r,x,y,w,d,tint,0,0,r.w,cap);
        if(h>2*d)quad(r,x,y+d,w,h-2*d,tint,0,r.h/2,r.w,1);
        quad(r,x,y+h-d,w,d,tint,0,r.h-cap,r.w,cap);
    }
    private float advance(int cp,float sz,boolean bold){
        if(ModernText.active())return width(Character.toString(cp),sz,bold);
        var r=cp<65536?glyph[bold?1:0][cp]:null;
        if(r!=null)return r.advance*sz/18f;
        return fallback.width(Character.toString(cp))*sz/9f;
    }
    float width(String s,float sz,boolean bold){
        if(ModernText.active())try{return ModernText.width(s,sz,bold);}
        catch(RuntimeException|LinkageError|java.awt.AWTError e){ModernText.disable(e);}
        float w=0;
        for(int i=0;i<s.length();){
            int cp=s.codePointAt(i);i+=Character.charCount(cp);
            w+=advance(cp,sz,bold);
        }
        return w;
    }
    float text(String s,float x,float y,float size,boolean bold,int color){
        return text(s,x,y,size,bold,color,1);
    }
    float text(String s,float x,float y,float size,boolean bold,int color,float opacity){
        if(alpha*opacity<=.001f)return x;
        int tint=argb(color,opacity);
        if(ModernText.active())try{
            float end=ModernText.draw(g,s,x,y,size,bold,tint);
            if(Float.isFinite(end))return end;
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){ModernText.disable(e);}
        float k=size/18f;
        for(int i=0;i<s.length();){
            int cp=s.codePointAt(i);i+=Character.charCount(cp);
            var r=cp<65536?glyph[bold?1:0][cp]:null;
            if(r!=null){
                if(cp!=' ')quad(r,x-2*k,y-12*k,24*k,25*k,tint);
                x+=r.advance*k;
            }else{
                var mat=g.pose();
                String unit=Character.toString(cp);
                mat.pushMatrix();
                mat.translate(x,y-size*.43f).scale(size/9f);
                g.text(fallback,unit,0,0,tint,false);
                mat.popMatrix();
                x+=fallback.width(unit)*size/9f;
            }
        }
        return x;
    }
    void center(String s,float x,float y,float size,boolean bold,int color){
        text(s,x-width(s,size,bold)/2f,y,size,bold,color);
    }
    void right(String s,float x,float y,float size,boolean bold,int color){
        text(s,x-width(s,size,bold),y,size,bold,color);
    }
    float fitSize(String s,float size,boolean bold,float available){
        float natural=width(s,size,bold);
        return natural>available?Math.max(size*.76f,size*available/natural):size;
    }
    void bounded(String s,float x,float y,float size,boolean bold,int color,float available){
        float scaled=fitSize(s,size,bold,available);
        text(fit(s,scaled,bold,available),x,y,scaled,bold,color);
    }
    void centered(String s,float x,float y,float size,boolean bold,int color,float available){
        float scaled=fitSize(s,size,bold,available);
        center(fit(s,scaled,bold,available),x,y,scaled,bold,color);
    }
    void description(String s,float x,float y,int available,int color){
        if(width(s,16,false)<=available){text(s,x,y,16,false,color);return;}
        var lines=wrap(s,available,2,15);
        for(int i=0;i<lines.size();i++)text(lines.get(i),x,y+(i-(lines.size()-1)/2f)*20,15,false,color);
    }
    String fit(String s,float size,boolean bold,float maxWidth){
        if(width(s,size,bold)<=maxWidth+.01f)return s;
        var chars=com.ibm.icu.text.BreakIterator.getCharacterInstance(Locale.ROOT);
        chars.setText(s);
        int end=0;
        for(int p=chars.next();p!=com.ibm.icu.text.BreakIterator.DONE;p=chars.next()){
            if(width(s.substring(0,p)+"…",size,bold)>maxWidth)break;
            end=p;
        }
        return s.substring(0,end).stripTrailing()+"…";
    }
    List<String> wrap(String s,int maxWidth,int maxLines,int size){
        var lines=new ArrayList<String>();
        var breaks=com.ibm.icu.text.BreakIterator.getLineInstance(Locale.ROOT);
        var chars=com.ibm.icu.text.BreakIterator.getCharacterInstance(Locale.ROOT);
        breaks.setText(s);chars.setText(s);
        int start=0;
        while(start<s.length()&&lines.size()<maxLines){
            if(lines.size()==maxLines-1){lines.add(fit(s.substring(start).replace('\n',' '),size,false,maxWidth));break;}
            int next=start;
            for(int p=breaks.following(start);p!=com.ibm.icu.text.BreakIterator.DONE;p=breaks.next()){
                if(width(s.substring(start,p).stripTrailing(),size,false)>maxWidth)break;
                next=p;
                if(s.charAt(p-1)=='\n')break;
            }
            if(next==start)for(int p=chars.following(start);p!=com.ibm.icu.text.BreakIterator.DONE;p=chars.next()){
                if(next>start&&width(s.substring(start,p),size,false)>maxWidth)break;
                next=p;
            }
            if(next<=start)break;
            lines.add(s.substring(start,next).stripTrailing());start=next;
        }
        return lines.isEmpty()?List.of(" "):lines;
    }
}
