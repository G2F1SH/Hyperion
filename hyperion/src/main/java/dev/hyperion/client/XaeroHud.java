package dev.hyperion.client;

import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import static dev.hyperion.client.HudLayout.*;

/** Only retain the map's on-screen extent. Coordinates and waypoint data stay with Xaero. */
public final class XaeroHud {
    private static final boolean JEI=FabricLoader.getInstance().isModLoaded("jei");
    private static final boolean WORLD=FabricLoader.getInstance().isModLoaded("xaeroworldmap");
    private static int x,y,width,height,size,lines,age;
    private static float lineHeight;
    private static java.lang.reflect.Method displayId;
    private static boolean lookupFailed;
    static float unit(){return lineHeight*.1f;}
    static int size(){return size;}
    public static boolean mini(){return HyperionClient.preferences!=null&&HyperionClient.preferences.enabled("mini_style");}
    public static boolean atlas(){return WORLD&&HyperionClient.preferences!=null&&HyperionClient.preferences.enabled("atlas_style");}
    public static boolean redundant(Object display){
        if(!mini()||lookupFailed||!HyperionClient.preferences.enabled("coordinates"))return false;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.showOnlyReducedInfo()||mc.getDebugOverlay().showDebugScreen())return false;
        try{
            if(displayId==null)displayId=display.getClass().getMethod("getId");
            return "coords".equals(displayId.invoke(display));
        }catch(ReflectiveOperationException|RuntimeException e){lookupFailed=true;HyperionClient.report(e);return false;}
    }
    private XaeroHud(){}

    public static void position(int left,int top,int screenW,int screenH,int box,float ratio){
        x=left;y=top;width=screenW;height=screenH;size=box;
        lineHeight=10f*ratio;
        lines=age=0;
    }
    public static void labels(int count){lines+=count;}
    static void tick(Minecraft mc){
        if(mc.level==null||HyperionClient.privateMode()){size=0;return;}
        // Xaero can hide the map under screens. Retain its last footprint for the layout editor.
        if(size>0&&mc.gui.screen()==null&&++age>3)size=0;
    }
    static Box bounds(float w,float h){
        if(size<=0||width<=0||height<=0||HyperionClient.privateMode())return null;
        float sx=w/width,sy=h/height;
        float extra=Math.min(height,lines*lineHeight);
        float top=y+size*.5f>=height*.5f?y-extra:y;
        return new Box("xaerominimap",x*sx-4,top*sy-4,size*sx+8,(size+extra)*sy+8,1);
    }
    static boolean coversHud(Screen screen){
        if(screen==null)return false;
        String type=screen.getClass().getName();
        return WORLD&&type.startsWith("xaero.map.gui.")
            ||JEI&&(screen instanceof AbstractContainerScreen<?>||type.startsWith("mezz.jei.")
                ||type.startsWith("net.mezzdev.config.gui."));
    }
}
