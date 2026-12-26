package dev.hyperion.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.*;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.PanelScreen.*;
import static dev.hyperion.client.Canvas.*;

final class BindingList {
    static final int ROW=30,HEADER=31,START=89,END=518,KEY_LEFT_EDGE=675,RESET=889;
    final PanelScreen panel;
    final List<Row> all=new ArrayList<>(),visible=new ArrayList<>();
    private Options options;
    private int filter;
    private int focus=-1;
    private Row hovered,recording;
    private int pendingModifier=-1;
    private int pendingBits;
    private String words="";
    static final class Row {
        final KeyMapping key;
        final String name,category,keywords;
        String value,keyNames,conflict="";
        boolean heading;
        int top;
        float hot;
        Row(KeyMapping key,String category){
            this.key=key;
            this.category=category;
            name=title(key);
            String id=key.getName();
            String alias=switch(id){
                case "key.hyperion.wheel"->"wheel 收藏";
                case "key.hyperion.open"->"open settings panel";
                case "key.hyperion.layout"->"edit hud layout";
                case "key.hyperion.zoom"->"zoom 变焦 望远镜";
                case "key.hyperion.privacy"->"screenshot privacy";
                case "key.screenshot"->"截图 屏幕快照";
                case "key.toggleGui"->"隐藏界面 hud";
                case "key.jei.showRecipe"->"合成 配方";
                case "key.jei.showUses"->"用途 用法";
                case "key.jei.toggleOverlay"->"物品列表";
                case "key.jei.focusSearch"->"搜索";
                case "key.wi_zoom.zoom"->"wi zoom 变焦";
                case "key.unlockIME"->"imblocker 输入法";
                default->"";
            };
            if(id.contains("waypoint"))alias+=" 路点 航点";
            if(id.startsWith("gui.xaero_"))alias+=" 地图 xaero's "+(key.getCategory().id().getNamespace().equals("xaeroworldmap")?"world map 大地图":"minimap");
            if(id.startsWith("key.jei."))alias+=" just enough items";
            var cat=key.getCategory().id();
            keywords=normalize(category+" "+name+" "+UiLang.searchLabels("@option."+cat.getNamespace())+" "+id+" "+cat+" "+alias+" "+Component.translatable(id).getString()
                +" "+Language.DEFAULT_INSTANCE.getOrDefault(id,"")+" "+Language.DEFAULT_INSTANCE.getOrDefault(cat.toLanguageKey("key.category"),""));
        }
        boolean modified(){return !key.isDefault()&&!(key==HyperionClient.wheel&&HyperionClient.wheel.temporary());}
    }
    BindingList(PanelScreen panel){this.panel=panel;}
    private static String title(KeyMapping k){
        return switch(k.getName()){
            case "key.hyperion.open"->UiLang.tr("bind.open");
            case "key.hyperion.wheel"->UiLang.tr("bind.wheel");
            case "key.hyperion.layout"->UiLang.tr("bind.layout");
            case "key.hyperion.zoom"->UiLang.tr("option.assist_zoom");
            case "key.hyperion.privacy"->UiLang.tr("option.privacy");
            default->Language.getInstance().getOrDefault("hyperion_zh."+k.getName(),Component.translatable(k.getName()).getString());
        };
    }
    private static String category(KeyMapping k){
        String id=k.getName();
        if(id.startsWith("key.hyperion."))return "Hyperion";
        String mod=k.getCategory().id().getNamespace();
        if(mod.equals("xaerominimap"))return UiLang.tr("option.xaerominimap");
        if(mod.equals("xaeroworldmap"))return UiLang.tr("option.xaeroworldmap");
        return k.getCategory().label().getString();
    }
    private static String normalize(String s){
        return UiLang.fold(s).replace("control","ctrl").replace("＋","+").replaceAll("\\s*\\+\\s*","+").replace("鼠标按键","鼠标")
            .replace("左击","左键").replace("右击","右键");
    }
    private static String keyNames(Row row){
        if(row.key.isUnbound())return UiLang.tr("bind.free")+" 未绑定 unbound";
        String label=normalize(row.value);
        // saveString() deliberately retains Y while the wheel is temporarily on K.
        if(row.key==HyperionClient.wheel&&HyperionClient.wheel.temporary())return label;
        String id=row.key.saveString();
        if(id.startsWith("key.mouse.")){
            String side=id.substring("key.mouse.".length());
            String number=switch(side){case "left"->"1";case "right"->"2";case "middle"->"3";default->side;};
            return label+" "+id+" souris"+number+" мышь"+number+" mouse"+number+" 鼠标"+number+" 鼠标"+label+" "+(side.equals(number)?"侧键"+number:"");
        }
        String english=id.replace("key.keyboard.","").replace('.',' ');
        return label+" "+normalize(english)+" "+normalize(Language.DEFAULT_INSTANCE.getOrDefault(id,""));
    }
    void reload(Options options){
        this.options=options;
        all.clear();recording=hovered=null;pendingModifier=-1;
        var ordered=options.keyMappings.clone();
        Arrays.sort(ordered);
        var groups=new LinkedHashMap<String,List<Row>>();
        groups.put("Hyperion",new ArrayList<>());
        for(var key:ordered){
            var group=category(key);
            groups.computeIfAbsent(group,g->new ArrayList<>()).add(new Row(key,group));
        }
        groups.values().forEach(all::addAll);
        sync();
    }
    private boolean debugChord(KeyMapping key){
        return key.getCategory()==KeyMapping.Category.DEBUG&&key!=options.keyDebugModifier&&key!=options.keyDebugOverlay;
    }
    private void sync(){
        for(var row:all){
            row.value=row.key.isUnbound()?UiLang.tr("bind.free"):row.key.getTranslatedKeyMessage().getString();
            if(debugChord(row.key)&&!row.key.isUnbound()&&!options.keyDebugModifier.isUnbound())
                row.value=options.keyDebugModifier.getTranslatedKeyMessage().getString()+"+"+row.value;
            row.keyNames=keyNames(row);
            row.conflict="";
            if(row.key.isUnbound())continue;
            for(var other:all){
                if(row==other||other.key.isUnbound()||!row.modified()&&!other.modified())continue;
                if(debugChord(row.key)!=debugChord(other.key))continue;
                if(row.key.same(other.key)&&other.key.same(row.key)){
                    row.conflict=other.name;
                    break;
                }
            }
        }
        filter(filter,words);
    }
    void filter(int mode,String text){
        visible.clear();
        filter=mode;words=text;
        hovered=recording=null;focus=-1;pendingModifier=-1;
        String[] tokens=normalize(text.strip())
            .replaceAll("(鼠标|mouse|侧键|souris|мышь)\\s+(?=\\d)","$1").split("\\s+");
        String previous=null;
        int y=0;
        outer:for(var row:all){
            if(mode==1&&row.conflict.isEmpty()||mode==2&&!row.key.isUnbound())continue;
            String value=normalize(row.value);
            for(String token:tokens){
                if(token.isEmpty())continue;
                // A single letter searches the physical key, not every translation id containing it.
                boolean keyOnly=token.length()==1&&token.charAt(0)<128;
                if(keyOnly?!value.equals(token)&&!value.endsWith("+"+token)
                    :!row.keywords.contains(token)&&!row.keyNames.contains(token))continue outer;
            }
            row.heading=!row.category.equals(previous);
            if(row.heading)y+=HEADER;
            row.top=y;row.hot=0;
            y+=ROW;
            visible.add(row);
            previous=row.category;
        }
        panel.limit=Math.max(0,y-(END-START));
        panel.scroll=Math.min(panel.scroll,panel.limit);
        panel.goalScroll=Math.min(panel.goalScroll,panel.limit);
    }
    private Row hit(float x,float y){
        if(x<GRID_X||x>=970||y<CLIP_TOP||y>=CLIP_BOTTOM)return null;
        float v=y-START+panel.scroll;
        for(var row:visible)if(v>=row.top&&v<row.top+ROW)return row;
        return null;
    }
    boolean hover(){
        hovered=recording!=null||panel.dragScroll?null:hit(panel.mouseX,panel.mouseY);
        return hovered!=null&&(panel.mouseX<RESET||hovered.modified())
            ||panel.mouseX>=654&&panel.mouseX<791&&panel.mouseY>=544&&panel.mouseY<584;
    }
    private void focus(int target){
        if(visible.isEmpty())return;
        panel.blurSearch();
        focus=Math.clamp(target,0,visible.size()-1);
        var row=visible.get(focus);
        int top=row.top-(row.heading?HEADER:0);
        if(top<panel.goalScroll)panel.goalScroll=top;
        if(row.top+ROW>panel.goalScroll+END-START)panel.goalScroll=row.top+ROW-(END-START);
    }
    boolean capturing(){return recording!=null;}
    void start(Row row){
        if(row==null)return;
        panel.blurSearch();
        panel.noticeAt=0;
        panel.goalScroll=panel.scroll;
        focus(visible.indexOf(row));
        recording=row;
        pendingModifier=-1;pendingBits=0;
    }
    boolean click(MouseButtonEvent e,float x,float y){
        if(recording!=null){
            commit(recording,InputConstants.Type.MOUSE.getOrCreate(e.button()),e.modifiers(),false);
            return true;
        }
        if(e.button()!=MOUSE_BUTTON_LEFT)return false;
        if(x>=654&&x<791&&y>=544&&y<584){
            net.minecraft.client.Minecraft.getInstance().gui.setScreen(new KeyBindsScreen(panel,options));
            return true;
        }
        var row=hit(x,y);
        if(row==null)return false;
        if(x>=RESET){if(row.modified())reset(row);}
        else start(row);
        return true;
    }
    private void reset(Row row){commit(row,row.key.getDefaultKey(),0,true);}
    private static boolean jei(KeyMapping k){
        return k.getClass().getName().equals("mezz.jei.fabric.input.FabricKeyMapping");
    }
    private static void assign(KeyMapping k,InputConstants.Key key,int modifiers,boolean reset)throws ReflectiveOperationException{
        if(jei(k)){
            if(reset){
                k.setKey(key);
                k.getClass().getMethod("resetModifiersToDefault").invoke(k);
            }else{
                var mask=Class.forName("mezz.jei.fabric.input.FabricKeyModifier").getMethod("fromMask",int.class);
                var mods=mask.invoke(null,modifiers);
                k.getClass().getMethod("setKeyAndModifiers",InputConstants.Key.class,Set.class).invoke(k,key,mods);
            }
        }else Chords.assign(k,key,reset?0:modifiers);
    }
    private void commit(Row row,InputConstants.Key key,int modifiers,boolean reset){
        recording=null;pendingModifier=-1;
        try{
            assign(row.key,key,modifiers,reset);
            HyperionClient.wheel.reconcile(options);
            KeyMapping.resetMapping();
            options.save();
            try{panel.appearance.save();}catch(java.io.IOException e){throw new IllegalStateException(e);}
            sync();
            focus=visible.indexOf(row);
            panel.feedback(!row.conflict.isEmpty()?UiLang.format("bind.conflict",row.conflict):
                reset?UiLang.tr("bind.reset"):row.key.isUnbound()?UiLang.tr("bind.removed"):UiLang.tr("bind.saved"),!row.conflict.isEmpty());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            HyperionClient.report(ex);
            panel.feedback(UiLang.tr("bind.failed"),true);
        }
    }
    boolean press(KeyEvent e){
        int code=e.key();
        if(recording!=null){
            if(code==KEY_ESCAPE){recording=null;pendingModifier=-1;}
            else if(Chords.modifier(code)){pendingModifier=code;pendingBits=Chords.normalize(e.modifiers());}
            else commit(recording,code==KEY_DELETE?UNKNOWN:InputConstants.getKey(e),e.modifiers(),false);
            return true;
        }
        if(e.hasControlDown()&&code==KEY_TAB)return false;
        if(panel.search.isFocused()&&code!=KEY_TAB&&code!=KEY_DOWN&&code!=KEY_RETURN&&code!=KEY_NUMPADENTER)return false;
        switch(code){
            case KEY_TAB -> focus(focus<0?(e.hasShiftDown()?visible.size()-1:0):Math.floorMod(focus+(e.hasShiftDown()?-1:1),Math.max(1,visible.size())));
            case KEY_UP,KEY_DOWN -> focus(focus<0?0:focus+(code==KEY_UP?-1:1));
            case KEY_HOME,KEY_END -> focus(code==KEY_HOME?0:visible.size()-1);
            case KEY_PAGEUP,KEY_PAGEDOWN -> {
                int step=(code==KEY_PAGEUP?-1:1);
                if(focus<0)panel.goalScroll=Math.clamp(panel.goalScroll+step*ROW*10,0,panel.limit);
                else focus(focus+step*10);
            }
            case KEY_RETURN,KEY_NUMPADENTER,KEY_SPACE -> {
                if(focus<0||panel.search.isFocused())focus(0);
                else start(visible.get(focus));
            }
            case KEY_BACKSPACE,KEY_DELETE -> {
                if(focus<0)return false;
                if(code==KEY_DELETE)commit(visible.get(focus),UNKNOWN,0,false);
                else reset(visible.get(focus));
            }
            default -> {return false;}
        }
        return true;
    }
    boolean release(KeyEvent e){
        if(recording==null||pendingModifier!=e.key())return false;
        commit(recording,InputConstants.getKey(e),0,false);
        return true;
    }
    void clearFocus(){focus=-1;}
    void draw(Canvas c,float alpha){
        var style=panel.style;
        float saved=c.alpha;
        c.alpha=saved*alpha;
        if(visible.isEmpty()){
            c.icon("search",607,260,36,style.light);
            c.center(!words.isBlank()?UiLang.tr("bind.none"):filter==1?UiLang.tr("bind.none_conflict"):UiLang.tr("bind.none_free"),607,307,19,true,BODY);
        }
        float ease=panel.appearance.enabled("motion")?1-(float)Math.exp(-panel.frame*24):1;
        for(int index=0;index<visible.size();index++){
            var row=visible.get(index);
            float top=START+row.top-panel.scroll;
            if(top+ROW<=CLIP_TOP)continue;
            if(top-HEADER>=CLIP_BOTTOM)break;
            if(row.heading){
                float center=top-HEADER*.5f;
                float end=c.text(c.fit(row.category,15,true,460),255,center,15,true,style.light);
                c.line(end+15,center,954-end,1,WHITE,.14f);
            }
            if(top>=CLIP_BOTTOM)continue;
            boolean hot=hovered==row,selected=recording==row,focused=focus==index&&!panel.search.isFocused();
            boolean conflict=!row.conflict.isEmpty();
            row.hot+=((hot?1:0)-row.hot)*ease;
            float y=top+ROW*.5f;
            c.sliced("dockButton",GRID_X,top+1,725,ROW-2,8,selected||focused?style.accent:WHITE,
                (selected?.18f:focused?.1f:.018f)+.061f*row.hot);
            if(conflict)c.icon("info",659,y,16,WARM);
            String name=row.name;
            if(row.key==HyperionClient.wheel&&HyperionClient.wheel.temporary())name+="   ·   "+UiLang.tr("bind.auto");
            c.text(c.fit(name,16,false,385),257,y,16,false,selected?style.light:BODY);
            int tint=selected?style.fill:conflict?WARM:row.modified()?style.accent:WHITE;
            c.sliced("dockButton",KEY_LEFT_EDGE,top+4,202,ROW-8,8,tint,selected?1:conflict||row.modified()?.17f:.083f+.05f*row.hot);
            c.center(c.fit(selected?(pendingBits==0?UiLang.tr("bind.press"):Chords.prefix(pendingBits)+"…"):row.value,15,true,188),776,y,15,true,selected?WHITE:conflict?WARM:
                    row.key.isUnbound()?style.sub:row.modified()?style.light:BODY);
            boolean canReset=row.modified()&&!selected;
            if(canReset)c.sliced("dockButton",RESET,top+4,76,ROW-8,8,WHITE,hot&&panel.mouseX>=RESET?.16f:.069f);
            int color=canReset?BODY:blend(style.sub,0x343434,.44f);
            c.icon("reset",907,y,14,color);
            c.text(UiLang.tr("bind.reset_action"),921,y,14,false,color);
        }
        c.alpha=saved;
    }
    void footer(Canvas c,float opacity){
        float saved=c.alpha;
        c.alpha*=opacity;
        Row row=recording!=null?recording:focus>=0&&focus<visible.size()?visible.get(focus):hovered;
        boolean conflict=row!=null&&!row.conflict.isEmpty();
        String message=recording!=null?UiLang.format("bind.recording",row.name):
            conflict?UiLang.format("bind.conflict",row.conflict):row!=null?row.category+"  /  "+row.name:
            filter==1?UiLang.tr("bind.conflicts"):filter==2?UiLang.tr("bind.free"):UiLang.tr("bind.all");
        c.icon(conflict?"info":"keyboard",257,564,18,conflict?WARM:panel.style.light);
        c.text(c.fit(message,15,false,357),278,564,15,false,conflict?WARM:panel.style.sub);
        c.alpha=saved;
        boolean over=panel.mouseX>=654&&panel.mouseX<791&&panel.mouseY>=544&&panel.mouseY<584;
        c.sliced("dockButton",654,544,137,40,11,WHITE,over?.115f:.055f);
        c.icon("gamepad",679,564,18,panel.style.light);
        c.text(UiLang.tr("bind.vanilla"),698,564,15,true,BODY);
    }
}
