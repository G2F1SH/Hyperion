package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.*;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fc;
import static dev.hyperion.client.Canvas.*;

/** Composite the original PiP texture, keeping map coordinates and marker positions untouched. */
public final class MapFrame {
    private static final int SEGMENTS=24, COUNT=4*(SEGMENTS+1);
    private static final float[] DX=new float[COUNT],DY=new float[COUNT];
    private static boolean circle;
    static {
        for(int i=0;i<COUNT;i++){
            double angle=(i/(SEGMENTS+1)-1+i%(SEGMENTS+1)/(double)SEGMENTS)*Math.PI/2;
            DX[i]=(float)Math.cos(angle);DY[i]=(float)Math.sin(angle);
        }
    }
    private MapFrame(){}
    public static void circle(boolean rounded){circle=rounded;}
    static int drawn;
    public static boolean composite(PictureInPictureRenderState state,GuiRenderState gui,GpuTextureView view){
        if(!XaeroHud.mini()||view==null||!state.getClass().getName().startsWith("xaero.hud.minimap.render.MinimapPipRenderState"))return false;
        int width=state.x1()-state.x0(),height=state.y1()-state.y0();
        float unit=XaeroHud.unit(),half=XaeroHud.size()*.5f-8*unit;
        if(half<6||unit<=0||width<2*half||height<2*half)return false;
        float radius=circle?half:Math.clamp(half*.14f,3f*unit,11f*unit);
        var sample=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        var surface=TextureSetup.singleTexture(view,sample);
        var a=HyperionClient.preferences;
        var map=new Surface(state.pose(),state.scissorArea(),state.bounds(),state.x0()+width*.5f,state.y0()+height*.5f,
            width,height,half,radius,unit,a.hue().rgb,a.enabled("glass"),surface);
        gui.addGlyphToCurrentLayer(map);
        gui.addGlyphToCurrentLayer(new Outline(map));
        drawn++;
        return true;
    }
    private record Surface(Matrix3x2fc pose,ScreenRectangle scissorArea,ScreenRectangle bounds,float x,float y,
            int w,int h,float half,float radius,float unit,int tint,boolean glass,TextureSetup textureSetup) implements GuiElementRenderState {
        @Override public RenderPipeline pipeline(){return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;}
        float vx(int i,float pad){
            return (i/(SEGMENTS+1)<2?1:-1)*(half-radius)+DX[i]*(radius+pad);
        }
        float vy(int i,float pad){
            int quadrant=i/(SEGMENTS+1);
            return (quadrant==0||quadrant==3?-1:1)*(half-radius)+DY[i]*(radius+pad);
        }
        void point(VertexConsumer out,float dx,float dy){
            out.addVertexWith2DPose(pose,x+dx,y+dy).setUv(.5f+dx/w,.5f-dy/h).setColor(-1);
        }
        @Override public void buildVertices(VertexConsumer out){
            for(int i=0;i<COUNT;i++){
                int j=(i+1)%COUNT;
                point(out,vx(i,0),vy(i,0));point(out,0,0);point(out,0,0);point(out,vx(j,0),vy(j,0));
            }
        }
    }
    private record Outline(Surface map) implements GuiElementRenderState {
        @Override public RenderPipeline pipeline(){return RenderPipelines.GUI;}
        @Override public TextureSetup textureSetup(){return TextureSetup.noTexture();}
        @Override public ScreenRectangle scissorArea(){return map.scissorArea;}
        @Override public ScreenRectangle bounds(){return map.bounds;}
        @Override public void buildVertices(VertexConsumer out){
            int accent=blend(map.tint,WHITE,map.glass?.38f:.28f);
            band(out,3.5f,1.85f,0x00101010,0x7e101010);
            band(out,1.85f,.97f,0xf3161616,0xe31b1b1b);
            band(out,.97f,.31f,0xea000000|accent,0xdf000000|accent);
            band(out,.31f,-.42f,0xed151515,0xaa151515);
            band(out,-.42f,-.92f,0x78151515,0x00151515);
        }
        private void band(VertexConsumer out,float outer,float inner,int a,int b){
            for(int i=0;i<COUNT;i++){
                int j=(i+1)%COUNT;
                point(out,i,outer,a);point(out,i,inner,b);point(out,j,inner,b);point(out,j,outer,a);
            }
        }
        private void point(VertexConsumer out,int i,float d,int color){
            float pad=d*map.unit;
            out.addVertexWith2DPose(map.pose,map.x+map.vx(i,pad),map.y+map.vy(i,pad)).setColor(color);
        }
    }
    public static void info(GuiGraphicsExtractor g,Font font,Component label,int x,int y,int color){
        var a=HyperionClient.preferences;
        var c=new Canvas(g,font);
        int width=font.width(label);
        c.translate(x+width*.5f,y+4f);
        try{
            g.pose().scale(.25f);
            float w=width*3.52f+24;
            c.sliced("mapTile",-w/2,-19,w,38,11,0x131313,a.enabled("glass")?.73f:.85f);
            c.sliced("mapEdge",-w/2,-19,w,38,11,a.hue().rgb,.60f);
            g.pose().scale(3.52f);
            g.text(font,label,-width/2,-4,color,false);
        }finally{c.restore();}
    }
}
