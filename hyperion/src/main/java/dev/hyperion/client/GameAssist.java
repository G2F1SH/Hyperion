package dev.hyperion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.OptionsRenderState;

/** Sample panel drafts on the client thread. Never change the player's OptionInstances. */
public final class GameAssist {
    private GameAssist(){}
    private static int gamma=-1;
    private static volatile float exposureOffset;

    public static boolean enabled(String key){
        var a=HyperionClient.preferences;
        return a!=null&&a.enabled(key);
    }
    public static void extract(OptionsRenderState options){
        if(enabled("no_view_bob"))options.bobView=false;
        if(enabled("no_damage_tilt"))options.damageTiltStrength=0;
        int next=Minecraft.getInstance().gui.screen() instanceof PanelScreen panel&&panel.adjustingGamma()
            ?panel.draft:enabled("gamma_override")?HyperionClient.preferences.percent("gamma_percent"):-1;
        if(next!=gamma){
            gamma=next;
            // Prime PT renders its own lighting. Its default exposure is neutral at 50%.
            exposureOffset=next<0?0:(float)(Math.log((next+50)/100.0)/Math.log(2));
        }
    }
    public static int gamma(){return gamma;}
    private static float zoomProgress,zoomScale=1;
    private static long zoomFrame;
    public static float zoomScale(){return zoomScale;}
    public static float updateZoom(boolean panorama){
        var key=HyperionClient.zoom;
        if(key==null||zoomProgress==0&&!key.isDown())return 1;
        var mc=Minecraft.getInstance();
        boolean ready=!panorama&&!key.isUnbound()&&mc.player!=null&&mc.level!=null&&mc.gui.screen()==null&&mc.gui.overlay()==null
            &&mc.player.isAlive()&&!mc.player.isScoping()&&mc.getCameraEntity()==mc.player;
        long now=System.nanoTime();
        float step=Math.clamp((now-zoomFrame)*1e-9f,0f,.035f)*8;
        zoomFrame=now;
        if(!ready)zoomProgress=0;
        else if(!enabled("motion"))zoomProgress=key.isDown()?1:0;
        else zoomProgress=Math.clamp(zoomProgress+(key.isDown()?step:-step),0f,1f);
        return zoomScale=1-.75f*zoomProgress*zoomProgress*(3-2*zoomProgress);
    }
    public static float primeExposure(float ev){
        float offset=exposureOffset;
        return offset==0?ev:Math.clamp(ev+offset,-4f,4f);
    }
}
