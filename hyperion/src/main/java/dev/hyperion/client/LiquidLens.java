package dev.hyperion.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import static dev.hyperion.client.PanelScreen.*;

/** A short curved optical profile mapped onto the live colour buffer. */
final class LiquidLens implements AutoCloseable {
    private TextureTarget surface;
    private boolean unavailable;
    private static final int STEPS=24, N=4*(STEPS+1);
    private static final float R=22;
    private static final float[] nx=new float[N],ny=new float[N];
    private static final float[] inset={1.15f,2.25f,3,5,8,12,17,21};
    private static final float[] shift={29,26,20,13,7,3.2f,1,0};
    private static final float[] weight={0,.8f,.98f,.92f,.73f,.45f,.18f,0};
    static {
        for(int i=0;i<N;i++){
            double a=(i/(STEPS+1)-1+i%(STEPS+1)/(double)STEPS)*Math.PI/2;
            nx[i]=(float)Math.cos(a);
            ny[i]=(float)Math.sin(a);
        }
    }
    @Override public void close(){
        if(surface!=null){
            surface.destroyBuffers();
            surface=null;
        }
    }
    private void disable(Throwable e){
        unavailable=true;
        HyperionClient.report(e);
    }
    void submit(Minecraft mc,Canvas c,float strength,int dim){
        if(unavailable||strength<.005f||dim>=100||!RenderSystem.isOnRenderThread())return;
        var renderer=mc.gameRenderer;
        RenderTarget src=renderer.mainRenderTarget();
        var color=src.getColorTexture();
        if(color==null||color.isClosed()||(color.usage()&GpuTexture.USAGE_COPY_SRC)==0)return;
        int w=src.width,h=src.height;
        if(w<=0||h<=0)return;
        try{
            if(surface==null||surface.width!=w||surface.height!=h||surface.getColorTexture().getFormat()!=color.getFormat()){
                close();
                surface=new TextureTarget("Hyperion refraction",w,h,color.getFormat(),null);
            }
            var sample=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            var texture=TextureSetup.singleTexture(surface.getColorTextureView(),sample);
            var pose=new Matrix3x2f(c.g.pose());
            var bounds=new ScreenRectangle(0,0,W,H).transformMaxBounds(pose);
            var win=mc.getWindow();
            float px=win.getGuiScale();
            renderer.gameRenderState().guiRenderState.addGuiElement(
                new Rim(this,src,surface,texture,pose,bounds,px/w,px/h,strength,Math.round(255*(1-dim*.01f))));
        }catch(RuntimeException|LinkageError e){disable(e);}
    }

    private record Rim(LiquidLens owner,RenderTarget source,TextureTarget target,TextureSetup textureSetup,
                       Matrix3x2f pose,ScreenRectangle bounds,float ux,float vy,float strength,int tint)
            implements GuiElementRenderState {
        @Override public RenderPipeline pipeline(){return RenderPipelines.GUI_TEXTURED;}
        @Override public ScreenRectangle scissorArea(){return null;}
        @Override public void buildVertices(VertexConsumer out){
            // At mesh preparation the panorama/level is complete and the GUI hasn't been drawn.
            if(source.width!=target.width||source.height!=target.height||owner.surface!=target)return;
            try{
                target.copyColorFrom(source);
            }catch(RuntimeException|LinkageError ex){
                owner.disable(ex);return;
            }
            for(int k=0;k<inset.length-1;k++){
                for(int i=0;i<N;i++){
                    int j=(i+1)%N;
                    vertex(out,i,k);vertex(out,i,k+1);
                    vertex(out,j,k+1);vertex(out,j,k);
                }
            }
        }
        private void vertex(VertexConsumer out,int i,int k){
            int corner=i/(STEPS+1);
            float x=(corner<2?W-R:R)+nx[i]*(R-inset[k]);
            float y=(corner==0||corner==3?R:H-R)+ny[i]*(R-inset[k]);
            float u=(pose.m20()+pose.m00()*(x-nx[i]*shift[k]))*ux;
            float v=(pose.m21()+pose.m11()*(y-ny[i]*shift[k]))*vy;
            out.addVertexWith2DPose(pose,x,y).setUv(u,1-v).setColor(tint,tint,tint,Math.round(255*strength*weight[k]));
        }
    }
}
