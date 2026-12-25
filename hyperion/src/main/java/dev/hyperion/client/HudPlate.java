package dev.hyperion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

/** The same atlas corners, border and fill for the HUD and the optional Jade root overlay. */
public final class HudPlate {
    private static final Identifier ROOT=Identifier.withDefaultNamespace("root");
    private static MethodHandle expected;
    private static boolean unsupported;
    private static List<HudLayout.Box> last=List.of();
    private static long measured;
    public interface Rect {
        float hyperion$x();
        float hyperion$y();
        float hyperion$width();
        float hyperion$height();
        void hyperion$y(float value);
    }
    static void remember(List<HudLayout.Box> boxes){
        last=boxes;
        measured=System.nanoTime();
    }
    /** Move Jade's layout rectangle before its animation and mouse mapping, never just the pixels. */
    public static void avoid(Identifier tag,Object animation){
        var a=HyperionClient.preferences;
        if(unsupported||a==null||!ROOT.equals(tag)||!a.enabled("jade_style")||last.isEmpty()||
                System.nanoTime()-measured>250_000_000L)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.gui.screen()!=null||mc.level==null||mc.gui.hud.isHidden())return;
        Rect r;
        try{
            if(expected==null)expected=MethodHandles.publicLookup().unreflectGetter(animation.getClass()
                    .getField("expectedRect")).asType(MethodType.methodType(Object.class,Object.class));
            if(!((Object)expected.invokeExact(animation) instanceof Rect target))return;
            r=target;
        }catch(Throwable ignored){unsupported=true;return;}
        float k=HudLayout.scale(mc),gap=5*k;
        float x=r.hyperion$x(),y=r.hyperion$y(),w=r.hyperion$width(),h=r.hyperion$height(),top=y;
        // Only resolve overlaps with visible notices. Respect Jade's anchor and its own boss bar offset.
        for(int pass=0;pass<3;pass++){
            float previous=top;
            for(var b:last){
                if(!b.key().equals("music")&&!b.key().endsWith("_warn"))continue;
                if(x<b.right()*k+gap&&x+w>b.x()*k-gap&&top<b.bottom()*k+gap&&top+h>b.y()*k-gap)
                    top=(float)Math.ceil(b.bottom()*k+gap);
            }
            if(top==previous)break;
        }
        if(top!=y&&top+h<=mc.getWindow().getGuiScaledHeight())r.hyperion$y(top);
    }
    private HudPlate(){}
    static void draw(Canvas c,float x,float y,float w,float h,float opacity){
        c.sliced("hudBg",x,y,w,h,9,0x101010,opacity);
        c.sliced("hudRim",x,y,w,h,9,Canvas.WHITE,.21f*opacity);
    }
    public static boolean jade(GuiGraphicsExtractor g,Identifier tag,float x,float y,float w,float h,float alpha){
        var a=HyperionClient.preferences;
        if(a==null||!ROOT.equals(tag)||!a.enabled("jade_style")||w<=0||h<=0)return false;
        var mc=Minecraft.getInstance();
        var m=g.pose();
        float local=(float)Math.hypot(m.m00(),m.m01());
        if(!Float.isFinite(local)||local<=0)return false;
        float scale=HudLayout.scale(mc)*a.percent("hud_scale")*.01f/local;
        // Jade gives its default theme an opacity of .70. Normalize that value once,
        // while preserving its show/hide transition and custom opacity adjustments.
        float opacity=Canvas.clamp(a.percent("hud_opacity")*.01f*(alpha/.70f));
        m.pushMatrix();
        try{
            m.translate(x,y).scale(scale);
            draw(new Canvas(g,mc.font),0,0,w/scale,h/scale,opacity);
        }finally{m.popMatrix();}
        return true;
    }
}
