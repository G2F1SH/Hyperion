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
import net.minecraft.network.chat.contents.TranslatableContents;
import java.util.*;

public final class HyperionClient implements ClientModInitializer {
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
            while(open.consumeClick())if(mc.level!=null&&mc.gui.screen()==null&&mc.gui.overlay()==null)show(mc,null,false);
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
                } else if(screen instanceof VideoSettingsScreen && PrimePtConfig.discover(mc.options)!=null) {
                    for(var child:screen.children())if(child instanceof OptionsList list)Rows.compact(mc,screen,list);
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
    static void show(Minecraft mc,Screen parent,boolean prime){
        try{mc.gui.setScreen(new PanelScreen(parent,PrimePtConfig.discover(mc.options),mc,prime));}
        catch(RuntimeException | LinkageError e){report(e);}
    }
    private static Component label(){return Component.literal("Hyperion");}
    private static Button button(Minecraft mc,Screen screen,int x,int y,int w){
        boolean prime=screen instanceof VideoSettingsScreen;
        return Button.builder(prime?Component.literal("Hyperion   ·   Prime PT"):label(),b->show(mc,screen,prime)).bounds(x,y,w,20).build();
    }
    private static boolean prime(Component c){
        if(c.getContents() instanceof TranslatableContents t){
            if(t.getKey().startsWith("primept."))return true;
            for(Object a:t.getArgs())if(a instanceof Component part&&prime(part))return true;
        }
        return c.getSiblings().stream().anyMatch(HyperionClient::prime);
    }
    private abstract static class Rows extends OptionsList {
    private Rows(Minecraft mc,OptionsSubScreen s){super(mc,0,s);}
    private static void compact(Minecraft mc,Screen parent,OptionsList list){
        var kept=new ArrayList<OptionsList.AbstractEntry>();
        int removed=0;
        for(var row:list.children()){
            if(row.children().stream().anyMatch(c->c instanceof Button b&&b.getMessage().getString().equals("Hyperion   ·   Prime PT")))return;
            if(!row.children().isEmpty()&&row.children().stream().allMatch(c->c instanceof AbstractWidget w&&prime(w.getMessage())))removed++;
            else kept.add(row);
        }
        if(removed==0)return;
        var before=List.copyOf(list.children());
        var heights=new IdentityHashMap<OptionsList.AbstractEntry,Integer>();
        for(var row:before)heights.put(row,row.getHeight());
        try{
            list.addBig(button(mc,parent,0,0,310));
            kept.add(0,list.children().getLast());
            // replaceEntries resets custom heights, including section headers.
            list.replaceEntries(kept);
        }catch(RuntimeException e){
            list.replaceEntries(before);
            throw e;
        }finally{
            heights.forEach((row,height)->row.setHeight(height));
            list.setScrollAmount(list.scrollAmount());
        }
    }
}
}
