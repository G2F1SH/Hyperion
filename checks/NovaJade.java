package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import java.util.*;

public final class NovaJade implements ClientModInitializer {
    Minecraft mc;
    PanelScreen panel;
    Appearance a;
    final MusicSource song=new MusicSource(){
        public void configure(boolean active,boolean art,boolean lyrics){}
        public Song current(){return new Song("Hyperion","同步歌词演示",46500,183000,1,System.nanoTime(),null,
                Lyrics.current("沿着光，走过林间的风"),OnlineLyrics.Status.LOCAL);}
        public void close(){}
    };
    int tick,stage,loaded;
    long begin=System.nanoTime();
    void shot(String label){Screenshot.grab(mc.gameDirectory,label+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void cmd(String command){mc.getConnection().sendCommand(command);}
    void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("CHECK "+name);}
    void inspect()throws Exception{
        var overlay=Class.forName("snownee.jade.overlay.OverlayRenderer");
        var handler=Class.forName("snownee.jade.JadeClient").getMethod("tickHandler").invoke(null);
        var root=handler.getClass().getField("rootElement").get(handler);
        check(root!=null,"real Jade target "+mc.hitResult);
        check(Class.forName("dev.hyperion.client.mixin.jade.JadeTagAccess").isInstance(root),"Jade element tag");
        check(overlay.getField("shown").getBoolean(null),"Jade visible");
        Object animation=overlay.getField("animation").get(null);
        Object rect=animation.getClass().getField("rect").get(animation);
        String s="JADE_RECT";
        for(String k:List.of("X","Y","Width","Height"))s+=" "+rect.getClass().getMethod("get"+k).invoke(rect);
        System.out.println(s+" scale="+mc.getWindow().getGuiScale());
        if(tick==109)check(((Number)rect.getClass().getMethod("getY").invoke(rect)).floatValue()>24,"Jade avoids music");
    }
    void step()throws Exception{
        if(System.nanoTime()-begin>185_000_000_000L)throw new AssertionError("test timed out "+stage);
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        tick++;
        if(stage==0&&tick>14){
            a=HyperionClient.preferences;
            a.set("music",false);a.set("hud_opacity",78);a.set("coordinates",true);
            a.set("clock",true);a.set("facing",true);a.set("biome",true);a.set("vitals",true);
            check(a.enabled("jade_style"),"Jade skin default on");
            stage=1;
            var level=new LevelSettings("Jade check",GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("jade-world",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
            return;
        }
        if(stage==1&&mc.level!=null&&mc.player!=null&&mc.gui.screen()==null&&++loaded>35){
            cmd("gamerule minecraft:send_command_feedback false");
            cmd("gamerule minecraft:show_advancement_messages false");
            cmd("time set 1800");
            cmd("fill 68 123 16 72 123 22 minecraft:grass_block");
            cmd("setblock 70 125 21 minecraft:diamond_block");
            cmd("tp @s 70.5 124 18.5 0 0");
            cmd("item replace entity @s weapon.mainhand with minecraft:diamond_pickaxe");
            stage=2;tick=0;return;
        }
        if(stage==2)switch(tick){
            case 45->{inspect();shot("jade");a.set("jade_style",false);}
            case 56->{inspect();shot("original");a.set("jade_style",true);a.set("hud_opacity",28);}
            case 68->{shot("transparent");a.set("hud_opacity",100);a.set("hud_scale",120);}
            case 83->{
                shot("opaque");cmd("setblock 70 125 21 minecraft:chest");
                HyperionClient.hud.music.source.close();HyperionClient.hud.music.source=song;
                a.set("music",true);a.set("hud_opacity",78);
            }
            case 109->{inspect();shot("chest");mc.options.guiScale().set(2);mc.resizeGui();}
            case 128->{inspect();shot("scale2");mc.gui.setScreen(panel=new PanelScreen(null,null,mc,false));panel.select(PanelScreen.HUD);panel.section(2);}
            case 140->{shot("hud");panel.search.setValue("jade");check(panel.cards.stream().anyMatch(t->t.key().equals("jade_style")),"find style");}
            case 152->{
                shot("search");
                var jade=panel.catalog.entries.entrySet().stream().filter(e->e.getKey().key().equals("jade")).findFirst().orElseThrow();
                jade.getValue().action().open(panel);
                check(mc.gui.screen().getClass().getName().equals("snownee.jade.gui.HomeConfigScreen"),"Jade settings");
            }
            case 169->{shot("jade-ui");mc.gui.screen().onClose();check(mc.gui.screen()==panel,"return to Hyperion");panel.onClose();}
            case 176->{a.save();check(new Appearance().enabled("jade_style"),"style persisted");stage=3;mc.disconnectWithSavingScreen();tick=0;}
        }
        if(stage==3&&tick>16){check(mc.level==null,"disconnect");stage=4;System.out.println("HYPERION_JADE_OK");mc.stop();}
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){e.printStackTrace();System.out.println("TEST_FAIL");stage=4;mc.stop();}});
    }
}
