package dev.hyperion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.*;
import static dev.hyperion.client.Canvas.*;

/** Only decorate Xaero's map chrome. Screen input and all map data remain under Xaero's control. */
public final class WorldMapStyle {
    public interface Controls {
        String hyperion$icon(Button button);
    }
    private record Line(Component text,int color,int width) {}
    private static final List<Line> header=new ArrayList<>(2),status=new ArrayList<>(6);
    private static final Map<Button,Hover> hovers=new WeakHashMap<>();
    private static boolean collecting;
    private WorldMapStyle(){}

    private static final class Hover {
        long last;
        float amount;
        float value(boolean on){
            long now=System.nanoTime();
            float delta=(float)Math.min(.1,(now-last)*1e-9);
            last=now;
            float goal=on?1:0;
            amount=HyperionClient.preferences.enabled("motion")?amount+(goal-amount)*(1-(float)Math.exp(-delta*21)):goal;
            return amount;
        }
    }

    public static void begin(){
        header.clear();status.clear();
        collecting=XaeroHud.atlas()&&Minecraft.getInstance().gui.screen() instanceof Controls;
        if(collecting)ModernText.beginFrame();
    }
    public static boolean label(GuiGraphicsExtractor g,Component text,int x,int y,int color){
        if(!collecting||text==null||x!=g.guiWidth()/2)return false;
        boolean top=y==2||y==12;
        int fromBottom=g.guiHeight()-y;
        if(!top&&(fromBottom<12||fromBottom>96||fromBottom%12!=0))return false;
        int width=Minecraft.getInstance().font.width(text);
        if(width<=0)return false;
        (top?header:status).add(new Line(text,color,width));
        return true;
    }
    private static int accent(){return blend(HyperionClient.preferences.hue().rgb,WHITE,.34f);}
    private static void tile(Canvas c,float x,float y,float w,float h,float highlight){
        boolean glass=HyperionClient.preferences.enabled("glass");
        int tint=HyperionClient.preferences.hue().rgb;
        c.translate(x,y);
        try{
            c.g.pose().scale(.25f);
            c.sliced("mapTile",0,0,w*4,h*4,11,blend(0x181818,tint,.38f*highlight),glass?.80f:.93f);
            c.sliced("mapEdge",0,0,w*4,h*4,11,blend(WHITE,accent(),highlight),.24f+.70f*highlight);
        }finally{c.restore();}
    }
    private static void row(Canvas c,Line first,Line second,float y,String icon){
        float w=first.width+21+(second==null?0:second.width+18);
        float scale=Math.min(.93f,(c.g.guiWidth()-80f)/w);
        if(scale<=0)return;
        c.translate(c.g.guiWidth()/2f,y);
        try{
            c.g.pose().scale(scale).translate(-w/2,0);
            tile(c,0,-8,w,16,0);
            c.icon(icon,8,0,8.5f,accent());
            c.g.text(c.fallback,first.text,15,-4,first.color,false);
            if(second!=null){
                float left=first.width+19;
                c.line(left,-4,.48f,8,WHITE,.21f);
                c.icon("biome",left+7,0,8.5f,accent());
                c.g.text(c.fallback,second.text,(int)left+14,-4,second.color,false);
            }
        }finally{c.restore();}
    }
    public static void finish(GuiGraphicsExtractor g){
        if(!collecting)return;
        collecting=false;
        var c=new Canvas(g,Minecraft.getInstance().font);
        if(!header.isEmpty()){
            var first=header.getFirst();
            boolean pair=header.size()==2;
            if(pair&&first.width+header.get(1).width+40>g.guiWidth()-80){
                row(c,first,null,11,"pin");row(c,header.get(1),null,28,"biome");
            }else row(c,first,pair?header.get(1):null,11,first.text.getString().contains(":")?"pin":"biome");
        }
        for(int i=0;i<status.size();i++){
            var line=status.get(i);
            row(c,line,null,g.guiHeight()-11-17*i,line.text.getString().endsWith("x")?"mapZoom":"info");
        }
        ModernText.flush();
    }
    public static boolean button(GuiGraphicsExtractor g,Button b,int u,int v){
        if(!XaeroHud.atlas()||!(Minecraft.getInstance().gui.screen() instanceof Controls controls))return false;
        String icon=controls.hyperion$icon(b);
        if(icon==null)return false;
        // Preserve the state signalled by Xaero's active sprite without writing its configuration.
        boolean selected=b.active&&switch(icon){
            case "flag"->u==229&&v==48;
            case "radar"->u==213&&v==32;
            case "mapArea"->u==197&&v==64;
            case "mapCamera"->u==229&&v==80;
            case "layers"->u==97&&v==0;
            default->false;
        };
        var c=new Canvas(g,Minecraft.getInstance().font);
        float hover=hovers.computeIfAbsent(b,k->new Hover()).value(b.active&&(b.isHovered()||b.isFocused()));
        float x=b.getX()+b.getWidth()/2f,y=b.getY()+b.getHeight()/2f;
        float sz=Math.min(b.getWidth(),b.getHeight())-2;
        tile(c,x-sz/2,y-sz/2,sz,sz,selected?.36f+.64f*hover:hover);
        c.icon(icon,x,y,sz*(.58f+.05f*hover),selected?accent():blend(BODY,accent(),hover),b.active?1:.36f);
        if(selected)c.rail(x-2,y+sz*.5f-1.7f,4,.8f,accent(),1);
        return true;
    }
    public static void compass(GuiGraphicsExtractor g,int x,int y){
        var c=new Canvas(g,Minecraft.getInstance().font);
        c.icon("mapCircle",x,y,31,0x161616,HyperionClient.preferences.enabled("glass")?.8f:.94f);
        c.icon("mapCircleEdge",x,y,31,WHITE,.25f);
        c.icon("mapNorth",x,y,12,accent());
        c.center("N",x,y-10.4f,6.4f,true,accent());
        c.center("W",x-10.6f,y,5.6f,true,BODY);
        c.center("E",x+10.6f,y,5.6f,true,BODY);
        c.center("S",x,y+10.4f,5.6f,true,BODY);
    }
}
