package dev.hyperion.client;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static com.mojang.blaze3d.platform.InputConstants.*;

public class NovaInterop implements ClientModInitializer {
    Minecraft mc;
    int stage,tick,loaded;
    long start=System.nanoTime();
    Appearance settings;
    InfoHud hud;
    int composites,normal;
    int initialSprite;
    net.minecraft.client.gui.components.Button waypointToggle()throws Exception{
        var screen=mc.gui.screen();
        var controls=(WorldMapStyle.Controls)screen;
        for(var widget:screen.children())if(widget instanceof net.minecraft.client.gui.components.Button b&&"flag".equals(controls.hyperion$icon(b)))return b;
        throw new AssertionError("waypoint toggle missing");
    }
    int sprite()throws Exception{
        var field=Class.forName("xaero.map.gui.GuiTexturedButton").getDeclaredField("textureX");
        field.setAccessible(true);return field.getInt(waypointToggle());
    }
    Object runtime,overlay,recipes;
    static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("WORLD_CHECK "+label);
    }
    static Object call(Object obj,String api,String name)throws Exception{
        return Class.forName("mezz.jei.api.runtime."+api).getMethod(name).invoke(obj);
    }
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void cmd(String s){mc.getConnection().sendCommand(s);}
    void key(String s){KeyMapping.click(getKey("key.keyboard."+s));}
    void zoom(boolean down)throws Exception{
        var action=Class.forName("xaero.hud.minimap.controls.key.function.MinimapKeyMappingFunctions").getField("HELD_ENLARGE_MAP").get(null);
        action.getClass().getMethod(down?"onPress":"onRelease").invoke(action);
    }
    void step()throws Exception{
        if(System.nanoTime()-start>185_000_000_000L)throw new AssertionError("timeout "+mc.gui.screen());
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        tick++;
        if(stage==0&&tick>15){
            stage=1;
            var level=new LevelSettings("Hyperion",GameType.SURVIVAL,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("interop",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
            return;
        }
        if(stage==1&&mc.player!=null&&mc.level!=null&&mc.gui.screen()==null&&++loaded>=50){
            stage=2;tick=0;
            settings=HyperionClient.preferences;
            hud=HyperionClient.hud;
            cmd("gamerule minecraft:send_command_feedback false");
            cmd("tp @s 75 96 19 -45 22");
            cmd("time set 8800");
            cmd("effect give @s minecraft:slow_falling 120 0 true");
            cmd("give @s minecraft:oak_log");
            hud.layout.pins.put("fps",new HudLayout.Position(0,0,105));
            for(String key:List.of("clock","sunset","biome","facing","fps"))settings.set(key,true);
            settings.set("music",false);
            settings.set("coordinates",true);
            settings.set("accent",Appearance.Hue.BLUE);
            settings.set("glass",false);
            return;
        }
        if(stage==2)switch(tick){
            case 38->cmd("tp @s 75 106 19 -45 22");
            case 40->{
                shot("hud");
                var map=XaeroHud.bounds(1440,900);
                check(map!=null,"measured map "+map);
                check(MapFrame.drawn>0,"custom frame rendered");
                check(HyperionClient.wheel.matches(getKey("key.keyboard.k"))&&HyperionClient.wheel.temporary(),"wheel K");
                key("k");
            }
            case 48->{
                check(mc.gui.screen() instanceof WheelScreen,"wheel opens without triggering map");
                mc.gui.screen().onClose();
                settings.set("privacy",true);
            }
            case 61->{
                shot("privacy");
                check(XaeroHud.bounds(1440,900)==null,"privacy");
                settings.set("privacy",false);
            }
            case 73->{
                check(XaeroHud.bounds(1440,900)!=null,"map restored");
                settings.set("coordinates",true);
                mc.gui.setScreen(new LayoutScreen(null,hud));
            }
            case 84->{
                var edit=(LayoutScreen)mc.gui.screen();
                var map=XaeroHud.bounds(edit.w,edit.h);
                System.out.println("WORLD_LAYOUT "+map+" "+edit.boxes);
                shot("layout");
                check(map!=null,"map kept for editor");
                for(var b:edit.boxes)check(b.y()>=map.bottom()||b.x()>=map.right()||b.bottom()<=map.y()||b.right()<=map.x(),"avoids "+b.key());
                edit.onClose();
                check(hud.layout.pins.get("fps").equals(new HudLayout.Position(0,0,105)),"position preserved");
                mc.gui.setScreen(new InventoryScreen(mc.player));
            }
            case 97->{
                shot("inventory");
                check(XaeroHud.coversHud(mc.gui.screen()),"inventory unobstructed");
                runtime=Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
                overlay=call(runtime,"IJeiRuntime","getIngredientListOverlay");
                check((boolean)call(overlay,"IIngredientListOverlay","isListDisplayed"),"JEI item list");
                check((int)call(overlay,"IIngredientListOverlay","getPageCount")>0,"JEI pages");
                recipes=call(runtime,"IJeiRuntime","getRecipesGui");
                var type=Class.forName("mezz.jei.api.constants.RecipeTypes").getField("CRAFTING").get(null);
                Class.forName("mezz.jei.api.runtime.IRecipesGui").getMethod("showTypes",List.class).invoke(recipes,List.of(type));
            }
            case 110->{
                shot("recipes");
                check((boolean)call(recipes,"IRecipesGui","isOpen")&&XaeroHud.coversHud(mc.gui.screen()),"JEI recipe page");
                check(!((List<?>)call(recipes,"IRecipesGui","getVisibleRecipeLayouts")).isEmpty(),"JEI populated recipes");
                mc.gui.screen().onClose();
            }
            case 118->{if(mc.gui.screen()!=null)mc.gui.screen().onClose();}
            case 124->key("m");
            case 129->{
                initialSprite=sprite();
                waypointToggle().onPress(new KeyEvent(getKey("key.keyboard.enter").getValue(),0,0));
            }
            case 132->{
                check(initialSprite!=sprite(),"map waypoint toggle");
                shot("toggled");
                waypointToggle().onPress(new KeyEvent(getKey("key.keyboard.enter").getValue(),0,0));
            }
            case 134->{
                check(initialSprite==sprite(),"map waypoint toggle restored");
                check(mc.gui.screen() instanceof WorldMapStyle.Controls,"atlas controls");
                settings.set("atlas_style",false);
            }
            case 139->{shot("vanillaAtlas");settings.set("atlas_style",true);}
            case 145->{
                shot("atlas");
                check(mc.gui.screen()!=null&&mc.gui.screen().getClass().getName().startsWith("xaero.map."),"world map "+mc.gui.screen());
                mc.gui.screen().keyPressed(new KeyEvent(KEY_ESCAPE,0,0));
            }
            case 154->{if(mc.gui.screen()!=null)mc.gui.setScreen(null);key("y");}
            case 166->{
                check(mc.gui.screen()!=null&&mc.gui.screen().getClass().getName().startsWith("xaero.common.gui."),"Y opens minimap settings");
                mc.gui.screen().onClose();
            }
            case 175->{
                if(mc.gui.screen()!=null)mc.gui.setScreen(null);
                cmd("tp @s 75 112 19 -45 22");
                settings.set("coordinates",false);
            }
            case 195->{
                shot("restored");normal=XaeroHud.size();
                settings.set("mini_style",false);
            }
            case 200->composites=MapFrame.drawn;
            case 206->{
                shot("vanillaMap");
                check(composites==MapFrame.drawn,"vanilla frame");
                settings.set("mini_style",true);
            }
            case 218->{
                check(composites<MapFrame.drawn,"frame restored");
                zoom(true);
            }
            case 235->{
                shot("enlarged");
                check(XaeroHud.size()>normal,"enlarged "+XaeroHud.size()+" / "+normal);
                zoom(false);
            }
            case 254->{shot("afterZoom");check(XaeroHud.size()==normal,"zoom released");stage=3;tick=0;mc.disconnectWithSavingScreen();}
        }
        if(stage==3&&tick>18){
            check(mc.level==null,"disconnected");System.out.println("WORLD_INTEROP_OK");mc.stop();stage=4;
        }
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();stage=4;}
        });
    }
}
