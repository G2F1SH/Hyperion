package dev.hyperion.client;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.*;
import net.minecraft.network.chat.Component;

public final class HyperionClient implements ClientModInitializer {
    static final String GAME_VERSION=net.minecraft.SharedConstants.getCurrentVersion().name();
    static final String MOD_VERSION=net.fabricmc.loader.api.FabricLoader.getInstance()
        .getModContainer("hyperion").orElseThrow().getMetadata().getVersion().getFriendlyString();
    static KeyMapping open,privacy,layout,zoom;
    static WheelBinding wheel;
    static InfoHud hud;
    public static boolean privateMode(){return preferences!=null&&preferences.enabled("privacy");}
    static Appearance preferences;
    @Override public void onInitializeClient(){
        preferences=new Appearance();
        Detail.load(preferences);
        FontLibrary.load(preferences);
        hud=new InfoHud(preferences);
        hud.register();
        open=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hyperion.open",
            InputConstants.Type.KEYBOARD,InputConstants.KEY_F8,KeyMapping.Category.MISC));
        wheel=new WheelBinding();
        KeyMappingHelper.registerKeyMapping(wheel);
        privacy=registerKey("privacy",InputConstants.UNKNOWN.getValue());
        layout=registerKey("layout",InputConstants.UNKNOWN.getValue());
        if(!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("wi_zoom"))
            zoom=registerKey("zoom",InputConstants.UNKNOWN.getValue());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc->MenuBackdrop.invalidate());
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            MenuBackdrop.tick(mc);
            if(mc.options!=null&&mc.isGameLoadFinished()){
                Chords.load(mc.options);
                Chords.releaseMissing();
            }
            wheel.refresh(mc);
            if(zoom!=null)while(zoom.consumeClick()){}
            ItemAssist.tick(mc);
            hud.tick(mc);
            while(open.consumeClick())if(mc.level!=null&&mc.gui.screen()==null&&mc.gui.overlay()==null)show(mc,null);
            while(privacy.consumeClick())if(available(mc)){
                preferences.set("privacy",!privateMode());
                try{preferences.save();}catch(java.io.IOException e){report(e);}
                hud.notifyUser(privateMode()?UiLang.tr("hud.privacy_on"):UiLang.tr("hud.privacy_off"));
            }
            while(layout.consumeClick())if(available(mc))mc.gui.setScreen(new LayoutScreen(null,hud));
            while(wheel.consumeClick())if(available(mc))mc.gui.setScreen(new WheelScreen(mc));
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            try {
                if(screen instanceof OptionsScreen) {
                    var widgets=Screens.getWidgets(screen);
                    if(widgets.stream().noneMatch(b->b.getMessage().equals(label())))widgets.add(button(mc,screen,w-75,6,69));
                }
            }catch(RuntimeException | LinkageError ex){report(ex);}
        });
    }
    private static boolean available(Minecraft mc){
        return mc.level!=null&&mc.player!=null&&mc.gui.screen()==null&&mc.gui.overlay()==null;
    }
    private static KeyMapping registerKey(String name,int key){
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hyperion."+name,
            InputConstants.Type.KEYBOARD,key,KeyMapping.Category.MISC));
    }
    static void report(Throwable error){
        System.getLogger("Hyperion").log(System.Logger.Level.WARNING,"Hyperion client integration",error);
    }
    static void show(Minecraft mc,Screen parent){
        try{mc.gui.setScreen(new PanelScreen(parent,mc));}
        catch(RuntimeException | LinkageError e){report(e);}
    }
    private static Component label(){return Component.literal("Hyperion");}
    private static Button button(Minecraft mc,Screen screen,int x,int y,int w){
        return Button.builder(label(),b->show(mc,screen)).bounds(x,y,w,20).build();
    }
}
