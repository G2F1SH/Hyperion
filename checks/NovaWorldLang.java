package dev.hyperion.client;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

public final class NovaWorldLang implements ClientModInitializer {
    private final String[] codes={"zh_cn","fr_fr","ru_ru","en_gb","en_us","es_es","zh_cn"};
    private final String[] titles={"我的收藏","Favoris","Избранное","Favourites","Favorites","Favorites","我的收藏"};
    private final long started=System.nanoTime();
    private int phase,n,i;
    private Minecraft mc;
    private WheelScreen wheel;
    private CompletableFuture<?> reload;
    private void check(boolean ok,String what){if(!ok)throw new AssertionError(codes[i]+" "+what);}
    private void shot(String name){Screenshot.grab(mc.gameDirectory,codes[i]+"-"+name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    private void step(){
        if(phase==4)return;
        check(System.nanoTime()-started<230_000_000_000L,"world language timeout "+phase+" "+n);
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null||reload!=null&&!reload.isDone())return;
        if(reload!=null){reload.join();reload=null;}
        if(phase==0){
            if(n==0){
                try{
                    java.nio.file.Files.createDirectories(MenuBackdrop.DIR);
                    java.nio.file.Files.copy(java.nio.file.Path.of("../clip341.mp4"),MenuBackdrop.DIR.resolve("loop.mp4"));
                    HyperionClient.preferences.set("custom_home",true);
                    HyperionClient.preferences.extraValue("menu.image","loop.mp4");
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }catch(Exception e){throw new AssertionError(e);}
            }
            if(++n<15)return;
            if(!MenuBackdrop.playing()&&n<100)return;
            check(MenuBackdrop.playing(),"title video before world");
            phase=1;n=0;
            var level=new LevelSettings("Hyperion i18n",GameType.CREATIVE,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("i18n",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
            return;
        }
        if(phase==1){
            if(mc.player==null||mc.level==null||mc.gui.screen()!=null||++n<40)return;
            check(mc.hasSingleplayerServer(),"local test world");
            check(!MenuBackdrop.playing()&&ProcessHandle.current().children().noneMatch(p->
                p.info().command().orElse("").toLowerCase().contains("ffmpeg")),"world releases decoder");
            System.out.println("CHECK video stopped in world");
            for(String key:List.of("clock","sunset","biome","facing","vitals","fps","durability","gear_warn","effects","detailed"))HyperionClient.preferences.set(key,true);
            HyperionClient.preferences.set("music",false);
            mc.getConnection().sendCommand("gamerule minecraft:send_command_feedback false");
            mc.getConnection().sendCommand("time set 10200");
            mc.getConnection().sendCommand("effect give @s minecraft:speed 180 1 true");
            mc.getConnection().sendCommand("item replace entity @s weapon.mainhand with minecraft:diamond_pickaxe[minecraft:damage=1510]");
            mc.getConnection().sendCommand("tp @s 75 96 19 -45 22");
            mc.player.getAbilities().flying=true;
            mc.player.onUpdateAbilities();
            phase=2;n=-22;return;
        }
        if(phase==3){
            if(++n<25)return;
            check(mc.level==null,"disconnect");
            if(!MenuBackdrop.playing()&&n<100)return;
            check(MenuBackdrop.playing(),"title video on return");
            System.out.println("HYPERION_WORLD_LANG_OK");phase=4;mc.stop();return;
        }
        switch(++n){
            case 14->{
                check(PanelScreen.tabTitle(PanelScreen.SAVED).equals(titles[i]),"favorites in world");
                check(!UiLang.format("hud.ends","X").contains("%s")&&UiLang.format("hud.ends","X").contains("X"),"argument");
                if(codes[i].equals("es_es"))check(UiLang.tr("nav.color").equals("Color"),"US fallback");
                shot("hud");mc.gui.setScreen(wheel=new WheelScreen(mc));
                check(wheel.items.size()==6,"wheel setup");
            }
            case 25->{
                check(mc.gui.screen()==wheel,"wheel visible");
                check(wheel.getTitle().getString().equals(UiLang.tr("bind.wheel")),"wheel title");
                shot("wheel");
                System.out.println("CHECK "+codes[i]+" "+wheel.getTitle().getString()+" | "+UiLang.tr("hud.sunset")+" | "+wheel.items.stream().map(PanelScreen.Item::name).toList());
                wheel.onClose();
            }
            case 31->{
                n=0;
                if(i==codes.length-1){phase=3;mc.disconnectWithSavingScreen();return;}
                mc.getLanguageManager().setSelected(codes[++i]);
                mc.options.languageCode=codes[i];reload=mc.reloadResourcePacks();
            }
        }
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();phase=4;mc.stop();}
        });
    }
}
