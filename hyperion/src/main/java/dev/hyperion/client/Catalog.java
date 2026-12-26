package dev.hyperion.client;

import dev.hyperion.api.HyperionPage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.*;
import net.minecraft.client.gui.screens.options.controls.*;
import java.util.*;
import static dev.hyperion.client.PanelScreen.*;

/** Only advertise modules for which there is a usable action. */
final class Catalog {
    static final String VOX="voxlumen";
    record Entry(String icon,int accent,Action action,KeyMapping binding){}
    @FunctionalInterface interface Action { void open(PanelScreen parent) throws ReflectiveOperationException; }
    @FunctionalInterface private interface Resolver { Action get() throws ReflectiveOperationException; }
    final Map<Item,Entry> entries=new LinkedHashMap<>();
    private static final int MINI=0x78debb,WORLD=0x8cbcff,JEI=0xffc17d;
    private boolean optional(String id,String name,String hint,String icon,int color,Resolver resolver){
        if(!FabricLoader.getInstance().isModLoaded(id))return false;
        try{
            var action=resolver.get();
            if(action!=null){link(MODS,id,name,hint,icon,color,action);return true;}
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){HyperionClient.report(e);}
        return false;
    }
    static String aliases(String id){
        return switch(id){
            case "xaerominimap"->"xaero's minimap xaero minimap 雷达 小地图 路点 航点";
            case "xaeroworldmap"->"xaero's world map xaero worldmap 世界地图 大地图 全屏地图";
            case "jei"->"just enough items jei 物品 合成表 合成配方 书签 物品栏";
            case VOX->"Vox Lumen 光追 光线追踪 路径追踪 降噪 采样 重建 调试 调色 曝光 色调映射 饱和度 DLSS DLAA ray tracing denoise samples color grading exposure tone mapping";
            case "jade"->"Jade 玉 方块 实体 目标信息";
            default->"";
        };
    }
    private Item link(int group,String key,String name,String hint,String icon,int accent,Action action){
        var item=new Item(key,group,name,hint);
        entries.put(item,new Entry(icon,accent,action,null));
        return item;
    }
    private void binding(int group,KeyMapping key,String name,String hint,String icon,int accent){
        var item=new Item("bind."+group+"."+key.getName(),group,name,hint);
        entries.put(item,new Entry(icon,accent,s->s.capture(item),key));
    }
    Catalog(Minecraft mc){
        var loader=FabricLoader.getInstance();
        var opts=mc.options;
        link(APPEARANCE,"font_edit","@option.font_edit","@option.font_edit.hint","font",0x89dbbf,s->mc.gui.setScreen(new DetailScreen(s,false)));
        link(APPEARANCE,"tip_edit","@option.tip_edit","@option.tip_edit.hint","layers",0xffbb7c,s->mc.gui.setScreen(new DetailScreen(s,true)));
        link(APPEARANCE,"home_edit","@option.home_edit","@option.home_edit.hint","home",0x6fe0ba,s->mc.gui.setScreen(new LayoutScreen(s,HyperionClient.hud,true)));
        link(HOME,"edit_layout","@option.edit_layout","@option.edit_layout.hint","layout",0x57d7be,s->mc.gui.setScreen(new LayoutScreen(s,HyperionClient.hud)));
        link(Tools.MUSIC,"lyrics_folder","@option.lyrics_folder","@option.lyrics_folder.hint","folder",0xffcb81,s->s.openLyrics());
        optional(VOX,"@option.voxlumen","@option.voxlumen.hint",VOX,0x5ac5ee,VoxLumen::action);
        optional("xaerominimap","@option.xaerominimap","@option.xaerominimap.hint","radar",MINI,ModScreens::minimap);
        optional("xaeroworldmap","@option.xaeroworldmap","@option.xaeroworldmap.hint","atlas",WORLD,ModScreens::worldmap);
        optional("jade","@option.jade","@option.jade.hint","cube",0x6ce1b4,ModScreens::jade);
        if(!optional("jei","@option.jei","@option.jei.hint","recipes",JEI,ModScreens::jei)
                &&loader.isModLoaded("jei")){
            link(MODS,"jei","@option.jei_keys","@option.jei_keys.hint","recipes",JEI,s->s.showKeys("JEI"));
        }
        if(loader.isModLoaded("mousetweaks")){
            try{
                var ctor=Class.forName("yalter.mousetweaks.ConfigScreen",false,getClass().getClassLoader()).asSubclass(Screen.class).getConstructor(Screen.class);
                link(MODS,"mousetweaks","@option.mousetweaks","@option.mousetweaks.hint","pointer",0x97c5ff,s->mc.gui.setScreen(ctor.newInstance(s)));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException e){HyperionClient.report(e);}
        }
        KeyMapping zoom=HyperionClient.zoom;
        for(var k:opts.keyMappings){
            if("key.wi_zoom.zoom".equals(k.getName())){
                zoom=k;
                binding(MODS,k,"@option.zoom","@option.zoom.hint","binoculars",0x6be6c0);
            }
            if("key.unlockIME".equals(k.getName())){
                binding(MODS,k,"@option.ime","@option.ime.hint","languages",0xb9a6ff);
            }
        }
        if(zoom!=null){
            boolean builtin=zoom==HyperionClient.zoom;
            var entry=new Item("assist_zoom",ASSIST,"@option.assist_zoom",builtin?"@option.assist_zoom.hint":"@option.zoom");
            entries.put(entry,new Entry("binoculars",0x6be6c0,s->s.capture(entry),zoom));
        }else link(ASSIST,"assist_zoom","@option.assist_zoom","@option.zoom","binoculars",0x6be6c0,s->s.showKeys("wi_zoom"));
        for(var source:loader.getEntrypointContainers("hyperion:pages",HyperionPage.class)){
            try{
                var page=source.getEntrypoint();
                String key=source.getProvider().getMetadata().getId()+"."+entries.size();
                link(MODS,key,Objects.requireNonNull(page.title()),Objects.requireNonNull(page.description()),
                    "puzzle",0x80dacc,s->mc.gui.setScreen(Objects.requireNonNull(page.create(s))));
            }catch(LinkageError|RuntimeException e){HyperionClient.report(e);}
        }
        link(GAME,"video","@option.video","@option.video.hint","view",0x8caaff,s->mc.gui.setScreen(new VideoSettingsScreen(s,mc,opts)));
        link(GAME,"sound","@option.sound","@option.sound.hint","volume",0xffc38b,s->mc.gui.setScreen(new SoundOptionsScreen(s,opts)));
        link(GAME,"controls","@option.controls","@option.controls.hint","gamepad",0x91e8ca,s->mc.gui.setScreen(new ControlsScreen(s,opts)));
        link(GAME,"chat","@option.chat","@option.chat.hint","chat",0xbda1ff,s->mc.gui.setScreen(new ChatOptionsScreen(s,opts)));
        link(GAME,"accessibility","@option.accessibility","@option.accessibility.hint","access",0xff98b6,s->mc.gui.setScreen(new AccessibilityOptionsScreen(s,opts)));
        link(GAME,"keybinds","@option.keybinds","@option.keybinds.hint","keyboard",0x8bc1f5,s->s.showKeys(""));
    }
}
