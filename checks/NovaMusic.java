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
public class NovaMusic implements ClientModInitializer {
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
    static class Fake implements MusicSource {
        boolean enabled=true,art=true,sync=true,pause;
        int[] cover;
        long start;
        Lyrics lyrics;
        @Override public void configure(boolean active,boolean art,boolean lyrics){
            enabled=active;this.art=art;sync=lyrics;
        }
        @Override public Song current(){
            return !enabled||pause?null:new Song("Hyperion","音乐岛试听",30000,165000,1,start,art?cover:null,sync?lyrics:Lyrics.EMPTY);
        }
        @Override public void close(){}
    }
    Fake demo=new Fake();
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
                        check(ModernText.active(),"font enabled");
                        for(String k:List.of("coordinates","facing","speed","durability","vitals","clock","sunset","biome","music","lyrics","album"))a.set(k,true);
                        a.set("effect_limit",60);a.save();
                        var dir=mc.gameDirectory.toPath();
                        var lrc=dir.resolve("Hyperion.lrc");
                        Files.writeString(lrc,"[offset:200]\n[00:01.00][00:04.00]时间轴测试\n[00:29.000]沿着光，走过林间的风\n[00:34.60]日落之前，山海之间\n[01:49.30]结束\n");
                        check(Lyrics.importFile(lrc),"import");
                        var match=Lyrics.match(Lyrics.root(),"音乐岛试听","Hyperion");
                        demo.lyrics=Lyrics.read(match);
                        check(demo.lyrics.at(799,0).isBlank()&&demo.lyrics.at(801,0).equals("时间轴测试"),"LRC offset");
                        check(demo.lyrics.at(34410,0).startsWith("日落")&&demo.lyrics.at(34410,-500).startsWith("沿着"),"LRC seeking");
                        try(var in=NovaMusic.class.getResourceAsStream("/assets/hyperion/icon.png")){
                            demo.cover=MusicSource.Local.decode(in.readAllBytes());
                            check(demo.cover!=null&&demo.cover.length==9216,"art decode");
                        }
                        hud.music.source.close();hud.music.source=demo;
                        demo.pause=true;
                    }
                    case 109 -> {cmd("gamerule minecraft:show_advancement_messages false");}
                    case 150 -> {
                        check(!HudLayout.keys.contains("minimap"),"removed terrain overlay");
                        shot("plain");
                        demo.start=System.nanoTime();demo.pause=false;
                    }
                    case 170 -> {check(hud.music.playing()&&hud.music.hasLyrics(),"song and lyrics");shot("music");a.set("album",false);}
                    case 185 -> {
                        check(!demo.art,"cover switch");
                        check(hud.music.playing()&&hud.music.hasLyrics(),"no cover keeps playback and lyrics");
                        a.save();
                        var saved=new Appearance();
                        check(!saved.enabled("album")&&saved.enabled("lyrics")&&saved.enabled("music_progress"),
                            "cover off persists independently of lyrics and progress");
                        shot("no-art");key("f8");
                    }
                    case 198 -> {panel=(PanelScreen)mc.gui.screen();click(90,279);check(panel.tab==14,"music tab");aim(panel.screenX(554),panel.screenY(25));}
                    case 211 -> {shot("controls");click(922,130);check(a.enabled("album"),"cover click");click(418,284);check(!a.enabled("lyrics"),"lyrics toggle");panel.onClose();}
                    case 224 -> {
                        check(demo.art&&new Appearance().enabled("album"),"cover restored after panel close");
                        shot("metadata");a.set("lyrics",true);
                    }
                    case 238 -> {shot("line-two");mc.gui.setScreen(new LayoutScreen(null,hud));}
                    case 248 -> {
                        edit=(LayoutScreen)mc.gui.screen();
                        var box=edit.boxes.stream().filter(x->x.key().equals("music")).findFirst().orElseThrow();
                        var gear=edit.boxes.stream().filter(x->x.key().equals("gear_warn")).findFirst().orElseThrow();
                        check(gear.y()>box.bottom(),"alerts beneath island");
                        move("music",edit.w*.63f,edit.h*.33f,true);
                    }
                    case 256 -> {shot("layout");edit.keyPressed(new KeyEvent(KEY_RETURN,0,0));}
                    case 268 -> {
                        shot("music-moved");
                        check(hud.layout.pins.containsKey("music"),"island saved");
                        a.set("privacy",true);mc.debugEntries.toggleDebugOverlay();
                        cmd("say PRIVATECHAT");
                        cmd("title @s title \"PRIVATESERVER\"");
                    }
                    case 278 -> {shot("privacy");check(!demo.enabled,"privacy disables source");mc.debugEntries.toggleDebugOverlay();a.set("privacy",false);demo.pause=true;cmd("title @s clear");}
                    case 292 -> {shot("paused");check(!hud.music.playing(),"pause");a.set("gear_warn",false);a.set("effect_warn",false);}
                    case 300 -> {key("f8");}
                    case 311 -> {panel=(PanelScreen)mc.gui.screen();aim(panel.screenX(530),panel.screenY(34));shot("home");panel.search.setValue("字体");}
                    case 322 -> {shot("font");check(panel.cards.size()==4&&panel.cards.getFirst().key().equals("modern_text")&&panel.cards.stream().anyMatch(t->t.key().equals("font_shadow")),"font search");click(542,129);check(!ModernText.active(),"static rendering");}
                    case 330 -> {click(550,129);check(ModernText.active(),"dynamic rendering");panel.search.setValue("");panel.onClose();}
                    case 350 -> {stage=3;mc.disconnectWithSavingScreen();tick=0;}
                }
                if(stage==3&&tick>14){check(mc.level==null,"disconnected");System.out.println("WORLD_TEST_OK");mc.stop();stage=4;}
            }catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();stage=4;}
        });
    }
}
