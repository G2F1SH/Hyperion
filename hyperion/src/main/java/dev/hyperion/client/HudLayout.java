package dev.hyperion.client;

import java.util.*;
import net.minecraft.client.Minecraft;

/** Locations are fractions of the travel available to a whole widget, including its scale. */
final class HudLayout {
    static final float EDGE=12;
    static final List<String> keys=List.of("fps","coordinates","facing","speed","ping","durability","vitals",
        "clock","sunset","biome","portal_coords","held_count","free_slots","effects",
        "music","health_warn","air_warn","food_warn","gear_warn","effect_warn");
    record Position(float x,float y,int size){
        Position {
            x=Float.isFinite(x)?Canvas.clamp(x):0;
            y=Float.isFinite(y)?Canvas.clamp(y):0;
            size=Math.clamp(size,50,200);
        }
        static Position parse(String raw){
            try {
                var parts=raw.split(",");
                if(parts.length==3)return new Position(Float.parseFloat(parts[0]),Float.parseFloat(parts[1]),Integer.parseInt(parts[2]));
            }catch(IllegalArgumentException ignored){}
            return null;
        }
        String serialize(){return x+","+y+","+size;}
    }
    record Box(String key,float x,float y,float w,float h,float zoom){
        float right(){return x+w;}
        float bottom(){return y+h;}
        float centerX(){return x+w*.5f;}
        float centerY(){return y+h*.5f;}
        boolean hit(float mx,float my){
            return mx>=x-2&&mx<=right()+2&&my>=y-2&&my<=bottom()+2;
        }
        Position move(float left,float top,float width,float height,int percent){
            return new Position((left-EDGE)/Math.max(1,width-2*EDGE-w),(top-EDGE)/Math.max(1,height-2*EDGE-h),percent);
        }
    }
    final LinkedHashMap<String,Position> pins=new LinkedHashMap<>();
    final Set<String> hidden=new LinkedHashSet<>();
    final boolean menu;
    String picture="";
    private static final int DEFAULT_SHADE=50;
    int shade=DEFAULT_SHADE;
    HudLayout(Appearance a){
        this(a,false);
    }
    HudLayout(Appearance a,boolean menu){
        this.menu=menu;
        if(menu){
            picture=a.extra("menu.image","");
            shade=shade(a);
        }
        for(String key:elements()){
            var pos=Position.parse(a.extra((menu?"menu.place.":"place.")+key,""));
            if(pos!=null)pins.put(key,pos);
            if(menu&&a.extra("menu.hide."+key,"").equals("true")&&!key.equals("edit"))hidden.add(key);
        }
    }
    static int shade(Appearance a){
        try{return Math.clamp(Integer.parseInt(a.extra("menu.shade",Integer.toString(DEFAULT_SHADE))),0,95);}
        catch(NumberFormatException ignored){return DEFAULT_SHADE;}
    }
    HudLayout(HudLayout other){menu=other.menu;restore(other);}
    void restore(HudLayout other){
        pins.clear();pins.putAll(other.pins);hidden.clear();hidden.addAll(other.hidden);
        picture=other.picture;shade=other.shade;
    }
    List<String> elements(){return menu?HomeMenu.KEYS:keys;}
    void save(Appearance a){
        if(menu){
            a.extraValue("menu.image",picture.isEmpty()?null:picture);
            a.extraValue("menu.shade",Integer.toString(shade));
        }
        for(String key:elements()){
            Position p=pins.get(key);
            a.extraValue((menu?"menu.place.":"place.")+key,p==null?null:p.serialize());
            if(menu)a.extraValue("menu.hide."+key,hidden.contains(key)?"true":null);
        }
    }
    int percent(String key){return pins.containsKey(key)?pins.get(key).size():100;}
    static float scale(Minecraft mc){
        var win=mc.getWindow();
        return Math.clamp(Math.min(win.getHeight()/900f,win.getWidth()/1060f),.60f,3.5f)/win.getGuiScale();
    }
    Box place(String key,float w,float h,float base,float screenW,float screenH,float left,float top){
        Position pin=pins.get(key);
        float k=Math.min(base*percent(key)*.01f,Math.min((screenW-EDGE*2)/w,(screenH-EDGE*2)/h));
        w*=k;h*=k;
        float tx=Math.max(0,screenW-2*EDGE-w);
        float ty=Math.max(0,screenH-2*EDGE-h);
        float x=pin==null?Math.clamp(left,EDGE,tx+EDGE):EDGE+pin.x*tx;
        float y=pin==null?Math.clamp(top,EDGE,ty+EDGE):EDGE+pin.y*ty;
        return new Box(key,x,y,w,h,k);
    }
}
