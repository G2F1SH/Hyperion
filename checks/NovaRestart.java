package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class NovaRestart implements ClientModInitializer {
    int tick;
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);System.out.println("CHECK "+what);}
    void run(Minecraft mc)throws Exception{
        KeyMapping priv=HyperionClient.privacy,layout=HyperionClient.layout;
        boolean loaded=!HyperionClient.preferences.extra("chord."+priv.getName(),"").isEmpty();
        if(!loaded){
            Chords.assign(priv,getKey("key.keyboard.f8"),MOD_CONTROL|MOD_SHIFT);
            Chords.assign(layout,com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(4),MOD_ALT);
            KeyMapping.resetMapping();
            mc.options.save();HyperionClient.preferences.save();
        }
        check(Chords.required(priv)==3,"Ctrl+Shift mask");
        check(Chords.required(layout)==4,"Alt mask");
        var hot=new KeyEvent(KEY_F8,0,MOD_CONTROL|MOD_SHIFT);
        var plain=new KeyEvent(KEY_F8,0,0);
        check(priv.matches(hot)&&!priv.matches(plain)&&!HyperionClient.open.matches(hot)&&HyperionClient.open.matches(plain),"plain and multi-modifier coexist");
        check(layout.matchesMouse(new MouseButtonEvent(10,10,new MouseButtonInfo(4,MOD_ALT))),"Alt+mouse5");
        check(!layout.matchesMouse(new MouseButtonEvent(10,10,new MouseButtonInfo(4,0))),"mouse shortcut isolated");
        check(priv.getTranslatedKeyMessage().getString().startsWith("Ctrl+Shift+"),"translated shortcut");
        System.out.println(loaded?"HYPERION_RESTART_LOAD_OK":"HYPERION_RESTART_SAVE_OK");
        mc.stop();
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(mc->{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null||++tick!=20)return;
        try{run(mc);}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}
    });}
}
