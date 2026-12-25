package dev.hyperion.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;

final class WheelBinding extends KeyMapping {
    private static final int[] ALTERNATES={InputConstants.KEY_K,InputConstants.KEY_J,InputConstants.KEY_GRAVE,
        InputConstants.KEY_F7,InputConstants.KEY_F6};
    private final boolean minimap=FabricLoader.getInstance().isModLoaded("xaerominimap");
    private boolean temporary,initialized;
    private Screen lastScreen;

    WheelBinding(){
        super("key.hyperion.wheel",InputConstants.Type.KEYBOARD,InputConstants.KEY_Y,KeyMapping.Category.MISC);
    }
    boolean temporary(){return temporary;}
    boolean mapUsesDefault(){
        var key=KeyMapping.get("gui.xaero_minimap_settings");
        return minimap&&key!=null&&key.matches(getDefaultKey());
    }
    @Override public void setKey(Key key){
        temporary=false;
        initialized=false;
        super.setKey(key);
    }
    // Save the player's choice, never the temporary key from this mod combination.
    @Override public String saveString(){return temporary?getDefaultKey().getName():super.saveString();}
    void refresh(Minecraft mc){
        if(!minimap||mc.options==null||!mc.isGameLoadFinished())return;
        if(initialized&&lastScreen==mc.gui.screen())return;
        initialized=true;
        lastScreen=mc.gui.screen();
        if(reconcile(mc.options))KeyMapping.resetMapping();
    }
    boolean reconcile(Options options){
        if(!minimap||(!temporary&&!isDefault()))return false;
        Key next=getDefaultKey();
        boolean avoid=mapUsesDefault();
        if(avoid){
            next=InputConstants.UNKNOWN;
            outer:for(int code:ALTERNATES){
                var candidate=InputConstants.Type.KEYBOARD.getOrCreate(code);
                for(var key:options.keyMappings)if(key!=this&&key.matches(candidate))continue outer;
                next=candidate;
                break;
            }
        }
        temporary=avoid;
        if(matches(next)||isUnbound()&&next.equals(InputConstants.UNKNOWN))return false;
        super.setKey(next);
        setDown(false);
        while(consumeClick()){}
        return true;
    }
}
