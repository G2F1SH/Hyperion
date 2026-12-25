package dev.hyperion.client;

import com.mojang.blaze3d.font.GlyphInfo;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import java.util.*;
import static dev.hyperion.client.Detail.*;

/** Aligned skyline atlas. Each packed rectangle owns all of its mip levels. */
final class TypeAtlas extends AbstractTexture {
    private static final int SIDE=512,UNIT=4;
    private static final List<TypeAtlas> pages=new ArrayList<>();
    private static final Map<Key,Tile> tiles=new HashMap<>();
    // Render-thread staging area. The command encoder copies the supplied bytes synchronously,
    // just as it does for a temporary NativeImage. Reuse this memory across all glyphs and mips.
    private static int[] staging=new int[0];
    private static ByteBuffer bytes;
    private static IntBuffer ints;
    private static final Set<GpuTextureView> views=Collections.newSetFromMap(new IdentityHashMap<>());
    private record Key(Object face,int glyph,int px,boolean bold,boolean italic,boolean emoji,boolean sdf){}
    private final int[] skyline=new int[SIDE/UNIT];
    private final Identifier id;
    private final GlyphRenderTypes renderTypes;
    private final int levels;
    private TypeAtlas(){
        id=Identifier.fromNamespaceAndPath("hyperion","dynamic/modern_"+pages.size());
        levels=MIPS.on()?3:1;
        var device=RenderSystem.getDevice();
        texture=device.createTexture(id::toString,GpuTexture.USAGE_COPY_DST|GpuTexture.USAGE_TEXTURE_BINDING,GpuFormat.RGBA8_UNORM,SIDE,SIDE,1,levels);
        textureView=device.createTextureView(texture);
        sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR,levels>1);
        renderTypes=GlyphRenderTypes.createForColorTexture(id);
        views.add(textureView);
        Minecraft.getInstance().getTextureManager().register(id,this);
    }
    static boolean owns(GpuTextureView v){return views.contains(v);}
    static int count(){return tiles.size();}
    static int pageCount(){return pages.size();}
    static boolean exhausted(){return tiles.size()>=16384||pages.size()>=48;}
    static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(var p:pages)manager.release(p.id);
        pages.clear();views.clear();tiles.clear();
        staging=new int[0];bytes=null;ints=null;
    }
    private int allocate(int w,int h){
        int span=w/UNIT,best=-1,bottom=SIDE+1;
        for(int i=0;i+span<=skyline.length;i++){
            int y=0;
            for(int j=0;j<span;j++)y=Math.max(y,skyline[i+j]);
            if(y+h<=SIDE&&y<bottom){best=i;bottom=y;if(y==0)break;}
        }
        if(best<0)return -1;
        Arrays.fill(skyline,best,best+span,bottom+h);
        return bottom*SIDE+best*UNIT;
    }
    record Tile(TypeAtlas page,int x,int y,int w,int h,int left,int top,float px,boolean color){
        void blit(net.minecraft.client.gui.GuiGraphicsExtractor g,int tint){
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,page.id,0,0,
                    (float)x,(float)y,w,h,SIDE,SIDE,tint);
        }
        BakedSheetGlyph bake(GlyphInfo info,float em){
            float f=em/px;
            return new BakedSheetGlyph(info,page.renderTypes,page.textureView,(x+.01f)/SIDE,(x+w-.01f)/SIDE,
                (y+.01f)/SIDE,(y+h-.01f)/SIDE,left*f,(left+w)*f,7+top*f,7+(top+h)*f);
        }
    }
    static Tile get(NativeType.Face face,int glyph,int px,boolean bold,boolean italic,boolean emoji){
        return lookup(new Key(face,glyph,px,bold,italic,emoji,SDF.on()&&!emoji));
    }
    static Tile get(EngineFace face,int glyph,int px){
        return lookup(new Key(face,glyph,px,false,false,false,false));
    }
    private static Tile lookup(Key key){
        var found=tiles.get(key);
        if(found!=null||tiles.containsKey(key))return found;
        if(!RenderSystem.isOnRenderThread()||tiles.size()>=16384)return null;
        var data=key.face instanceof NativeType.Face ft
            ?ft.render(key.glyph,key.px,key.bold,key.italic,key.emoji,key.sdf)
            :((EngineFace)key.face).raster(key.glyph,key.px);
        if(data==null){tiles.put(key,null);return null;}
        int w=(data.w()+11)&~3,h=(data.h()+11)&~3;
        if(w>SIDE||h>SIDE)return null;
        int slot=-1;
        TypeAtlas page=null;
        for(int i=pages.size()-1;i>=Math.max(0,pages.size()-4);i--){
            page=pages.get(i);slot=page.allocate(w,h);
            if(slot>=0)break;
        }
        if(slot<0){
            if(pages.size()>=48)return null;
            page=new TypeAtlas();pages.add(page);slot=page.allocate(w,h);
        }
        int x=slot%SIDE,y=slot/SIDE;
        page.upload(data,x,y,w,h);
        Tile tile=new Tile(page,x+2,y+2,data.w()+4,data.h()+4,data.left()-2,data.top()-2,key.px,data.color());
        tiles.put(key,tile);
        return tile;
    }
    private void upload(NativeType.Raster r,int x,int y,int w,int h){
        int area=w*h;
        if(staging.length<area){
            int size=Math.max(4096,Integer.highestOneBit(area-1)<<1);
            staging=new int[size];
            bytes=ByteBuffer.allocateDirect(size*4).order(ByteOrder.nativeOrder());
            ints=bytes.asIntBuffer();
        }
        int[] pixels=staging;
        Arrays.fill(pixels,0,area,0x00ffffff);
        boolean smooth=AA.on();
        for(int j=0;j<r.h();j++){
            int dst=(j+4)*w+4,src=j*r.w();
            if(!r.color()&&!r.sdf()&&smooth){
                System.arraycopy(r.argb(),src,pixels,dst,r.w());
                continue;
            }
            for(int i=0;i<r.w();i++){
                int pixel=r.argb()[src+i];
                if(r.color()){
                    pixel=(pixel&0xff00ff00)|((pixel&0xff)<<16)|((pixel>>>16)&0xff);
                }else{
                    int a=pixel>>>24;
                    if(r.sdf())a=Math.clamp(Math.round(127.5f+(a-128)*15.94f),0,255);
                    if(!smooth)a=a>=128?255:0;
                    pixel=0x00ffffff|(a<<24);
                }
                pixels[dst+i]=pixel;
            }
        }
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        for(int level=0;level<levels;level++){
            ints.clear().put(pixels,0,w*h);
            bytes.clear().limit(w*h*4);
            encoder.writeToTexture(texture,bytes,level,0,x>>level,y>>level,w,h);
            if(level==levels-1)break;
            int dest=0;
            for(int j=0;j<h/2;j++)for(int i=0;i<w/2;i++){
                int index=j*2*w+i*2;
                if(!r.color()){
                    int alpha=(pixels[index]>>>24)+(pixels[index+1]>>>24)
                            +(pixels[index+w]>>>24)+(pixels[index+w+1]>>>24);
                    pixels[dest++]=0x00ffffff|((alpha+2)/4<<24);
                }else{
                    int red=0,green=0,blue=0,alpha=0;
                    for(int k=0;k<4;k++){
                        int color=pixels[index+(k&1)+(k>>1)*w],a=color>>>24;
                        red+=(color&255)*a;green+=(color>>8&255)*a;blue+=(color>>16&255)*a;alpha+=a;
                    }
                    pixels[dest++]=alpha==0?0xffffff:((alpha+2)/4<<24)|(blue/alpha<<16)|(green/alpha<<8)|red/alpha;
                }
            }
            w/=2;h/=2;
        }
    }
}
