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
    public static float primeExposure(float ev){
        float offset=exposureOffset;
        return offset==0?ev:Math.clamp(ev+offset,-4f,4f);
    }
}
