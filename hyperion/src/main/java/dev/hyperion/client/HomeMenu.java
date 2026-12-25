package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import java.util.*;
import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.HudLayout.*;

public final class HomeMenu {
    static final List<String> KEYS=List.of("brand","version","rule","play","multi","settings","realms","mods","exit","edit","credits");
    private static final Map<String,String> LABELS=Map.of("brand","home.brand","version","home.version","rule","home.rule","edit","option.home_edit","mods","nav.mods");
    private static final Map<String,String> LINKS=Map.of("play","menu.singleplayer","multi","menu.multiplayer","realms","menu.online",
        "settings","menu.options","exit","menu.quit","credits","title.credits");
    private static final String VERSION=FabricLoader.getInstance().getModContainer("hyperion").orElseThrow().getMetadata().getVersion().getFriendlyString();
    private final Map<String,AbstractWidget> actions=new LinkedHashMap<>();
    private final List<AbstractWidget> extras=new ArrayList<>();
    private final Map<String,Float> glow=new HashMap<>();
    private long last;
    private final HudLayout layout;
    private HomeMenu(HudLayout state){layout=state;}
    public static HomeMenu attach(TitleScreen title){
        var a=HyperionClient.preferences;
        if(a==null||!a.enabled("custom_home"))return null;
        var widgets=Screens.getWidgets(title);
        var page=new HomeMenu(new HudLayout(a,true));
        var mc=Minecraft.getInstance();
        for(var widget:widgets){
            String caption=widget.getMessage().getString();
            String id=null;
            for(var entry:LINKS.entrySet())if(Component.translatable(entry.getValue()).getString().equals(caption)){id=entry.getKey();break;}
            if(id!=null)page.actions.put(id,widget);
            else page.extras.add(widget);
        }
        if(!page.actions.keySet().containsAll(List.of("play","multi","settings","exit")))return null;
        page.actions.put("edit",Button.builder(Component.literal(label("edit")),b->
            mc.gui.setScreen(new LayoutScreen(title,HyperionClient.hud,true))).bounds(0,0,20,20).build());
        page.actions.put("mods",Button.builder(Component.literal(label("mods")),b->{
            var panel=new PanelScreen(title,PrimePtConfig.discover(mc.options),mc,false);
            mc.gui.setScreen(panel);panel.select(PanelScreen.MODS);
        }).bounds(0,0,20,20).build());
        widgets.add(page.actions.get("edit"));widgets.add(page.actions.get("mods"));
        return page;
    }
    static String label(String key){
        String translation=LINKS.get(key);
        return translation!=null?Component.translatable(translation).getString():UiLang.tr(LABELS.get(key));
    }
    static boolean background(GuiGraphicsExtractor g,HudLayout model,int width,int height){
        return MenuBackdrop.draw(g,model.picture,width,height);
    }
    public void render(GuiGraphicsExtractor g,int mx,int my,float delta,int width,int height){
        var mc=Minecraft.getInstance();
        float k=scale(mc);
        var c=new Canvas(g,mc.font);
        ModernText.beginFrame();c.translate(0,0);
        try{
            g.pose().scale(k);
            paint(c,width/k,height/k,layout,this,mx/k,my/k);
        }finally{c.restore();ModernText.flush();}
        int x=width-6,y=height-26;
        for(var b:extras){
            if(!b.visible)continue;
            if(x-b.getWidth()<width*.4f){x=width-6;y-=24;}
            x-=b.getWidth();
            b.setX(x);b.setY(y);
            b.extractRenderState(g,mx,my,delta);
            x-=4;
        }
    }
    static List<Box> paint(Canvas c,float w,float h,HudLayout model,HomeMenu home,float mx,float my){
        var result=new ArrayList<Box>();
        float factor=Math.min(1,Math.min(w/790f,h/705f));
        float margin=Math.max(38,Math.min(w*.065f,105)),base=(h-500*factor)*.47f;
        float shade=model.shade*.01f;
        c.line(0,0,w,h,0x0e0c11,shade*.24f);
        float span=Math.min(w*.75f,920);
        c.g.pose().pushMatrix();
        c.g.pose().scale(span/512f,h/4f);
        c.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("hyperion","textures/fade.png"),
            0,0,0f,0f,512,4,512,4,Math.round(255*shade)<<24|0x0d0c12);
        c.g.pose().popMatrix();
        long now=System.nanoTime();
        float t=home==null||!HyperionClient.preferences.enabled("motion")?1:1-(float)Math.exp(-Math.clamp((now-home.last)*1e-9f,0,.12f)*18);
        if(home!=null)home.last=now;
        for(String key:KEYS){
            var action=home==null?null:home.actions.get(key);
            boolean hidden=model.hidden.contains(key);
            if(action!=null)action.visible=!hidden;
            if(home!=null&&(hidden||action==null&&LINKS.containsKey(key)))continue;
            float x=margin,y=base,bw=288,bh=54;
            switch(key){
                case "brand"->{bw=226;bh=50;}
                case "version"->{bh=30;y+=54*factor;}
                case "rule"->{bh=14;y+=98*factor;}
                case "play"->{bh=85;y+=136*factor;}
                case "multi","settings","realms","mods"->y+=(242+61*(KEYS.indexOf(key)-4))*factor;
                case "exit"->{bw=bh=44;x=w-66;y=24;}
                case "edit"->{bw=bh=44;x=w-122;y=24;}
                case "credits"->{bw=365;bh=29;x=24;y=h-48;}
            }
            var b=model.place(key,bw,bh,factor,w,h,x,y);
            result.add(b);
            boolean over=action!=null&&(b.hit(mx,my)||action.isFocused());
            if(action!=null){
                float unit=scale(Minecraft.getInstance());
                action.setRectangle(Math.round(b.w()*unit),Math.round(b.h()*unit),Math.round(b.x()*unit),Math.round(b.y()*unit));
                if(over&&action.active)c.g.requestCursor(CursorTypes.POINTING_HAND);
                if(over&&(key.equals("exit")||key.equals("edit")||!action.active))c.g.setTooltipForNextFrame(
                    action.active?Component.literal(label(key)):Component.translatable("title.multiplayer.disabled"),Math.round(mx*unit),Math.round(my*unit));
            }
            float hot=home==null?0:home.glow.getOrDefault(key,0f);
            hot+=((over?1:0)-hot)*t;
            if(home!=null)home.glow.put(key,hot);
            c.translate(b.x(),b.y());
            c.g.pose().scale(b.zoom());
            c.alpha=hidden?.28f:action!=null&&!action.active?.52f:1;
            if(hidden)c.sliced("hudRim",0,0,bw,bh,6,WHITE,.65f);
            draw(c,key,bw,bh,hot);
            c.alpha=1;c.restore();
        }
        return result;
    }
    private static void draw(Canvas c,String key,float w,float h,float hot){
        switch(key){
            case "brand"->c.wordmark(0,0,w);
            case "version"->c.bounded("Java Edition    /    v"+VERSION,3,h/2,17,false,BODY,w-6);
            case "rule"->{c.line(2,6,w-2,2,WHITE,.65f);c.icon("circle",5,7,8,WHITE);}
            case "exit","edit"->{
                c.sliced("hudBg",0,0,w,h,9,key.equals("exit")&&hot>.4f?0xbe4652:0x111111,.32f+.46f*hot);
                c.icon(key.equals("exit")?"x":"layout",w/2,h/2,26,WHITE);
            }
            case "credits"->c.text("Minecraft 26.3    /    © Mojang AB",0,h/2,15,false,BODY);
            default->{
                boolean play=key.equals("play");
                String icon=switch(key){case "play"->"gamepad";case "multi"->"signal";case "settings"->"mapGear";case "realms"->"mapWorld";default->"puzzle";};
                float dx=hot*8;
                c.sliced("hudBg",-10,0,w,h,10,WHITE,hot*.13f);
                c.icon(icon,dx+(play?33:18),h/2,play?60:31,WHITE);
                float size=play?38:23;
                String name=label(key);
                size=Math.min(size,(w-(play?92:68))*size/Math.max(1,c.width(name,size,true)));
                c.text(name,dx+(play?82:54),h/2,size,true,WHITE);
                if(key.equals("mods"))c.right(Integer.toString(FabricLoader.getInstance().getAllMods().size()),w-32,h/2,18,false,BODY);
            }
        }
    }
}
