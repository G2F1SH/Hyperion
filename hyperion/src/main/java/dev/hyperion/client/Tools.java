package dev.hyperion.client;

import java.util.*;
import dev.hyperion.client.PanelScreen.Item;

final class Tools {
    static final int SURVIVAL=13,MUSIC=14,ASSIST=15;
    static final List<Item> items=List.of(
        new Item("gear_warn",SURVIVAL,"@option.gear_warn","@option.gear_warn.hint"),
        new Item("effect_warn",SURVIVAL,"@option.effect_warn","@option.effect_warn.hint"),
        new Item("gear_limit",SURVIVAL,"@option.gear_limit","@option.gear_limit.hint",1,50),
        new Item("effect_limit",SURVIVAL,"@option.effect_limit","@option.effect_limit.hint",3,60),
        new Item("privacy",HudSettings.TAB,"@option.privacy","@option.privacy.hint"),
        new Item("music",MUSIC,"@option.music","@option.music.hint"),
        new Item("album",MUSIC,"@option.album","@option.album.hint"),
        new Item("lyrics",MUSIC,"@option.lyrics","@option.lyrics.hint"),
        new Item("music_progress",MUSIC,"@option.music_progress","@option.music_progress.hint"),
        new Item("lyric_shift",MUSIC,"@option.lyric_shift","@option.lyric_shift.hint",-50,50),
        new Item("online_lyrics",MUSIC,"@option.online_lyrics","@option.online_lyrics.hint"),
        new Item("slot_numbers",SURVIVAL,"@option.slot_numbers","@option.slot_numbers.hint"),
        new Item("unbreaking_factor",SURVIVAL,"@option.unbreaking_factor","@option.unbreaking_factor.hint"),
        new Item("gamma_override",ASSIST,"@option.gamma_override","@option.gamma_override.hint"),
        new Item("gamma_percent",ASSIST,"@option.gamma_percent","@option.gamma_percent.hint",0,1500),
        new Item("steady_light",ASSIST,"@option.steady_light","@option.steady_light.hint"),
        new Item("steady_vision",ASSIST,"@option.steady_vision","@option.steady_vision.hint"),
        new Item("no_view_bob",ASSIST,"@option.no_view_bob","@option.no_view_bob.hint"),
        new Item("no_damage_tilt",ASSIST,"@option.no_damage_tilt","@option.no_damage_tilt.hint"),
        assist("health_warn"),assist("health_limit",1,10),assist("air_warn"),assist("food_warn"),
        assist("portal_coords"),assist("mining_guard"),assist("mining_limit",1,32),
        assist("drop_confirm"),assist("single_place"),assist("held_count"),assist("free_slots")
    );
    private static Item assist(String id){return assist(id,0,0);}
    private static Item assist(String id,int lo,int hi){return new Item(id,ASSIST,"@option."+id,"@option."+id+".hint",lo,hi);}
    static final String[] icons={"shield","bell","armor","timer","privacy","music","album","lyrics","progress","delay","signal","pick","stars",
        "sun","exposure","flame","moon","footprints","heart",
        "heart","healthLimit","airWaves","food","portal","guard","pick","lock","brick","boxes","bag"};
    static final Map<String,Object> defaults=Map.ofEntries(
        Map.entry("gear_warn",true),Map.entry("effect_warn",true),
        Map.entry("gear_limit",10),Map.entry("effect_limit",10),Map.entry("privacy",false),
        Map.entry("music",true),Map.entry("album",true),Map.entry("lyrics",true),
        Map.entry("music_progress",true),Map.entry("lyric_shift",0),Map.entry("online_lyrics",false),
        Map.entry("slot_numbers",true),Map.entry("unbreaking_factor",true),
        Map.entry("gamma_override",false),Map.entry("gamma_percent",200),
        Map.entry("steady_light",false),Map.entry("steady_vision",false),
        Map.entry("no_view_bob",false),Map.entry("no_damage_tilt",false),
        Map.entry("health_warn",false),Map.entry("health_limit",4),Map.entry("air_warn",false),
        Map.entry("food_warn",false),Map.entry("portal_coords",false),
        Map.entry("mining_guard",false),Map.entry("mining_limit",3),Map.entry("drop_confirm",false),
        Map.entry("single_place",false),Map.entry("held_count",false),Map.entry("free_slots",false)
    );
    static boolean group(int group){return group==SURVIVAL||group==MUSIC||group==ASSIST;}
    static Item find(String key){
        return items.stream().filter(t->t.key().equals(key)).findFirst().orElseThrow();
    }
    static String icon(Item t){return icons[items.indexOf(t)];}
    static String keywords(String key){
        return switch(key){
            case "gamma_override","gamma_percent"->"伽玛 伽马 亮度 夜间 高亮 全亮 洞穴 gamma brightness fullbright";
            case "steady_light"->"火把 光源 闪烁 torch flicker";
            case "steady_vision"->"夜视 药水 防闪 night vision flashing";
            case "no_view_bob"->"走路 晃动 镜头 防晕 view bobbing";
            case "no_damage_tilt"->"受击 受伤 视角 抖动 镜头 hurt camera damage tilt";
            case "health_warn","health_limit"->"残血 低血量 生命 红心 health threshold hearts";
            case "air_warn"->"氧气 气泡 水下 溺水 呼吸 oxygen underwater air";
            case "food_warn"->"饥饿 饥饿值 饱食度 进食 疾跑 hunger food sprint";
            case "portal_coords"->"下界 地狱 主世界 传送门 坐标换算 xyz nether overworld portal";
            case "mining_guard","mining_limit"->"停挖 耐久 保护 防损坏 工具 镐 durability mining protection";
            case "drop_confirm"->"防误丢 防误扔 防丢 丢弃 q ctrl confirm drop";
            case "single_place"->"建造 搭方块 单击 右键 防连放 block placement build";
            case "held_count"->"总量 背包 同类 材料 方块 数量 inventory item count";
            case "free_slots"->"背包 容量 空格 空位 余量 inventory slots";
            case "assist_zoom"->"变焦 缩放 放大 望远镜 zoom";
            case "privacy"->"隐私模式 截图隐藏 聊天栏 计分板 F3 隐藏服务器";
            case "gear_warn"->"装备耐久提醒 盔甲 护甲 武器";
            case "slot_numbers","unbreaking_factor"->"装备耐久 工具 物品栏 附魔 快捷栏 unbreaking durability";
            case "music"->"QQ音乐 网易云 动态岛 歌词 now playing";
            case "lyrics"->"lrc 歌词同步";
            case "online_lyrics"->"LRCLIB QQ音乐 网易云 在线匹配 同步歌词 online lyrics";
            default->"";
        };
    }
}
