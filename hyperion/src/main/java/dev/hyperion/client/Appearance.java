package dev.hyperion.client;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Local client preferences, independent of the renderer's PtSettings. */
final class Appearance {
    enum Hue {
        BLUE("color.blue",0x527dff,0x426bf6),
        CYAN("color.cyan",0x39bbf4,0x087ab7),
        JADE("color.jade",0x42dab4,0x057d72),
        GOLD("color.gold",0xffbc62,0xb26716),
        ROSE("color.rose",0xff7e95,0xc14969),
        LILAC("color.lilac",0xb198ff,0x8258dc);
        final String title;
        final int rgb,fill;
        Hue(String title,int rgb,int fill){this.title=title;this.rgb=rgb;this.fill=fill;}
    }
    static final Hue[] hues=Hue.values();
    static final String[] icons={"glass","paint","opacity","moon","blur","motion","font","languages","layers","radar","atlas","layout","cube","motion"};
    static final int TAB=6;
    static final List<PanelScreen.Item> items=List.of(
        new PanelScreen.Item("glass",TAB,"@option.glass","@option.glass.hint"),
        new PanelScreen.Item("accent",TAB,"@option.accent","@option.accent.hint"),
        new PanelScreen.Item("transparency",TAB,"@option.transparency","@option.transparency.hint",0,100),
        new PanelScreen.Item("dimming",TAB,"@option.dimming","@option.dimming.hint",0,100),
        new PanelScreen.Item("blur",TAB,"@option.blur","@option.blur.hint"),
        new PanelScreen.Item("motion",TAB,"@option.motion","@option.motion.hint"),
        new PanelScreen.Item("modern_text",TAB,"@option.modern_text","@option.modern_text.hint"),
        new PanelScreen.Item("game_text",TAB,"@option.game_text","@option.game_text.hint"),
        new PanelScreen.Item("font_shadow",TAB,"@option.font_shadow","@option.font_shadow.hint"),
        new PanelScreen.Item("mini_style",TAB,"@option.mini_style","@option.mini_style.hint"),
        new PanelScreen.Item("atlas_style",TAB,"@option.atlas_style","@option.atlas_style.hint"),
        new PanelScreen.Item("custom_home",TAB,"@option.custom_home","@option.custom_home.hint"),
        new PanelScreen.Item("bedrock",TAB,"@option.bedrock","@option.bedrock.hint"),
        new PanelScreen.Item("smooth_scroll",TAB,"@option.smooth_scroll","@option.smooth_scroll.hint")
    );
    static final Map<String,Object> visualDefaults=Map.ofEntries(
        Map.entry("glass",false),Map.entry("accent",Hue.BLUE),Map.entry("transparency",0),Map.entry("dimming",0),
        Map.entry("blur",true),Map.entry("motion",true),Map.entry("modern_text",true),Map.entry("game_text",true),
        Map.entry("font_shadow",true),Map.entry("mini_style",true),Map.entry("atlas_style",true),
        Map.entry("custom_home",false),Map.entry("bedrock",false),Map.entry("smooth_scroll",true)
    );
    static String keywords(String key){
        return switch(key){
            case "glass" -> "经典深色 液态玻璃 玻璃质感 liquid glass classic";
            case "accent" -> "颜色 海蓝 冰川 薄荷 琥珀 珊瑚 鸢尾 theme color";
            case "transparency" -> "透明 不透明度 opacity";
            case "dimming" -> "暗度 亮度 dim";
            case "blur" -> "毛玻璃 磨砂";
            case "motion" -> "动画 减少动态效果 animation";
            case "modern_text" -> "Modern Text Engine MTE 文字引擎 字体 平滑 font text";
            case "game_text" -> "全局字体 现代文本 文字引擎 原版菜单文字 聊天 命令 补全 font text";
            case "font_shadow" -> "投影 文字阴影 字体阴影 font text shadow";
            case "mini_style" -> "xaero minimap 小地图 边框 样式";
            case "atlas_style" -> "xaero world map 世界地图 大地图 样式";
            case "custom_home","home_edit" -> "首页 主界面 主页面 主菜单 拖动 壁纸 背景图片 视频背景 动态壁纸 home title wallpaper video mp4 webm";
            case "bedrock" -> "基岩版 预设 bedrock preset";
            default -> "";
        };
    }
    static final Map<String,Object> defaults=new LinkedHashMap<>(visualDefaults);
    static {
        defaults.putAll(HudSettings.defaults);
        defaults.putAll(Tools.defaults);
    }
    private final Path file;
    private final Map<String,Object> current=new LinkedHashMap<>(defaults);
    private final Properties properties=new Properties();
    private boolean dirty;
    private boolean unreadable;

    Appearance(){
        this(FabricLoader.getInstance().getConfigDir().resolve("hyperion.properties"));
    }
    Appearance(Path file){
        this.file=file;
        boolean legacy=Files.notExists(file);
        Path source=legacy?file.resolveSibling("primept-panel.properties"):file;
        if(Files.notExists(source))return;
        try(var reader=Files.newBufferedReader(source,StandardCharsets.UTF_8)){
            properties.load(reader);
            defaults.forEach((key,base)->{
                if(legacy&&!visualDefaults.containsKey(key))return;
                var raw=properties.getProperty(key);
                if(raw==null)return;
                try{
                    String s=raw.strip();
                    if(base instanceof Boolean){
                        if(s.equalsIgnoreCase("true")||s.equalsIgnoreCase("false"))current.put(key,Boolean.valueOf(s));
                    }else if(base instanceof Integer)current.put(key,bounded(key,Integer.parseInt(s)));
                    else if(base instanceof Hue)current.put(key,Hue.valueOf(s.toUpperCase(Locale.ROOT)));
                }catch(IllegalArgumentException ignored){
                    // An invalid field does not discard the other preferences.
                }
            });
        }catch(IOException|IllegalArgumentException ex){
            unreadable=true;
            HyperionClient.report(ex);
        }
    }
    private static int bounded(String key,int n){
        for(var t:Tools.items)if(t.key().equals(key)&&t.slider())return Math.clamp(n,t.lo(),t.hi());
        return key.equals("hud_scale")?Math.clamp(n,65,150):Math.clamp(n,0,100);
    }
    Object get(String key){return current.get(key);}
    boolean enabled(String key){return Boolean.TRUE.equals(get(key));}
    int percent(String key){return (Integer)get(key);}
    Hue hue(){return (Hue)get("accent");}
    boolean dirty(){return dirty;}
    boolean unreadable(){return unreadable;}
    void set(String key,Object value){
        Object base=defaults.get(key);
        if(base==null||!base.getClass().isInstance(value))throw new IllegalArgumentException(key);
        if(value instanceof Integer i)value=bounded(key,i);
        if(!Objects.equals(current.put(key,value),value))dirty=true;
    }
    private static final Set<String> removed=Set.of("gui_scale","minimap","map_rotate","map_radius","map_size",
        "map_cardinals","map_shade","crosshair","aim_color","aim_size","aim_gap","aim_width",
        "aim_dynamic","aim_dot","aim_outline","place.minimap");
    String extra(String key,String fallback){return properties.getProperty(key,fallback);}
    void extraValue(String key,String value){
        if(!Objects.equals(properties.getProperty(key),value)){
            if(value==null)properties.remove(key);else properties.setProperty(key,value);
            dirty=true;
        }
    }
    LinkedHashSet<String> favorites(){
        var keys=new LinkedHashSet<String>();
        for(String key:extra("favorites","").split(",")){
            String id=key.strip();
            if(!id.isBlank()&&!removed.contains(id))keys.add(id.equals("menu_text")?"game_text":id);
        }
        return keys;
    }
    void favorites(Collection<String> keys){extraValue("favorites",String.join(",",keys));}
    void saveExtras(Map<String,String> updates)throws IOException{
        Properties before=(Properties)properties.clone();
        boolean pending=dirty;
        try{
            updates.forEach(this::extraValue);
            save();
        }catch(IOException|RuntimeException failure){
            properties.clear();properties.putAll(before);
            dirty=pending;
            throw failure;
        }
    }
    void save()throws IOException{
        if(!dirty)return;
        if(unreadable)throw new IOException("Could not read "+file+" so it was left unchanged");
        Files.createDirectories(file.getParent());
        removed.forEach(properties::remove);
        if(properties.containsKey("favorites"))properties.setProperty("favorites",String.join(",",favorites()));
        current.forEach((key,v)->properties.setProperty(key,v.toString().toLowerCase(Locale.ROOT)));
        Path tmp=Files.createTempFile(file.getParent(),"hyperion-", ".tmp");
        try{
            try(var writer=Files.newBufferedWriter(tmp,StandardCharsets.UTF_8)){
                properties.store(writer,"Hyperion");
            }
            try{
                Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }catch(AtomicMoveNotSupportedException e){
                Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
            }
            dirty=false;
        }finally{Files.deleteIfExists(tmp);}
    }
}
