package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import static dev.hyperion.client.Detail.*;
import java.util.*;

/** Supersampled rounded rectangle with a continuous border and a soft distance falloff. */
final class TipSkin {
    private record Shape(int w,int h,int corner,int shade,int opacity,int top,int bottom,int start,int end,int stroke,int scale){}
    private static final class Texture extends DynamicTexture {
        Texture(int w,int h){
            super("Hyperion tooltip",w,h,true);
            sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
    private static final LinkedHashMap<Shape,Identifier> cache=new LinkedHashMap<>(12,.75f,true);
    private static int sequence;
    static void paint(GuiGraphicsExtractor g,GuiRenderState state,int x,int y,int width,int height,int tint){
        int shade=SHADOW.get(),pad=shade+1;
        int start=EDGE_TOP.get(),end=EDGE_BOTTOM.get();
        if(RARITY.on()&&tint>0&&tint!=0xffffff){
            start=Canvas.blend(tint,0xffffff,.17f);
            end=Canvas.blend(tint,TIP_BOTTOM.get(),.68f);
        }
        int scale=Math.min(3,Math.max(1,1440/Math.max(width+pad*2,height+pad*2)));
        // The rim has a separate motion switch. The panel animation preference only controls the panel.
        float thickness=strokeWidth();
        var outline=thickness>0?TipRim.make(g,x,y,width,height,CORNER.get(),start,end,
                FLOW.on()?PERIOD.get():0,thickness):null;
        boolean baked=outline==null&&thickness>0;
        Shape key=new Shape(width,height,CORNER.get(),shade,STRENGTH.get(),TIP_TOP.get(),TIP_BOTTOM.get(),
                baked?start:0,baked?end:0,baked?STROKE.get():0,scale);
        Identifier id=cache.get(key);
        int w=(width+pad*2)*scale,h=(height+pad*2)*scale;
        if(id==null){
            var manager=Minecraft.getInstance().getTextureManager();
            if(cache.size()>=8)manager.release(cache.pollFirstEntry().getValue());
            id=Identifier.fromNamespaceAndPath("hyperion","dynamic/tooltip_"+(++sequence));
            var sheet=new Texture(w,h);
            var dst=sheet.getPixels().getPixelBytes().order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();
            float radius=Math.min(key.corner,Math.min(width,height)*.5f);
            float ax=width*.5f-radius,ay=height*.5f-radius;
            int margin=Math.min((w+1)/2,(int)Math.ceil((pad+Math.max(radius,baked?thickness:0)+1)*scale));
            int[] scanline=new int[w];
            for(int j=0;j<h;j++){
                float v=((j+.5f)/scale-pad)/height;
                int fill=Canvas.blend(key.top,key.bottom,v),stroke=Canvas.blend(start,end,v);
                float ry=Math.abs((j+.5f-h*.5f)/scale)-ay;
                // Distance varies only in the two end caps. Reflect one cap and bulk-copy the span.
                for(int i=0;i<margin;i++){
                    float rx=Math.abs((i+.5f-w*.5f)/scale)-ax;
                    float d=(float)Math.hypot(Math.max(0,rx),Math.max(0,ry))+Math.min(0,Math.max(rx,ry))-radius;
                    float mask=Canvas.clamp(.5f-d*scale);
                    float shadow=shade==0?0:Canvas.clamp(1-d/shade);
                    int color=baked?Canvas.blend(fill,stroke,Canvas.clamp(.5f+(d+thickness)*scale)):fill;
                    int alpha=Math.round(247*mask+255*shadow*shadow*(1-mask)*key.opacity*.01f);
                    scanline[i]=scanline[w-1-i]=net.minecraft.util.ARGB.toABGR((alpha<<24)|Canvas.blend(0,color,mask));
                }
                if(w>2*margin)Arrays.fill(scanline,margin,w-margin,scanline[margin-1]);
                dst.put(scanline);
            }
            sheet.upload();manager.register(id,sheet);
            cache.put(key,id);
        }
        g.pose().pushMatrix();
        try{
            g.pose().translate(x-pad,y-pad).scale(1f/scale);
            g.blit(RenderPipelines.GUI_TEXTURED,id,0,0,0f,0f,w,h,w,h,-1);
        }finally{g.pose().popMatrix();}
        if(outline!=null)state.addGuiElement(outline);
    }
    private TipSkin(){}
}
