package dev.hyperion.client;
import java.nio.file.*;
import java.util.Objects;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static dev.hyperion.client.OnlineLyrics.Status.*;

/** Uses controlled media events with the live opt-in HTTPS provider. Does not touch actual playback. */
public final class NovaOnline implements ClientModInitializer {
    static final class TestPlayer implements MusicSource.Reader {
        volatile int index;
        volatile long position=74000;
        volatile boolean pause;
        public WindowsMedia.Track read(boolean artwork,boolean includePaused){
            if(pause)return null;
            boolean first=index==0;
            String name=first?"晴天":"起风了",artist=first?"周杰伦":"买辣椒也用券";
            String id=(first?"QQMusic.exe":"cloudmusic.exe")+"\n"+name+"\n"+artist+"\n";
            return new WindowsMedia.Track(id,name,artist,"",true,position,first?270000:326000,1,System.nanoTime(),null);
        }
        public void close(){}
    }
    TestPlayer player=new TestPlayer();
    MusicIsland island;
    Appearance a;
    Minecraft mc;
    int tick,stage;
    long begin=System.nanoTime();
    PanelScreen panel;
    String last="";
    void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("CHECK "+name);}
    void snap(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void next(){stage++;tick=0;}
    void step()throws Exception{
        if(stage>=13)return;
        if(System.nanoTime()-begin>190_000_000_000L||tick>800)throw new AssertionError("timeout stage="+stage+" status="+(island==null?"":island.lyricStatus()));
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        tick++;
        var song=island==null?null:island.source.current();
        switch(stage){
        case 0->{
            if(tick<15)return;
            a=HyperionClient.preferences;
            check(!a.enabled("online_lyrics"),"offline default");
            island=HyperionClient.hud.music;island.source.close();island.source=new MusicSource.Local(()->player);
            a.set("album",false);
            next();
            var level=new LevelSettings("Online lyrics",GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("music",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
        }
        case 1->{
            if(mc.level==null||mc.player==null||mc.gui.screen()!=null||song==null)return;
            check(song.status()==OFFLINE&&!island.hasLyrics(),"media metadata before opt-in");
            panel=new PanelScreen(null,null,mc,false);mc.gui.setScreen(panel);panel.select(PanelScreen.MUSIC);
            var win=mc.getWindow();
            mc.mouseHandler.onMove(win.handle(),panel.screenX(416)*win.getScreenWidth()/win.getGuiScaledWidth(),panel.screenY(45)*win.getScreenHeight()/win.getGuiScaledHeight(),0,0);
            check(panel.limit==0&&panel.cards.size()==6&&panel.cards.get(5).key().equals("online_lyrics"),"one page and folder in header");
            a.set("online_lyrics",true);a.save();check(new Appearance().enabled("online_lyrics"),"opt-in persists");
            next();
        }
        case 2->{
            if(song==null||song.status()!=ONLINE)return;
            last=song.lyrics().at(song.position(),0);
            check(!last.isBlank()&&song.cover()==null&&island.hasLyrics(),"QQ Music session with real timed lyrics and no cover");
            next();
        }
        case 3->{
            var win=mc.getWindow();
            mc.mouseHandler.onMove(win.handle(),panel.screenX(420)*win.getScreenWidth()/win.getGuiScaledWidth(),panel.screenY(45)*win.getScreenHeight()/win.getGuiScaledHeight(),0,0);
            if(tick<24)return;
            snap("synced");
            panel.onClose();player.position=119000;next();
        }
        case 4->{
            if(song==null||song.position()<119000)return;
            check(!Objects.equals(last,song.lyrics().at(song.position(),0)),"player seek moves to a different line");
            player.index=1;next();
        }
        case 5->{
            if(song==null||!song.title().equals("起风了"))return;
            check(song.status()==SEARCH&&song.lyrics().empty(),"old timeline dropped on switch");
            next();
        }
        case 6->{
            if(song==null||song.status()!=ONLINE)return;
            check(island.hasLyrics()&&song.lyrics().usable(326),"NetEase session with real timed lyrics");
            Files.writeString(Files.createDirectories(Lyrics.root()).resolve("起风了.lrc"),"[00:00.01]Hyperion\\n[00:30.00]本地优先".replace("\\n","\n"));
            next();
        }
        case 7->{
            if(song==null||song.status()!=LOCAL)return;
            check(song.lyrics().at(119000,0).equals("本地优先"),"local import takes priority");
            a.set("privacy",true);next();
        }
        case 8->{
            if(tick<14)return;
            check(song==null&&!island.playing(),"privacy clears song");
            a.set("privacy",false);player.pause=true;next();
        }
        case 9->{
            if(tick<18)return;
            check(!island.playing(),"paused session hidden");a.set("online_lyrics",false);player.pause=false;next();
        }
        case 10->{
            if(song==null||song.status()!=LOCAL)return;
            check(island.hasLyrics(),"local import works offline");
            a.set("lyrics",false);next();
        }
        case 11->{
            if(tick<16)return;
            check(!island.hasLyrics()&&island.playing(),"lyrics switch does not hide player");
            mc.disconnectWithSavingScreen();next();
        }
        case 12->{
            if(tick<14)return;
            check(mc.level==null,"disconnect");next();System.out.println("HYPERION_ONLINE_OK");mc.stop();
        }
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){e.printStackTrace();System.out.println("TEST_FAIL");stage=13;mc.stop();}});
    }
}
