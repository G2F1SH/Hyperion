package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.input.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import java.nio.file.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
public class NovaWorld implements ClientModInitializer {
    int stage,tick,loaded;
    long started=System.nanoTime();
    PanelScreen panel;
    Minecraft mc;
    Appearance a;
    InfoHud hud;
    LayoutScreen edit;
    WheelScreen menu;
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("WORLD_CHECK "+s);}
    void cmd(String s){mc.getConnection().sendCommand(s);}
    void key(String s){KeyMapping.click(InputConstants.getKey("key.keyboard."+s));}
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->System.out.println(msg.getString()));}
    MouseButtonEvent button(double x,double y){return new MouseButtonEvent(x,y,new MouseButtonInfo(1,0));}
    void click(float x,float y){var e=button(panel.screenX(x),panel.screenY(y));panel.mouseClicked(e,false);panel.mouseReleased(e);}
    void aim(float x,float y){
        var w=mc.getWindow();
        mc.mouseHandler.onMove(w.handle(),x*w.getScreenWidth()/w.getGuiScaledWidth(),y*w.getScreenHeight()/w.getGuiScaledHeight(),0,0);
    }
    void move(String key,float x,float y,boolean release){
        var box=edit.boxes.stream().filter(b->b.key().equals(key)).findFirst().orElseThrow();
        var from=button(box.centerX()*edit.k,box.centerY()*edit.k);
        var to=button(x*edit.k,y*edit.k);
        edit.mouseClicked(from,false);
        edit.mouseDragged(to,to.x()-from.x(),to.y()-from.y());
        if(release)edit.mouseReleased(to);
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            if((System.nanoTime()-started)>220000000000L){System.out.println("WORLD_TIMEOUT "+mc.gui.screen());mc.stop();return;}
            if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
            try{
                ++tick;
                if(stage==0&&tick>12){
                    stage=1;
                    a=HyperionClient.preferences;
                    hud=HyperionClient.hud;
                    var level=new LevelSettings("Nova sandbox",GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("nova-world",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
                    return;
                }
                if(stage==1&&mc.level!=null&&mc.player!=null&&mc.gui.screen()==null&&++loaded>=45){
                    check(mc.hasSingleplayerServer(),"local level ready");
                    cmd("gamerule minecraft:send_command_feedback false");
                    cmd("tp @s 75 96 19 -45 22");
                    mc.player.getAbilities().flying=true;
                    mc.player.onUpdateAbilities();
                    cmd("effect give @s minecraft:speed 120 1");
                    cmd("effect give @s minecraft:regeneration 60 0");
                    cmd("effect give @s minecraft:resistance infinite 0");
                    cmd("effect give @s minecraft:haste 90 1 true");
                    cmd("item replace entity @s weapon.mainhand with minecraft:diamond_pickaxe[minecraft:damage=1510]");
                    cmd("item replace entity @s armor.head with minecraft:iron_helmet[minecraft:damage=161]");
                    cmd("time set 10800");
                    stage=2;tick=0;return;
                }
                if(stage==2)switch(tick){
                    case 6 -> {mc.player.getAbilities().flying=true;mc.player.onUpdateAbilities();}
                    case 25 -> {
                        check(mc.player.getActiveEffects().size()>=3,"effects");
                        check(mc.player.getMainHandItem().isDamageableItem(),"tool supplied");
                        check(mc.getFps()>0,"fps count");
                        check(ModernText.active(),"font enabled");
                        shot("default");
                        for(String k:List.of("coordinates","facing","speed","durability","vitals","clock","sunset","biome"))a.set(k,true);
                        a.set("effect_limit",60);a.save();
                        key("f8");
                    }
                    case 34 -> {
                        panel=(PanelScreen)mc.gui.screen();
                        check(panel.tab==12,"home via F8");
                        aim(panel.screenX(527),panel.screenY(47));
                    }
                    case 44 -> {shot("home");click(90,172);check(panel.tab==8,"HUD from sidebar");}
                    case 55 -> {shot("hud");click(548,47);check(panel.cards.stream().anyMatch(t->t.key().equals("clock")),"clock group");}
                    case 65 -> {shot("world");click(83,224);}
                    case 75 -> {check(panel.tab==13,"survival page");shot("gear");click(617,47);}
                    case 85 -> {check(panel.cards.getFirst().key().equals("effects"),"effects");shot("potions");click(84,276);}
                    case 95 -> {check(panel.tab==14,"music");shot("music");click(87,122);}
                    case 105 -> {check(panel.tab==12,"favorites");shot("saved");click(90,327);}
                    case 115 -> {check(panel.tab==6,"theme");shot("theme");click(89,120);click(710,564);}
                    case 125 -> {
                        edit=(LayoutScreen)mc.gui.screen();check(edit.boxes.size()>=12,"edit count "+edit.boxes.size());
                        System.out.println("WORLD_LAYOUT "+edit.boxes);
                        shot("edit");move("fps",edit.w/2,edit.h*.31f,false);
                    }
                    case 133 -> {
                        shot("drag");
                        edit.mouseReleased(button(0,0));
                        check(edit.draft.pins.containsKey("fps"),"drag FPS");
                        move("clock",edit.w*.86f,edit.h*.49f,true);
                    }
                    case 140 -> {edit.mouseScrolled(edit.w*.86f*edit.k,edit.h*.49f*edit.k,0,1);}
                    case 148 -> {
                        shot("moved");edit.keyPressed(new KeyEvent(KEY_RETURN,0,0));
                        check(mc.gui.screen()==panel,"return to panel");
                        check(hud.layout.percent("clock")==105,"scaled clock");
                        check(new HudLayout(new Appearance()).pins.equals(hud.layout.pins),"layout on disk");
                        panel.onClose();
                    }
                    case 160 -> {
                        check(mc.gui.screen()==null,"closed");shot("live");
                        check(edit.boxes.stream().noneMatch(b->b.key().equals("minimap")),"map absent");
                        boolean alternate=HyperionClient.wheel.temporary();
                        check(HyperionClient.wheel.matches(InputConstants.getKey(alternate?"key.keyboard.k":"key.keyboard.y")),"effective wheel binding");
                        key(alternate?"k":"y");
                    }
                    case 169 -> {
                        menu=(WheelScreen)mc.gui.screen();check(menu.items.size()>=6,"wheel list");
                        aim(menu.width/2f,menu.height*.2f);
                    }
                    case 178 -> {
                        shot("wheel");menu.keyReleased(new KeyEvent(HyperionClient.wheel.temporary()?KEY_K:KEY_Y,0,0));
                        check(!a.enabled("fps"),"wheel toggled fps");
                    }
                    case 186 -> {
                        check(mc.gui.screen()==null,"return from wheel");
                        a.set("fps",true);
                        a.set("privacy",true);
                        cmd("scoreboard objectives add Private dummy");
                        cmd("scoreboard objectives setdisplay sidebar Private");
                        cmd("scoreboard players set @s Private 12345");
                        cmd("say PRIVATECHAT");
                        cmd("title @s title \"PRIVATESERVER\"");
                    }
                    case 201 -> {shot("privacy");check(!hud.music.playing(),"privacy hides music");a.set("privacy",false);}
                    case 219 -> {shot("public");mc.player.setReducedDebugInfo(true);}
                    case 225 -> {check(mc.showOnlyReducedInfo(),"reduced");shot("reduced");mc.player.setReducedDebugInfo(false);mc.gui.hud.toggle();}
                    case 232 -> {shot("f1");mc.gui.hud.toggle();cmd("scoreboard objectives remove Private");cmd("title @s clear");}
                    case 245 -> {hud.layout.pins.clear();a.set("effect_limit",10);a.set("gear_warn",false);}
                    case 270 -> {shot("clean");mc.gui.setScreen(new LayoutScreen(null,hud));}
                    case 277 -> {edit=(LayoutScreen)mc.gui.screen();move("clock",edit.w/2,edit.h/2,true);edit.onClose();check(hud.layout.pins.isEmpty(),"cancel preserves layout");}
                    case 285 -> {check(mc.gui.screen()==null,"world returned");stage=3;mc.disconnectWithSavingScreen();tick=0;}
                }
                if(stage==3&&tick>14){check(mc.level==null,"disconnected");System.out.println("WORLD_TEST_OK");mc.stop();stage=4;}
            }catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();stage=4;}
        });
    }
}
