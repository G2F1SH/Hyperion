package dev.hyperion.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

/** One cached, antialiased mesh. Only the two phase coefficients change as the light moves. */
record TipRim(Matrix3x2f pose,ScreenRectangle bounds,Point[] path,int light,int dark,
              float phaseX,float phaseY,boolean moving,int opacity) implements GuiElementRenderState {
    private record Size(int w,int h,int radius,float thickness,float feather){}
    private record Vertex(float x,float y){}
    private record Point(Vertex outer,Vertex a,Vertex b,Vertex inner,float cos,float sin,float vertical){}
    private static final LinkedHashMap<Size,Point[]> paths=new LinkedHashMap<>(16,.75f,true);

    static TipRim make(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int light,int dark,
                       int seconds,float thickness){
        Matrix3x2f pose=new Matrix3x2f(g.pose()).translate(x,y);
        var bounds=new ScreenRectangle(0,0,w,h).transformMaxBounds(pose);
        // A clipped tooltip keeps the exact parent clip via the texture fallback.
        if(!g.containsPointInScissor(bounds.left(),bounds.top())||
           !g.containsPointInScissor(bounds.right()-1,bounds.bottom()-1))return null;
        double pixels=Math.hypot(pose.m00(),pose.m01())*Minecraft.getInstance().getWindow().getGuiScale();
        float feather=(float)Math.clamp(.92/Math.max(.01,pixels),.10,.95);
        Size size=new Size(w,h,radius,Math.max(thickness,feather),feather);
        Point[] path=paths.computeIfAbsent(size,TipRim::outline);
        if(paths.size()>32)paths.pollFirstEntry();
        long period=seconds*1_000_000_000L;
        double phase=seconds==0?0:Math.floorMod(System.nanoTime(),period)*(2*Math.PI/period);
        return new TipRim(pose,bounds,path,light,dark,(float)Math.cos(phase),(float)Math.sin(phase),
                seconds!=0,Math.round(255*Math.min(1,thickness/feather)));
    }

    private static Point[] outline(Size size){
        float w=size.w,h=size.h,r=Math.min(size.radius,Math.min(w,h)*.5f);
        double arc=r*Math.PI*.5,perimeter=2*(w+h-4*r)+4*arc;
        double dist=0,unit=2*Math.PI/perimeter;
        List<Point> out=new ArrayList<>(128);
        for(int side=0;side<4;side++){
            double length=(side%2==0?w:h)-2*r;
            int samples=Math.max(1,(int)Math.ceil(length*96/perimeter));
            float cx=side<2?w-r:r,cy=side==0||side==3?r:h-r;
            float nx=side==1?1:side==3?-1:0,ny=side==0?-1:side==2?1:0;
            // Each inset follows the same fraction of its own side. Even a 4px border
            // with a 1px corner then collapses to a clean inner miter without folding.
            if(length>0)for(int i=0;i<samples;i++){
                float f=(float)i/samples,s=(float)(length*(1-f));
                out.add(point(size,r,cx+nx*r+ny*s,cy+ny*r-nx*s,nx,ny,
                        nx+ny*(1-2*f),ny-nx*(1-2*f),(dist+length*f)*unit));
            }
            dist+=length;
            int segments=(int)Math.ceil(arc*1.25);
            for(int i=0;i<segments;i++){
                double a=(side-1+i/(double)segments)*Math.PI*.5;
                float u=(float)Math.cos(a),v=(float)Math.sin(a);
                out.add(point(size,r,cx+u*r,cy+v*r,u,v,nx-ny,ny+nx,(dist+i*arc/segments)*unit));
            }
            dist+=arc;
        }
        return out.toArray(Point[]::new);
    }
    private static Point point(Size size,float radius,float x,float y,float nx,float ny,float mx,float my,double angle){
        float aa=size.feather*.5f,band=size.thickness;
        return new Point(inset(x,y,nx,ny,mx,my,radius,-aa),inset(x,y,nx,ny,mx,my,radius,aa),
                inset(x,y,nx,ny,mx,my,radius,band-aa),inset(x,y,nx,ny,mx,my,radius,band+aa),
                (float)Math.cos(angle),(float)Math.sin(angle),y/size.h);
    }
    private static Vertex inset(float x,float y,float nx,float ny,float mx,float my,float radius,float distance){
        float arc=radius==0?0:Math.min(radius,distance),square=distance-arc;
        return new Vertex(x-nx*arc-mx*square,y-ny*arc-my*square);
    }
    @Override public RenderPipeline pipeline(){return RenderPipelines.GUI;}
    @Override public TextureSetup textureSetup(){return TextureSetup.noTexture();}
    @Override public ScreenRectangle scissorArea(){return bounds;}
    private int color(Point p){
        if(!moving)return Canvas.blend(light,dark,p.vertical);
        float a=Canvas.clamp(.5f+.5f*(p.cos*phaseX+p.sin*phaseY));
        int base=Canvas.blend(dark,light,a*a*(3-2*a));
        float peak=a*a;peak*=peak;peak*=peak;peak*=peak;
        // A narrow moving highlight and a soft trailing shadow remain visible on monochrome rims.
        float shade=1-a;shade*=shade;shade*=shade;
        return Canvas.blend(Canvas.blend(base,0,.24f*shade),0xffffff,.52f*peak);
    }
    @Override public void buildVertices(VertexConsumer out){
        Point prev=path[path.length-1];
        int a=color(prev);
        for(Point p:path){
            int b=color(p);
            strip(out,prev.outer,prev.a,p.a,p.outer,a,b,0,opacity);
            strip(out,prev.a,prev.b,p.b,p.a,a,b,opacity,opacity);
            strip(out,prev.b,prev.inner,p.inner,p.b,a,b,opacity,0);
            prev=p;a=b;
        }
    }
    private void strip(VertexConsumer out,Vertex a,Vertex b,Vertex c,Vertex d,int ca,int cb,int lo,int hi){
        vertex(out,a,ca,lo);vertex(out,b,ca,hi);
        vertex(out,c,cb,hi);vertex(out,d,cb,lo);
    }
    private void vertex(VertexConsumer out,Vertex v,int rgb,int alpha){
        out.addVertexWith2DPose(pose,v.x,v.y).setColor(alpha<<24|rgb&0xffffff);
    }
}
