package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Canvas.*;

public final class PanelScreen extends Screen {
    private static final String VERSION=net.fabricmc.loader.api.FabricLoader.getInstance()
        .getModContainer("hyperion").map(mod->"v"+mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    static final int HOME=0, APPEARANCE=Appearance.TAB, MODS=7, HUD=HudSettings.TAB, KEYS=9, PRIME=10, GAME=11;
    static final int SAVED=12, SURVIVAL=Tools.SURVIVAL, MUSIC=Tools.MUSIC, ASSIST=Tools.ASSIST;
    static final String[] tabs={"nav.back","nav.paths","nav.performance","nav.light","nav.color","nav.offline","nav.look","nav.mods","nav.hud","nav.keys","nav.general","nav.game","nav.saved","nav.survival","nav.music","nav.assist"};
    static String tabTitle(int id){return UiLang.tr(tabs[id]);}
    static final String[] navIcons={"back","rays","fast","sun","palette","camera","paint","puzzle","view","keyboard","sliders","gamepad","star","shield","music","access"};
    static final int[] rootNav={SAVED,HUD,SURVIVAL,ASSIST,MUSIC,APPEARANCE,KEYS,MODS,GAME}, primeNav={HOME,PRIME,1,2,3,4,5};
    private record Section(String name,List<String> keys){
        Section(String label,String... ids){this(label,List.of(ids));}
    }
    private static final Map<Integer,List<Section>> sections=Map.of(
        HUD,List.of(new Section("group.basic","fps","ping","speed","privacy"),
            new Section("group.world","coordinates","facing","clock","sunset","biome"),
            new Section("group.style","hud_scale","hud_opacity","hud_right","jade_style")),
        SURVIVAL,List.of(new Section("group.gear","durability","vitals","gear_warn","gear_limit","slot_numbers","unbreaking_factor"),
            new Section("group.effects","effects","detailed","effect_warn","effect_limit")),
        ASSIST,List.of(new Section("group.visual","gamma_override","gamma_percent","steady_light","steady_vision","no_view_bob","no_damage_tilt"),
            new Section("group.explore","health_warn","health_limit","air_warn","food_warn","portal_coords","assist_zoom"),
            new Section("group.items","mining_guard","mining_limit","drop_confirm","single_place","held_count","free_slots")),
        APPEARANCE,List.of(new Section("group.panel","glass","accent","transparency","dimming","blur","motion"),
            new Section("group.text","modern_text","game_text","font_shadow","font_edit","tip_edit"),new Section("group.map","mini_style","atlas_style"),
            new Section("group.layout","custom_home","home_edit","bedrock","smooth_scroll")),
        KEYS,List.of(new Section("group.all"),new Section("group.conflict"),new Section("group.unbound")));
    private final int[] activeSection=new int[tabs.length];
    private List<Section> sections(){return sections.getOrDefault(tab,List.of());}
    private int sectionOf(Item t){
        var groups=sections.getOrDefault(t.group,List.of());
        for(int i=0;i<groups.size();i++)if(groups.get(i).keys.contains(t.key))return i;
        return 0;
    }
    private String location(Item t){
        if(t.group>=1&&t.group<=5)return "Prime PT  /  "+tabTitle(t.group);
        if(t.group==HOME)return UiLang.tr("nav.hud");
        if(!sections.containsKey(t.group))return tabTitle(t.group);
        return tabTitle(t.group)+"  /  "+UiLang.tr(sections.get(t.group).get(sectionOf(t)).name);
    }
    private boolean primePage(){return tab==PRIME||tab>=1&&tab<=5;}
    private int[] navigation(){return primePage()?primeNav:rootNav;}
    List<Item> favoriteItems(){
        var list=new ArrayList<Item>();
        for(String key:favorites){
            for(Item t:allItems)if(t.key.equals(key)&&canStar(t)){list.add(t);break;}
        }
        return list;
    }
    private boolean canStar(Item t){return !catalog.entries.containsKey(t);}
    private void star(Item t){
        if(!canStar(t))return;
        boolean add=!favorites.remove(t.key);
        if(add)favorites.add(t.key);
        appearance.favorites(favorites);
        if(saveAppearance())feedback(add?UiLang.tr("panel.star"):UiLang.tr("panel.unstar"),false);
        if(tab==SAVED&&query.isBlank()){
            float old=goalScroll;
            refresh();
            scroll=goalScroll=Math.min(old,limit);
        }
    }
    private float starX(Item t){
        return Math.min(titleRoom(t)+83,83+new Canvas(null,font).width(t.name(),18,true));
    }
    private int titleRoom(Item t){
        return switch(t.key){
            case "ser","omm","dlss_rr"->132;
            case "vcm_paths","exposure_ev","lyric_shift","accent"->138;
            default->t.slider()?155:177;
        };
    }
    static String icon(Item item){
        if(Tools.items.contains(item))return Tools.icon(item);
        if(HudSettings.items.contains(item))return HudSettings.icons[HudSettings.items.indexOf(item)];
        if(item.group==APPEARANCE)return Appearance.icons[Appearance.items.indexOf(item)];
        return icons[items.indexOf(item)];
    }
    private int subStep(){return switch(tab){case SURVIVAL->112;case APPEARANCE->70;case KEYS->87;default->80;};}
    private int subLeft(){return 657-subStep()*sections().size();}
    private int subAt(float x,float y){
        int left=subLeft();
        return (tab==KEYS||query.isBlank())&&!sections().isEmpty()&&inside(x,y,left,25,657-left,42)?(int)((x-left)/subStep()):-1;
    }
    void section(int i){
        if(i<0||i>=sections().size()||i==activeSection[tab])return;
        startPage(i>activeSection[tab]?1:-1);
        subFrom=subPos;subStart=switchedAt;
        activeSection[tab]=i;refresh();blurSearch();
    }
    void wheelAction(Item t){
        if(read(t) instanceof Boolean){
            change(t,0);
            HyperionClient.hud.notifyUser(error?notice:t.name()+"  ·  "+value(t,read(t)));
        }else{
            Minecraft.getInstance().gui.setScreen(this);
            select(t.group);
            section(sectionOf(t));
            keyFocus(Math.max(0,cards.indexOf(t)));
        }
    }
    private int navIndex(){
        var nav=navigation();
        for(int i=0;i<nav.length;i++)if(nav[i]==tab)return i;
        return 0;
    }
    static final String[] icons={"cube","view","stars","layers","bounce","exposure","split","rays","eye","chip",
        "layers","sliders","pause","fog","cube","orbit","sun","palette","sliders","stars","camera","bounce","split"};
    static final int[] accents={0x75e1c0,0xc4a9fb,0xffac86,0xa6d9ff,0xff91a6,0xf4ca75};
    record Item(String key,int group,String name,String hint,int lo,int hi){
        Item(String k,int g,String n,String h){this(k,g,n,h,0,0);}
        public String name(){return UiLang.label(name);}
        public String hint(){return UiLang.label(hint);}
        boolean slider(){return hi>lo;}
        boolean ui(){return group==APPEARANCE||group==HUD||Tools.group(group);}
        boolean swatches(){return key.equals("accent");}
    }
    static final List<Item> items=List.of(
        new Item("path_tracing",1,"@option.path_tracing","@option.path_tracing.hint"),
        new Item("mode",5,"@option.mode","@option.mode.hint"),
        new Item("dlss_rr",2,"@option.dlss_rr","@option.dlss_rr.hint"),
        new Item("dlss_mode",2,"@option.dlss_mode","@option.dlss_mode.hint"),
        new Item("realtime_bounces",1,"@option.realtime_bounces","@option.realtime_bounces.hint",1,256),
        new Item("exposure_ev",4,"@option.exposure_ev","@option.exposure_ev.hint",-80,80),
        new Item("primary_split",1,"@option.primary_split","@option.primary_split.hint"),
        new Item("specular_chain",1,"@option.specular_chain","@option.specular_chain.hint"),
        new Item("ray_traced_visibility",1,"@option.ray_traced_visibility","@option.ray_traced_visibility.hint"),
        new Item("ser",2,"@option.ser","@option.ser.hint"),
        new Item("omm",2,"@option.omm","@option.omm.hint"),
        new Item("mesh_budget",2,"@option.mesh_budget","@option.mesh_budget.hint",1,64),
        new Item("mesh_paused",2,"@option.mesh_paused","@option.mesh_paused.hint"),
        new Item("view_fog",3,"@option.view_fog","@option.view_fog.hint"),
        new Item("seamless_glass",3,"@option.seamless_glass","@option.seamless_glass.hint"),
        new Item("latitude",3,"@option.latitude","@option.latitude.hint",-90,90),
        new Item("solar_longitude",3,"@option.solar_longitude","@option.solar_longitude.hint",0,359),
        new Item("hue_recovery",4,"@option.hue_recovery","@option.hue_recovery.hint",0,100),
        new Item("saturation_adjustment",4,"@option.saturation_adjustment","@option.saturation_adjustment.hint",-100,100),
        new Item("bloom",4,"@option.bloom","@option.bloom.hint"),
        new Item("offline_renderer",5,"@option.offline_renderer","@option.offline_renderer.hint"),
        new Item("offline_bounces",5,"@option.offline_bounces","@option.offline_bounces.hint",1,256),
        new Item("vcm_paths",5,"@option.vcm_paths","@option.vcm_paths.hint",8,23)
    );

    final List<Item> allItems=new ArrayList<>();
    final Catalog catalog;
    final BindingList bindings=new BindingList(this);
    Item recording;
    private int pendingModifier=-1;
    int backTab=SAVED;
    Object read(Item t){
        if(catalog.entries.containsKey(t))return t.key;
        return t.ui()?appearance.get(t.key):cfg.get(t.key);
    }
    private Object original(Item t){return (t.ui()?Appearance.defaults:cfg.defaults).get(t.key);}
    private int scope(){
        if(cards.isEmpty()||!query.isBlank()||tab==HOME||tab==SAVED)return -1;
        if(Tools.group(tab))return tab;
        if(cards.stream().allMatch(i->i.group==HUD))return HUD;
        if(cards.stream().allMatch(i->i.group==APPEARANCE))return APPEARANCE;
        if(cards.stream().allMatch(i->i.group>=1&&i.group<=5))return PRIME;
        return -1;
    }
    private boolean animations(){return appearance.enabled("motion");}
    private int preview(String key){
        return sliding!=null&&sliding.key.equals(key)?draft:appearance.percent(key);
    }
    boolean adjustingGamma(){return sliding!=null&&sliding.key.equals("gamma_percent");}
    String actionLabel(Item t){
        return read(t) instanceof Boolean b?value(t,!b):UiLang.tr("value.edit");
    }
    String value(Item t,Object v){
        int n=v instanceof Integer i?i:0;
        return switch(t.key){
            case "mode" -> (boolean)v?UiLang.tr("value.freeze"):UiLang.tr("value.live");
            case "offline_renderer" -> (boolean)v?"VCM":"PT";
            case "omm","ser","dlss_rr" -> (boolean)v?UiLang.tr("value.auto"):UiLang.tr("value.off");
            case "dlss_mode" -> switch(((Enum<?>)v).name()){
                case "QUALITY"->UiLang.tr("value.quality");case "BALANCED"->UiLang.tr("value.balanced");case "PERFORMANCE"->UiLang.tr("value.speed");
                case "ULTRA_PERFORMANCE"->UiLang.tr("value.ultra");default->"DLAA";};
            case "latitude","solar_longitude" -> n+"°";
            case "exposure_ev" -> String.format(Locale.ROOT,"%.2f EV",n/20.0);
            case "vcm_paths" -> String.format(Locale.ROOT,"%,d",1<<n);
            case "hue_recovery","saturation_adjustment","transparency","dimming","hud_opacity","hud_scale","gear_limit","gamma_percent" -> n+"%";
            case "effect_limit" -> UiLang.format("value.seconds",n);
            case "health_limit" -> UiLang.format("value.hearts",n);
            case "lyric_shift" -> (n>0?"+":"")+(n*100)+" ms";
            case "detailed" -> (boolean)v?UiLang.tr("value.detailed"):UiLang.tr("value.icons");
            case "hud_right" -> (boolean)v?UiLang.tr("value.right"):UiLang.tr("value.left");
            case "glass" -> (boolean)v?UiLang.tr("value.glass"):UiLang.tr("value.dark");
            case "accent" -> UiLang.tr(((Appearance.Hue)v).title);
            default -> v instanceof Boolean b?(b?UiLang.tr("value.on"):UiLang.tr("value.off")):v.toString();
        };
    }

    static final int W=1000,H=596, NAV_Y=93,NAV_STEP=48,NAV_HEIGHT=42, GRID_X=245,GRID_Y=95,STEP_X=370,STEP_Y=143;
    static final int CW=355,CH=126, CLIP_TOP=85,CLIP_BOTTOM=522;
    private static final int TRACK_Y=GRID_Y,TRACK_HEIGHT=STEP_Y*2+CH;
    static final int SWATCH_X=42,SWATCH_STEP=54,SWATCH_Y=88;
    static final int SEARCH_X=675, SEARCH_Y=25, SEARCH_W=242;
    static final int RAIL=66, RAIL_END=CW-RAIL;
    final Screen parent;
    final PrimePtConfig cfg;
    final Appearance appearance=HyperionClient.preferences;
    final LinkedHashSet<String> favorites=appearance.favorites();
    private Item starOver,swatchItem,located;
    private boolean emptyFavorites(){return tab==SAVED&&query.isBlank()&&cards.isEmpty();}
    final GlassStyle style=new GlassStyle(appearance);
    final LiquidLens lens=new LiquidLens();
    int tab=SAVED,focus=-1;
    EditBox search;
    String query="",preedit="";
    float scale=1,originX,originY,scroll,goalScroll,navPos;
    int limit;
    float mouseX,mouseY;
    float previousMx=-100,previousMy=-100;
    float open,closeT,doneT,resetT,searchT,alertT,alertNo,alertYes,menuT,tipT;
    float frame,navFrom,subFrom,subPos;
    long subStart;
    boolean confirm,closing,dragScroll,dragText,slashShortcut;
    boolean peekMouse,peekKey;
    float peekT,eyeT,gammaFocus;
    private boolean peeking(){return peekMouse||peekKey;}
    long opened,closingAt,lastFrame,stillSince,noticeAt,focusAt;
    String notice="";
    boolean error;
    Item sliding,tip,oldTip;
    float dragOffset,slideStart;
    int draft;
    Item drop;
    int menuChoice,menuOver=-1;
    boolean menuOpen,menuKeys,resetSelected;
    float menuX,menuY;
    int caretAnchor,viewIndex;
    int lastCursor;
    List<Item> cards=List.of();
    final List<Fade> outgoing=new ArrayList<>();
    final Map<Item,Motion> motion=new HashMap<>();
    final float[] navHover=new float[tabs.length];
    final float[] swatchHover=new float[Appearance.hues.length];
    final float[] swatchOn=new float[Appearance.hues.length];
    int swatchOver=-1;
    final float[] dropHover=new float[6];
    static final class Motion {
        float hot,press,value,minus,plus,field;
        long pressedAt,changedAt;
        Object last;
        String oldValue;
    }
    record Fade(Item item,float x,float y,float a,long time){}
    long switchedAt,navStart;
    int direction;
    PanelScreen(Screen from,PrimePtConfig config,Minecraft mc,boolean startPrime){
        super(Component.literal("Hyperion"));
        catalog=new Catalog(mc,config!=null);
        if(config!=null)allItems.addAll(items);
        allItems.addAll(HudSettings.items);
        allItems.addAll(Tools.items);
        allItems.addAll(Appearance.items);
        allItems.addAll(catalog.entries.keySet());
        if(startPrime&&config!=null)tab=PRIME;
        parent=from;
        cfg=config;
        swatchOn[appearance.hue().ordinal()]=1;
        for(Item item:allItems){
            var m=new Motion();
            m.last=read(item);
            m.value=progress(item,m.last);
            motion.put(item,m);
        }
    }
    static float progress(Item item,Object v){
        if(v instanceof Boolean b)return b?1:0;
        if(v instanceof Integer i)return (i-item.lo)/(float)(item.hi-item.lo);
        return 0;
    }
    static boolean segmented(Item item){
        return item.key.equals("mode")||item.key.equals("offline_renderer")||item.key.equals("glass")||item.key.equals("detailed")||item.key.equals("hud_right");
    }
    @Override protected void init(){
        // Search uses vanilla keyboard, IME, clipboard and selection handling.
        // Its visual layer and caret are painted at the same scale as the panel.
        search=addWidget(new EditBox(font,0,0,100,16,Component.literal(UiLang.tr("panel.search"))));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(this::onQuery);
        if(tab==KEYS)bindings.reload(minecraft.options);
        else if(cards.isEmpty()&&query.isBlank())refresh();
        sliding=null;gammaFocus=0;dragScroll=dragText=peekMouse=peekKey=false;
        if(opened==0)navFrom=navPos=navIndex();
        measure(1,0);
        // Initial texture upload must precede the opening clock on the first visit.
        var tm=minecraft.getTextureManager();
        tm.getTexture(BASE);
        tm.getTexture(GLAZE);
        for(var p:Canvas.pages)tm.getTexture(p);
        if(opened==0)opened=System.nanoTime();
        lastFrame=System.nanoTime();
    }
    @Override protected void setInitialFocus(){
        // Keyboard entry should not direct the next shortcut into the search box.
    }
    @Override public void removed(){
        lens.close();
        if(search!=null&&search.isFocused())blurSearch();
        if(appearance.dirty())saveAppearance();
        super.removed();
    }
    private void measure(float zoom,float rise){
        var win=minecraft.getWindow();
        int fw=win.getWidth(),fh=win.getHeight();
        float px=Math.min(fw/(float)width,fh/(float)height);
        float max=Math.min(fw*.955f/W,fh*.942f/H);
        float units=Math.min(max,Math.max(.92f,(float)Math.sqrt((double)fw*fh/1370000.)));
        scale=zoom*units/px;
        originX=(width-W*scale)/2;
        originY=(height-H*scale)/2+rise*scale;
        int w=Math.max(4,Math.round(164*scale)),h=Math.max(4,Math.round(24*scale));
        int x=Math.round(screenX(SEARCH_X+42)),y=Math.round(screenY(SEARCH_Y+9));
        if(search.getX()!=x||search.getY()!=y||search.getWidth()!=w||search.getHeight()!=h)
            search.setRectangle(w,h,x,y);
    }
    float screenX(float local){return originX+local*scale;}
    float screenY(float local){return originY+local*scale;}
    float localX(double sx){return (float)((sx-originX)/scale);}
    float localY(double sy){return (float)((sy-originY)/scale);}
    static float smooth(float t){
        t=clamp(t);
        return t*t*(3-2*t);
    }
    static float out(float t){
        float r=1-clamp(t);
        return 1-r*r*r*r;
    }
    // Solve cubic-bezier(.22, .76, .24, 1) directly in time. A second tab
    // click starts at the currently displayed highlight, even between tabs.
    static float bezier(float x){
        if(x<=0||x>=1)return clamp(x);
        float t=x;
        for(int i=0;i<5;i++){
            float f=t*(.66f+t*(-.60f+t*.94f))-x;
            t=clamp(t-f/(.66f+t*(-1.20f+2.82f*t)));
        }
        return t*(2.28f+t*(-1.56f+.28f*t));
    }
    private float chase(float a,float b,float speed){
        if(!animations()||Math.abs(b-a)<.0008f)return b;
        return a+(b-a)*(1-(float)Math.exp(-frame*speed));
    }
    private float hover(float a,boolean hot){return chase(a,hot?1:0,hot?23:15);}
    private static float ms(long now,long start){return (now-start)/1_000_000f;}
    private static boolean inside(float mx,float my,float x,float y,float w,float h){
        return mx>=x&&mx<x+w&&my>=y&&my<y+h;
    }
    private boolean over(float x,float y,float w,float h){
        return !closing&&!confirm&&!menuOpen&&inside(mouseX,mouseY,x,y,w,h);
    }
    private boolean pointer(float x,float y,float w,float h){return inside(mouseX,mouseY,x,y,w,h);}
    private void refresh(){
        var q=UiLang.fold(query.strip());
        if(tab==KEYS){
            cards=List.of();
            bindings.filter(activeSection[KEYS],query);
        }else if(q.isEmpty())cards=switch(tab){
            case SAVED->favoriteItems();
            case MUSIC->Tools.items.stream().filter(t->t.group==MUSIC).toList();
            case HUD,SURVIVAL,APPEARANCE,ASSIST->{
                var keys=sections().get(activeSection[tab]).keys;
                yield keys.stream().map(key->allItems.stream().filter(t->t.key.equals(key)).findFirst().orElseThrow()).toList();
            }
            case PRIME->items.subList(0,6);
            default->allItems.stream().filter(t->t.group==tab).toList();
        };
        else cards=allItems.stream().filter(t->{
            if(t.group==HOME&&!t.key.equals("edit_layout"))return false;
            if(t.group==MODS&&t.key.equals("bind."+MODS+".key.wi_zoom.zoom"))return false;
            String keywords=switch(t.group){
                case HUD,SURVIVAL->"hud 信息显示 "+Tools.keywords(t.key)+" "+switch(t.key){
                    case "fps"->"帧数 帧速";
                    case "effects"->"药水 药效 buff debuff potion 状态效果";
                    case "detailed"->"效果样式 药水样式 倒计时 duration";
                    case "durability"->"物品耐久 工具耐久";
                    case "effect_limit"->"剩余时间 药水 药效到期";
                    case "gear_limit"->"剩余耐久 装备";
                    case "coordinates"->"位置 坐标 xyz";
                    case "jade_style"->"玉 Jade 方块信息框 框体 HUD 边框 overlay";
                    case "vitals"->"血量 饱食度 health food";
                    default->"";
                };
                case APPEARANCE->Appearance.keywords(t.key)+" "+DetailScreen.terms(t.key);
                case MODS->Catalog.aliases(t.key);
                case MUSIC->"音乐 歌曲 "+Tools.keywords(t.key);
                case ASSIST->"游戏辅助 "+Tools.keywords(t.key);
                case 1,2,3,4,5->"prime pt primept 光追";
                default->"";
            };
            return UiLang.fold(UiLang.searchLabels(t.name)+" "+UiLang.searchLabels(t.hint)+" "+t.key+" "+location(t)+" "+keywords).contains(q);
        }).toList();
        if(tab!=KEYS)limit=Math.max(0,((cards.size()+1)/2-3)*STEP_Y);
        scroll=goalScroll=0;
        menuOpen=false;drop=null;menuT=0;
        focus=-1;
        sliding=null;
        dragScroll=false;
        swatchOver=-1;
        oldTip=tip=null;
        tipT=0;
    }
    private void onQuery(String s){
        if(query.equals(s))return;
        if(!error)noticeAt=0;
        if(!s.isBlank()||!query.isBlank()){
            // Don't restart an invisible transition on every fast keystroke.
            if(!query.isBlank()&&!s.isBlank()&&ms(System.nanoTime(),switchedAt)<165){
                outgoing.clear();switchedAt=0;
            }else startPage(1);
        }
        query=s;
        refresh();
        focusAt=System.nanoTime();
        if(s.isEmpty())viewIndex=0;
    }
    private void startPage(int dir){
        long now=System.nanoTime();
        if(!error)noticeAt=0;
        outgoing.clear();
        if(!animations()){switchedAt=0;return;}
        for(int i=0;i<cards.size();i++){
            float y=cardY(i);
            if(y+CH>CLIP_TOP&&y<CLIP_BOTTOM)
                outgoing.add(new Fade(cards.get(i),cardX(i),y,entryAlpha(i,now),now));
        }
        direction=dir;switchedAt=now;
    }
    void select(int n){
        if(n==PRIME&&!primePage())backTab=tab;
        if(primePage()&&n==HOME)n=backTab;
        if(!query.isEmpty()||n!=tab){
            if(!query.isEmpty()){
                query="";
                search.setValue("");
                viewIndex=0;
            }
            int oldIndex=navIndex();
            startPage(n<tab?-1:1);
            navFrom=navPos;navStart=switchedAt;
            tab=n;
            if(tab==KEYS)bindings.reload(minecraft.options);
            subFrom=subPos=activeSection[tab];subStart=0;
            direction=navIndex()<oldIndex?-1:1;
            refresh();
            if(!animations())navPos=navFrom=navIndex();
        }else goalScroll=0;
        blurSearch();
    }
    void showKeys(String term){
        activeSection[KEYS]=0;
        select(KEYS);
        search.setValue(term);
    }
    static int cardX(int i){return GRID_X+i%2*STEP_X;}
    float cardY(int i){return GRID_Y+i/2*STEP_Y-scroll;}
    private float entryAlpha(int i,long now){
        if(!animations()||switchedAt==0)return 1;
        return bezier((ms(now,switchedAt)-56-Math.min(i/2,2)*15)/188);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(minecraft.level==null)extractPanorama(g,delta);
        long now=System.nanoTime();
        float elapsed=Math.clamp((now-lastFrame)*1e-9f,0f,.1f);
        peekT=animations()?clamp(peekT+(peeking()?9:-6)*elapsed):(peeking()?1:0);
        boolean previewGamma=adjustingGamma()&&minecraft.level!=null;
        gammaFocus=animations()?clamp(gammaFocus+(previewGamma?8:-7)*elapsed):(previewGamma?1:0);
        if(appearance.enabled("blur")&&peekT<.45f&&gammaFocus<.45f)extractBlurredBackground(g);
        float a=animations()?(closing?1-smooth(ms(now,closingAt)/155):out(ms(now,opened)/240)):1;
        a*=(1-smooth(peekT))*(1-smooth(gammaFocus));
        int dim=preview("dimming");
        if(dim>0)g.fill(0,0,width,height,(Math.round(255*a*dim/100f)<<24)|0x060606);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        long now=System.nanoTime();
        frame=Math.clamp((now-lastFrame)*1e-9f,0f,.1f);
        lastFrame=now;
        float age=ms(now,opened);
        boolean animated=animations();
        float enter=animated?bezier(age/320):1;
        float exit=closing&&animated?smooth(ms(now,closingAt)/155):0;
        open=(animated?out(age/210)*(1-exit):1)*(1-smooth(peekT));
        if(peekT==1)return;
        measure(1-.048f*(1-enter)-.032f*exit,(1-enter)*24+exit*12);
        var win=minecraft.getWindow();
        double realX=minecraft.mouseHandler.getScaledXPos(win),realY=minecraft.mouseHandler.getScaledYPos(win);
        mouseX=localX(Math.abs(mx-realX)<1.1?realX:mx);
        mouseY=localY(Math.abs(my-realY)<1.1?realY:my);
        if(Math.abs(previousMx-mouseX)+Math.abs(previousMy-mouseY)>3){
            stillSince=now;previousMx=mouseX;previousMy=mouseY;menuKeys=false;
        }
        scroll=chase(scroll,goalScroll,20);
        if(Math.abs(goalScroll-scroll)<.06f)scroll=goalScroll;
        if(!animated){navFrom=navPos=navIndex();switchedAt=navStart=0;outgoing.clear();}
        if(navStart!=0)navPos=navFrom+(navIndex()-navFrom)*bezier(ms(now,navStart)/256);
        subPos=!animated||subStart==0?activeSection[tab]:subFrom+(activeSection[tab]-subFrom)*bezier(ms(now,subStart)/205);
        searchT=hover(searchT,search.isFocused()||over(SEARCH_X,SEARCH_Y,SEARCH_W,42));
        closeT=hover(closeT,over(930,25,40,42));
        resetT=hover(resetT,over(245,544,112,40));
        doneT=hover(doneT,over(858,544,112,40));
        eyeT=hover(eyeT,over(804,544,42,40));
        alertT=chase(alertT,confirm?1:0,confirm?26:32);
        menuT=chase(menuT,menuOpen?1:0,menuOpen?32:38);
        if(menuT<.005f&&!menuOpen){drop=null;menuT=0;}
        if(!outgoing.isEmpty()&&ms(now,switchedAt)>136)outgoing.clear();
        boolean hand=tab==KEYS&&bindings.hover()||subAt(mouseX,mouseY)>=0||layoutAction()&&over(653,544,139,40)
            ||lyricsAction()&&over(500,26,157,40)
            ||emptyFavorites()&&over(539,349,136,40);
        if(scope()>=0&&over(245,544,112,40)||over(858,544,112,40)||over(930,25,40,42)||over(804,544,42,40))hand=true;
        for(int i=0;i<navigation().length;i++){
            boolean hot=over(18,NAV_Y+i*NAV_STEP,179,NAV_HEIGHT);
            navHover[i]=hover(navHover[i],hot);
            hand|=hot;
        }
        Item nextTip=null;
        starOver=swatchItem=null;
        located=focus>=0&&focus<cards.size()?cards.get(focus):null;
        swatchOver=-1;
        for(Item t:allItems){
            Motion m=motion.get(t);
            int i=cards.indexOf(t);
            float x=cardX(i),y=cardY(i);
            boolean inside=i>=0&&over(x,y,CW,CH)&&mouseY>=CLIP_TOP&&mouseY<CLIP_BOTTOM;
            boolean hot=inside||sliding==t||(t==drop&&menuOpen);
            m.hot=hover(m.hot,hot);
            m.press=!animated||m.pressedAt==0?0:1-out(ms(now,m.pressedAt)/235);
            boolean track=inside&&mouseY>=y+64;
            m.minus=hover(m.minus,track&&mouseX<x+55);
            m.plus=hover(m.plus,track&&mouseX>x+CW-55);
            m.field=hover(m.field,track);
            Object v=sliding==t?Integer.valueOf(draft):read(t);
            if(t.key.equals("gamma_override")&&adjustingGamma())v=true;
            if(!Objects.equals(m.last,v)){
                m.oldValue=value(t,m.last);m.last=v;m.changedAt=now;
            }
            m.value=sliding==t?progress(t,v):chase(m.value,progress(t,v),t.slider()?25:21);
            if(inside){
                located=t;
                if(canStar(t)&&inside(mouseX-x,mouseY-y+lift(m),starX(t)-13,22,26,26)){
                    starOver=t;hand=true;
                }else if(t.swatches()){
                    swatchItem=t;
                    swatchOver=swatchAt(mouseX-x,mouseY-y+lift(m));
                    hand|=swatchOver!=-1;
                }else if(track||(!t.slider()&&!segmented(t)))hand=true;
                if(starOver==null&&!catalog.entries.containsKey(t)&&mouseY<y+61&&sliding==null&&!dragScroll&&Math.abs(goalScroll-scroll)<.1f&&age>350)nextTip=t;
            }
        }
        for(int i=0;i<swatchHover.length;i++){
            swatchHover[i]=hover(swatchHover[i],i==swatchOver);
            swatchOn[i]=chase(swatchOn[i],i==appearance.hue().ordinal()?1:0,26);
        }
        style.update(appearance,preview("transparency"),mouseX,mouseY,frame);
        if(nextTip!=tip){tip=nextTip;stillSince=now;}
        if(tip!=null&&ms(now,stillSince)>710)oldTip=tip;
        tipT=chase(tipT,tip!=null&&tip==oldTip&&ms(now,stillSince)>710?1:0,26);
        if(menuOpen){
            menuOver=menuKeys?-1:menuIndex(mouseX,mouseY);hand=menuOver>=0;
        }
        if(confirm)hand=pointer(469,344,101,41)||pointer(580,344,109,41);
        if(!closing){
            if(over(SEARCH_X,SEARCH_Y,SEARCH_W,42)&&!(pointer(SEARCH_X+201,SEARCH_Y,41,42)&&!query.isEmpty()))
                g.requestCursor(CursorTypes.IBEAM);
            else if(hand||sliding!=null||(limit>0&&over(974,CLIP_TOP,22,437))||
                (!query.isEmpty()&&over(SEARCH_X+201,SEARCH_Y,41,42)))
                g.requestCursor(CursorTypes.POINTING_HAND);
        }
        ModernText.beginFrame();
        var c=new Canvas(g,font);
        c.alpha=open*(1-smooth(gammaFocus));
        c.translate(originX,originY);
        g.pose().scale(scale);
        if(c.alpha>.002f){
            lens.submit(minecraft,c,c.alpha*style.glass*clamp(3*style.transparency),preview("dimming"));
            style.shell(c);
            sidebar(c);
            header(c,now);
        }
        grid(c,now);
        if(c.alpha>.002f)footer(c,now);
        if(tipT>.005f&&oldTip!=null&&!menuOpen&&!confirm&&recording==null)tooltip(c);
        if(drop!=null&&menuT>.003f)dropdown(c);
        if(alertT>.004f)dialog(c);
        c.restore();
        ModernText.flush();
    }


    private void sidebar(Canvas c){
        if(!style.bedrock)c.draw("waves",1,496,214,35,style.accent,.46f);
        c.wordmark(20,25,175);
        boolean searching=tab!=KEYS&&!query.isBlank();
        float y=NAV_Y+navPos*NAV_STEP;
        float active=searching?.14f:1f;
        if(style.bedrock)BedrockStyle.bevel(c,17,y,181,NAV_HEIGHT,style.fill,active);
        else c.draw("nav",2,y-16,211,NAV_HEIGHT+32,style.fill,active);
        if(!style.bedrock)c.draw("navShine",18,y,179,NAV_HEIGHT,WHITE,active);
        for(int i=0;i<navigation().length;i++){
            int top=NAV_Y+i*NAV_STEP;
            float on=searching?0:clamp(1-Math.abs(i-navPos)*1.25f);
            float hot=navHover[i];
            c.draw("navHover",18,top,179,NAV_HEIGHT,WHITE,hot*.069f);
            int color=blend(style.sub,WHITE,Math.max(on,hot*.85f));
            float offset=animations()?2*hot:0;
            int n=navigation()[i];
            boolean back=n==HOME&&primePage();
            float center=top+NAV_HEIGHT*.5f;
            c.icon(back?"back":navIcons[n],46+offset,center,20,color);
            c.bounded(back?UiLang.tr("nav.back"):tabTitle(n),70+offset,center,17,i==navIndex()&&!searching,color,n==SAVED?98:118);
            if(n==SAVED&&!favorites.isEmpty())c.right(Integer.toString(favoriteItems().size()),181,center,13,true,color);
        }
        c.line(24,532,167,1,WHITE,.09f);
        c.icon("dot",34,553,8,MINT);
        c.text("Fabric 26.3",49,553,15,true,0xdedede);
        c.bounded(VERSION,49,575,14,false,style.sub,145);
    }
    private void header(Canvas c,long now){
        String title=tab==KEYS?UiLang.tr("option.keybinds"):query.isBlank()?(primePage()?"Prime PT  /  ":"")+tabTitle(tab):UiLang.tr("panel.results");
        int room=(tab==KEYS||query.isBlank())&&!sections().isEmpty()?subLeft()-259:340;
        if(tab==KEYS)room-=49;
        float fs=c.fitSize(title,26,true,room);
        float end=c.text(c.fit(title,fs,true,room),245,46,fs,true,BODY);
        if(tab==KEYS)c.text(UiLang.format("panel.count",bindings.visible.size()),end+13,48,14,false,style.sub);
        if((tab==KEYS||query.isBlank())&&!sections().isEmpty()){
            int selected=activeSection[tab];
            int left=subLeft(),step=subStep();
            if(style.bedrock){c.line(left,26,657-left,40,0x141516,1);BedrockStyle.bevel(c,left+subPos*step,26,step,40,style.fill,1);}
            else c.sliced("smallTabs",left,26,657-left,40,12,0x080808,.48f);
            if(!style.bedrock)c.sliced("smallTab",left+3+subPos*step,29,step-6,34,11,style.fill,.94f);
            for(int i=0;i<sections().size();i++){
                boolean on=i==selected;
                boolean hot=subAt(mouseX,mouseY)==i;
                if(hot&&!on)c.sliced("smallTab",left+3+i*step,29,step-6,34,11,WHITE,.09f);
                int ink=blend(style.sub,WHITE,clamp(1-Math.abs(i-subPos)));
                c.centered(UiLang.tr(sections().get(i).name),left+step*(i+.5f),46,15,on,ink,step-16);
            }
        }else if(lyricsAction()){
            boolean hot=over(500,26,157,40);
            if(style.bedrock)BedrockStyle.bevel(c,500,26,157,40,0xd1d2d3,1);
            else c.sliced("smallTab",500,26,157,40,11,style.accent,hot?.32f:.16f);
            int fg=style.bedrock?0x171717:BODY;
            c.icon("folder",521,46,19,fg);
            c.centered(UiLang.tr("option.lyrics_folder"),590,46,15,true,fg,111);
        }else if(tab!=HOME||!query.isBlank())c.text(UiLang.format("panel.count",cards.size()),end+16,49,15,false,style.sub);
        if(style.bedrock){c.line(SEARCH_X,SEARCH_Y,SEARCH_W,42,search.isFocused()?WHITE:0x101111,1);c.line(SEARCH_X+2,SEARCH_Y+3,SEARCH_W-4,37,0x303132,1);}
        else c.draw("searchField",SEARCH_X,SEARCH_Y,SEARCH_W,42,WHITE,.96f-.26f*style.glass);
        if(!style.bedrock)c.draw("searchFocus",SEARCH_X-9,SEARCH_Y-9,260,60,style.accent,searchT*(search.isFocused()?1:.53f));
        c.icon("search",698,46,20,blend(SUB,style.light,searchT));
        if(query.isEmpty()&&preedit.isEmpty()&&!search.isFocused()){
            c.bounded(tab==KEYS?UiLang.tr("panel.find_key"):UiLang.tr("panel.search"),716,46,15,false,0xb4b4b4,158);
            c.draw("key",882,35,22,22,0xeeeeee,.10f);
            c.icon("slant",893,46,15,SUB);
        }else{
            int pos=Math.clamp(search.getCursorPosition(),0,query.length());
            int a=pos,b=pos;
            String selected=search.getHighlighted();
            if(!selected.isEmpty()){
                if(query.startsWith(selected,pos))b=pos+selected.length();
                else a=Math.max(0,pos-selected.length());
            }
            float caret=c.width(query.substring(0,pos),16,false);
            float delta=c.width(preedit,16,false);
            if(viewIndex>caret)viewIndex=Math.max(0,(int)caret-2);
            if(caret+delta-viewIndex>155)viewIndex=Math.round(caret+delta-155);
            float xx=716-viewIndex;
            c.clip(715,29,875,65);
            if(!selected.isEmpty()&&search.isFocused())
                c.line(xx+c.width(query.substring(0,a),16,false),35,c.width(query.substring(a,b),16,false),23,style.fill,.67f);
            float next=c.text(query.substring(0,pos),xx,46,16,false,BODY);
            if(!preedit.isEmpty()){
                c.text(preedit,next,46,16,false,style.light);
                c.line(next,57,delta,1,style.light,1);
                next+=delta;
            }
            c.text(query.substring(pos),next,46,16,false,BODY);
            if(pos!=lastCursor){lastCursor=pos;focusAt=now;}
            if(search.isFocused()&&selected.isEmpty()){
                float pulse=animations()?(float)(.57+.43*Math.cos((now-focusAt)*6.8e-9)):1;
                c.line(next,36,1.8f,21,style.light,pulse);
            }
            c.unclip();
            if(!query.isEmpty()){
                c.icon("circle",894,46,22,WHITE,over(875,25,42,42)?.20f:.11f);
                c.icon("x",894,46,15,BODY);
            }
        }
        c.draw("close",930,26,40,40,WHITE,.085f*closeT);
        c.icon("x",950,46,23,blend(SUB,WHITE,closeT));
    }
    private void grid(Canvas c,long now){
        float saved=c.alpha;
        c.clip(235,CLIP_TOP,980,CLIP_BOTTOM);
        for(var f:outgoing){
            float t=clamp(ms(now,f.time)/100);
            c.alpha=saved*f.a*(1-smooth(t));
            if(c.alpha>.002f)drawCard(c,f.item,f.x-direction*12*t,f.y-5*t,now,false);
        }
        if(tab==KEYS)bindings.draw(c,entryAlpha(0,now));
        else if(cards.isEmpty()){
            float t=entryAlpha(0,now);
            c.alpha=saved*t;
            c.icon(tab==SAVED&&query.isBlank()?"star":"search",607,258,42,style.light);
            c.center(query.isBlank()?tab==SAVED?UiLang.tr("panel.empty"):UiLang.tr("panel.no_mods"):UiLang.tr("panel.no_results"),607,315,20,true,BODY);
            if(emptyFavorites()){
                c.sliced("dockButton",539,349,136,40,12,style.fill,over(539,349,136,40)?1:.8f);
                c.center(UiLang.tr("panel.browse"),596,369,16,true,WHITE);
                c.icon("next",654,369,17,WHITE);
            }
        }
        for(int i=0;i<cards.size();i++){
            Item t=cards.get(i);
            float x=cardX(i),y=cardY(i);
            if(y+CH+7<CLIP_TOP||y-7>CLIP_BOTTOM)continue;
            float a=entryAlpha(i,now);
            float entering=animations()?out((ms(now,opened)-20-19*(i/2))/285f):1;
            float opacity=gammaFocus>0&&t.key.equals("gamma_percent")?open:saved;
            c.alpha=opacity*a*(.5f+.5f*entering);
            if(c.alpha<.002f)continue;
            drawCard(c,t,x+direction*(1-a)*13,y+(1-entering)*15+(1-a)*9,now,focus==i);
        }
        c.alpha=saved;
        c.unclip();
        if(limit>0){
            float h=thumbHeight(),y=thumbY();
            c.verticalRail(981,TRACK_Y,5,TRACK_HEIGHT,WHITE,.08f);
            c.verticalRail(981,y,5,h,dragScroll||over(974,CLIP_TOP,22,437)?style.light:style.accent,1);
        }
    }
    private float lift(Motion m){return animations()?m.hot*2:0;}
    private static int swatchAt(float x,float y){
        int i=Math.round((x-SWATCH_X)/SWATCH_STEP);
        if(i<0||i>=Appearance.hues.length)return -1;
        return Math.abs(x-SWATCH_X-i*SWATCH_STEP)<23&&Math.abs(y-SWATCH_Y)<23?i:-1;
    }
    private void swatches(Canvas c,Item t){
        var chosen=(Appearance.Hue)read(t);
        var current=swatchOver<0||t!=swatchItem?chosen:Appearance.hues[swatchOver];
        c.right(UiLang.tr(current.title),334,35,16,true,blend(current.rgb,WHITE,.48f));
        for(int i=0;i<Appearance.hues.length;i++){
            var hue=Appearance.hues[i];
            float cx=SWATCH_X+i*SWATCH_STEP;
            float on=t.key.equals("accent")?swatchOn[i]:chosen==hue?1:0,hot=t==swatchItem?swatchHover[i]:0;
            float size=30+(animations()?3*hot:0);
            c.icon("ring",cx,SWATCH_Y,size+9,blend(hue.rgb,WHITE,.32f),Math.max(on,.56f*hot));
            c.icon("swatch",cx,SWATCH_Y,size,hue.rgb);
            c.icon("swatchRim",cx,SWATCH_Y,size,WHITE);
            c.icon("check",cx,SWATCH_Y,16+3*on,0x191919,on);
        }
    }
    private void drawCard(Canvas c,Item item,float x,float y,long now,boolean focused){
        var m=motion.get(item);
        Object v=m.last;
        boolean slider=item.slider(),seg=segmented(item),toggle=v instanceof Boolean&&!seg;
        float lift=lift(m);
        c.translate(x,y-lift);
        c.save(CW/2f,CH/2f,1-m.press*.015f);
        if(gammaFocus>0&&!style.bedrock&&item.key.equals("gamma_percent"))
            c.draw("surface",0,0,CW,CH,0x151515,smooth(gammaFocus)*.88f);
        style.card(c,x,y-lift,m.hot,focused);
        var link=catalog.entries.get(item);
        if(link!=null){
            drawLink(c,item,link,m);
            c.restore();c.restore();
            return;
        }
        int i=Tools.items.contains(item)?Tools.items.indexOf(item):HudSettings.items.contains(item)?HudSettings.items.indexOf(item):item.ui()?Appearance.items.indexOf(item):items.indexOf(item);
        int accent=blend(accents[item.ui()?i%6:i<6?i:item.group],WHITE,.10f*style.glass);
        c.draw("tile",20,18,34,34,accent,.125f+.055f*m.hot);
        c.icon(icon(item),37,35,21,accent);
        c.bounded(item.name(),66,35,18,true,BODY,titleRoom(item));
        boolean saved=favorites.contains(item.key);
        if(starOver==item)c.icon("starDot",starX(item),35,27,0xffce74,.14f);
        c.icon(saved?"saved":"star",starX(item),35,16,saved||starOver==item?0xffce74:SUB,
            saved||starOver==item?1:.38f+.48f*m.hot);
        if(item.swatches())swatches(c,item);
        else if(toggle){
            float knob=m.value;
            int color=blend(0x626262,style.toggle,knob);
            if(style.bedrock)BedrockStyle.toggle(c,knob);
            else c.draw("track",285,21,50,28,color,1);
            if(!style.bedrock)c.draw("trackShine",285,21,50,28,WHITE,style.glass);
            float squeeze=.75f*m.press+1.6f*4*knob*(1-knob);
            if(!style.bedrock)c.draw("knob",283+knob*22-squeeze,19,32+squeeze*2,32);
            boolean auto=item.key.equals("dlss_rr")||item.key.equals("ser")||item.key.equals("omm");
            if(auto)c.right(value(item,v),274,35,14,false,knob>.6f?style.light:style.sub);
            String hint=item.key.equals("blur")&&minecraft.options.getMenuBackgroundBlurriness()==0
                ?UiLang.tr("panel.blur_zero"):item.hint();
            if(item.key.equals("gamma_override")&&cfg!=null&&Boolean.TRUE.equals(cfg.get("path_tracing"))){
                float ev=(int)cfg.get("exposure_ev")/20f;
                c.description(String.format(Locale.ROOT,"Prime PT  ·  %+.2f EV",GameAssist.primeExposure(ev)),22,88,315,style.sub);
            }else if(item.key.equals("gamma_override")&&!(boolean)v&&!adjustingGamma()){
                c.description(UiLang.format("panel.gamma_vanilla",Math.round(minecraft.options.gamma().get()*100)),22,88,315,style.sub);
            }else if(minecraft.player!=null&&(boolean)v&&item.key.equals("fps")){
                float end=c.text(Integer.toString(minecraft.getFps()),22,87,23,true,BODY);
                c.text("FPS",end+9,89,15,true,style.light);
            }else if(minecraft.player!=null&&(boolean)v&&item.key.equals("effects")){
                int count=0;
                for(var e:minecraft.player.getActiveEffects())if(e.showIcon()&&(e.getDuration()>0||e.isInfiniteDuration()))count++;
                c.text(count==0?UiLang.tr("panel.no_effects"):UiLang.format("panel.active",count),22,88,16,true,BODY);
                c.right(value(HudSettings.items.get(6),appearance.enabled("detailed")),332,88,15,false,style.light);
            }else if(item.key.equals("music")&&(boolean)v){
                var music=HyperionClient.hud.music;
                boolean hidden=appearance.enabled("privacy");
                c.icon("dot",27,88,9,hidden?WARM:music.playing()?MINT:SUB);
                c.text(hidden?UiLang.tr("panel.hidden"):music.playing()?UiLang.tr("panel.playing"):UiLang.tr("panel.wait"),44,88,16,false,style.sub);
            }else if(item.key.equals("lyrics")&&(boolean)v&&HyperionClient.hud.music.playing()){
                c.description(HyperionClient.hud.music.lyricStatus(),22,88,315,style.sub);
            }else c.description(hint,22,88,315,style.sub);
        }else if(slider){
            String str=value(item,v);
            float ww=c.width(str,16,true)+19;
            c.draw("numberBg",335-ww,21.5f,ww,27,0x101010,.43f*style.glass);
            boolean preset=item.key.equals("gamma_percent")&&!appearance.enabled("gamma_override")&&!adjustingGamma();
            c.draw("numberBg",335-ww,21.5f,ww,27,preset?style.sub:style.accent,preset?.09f:.17f);
            c.right(str,326,35,16,true,preset?style.sub:style.light);
            c.draw("step",20,75,28,28,WHITE,.055f+.09f*m.minus);
            c.draw("step",307,75,28,28,WHITE,.055f+.09f*m.plus);
            c.icon("minus",34,89,17,blend(SUB,WHITE,m.minus));
            c.icon("plus",321,89,17,blend(SUB,WHITE,m.plus));
            float pos=RAIL+(RAIL_END-RAIL)*m.value;
            c.rail(RAIL,86,RAIL_END-RAIL,6,0x656565,1);
            c.rail(RAIL,86,pos-RAIL,6,style.rail,1);
            float h=sliding==item?1:m.field*.57f;
            c.icon("halo",pos,89,28+h*8,style.light,.12f+.16f*h);
            c.icon("circle",pos,89,17+1.5f*h,0xf9f9f9);
            c.icon("circle",pos,89,8+1.5f*h,style.accent);
        }else if(seg){
            if(style.bedrock)BedrockStyle.segment(c,m.value);
            else c.draw("seg",20,69,315,38,WHITE,1-.21f*style.glass);
            if(!style.bedrock)c.draw("segment",19+m.value*156,68,161,40,blend(0x303030,style.fill,.59f),1);
            if(!style.bedrock)c.draw("segmentShine",23+m.value*156,72,153,32,WHITE,1);
            c.centered(value(item,false),99.5f,88,16,true,blend(style.bedrock?0x131313:SUB,WHITE,1-m.value),144);
            c.centered(value(item,true),255.5f,88,16,true,blend(style.bedrock?0x131313:SUB,WHITE,m.value),144);
        }else{
            c.draw("seg",20,69,315,38);
            boolean showing=drop==item&&menuOpen;
            c.draw("half",21,70,313,36,style.light,showing?.145f:m.field*.072f);
            float a=!animations()||m.oldValue==null?1:out(ms(now,m.changedAt)/225);
            if(a<1)c.text(m.oldValue,35,88-a*8,16,true,BODY,1-a);
            c.text(value(item,v),35,88+8*(1-a),16,true,BODY,a);
            c.translate(311,88);
            c.g.pose().rotate((float)Math.PI*(drop==item?menuT:0));
            c.icon("chev",0,0,17,showing?style.light:SUB);
            c.restore();
        }
        c.restore();c.restore();
    }
    private void drawLink(Canvas c,Item item,Catalog.Entry e,Motion m){
        boolean editing=recording==item;
        int accent=e.accent();
        c.draw("tile",20,18,36,36,accent,.13f+.07f*m.hot);
        c.icon(e.icon(),38,36,22,accent);
        c.text(c.fit(item.name(),19,true,237),68,36,19,true,BODY);
        if(e.binding()!=null){
            String name=editing?"…":e.binding().getTranslatedKeyMessage().getString();
            name=c.fit(name,15,true,105);
            float w=Math.max(42,c.width(name,15,true)+22);
            c.draw("numberBg",335-w,74,w,30,editing?style.fill:style.accent,editing?1:.17f);
            c.center(name,335-w/2,89,15,true,editing?WHITE:style.light);
            String hint=e.binding()==HyperionClient.wheel&&HyperionClient.wheel.temporary()
                ?UiLang.tr("bind.avoid"):item.hint();
            c.text(c.fit(hint,16,false,305-w),22,89,16,false,style.sub);
        }else{
            c.icon("next",320+4*m.hot,36,20,blend(style.sub,WHITE,m.hot));
            c.description(item.hint(),22,89,308,style.sub);
        }
    }
    void capture(Item item){
        recording=item;pendingModifier=-1;
        blurSearch();
        tip=oldTip=null;
        tipT=0;
    }
    private void launch(Item item){
        try{catalog.entries.get(item).action().open(this);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            feedback(UiLang.tr("panel.failed"),true);
            HyperionClient.report(e);
        }
    }
    private void bind(Item item,InputConstants.Key key){bind(item,key,0);}
    private void bind(Item item,InputConstants.Key key,int modifiers){
        recording=null;
        var k=catalog.entries.get(item).binding();
        if(k==null)return;
        boolean auto=k==HyperionClient.wheel&&key.equals(k.getDefaultKey())&&HyperionClient.wheel.mapUsesDefault();
        if(!auto&&!key.equals(UNKNOWN)&&!k.matches(key)){
            for(var other:minecraft.options.keyMappings)if(other!=k&&other.matches(key)&&Chords.required(other)==Chords.normalize(modifiers)){
                feedback(UiLang.format("bind.conflict",key.getDisplayName().getString()),true);
                return;
            }
        }
        Chords.assign(k,key,modifiers);
        saveAppearance();
        HyperionClient.wheel.reconcile(minecraft.options);
        KeyMapping.resetMapping();
        minecraft.options.save();
        feedback(UiLang.tr("bind.saved"),false);
    }
    private void restore(Item t){
        var e=catalog.entries.get(t);
        if(e==null)apply(t,original(t),true);
        else if(e.binding()!=null)bind(t,e.binding().getDefaultKey());
    }
    private boolean layoutAction(){return query.isBlank()&&(tab==SAVED||tab==HUD||tab==SURVIVAL||tab==MUSIC||tab==ASSIST&&activeSection[ASSIST]!=0);}
    private boolean lyricsAction(){return query.isBlank()&&tab==MUSIC;}
    void openLyrics(){
        try{
            var path=java.nio.file.Files.createDirectories(Lyrics.root());
            if(System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows"))
                new ProcessBuilder("explorer.exe",path.toString()).start();
            else java.awt.Desktop.getDesktop().open(path.toFile());
        }catch(IOException|RuntimeException ex){feedback(UiLang.tr("panel.folder_error"),true);}
    }
    @Override public void onFilesDrop(List<java.nio.file.Path> files){
        if(files.stream().noneMatch(p->p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".lrc")))return;
        int count=0;
        for(var file:files)try{if(Lyrics.importFile(file))count++;}
        catch(IOException|RuntimeException ex){feedback(UiLang.tr("panel.import_error"),true);return;}
        feedback(count==0?UiLang.tr("panel.invalid"):UiLang.format("panel.imported",count),count==0);
    }
    private void footer(Canvas c,long now){
        int scope=scope();
        if(scope>=0){
        if(style.bedrock)BedrockStyle.bevel(c,245,544,112,40,0xd1d2d3,1);
        else c.draw("button",245,544,112,40,WHITE,.035f+resetT*.075f);
        int color=style.bedrock?0x121212:blend(style.sub,WHITE,resetT);
        c.translate(265,564);
        if(animations())c.g.pose().rotate(-.46f*resetT);
        c.icon("reset",0,0,18,color);
        c.restore();
        c.text(scope==PRIME?UiLang.tr("panel.reset_pt"):UiLang.tr("panel.reset"),282,564,15,false,color);
        }
        float t=noticeAt==0?0:ms(now,noticeAt);
        float appear=noticeAt==0?0:animations()?Math.min(out(t/160f),clamp((2000-t)/225)):(t<2000?1:0);
        if(tab==KEYS)bindings.footer(c,1-appear);
        else if(appear<1){
            if(appearance.unreadable()||appearance.dirty()){
                c.icon("info",396,564,17,WARM,1-appear);
                c.text(appearance.unreadable()?UiLang.tr("panel.unreadable"):UiLang.tr("panel.unsaved"),412,564,14,false,WARM,1-appear);
            }else{
                if(recording!=null)c.text(UiLang.tr("bind.press"),245,564,15,true,style.light);
                else if((tab==SAVED||!query.isBlank())&&located!=null){
                    c.icon("layers",257,564,18,style.light,1-appear);
                    c.text(location(located),278,564,15,true,style.sub,1-appear);
                }else if(tab==SAVED&&query.isBlank()){
                    c.icon("wheel",257,564,18,style.light,1-appear);
                    var wheel=HyperionClient.wheel;
                    String label=wheel.isUnbound()?UiLang.tr("bind.wheel"):UiLang.tr("bind.wheel")+"  ·  "+wheel.getTranslatedKeyMessage().getString();
                    c.text(c.fit(label,15,true,340),278,564,15,true,style.sub,1-appear);
                }
            }
        }
        if(appear>0){
            int ink=error?WARM:MINT;
            c.icon(error?"info":"checked",396,564-(1-appear)*5,19,ink,appear);
            c.text(c.fit(notice,15,false,layoutAction()||tab==KEYS?228:372),412,564-(1-appear)*5,15,false,ink,appear);
        }
        if(layoutAction()){
            boolean hot=over(653,544,139,40);
            if(style.bedrock)BedrockStyle.bevel(c,653,544,139,40,0xd1d2d3,1);
            else c.draw("button",653,544,139,40,style.accent,hot?.28f:.13f);
            c.icon("layout",678,564,19,style.bedrock?0x121212:style.light);
            c.bounded(UiLang.tr("layout.edit"),697,564,16,true,style.bedrock?0x121212:style.light,84);
        }
        float dy=animations()?doneT*1.5f:0;
        c.draw("close",804,544,42,40,WHITE,.055f+eyeT*.10f);
        c.icon("preview",825,564,21,blend(style.sub,WHITE,eyeT));
        if(eyeT>.92f&&!peeking()&&over(804,544,42,40)){
            c.draw("eyeHint",733,490,184,58);
            c.center(UiLang.tr("panel.preview"),825,519,15,true,BODY);
        }
        if(style.bedrock)BedrockStyle.bevel(c,858,544-dy,112,40,style.fill,1);
        else c.draw("done",844,530-dy,140,68,style.fill,1);
        if(!style.bedrock)c.draw("doneShine",858,544-dy,112,40,WHITE,1);
        c.draw("button",858,544-dy,112,40,WHITE,.094f*doneT);
        String done=UiLang.tr("panel.done");
        float labelX=927-c.width(done,16,true)*.5f;
        c.icon("check",labelX-18,564-dy,18,WHITE);
        c.text(done,labelX,564-dy,16,true,WHITE);
    }
    private float thumbHeight(){return Math.max(24,TRACK_HEIGHT*(float)TRACK_HEIGHT/(TRACK_HEIGHT+limit));}
    private float thumbY(){return TRACK_Y+(TRACK_HEIGHT-thumbHeight())*scroll/Math.max(1,limit);}
    private void tooltip(Canvas c){
        int i=cards.indexOf(oldTip);
        if(i<0)return;
        String t=oldTip.ui()||catalog.entries.containsKey(oldTip)?oldTip.hint():Component.translatableWithFallback("primept.settings."+oldTip.key+".tooltip",oldTip.hint()).getString();
        var lines=c.wrap(t,338,8,15);
        int h=54+22*lines.size();
        float x=cardX(i)+(i%2==0?CW+7:-387);
        float y=Math.clamp(cardY(i)+9,34,H-h-32)+6*(1-tipT);
        float a=c.alpha;
        c.alpha*=tipT;
        c.draw("hint",x-18,y-18,416,h+36);
        c.text(oldTip.name(),x+19,y+23,16,true,BODY);
        for(int j=0;j<lines.size();j++)c.text(lines.get(j),x+19,y+48+22*j,15,false,0xd8d8d8);
        c.alpha=a;
    }
    private void dropdown(Canvas c){
        float a=c.alpha;
        c.alpha*=menuT;
        c.translate(menuX,menuY+(menuY<cardY(cards.indexOf(drop))+69?6:-6)*(1-menuT));
        c.save(157.5f,99,.975f+.025f*menuT);
        c.draw("menu",-21,-21,357,240);
        var selected=(Enum<?>)cfg.get(drop.key);
        Object[] vals=selected.getDeclaringClass().getEnumConstants();
        for(int i=0;i<vals.length;i++){
            int y=9+i*36;
            boolean sel=selected.ordinal()==i;
            boolean hot=menuOver<0?menuChoice==i:menuOver==i;
            dropHover[i]=hover(dropHover[i],hot);
            c.draw("menuItem",7,y,301,36,sel?style.accent:WHITE,(sel?.21f:0)+.07f*dropHover[i]);
            c.text(value(drop,vals[i]),21,y+18,16,sel,sel?style.light:BODY);
            if(sel)c.icon("check",285,y+18,18,style.light);
        }
        c.restore();c.restore();
        c.alpha=a;
    }
    private void dialog(Canvas c){
        float a=c.alpha;c.alpha*=alertT;
        c.draw("shade",0,0,W,H,0x070707,.66f);
        c.save(500,298,.96f+.04f*alertT);
        c.translate(285,186+11*(1-alertT));
        c.draw("dialog",-36,-36,502,296);
        c.draw("alert",26,26,48,48,WARM,.12f);
        c.icon("reset",50,50,25,WARM);
        int n=scope();
        String category=n==PRIME?"Prime PT":tabTitle(tab);
        String section=n==PRIME||sections().isEmpty()?"":UiLang.tr(sections().get(activeSection[tab]).name);
        String title=UiLang.format("panel.confirm_title",section.isEmpty()?category:category+" · "+section);
        int count=n==PRIME?items.size():(int)cards.stream().filter(this::canStar).count();
        if(!section.isEmpty()&&c.width(title,19,true)>319){
            c.bounded(category,90,35,14,false,SUB,319);
            c.bounded(UiLang.format("panel.confirm_title",section),90,61,21,true,BODY,319);
        }else c.bounded(title,90,50,22,true,BODY,319);
        c.bounded(UiLang.format(n==PRIME?"panel.confirm_prime":"panel.confirm_page",count),27,100,16,false,SUB,378);
        c.bounded(UiLang.tr("panel.keep"),27,126,16,false,SUB,378);
        alertNo=hover(alertNo,pointer(469,344,101,41)||(!resetSelected&&minecraft.getLastInputType().isKeyboard()));
        alertYes=hover(alertYes,pointer(580,344,109,41)||resetSelected);
        c.draw("button",184,158,101,41,WHITE,.07f+alertNo*.1f);
        c.centered(UiLang.tr("panel.cancel"),234,179,16,true,BODY,90);
        c.draw("button",295,158,109,41,blend(0xd35861,0xef757a,alertYes),1);
        c.centered(UiLang.tr("panel.confirm"),349.5f,179,16,true,WHITE,98);
        c.restore();c.restore();c.alpha=a;
    }


    void feedback(String msg,boolean failed){
        notice=msg;error=failed;noticeAt=System.nanoTime();
    }
    private boolean saveAppearance(){
        try{
            appearance.save();
            return true;
        }catch(IOException|SecurityException e){
            feedback(UiLang.tr("panel.session"),true);
            HyperionClient.report(e);
            return false;
        }
    }
    private void apply(Item item,Object v,boolean restore){
        try{
            if(item.ui()){
                appearance.set(item.key,v);
                if(!restore&&item.key.equals("gamma_percent"))appearance.set("gamma_override",true);
                if(saveAppearance())feedback(UiLang.format(restore?"panel.restored":"panel.saved",item.name()),false);
                return;
            }
            cfg.set(item.key,v);
            if(!cfg.get(item.key).equals(v))feedback(UiLang.tr("panel.rejected"),true);
            else feedback(restore?UiLang.format("panel.restored",item.name()):UiLang.tr("panel.applied"),false);
        }catch(RuntimeException|LinkageError e){
            feedback(UiLang.tr("panel.apply_error"),true);
            HyperionClient.report(e);
        }
    }
    void resetAll(){
        confirm=false;
        try{
            int scope=scope();
            if(scope<0)return;
            if(scope!=PRIME){
                for(Item t:cards)if(t.ui()&&canStar(t)){
                    appearance.set(t.key,original(t));
                }
                if(saveAppearance())feedback(UiLang.tr("panel.page_reset"),false);
                return;
            }
            cfg.resetAll();
            boolean ok=cfg.defaults.entrySet().stream().allMatch(e->e.getValue().equals(cfg.get(e.getKey())));
            feedback(ok?UiLang.tr("panel.pt_reset"):UiLang.tr("panel.partial"),!ok);
        }catch(RuntimeException|LinkageError e){
            feedback(UiLang.tr("panel.reset_error"),true);
            HyperionClient.report(e);
        }
    }
    private void change(Item item,int direction){
        Object v=read(item);
        if(item.slider())apply(item,Math.clamp((Integer)v+direction,item.lo,item.hi()),false);
        else if(v instanceof Boolean b)apply(item,segmented(item)&&direction!=0?direction>0:!b,false);
        else if(v instanceof Enum<?> choice){
            var opts=choice.getDeclaringClass().getEnumConstants();
            apply(item,opts[Math.floorMod(choice.ordinal()+direction,opts.length)],false);
        }
    }
    private void showMenu(Item item,int i){
        var v=(Enum<?>)cfg.get(item.key);
        drop=item;menuChoice=v.ordinal();menuOver=-1;menuOpen=true;menuKeys=false;
        menuX=cardX(i)+20;
        menuY=cardY(i);
        menuY+=menuY+113+198<526?113:-135;
        menuY=Math.clamp(menuY,28,H-215);
        goalScroll=scroll;
        Arrays.fill(dropHover,0);
    }
    int menuIndex(float mx,float my){
        if(!inside(mx,my,menuX+7,menuY+9,301,180))return -1;
        return (int)((my-menuY-9)/36);
    }
    private void choose(int i){
        if(i>=0&&drop!=null){
            Object[] opt=((Enum<?>)cfg.get(drop.key)).getDeclaringClass().getEnumConstants();
            if(i<opt.length)apply(drop,opt[i],false);
        }
        menuOpen=false;
    }
    void blurSearch(){
        setFocused(null);
        preedit="";
        dragText=slashShortcut=false;
    }
    void focusSearch(){
        setFocused(search);
        if(tab==KEYS)bindings.clearFocus();
        focus=-1;
        focusAt=System.nanoTime();
    }
    private int indexAt(float mx){
        var m=new Canvas(null,font);
        float px=mx-716+viewIndex;
        int previous=0;
        float start=0;
        for(int i=0;i<query.length();){
            i+=Character.charCount(query.codePointAt(i));
            float end=m.width(query.substring(0,i),16,false);
            if(px<(start+end)/2)return previous;
            previous=i;start=end;
        }
        return query.length();
    }
    @Override public boolean preeditUpdated(PreeditEvent e){
        if(!search.isFocused())return false;
        preedit=e==null?"":e.fullText();
        return search.preeditUpdated(e);
    }
    @Override public boolean charTyped(CharacterEvent e){
        if(closing||recording!=null||confirm||menuOpen||peeking()||!search.isFocused())return false;
        preedit="";
        if(slashShortcut){
            slashShortcut=false;
            if(e.codepoint()=='/')return true;
        }
        return search.charTyped(e);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(closing||sliding!=null||dragScroll||peeking())return true;
        float mx=localX(e.x()),my=localY(e.y());
        if(tab==KEYS&&bindings.capturing())return bindings.click(e,mx,my);
        if(recording!=null){
            if(e.button()==MOUSE_BUTTON_RIGHT)recording=null;
            else bind(recording,InputConstants.Type.MOUSE.getOrCreate(e.button()),e.modifiers());
            return true;
        }
        boolean left=e.button()==MOUSE_BUTTON_LEFT,right=e.button()==MOUSE_BUTTON_RIGHT;
        if(!left&&!right)return false;
        if(confirm){
            if(left&&inside(mx,my,580,344,109,41))resetAll();
            else if(left&&(inside(mx,my,469,344,101,41)||!inside(mx,my,285,186,430,224)))confirm=false;
            return true;
        }
        if(menuOpen){
            if(left)choose(menuIndex(mx,my));else menuOpen=false;
            return true;
        }
        if(left&&inside(mx,my,804,544,42,40)){peekMouse=true;return true;}
        if(left&&inside(mx,my,SEARCH_X,SEARCH_Y,SEARCH_W,42)){
            focusSearch();
            if(mx>=875&&!query.isEmpty()){search.setValue("");return true;}
            if(twice){
                search.moveCursorToEnd(false);
                search.setHighlightPos(0);
            }else{
                caretAnchor=indexAt(mx);search.moveCursorTo(caretAnchor,e.hasShiftDown());dragText=true;
            }
            return true;
        }
        blurSearch();
        focus=-1;
        if(left){
            if(emptyFavorites()&&inside(mx,my,539,349,136,40)){select(HUD);return true;}
            if(inside(mx,my,930,25,40,42)||inside(mx,my,858,544,112,40)){onClose();return true;}
            int sub=subAt(mx,my);
            if(sub>=0){section(sub);return true;}
            if(lyricsAction()&&inside(mx,my,500,26,157,40)){openLyrics();return true;}
            if(layoutAction()&&inside(mx,my,653,544,139,40)){
                minecraft.gui.setScreen(new LayoutScreen(this,HyperionClient.hud));return true;
            }
            if(scope()>=0&&inside(mx,my,245,544,112,40)){confirm=true;resetSelected=false;return true;}
            for(int i=0;i<navigation().length;i++)if(inside(mx,my,18,NAV_Y+i*NAV_STEP,179,NAV_HEIGHT)){select(navigation()[i]);return true;}
            if(limit>0&&inside(mx,my,974,CLIP_TOP,22,437)){
                if(tab==KEYS)bindings.clearFocus();
                float sz=thumbHeight();
                dragScroll=true;
                dragOffset=inside(mx,my,974,thumbY(),22,sz)?my-thumbY():sz/2;
                scrollBar(my);return true;
            }
        }
        if(tab==KEYS){bindings.click(e,mx,my);return true;}
        if(my<CLIP_TOP||my>=CLIP_BOTTOM)return true;
        for(int i=0;i<cards.size();i++){
            Item t=cards.get(i);
            float x=cardX(i),y=cardY(i)-lift(motion.get(t));
            if(!inside(mx,my,x,y,CW,CH))continue;
            var m=motion.get(t);
            float px=mx-x,py=my-y;
            if(left&&canStar(t)&&inside(px,py,starX(t)-13,22,26,26)){
                star(t);
            }else if(right){
                restore(t);
                m.pressedAt=System.nanoTime();
            }else if(catalog.entries.containsKey(t)){
                launch(t);
            }else if(t.swatches()){
                int selected=swatchAt(px,py);
                if(selected>=0){
                    apply(t,Appearance.hues[selected],false);
                    m.pressedAt=System.nanoTime();
                }
            }else if(segmented(t)){
                if(py>=60){change(t,px<CW/2f?-1:1);m.pressedAt=System.nanoTime();}
            }else if(t.slider()){
                if(py>=60){
                    if(px<54||px>CW-54){
                        change(t,px<54?-1:1);m.pressedAt=System.nanoTime();
                    }else{
                        sliding=t;slideStart=x+RAIL;goalScroll=scroll;
                        move(mx);
                    }
                }
            }else if(read(t) instanceof Boolean){
                change(t,0);m.pressedAt=System.nanoTime();
            }else showMenu(t,i);
            return true;
        }
        return true;
    }
    void move(float mx){
        draft=sliding.lo+Math.round(clamp((mx-slideStart)/(RAIL_END-RAIL))*(sliding.hi()-sliding.lo));
    }
    private void scrollBar(float my){
        scroll=goalScroll=clamp((my-TRACK_Y-dragOffset)/(TRACK_HEIGHT-thumbHeight()))*limit;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(closing||e.button()!=MOUSE_BUTTON_LEFT)return false;
        if(sliding!=null){move(localX(e.x()));return true;}
        if(dragScroll){scrollBar(localY(e.y()));return true;}
        if(dragText){
            search.moveCursorTo(indexAt(localX(e.x())),true);
            search.setHighlightPos(caretAnchor);
            return true;
        }
        return false;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(e.button()!=MOUSE_BUTTON_LEFT)return false;
        if(peekMouse){peekMouse=false;return true;}
        dragText=dragScroll=false;
        if(sliding!=null){
            move(localX(e.x()));
            apply(sliding,draft,false);sliding=null;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(closing||recording!=null||bindings.capturing()||confirm||dragScroll||sliding!=null||peeking())return true;
        if(menuOpen){
            menuChoice=Math.clamp(menuChoice-(int)Math.signum(dy),0,4);
            menuOver=-1;menuKeys=true;return true;
        }
        if(inside(localX(x),localY(y),230,CLIP_TOP,766,CLIP_BOTTOM-CLIP_TOP)){
            if(tab==KEYS)bindings.clearFocus();
            goalScroll=Math.clamp(goalScroll-(float)dy*(tab==KEYS?BindingList.ROW*3:86),0,limit);
            focus=-1;return true;
        }
        return false;
    }
    private void keyFocus(int target){
        if(cards.isEmpty()){focusSearch();return;}
        blurSearch();
        focus=Math.floorMod(target,cards.size());
        float y=(focus/2)*STEP_Y;
        if(y<goalScroll)goalScroll=y;
        else if(y>goalScroll+2*STEP_Y)goalScroll=y-2*STEP_Y;
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(closing)return true;
        slashShortcut=false;
        int k=e.key();
        if(tab==KEYS&&bindings.capturing())return bindings.press(e);
        if(recording!=null){
            if(k==KEY_ESCAPE)recording=null;
            else if(Chords.modifier(k))pendingModifier=k;
            else bind(recording,k==KEY_DELETE?UNKNOWN:InputConstants.getKey(e),e.modifiers());
            return true;
        }
        if(peeking()){
            if(k==KEY_ESCAPE)peekMouse=peekKey=false;
            return true;
        }
        if(sliding!=null||dragScroll){
            if(k==KEY_ESCAPE){sliding=null;dragScroll=false;}
            return true;
        }
        boolean enter=k==KEY_RETURN||k==KEY_NUMPADENTER;
        if(confirm){
            if(k==KEY_ESCAPE)confirm=false;
            else if(k==KEY_RIGHT||k==KEY_LEFT||k==KEY_TAB)resetSelected=k==KEY_TAB?!resetSelected:k==KEY_RIGHT;
            else if(enter||k==KEY_SPACE){if(resetSelected)resetAll();else confirm=false;}
            return true;
        }
        if(menuOpen){
            if(k==KEY_ESCAPE)menuOpen=false;
            else if(enter||k==KEY_SPACE)choose(menuChoice);
            else if(k==KEY_UP||k==KEY_DOWN){menuKeys=true;menuChoice=Math.floorMod(menuChoice+(k==KEY_UP?-1:1),5);}
            return true;
        }
        if(k==KEY_ESCAPE){
            if(search.isFocused()||!query.isEmpty()){
                search.setValue("");blurSearch();return true;
            }
            if(primePage()&&!(parent instanceof net.minecraft.client.gui.screens.options.VideoSettingsScreen))select(HOME);
            else onClose();
            return true;
        }
        if(HyperionClient.open.matches(e)&&!search.isFocused()){onClose();return true;}
        if(k==KEY_P&&!search.isFocused()&&!e.hasControlDown()&&!e.hasAltDown()){
            peekKey=true;return true;
        }
        if(k==KEY_O&&e.hasControlDown()&&lyricsAction()){openLyrics();return true;}
        if((k==KEY_F&&e.hasControlDown())||(k==KEY_SLASH&&!search.isFocused())){
            slashShortcut=k==KEY_SLASH;
            focusSearch();search.moveCursorToEnd(false);search.setHighlightPos(0);return true;
        }
        if(tab==KEYS&&bindings.press(e))return true;
        if(k==KEY_TAB){
            if(e.hasControlDown())select(navigation()[Math.floorMod(navIndex()+(e.hasShiftDown()?-1:1),navigation().length)]);
            else keyFocus(focus<0?(e.hasShiftDown()?cards.size()-1:0):focus+(e.hasShiftDown()?-1:1));
            return true;
        }
        if(search.isFocused()){
            if(enter||k==KEY_DOWN){keyFocus(0);return true;}
            return search.keyPressed(e);
        }
        if(emptyFavorites()&&enter){select(HUD);return true;}
        if(k==KEY_PAGEUP||k==KEY_PAGEDOWN){
            select(navigation()[Math.floorMod(navIndex()+(k==KEY_PAGEUP?-1:1),navigation().length)]);return true;
        }
        if(!cards.isEmpty()){
            if(k==KEY_UP||k==KEY_DOWN){keyFocus(focus<0?0:focus+(k==KEY_UP?-2:2));return true;}
            if(focus>=0&&focus<cards.size()){
                Item item=cards.get(focus);
                if(k==KEY_F){star(item);return true;}
                if(k==KEY_LEFT||k==KEY_RIGHT){change(item,(k==KEY_LEFT?-1:1)*(e.hasShiftDown()&&item.slider()?10:1));return true;}
                if(k==KEY_BACKSPACE){restore(item);return true;}
                if(enter||k==KEY_SPACE){
                    if(catalog.entries.containsKey(item))launch(item);
                    else if(item.swatches())change(item,e.hasShiftDown()?-1:1);
                    else if(read(item) instanceof Enum<?>)showMenu(item,focus);
                    else change(item,item.slider()?1:0);
                    return true;
                }
            }
        }
        return false;
    }
    @Override public boolean keyReleased(KeyEvent e){
        if(recording!=null&&e.key()==pendingModifier){bind(recording,InputConstants.getKey(e));return true;}
        if(e.key()==KEY_SLASH)slashShortcut=false;
        if(tab==KEYS&&bindings.release(e))return true;
        if(peekKey&&e.key()==KEY_P){peekKey=false;return true;}
        return super.keyReleased(e);
    }
    @Override public void onClose(){
        if(closing)return;
        if(sliding!=null){apply(sliding,draft,false);sliding=null;}
        blurSearch();closing=true;closingAt=System.nanoTime();
        if(!animations()&&minecraft.gui.screen()==this)minecraft.gui.setScreen(parent);
    }
    @Override public void tick(){
        super.tick();
        if(!minecraft.isWindowActive())peekMouse=peekKey=false;
        if(closing&&ms(System.nanoTime(),closingAt)>=155&&minecraft.gui.screen()==this)
            minecraft.gui.setScreen(parent);
    }
}
