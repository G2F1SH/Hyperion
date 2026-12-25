package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.options.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.input.*;
import java.util.*;
import java.nio.file.Files;
import static com.mojang.blaze3d.platform.InputConstants.*;
public class NovaCheck implements ClientModInitializer {
    int tick;
    Minecraft mc;
    OptionsScreen opts;
    VideoSettingsScreen video;
    PanelScreen panel;
    boolean reload;
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("CHECK "+s);}
    MouseButtonEvent event(float x,float y,int button){return new MouseButtonEvent(panel.screenX(x),panel.screenY(y),new MouseButtonInfo(button,0));}
    void click(float x,float y){var e=event(x,y,1);panel.mouseClicked(e,false);panel.mouseReleased(e);}
    void right(float x,float y){var e=event(x,y,3);panel.mouseClicked(e,false);panel.mouseReleased(e);}
    void key(int key){panel.keyPressed(new KeyEvent(key,0,0));}
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->System.out.println(msg.getString()));}
    void nav(int i){click(85,i==0?172:121+51*(i+1));check(panel.tab==(i==0?10:i),"tab "+i);}
    void search(String s){
        click(785,45);
        panel.search.setValue("");
        s.codePoints().forEach(cp->panel.charTyped(new CharacterEvent(cp)));
        check(panel.query.equals(s),"search "+s);
    }
    void open(){
        opts=new OptionsScreen(mc.gui.screen(),mc.options);mc.gui.setScreen(opts);
        var button=(Button)opts.children().stream().filter(o->o instanceof Button b && b.getMessage().getString().equals("Hyperion")).findFirst().orElseThrow();
        button.onPress(new KeyEvent(0,0,0));
        panel=(PanelScreen)mc.gui.screen();
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            if(!client.isGameLoadFinished()||client.gui.overlay()!=null)return;
            mc=client;
            try{
                switch(++tick){
                    case 12 -> {
                        mc.setLastInputType(InputType.KEYBOARD_TAB);
                        open();
                        check(!panel.search.isFocused(),"keyboard opens without unintended search");
                        check(panel.cfg.controls.size()==23,"settings 23 "+panel.width+"x"+panel.height+" guiScale="+mc.getWindow().getGuiScale());
                        check(panel.tab==12&&panel.cards.size()==6,"home");
                        check(panel.appearance.enabled("fps")&&panel.appearance.enabled("effects"),"defaults");
                        click(551,127);check(!panel.appearance.enabled("fps"),"toggle FPS");
                        right(554,131);check(panel.appearance.enabled("fps"),"restore FPS");
                        click(551,270);check(!panel.appearance.enabled("effects"),"hide effects");
                        click(551,270);check(panel.appearance.enabled("effects"),"enable effects");
                        click(87,172);click(537,46);check(panel.tab==8&&panel.cards.size()==5,"world settings");
                        click(398,130);check(panel.favorites.contains("coordinates"),"star coordinates");
                        check(!panel.appearance.enabled("coordinates"),"star leaves value unchanged");
                        check(new Appearance().favorites().contains("coordinates"),"star on disk");
                        click(398,130);check(!panel.favorites.contains("coordinates"),"unstar");
                        click(87,222);check(panel.tab==13,"survival");
                        click(549,274);check(!panel.appearance.enabled("gear_warn"),"alerts toggle");
                        click(280,567);check(panel.confirm,"reset confirm");
                        click(620,362);check(panel.appearance.enabled("gear_warn"),"reset alerts");
                        search("buff");check(panel.cards.size()==1&&panel.cards.getFirst().key().equals("effects"),"buff");
                        key(KEY_ESCAPE);
                        click(76,426);check(panel.tab==7,"mods");System.out.println(panel.cards);
                        click(282,135);check(panel.tab==10,"prime menu");
                        reload=Files.exists(mc.gameDirectory.toPath().resolve("reload.flag"));
                        if(reload){
                            check(panel.cfg.get("bloom").equals(false),"reload bloom");
                            check(panel.cfg.get("exposure_ev").equals(1),"reload exposure");
                            check(((Enum<?>)panel.cfg.get("dlss_mode")).name().equals("ULTRA_PERFORMANCE"),"reload dlss");
                            click(286,567);
                            check(panel.confirm && panel.cfg.get("bloom").equals(false),"confirm only");
                            click(615,359);
                            check(panel.cfg.defaults.entrySet().stream().allMatch(k->k.getValue().equals(panel.cfg.get(k.getKey()))),"reset all");
                        }
                    }
                    case 24 -> {shot("panel");check(panel.open>.99f,"animation settled");
                        check(panel.scale>0&&panel.originX>0&&panel.originY>0,"inside window");
                        check(panel.cfg.controls.keySet().equals(new java.util.LinkedHashSet<>(PanelScreen.items.stream().map(PanelScreen.Item::key).toList())),"all keys match");}
                    case 26 -> click(910,327);
                    case 34 -> {shot("menu");check(panel.menuT>.95f,"dropdown animation");click(panel.menuX+75,panel.menuY+171);
                        check(((Enum<?>)panel.cfg.get("dlss_mode")).name().equals("ULTRA_PERFORMANCE"),"dlss select");}
                    case 39 -> nav(1);
                    case 47 -> {shot("rays");nav(2);}
                    case 56 -> {shot("perf");nav(3);}
                    case 65 -> {shot("env");nav(4);}
                    case 74 -> {shot("color");nav(5);}
                    case 83 -> {shot("still");nav(0);}
                    case 90 -> {click(890,184);check(panel.cfg.get("mode").equals(true),"offline segment");click(670,184);check(panel.cfg.get("mode").equals(false),"live segment");}
                    case 94 -> search("曝光");
                    case 102 -> {
                        shot("search");check(panel.cards.size()==1,"hit count");
                        var drag=event(540,184,1);
                        panel.mouseClicked(event(310,184,1),false);
                        panel.mouseDragged(drag,220,0);check(panel.draft==80,"drag maximum");
                        check(panel.cfg.get("exposure_ev").equals(0),"change on release only");
                        panel.mouseReleased(drag);
                        check(panel.cfg.get("exposure_ev").equals(80),"full EV");
                        right(439,166);check(panel.cfg.get("exposure_ev").equals(0),"right click reset");
                        click(566,185);check(panel.cfg.get("exposure_ev").equals(1),"exposure step");
                        search("泛光");click(544,132);
                        check(panel.cfg.get("bloom").equals(false),"toggle");
                        var f=Files.readString(mc.gameDirectory.toPath().resolve("config/prime-pt.properties"));
                        check(f.contains("bloom=off")&&f.contains("exposure_ev=0.05"),"save config");
                    }
                    case 110 -> {shot("bloom");search("_");check(panel.limit>0,"scrolling list");
                        panel.mouseScrolled(panel.screenX(450),panel.screenY(202),0,-5);}
                    case 116 -> {shot("scroll");check(panel.scroll>0,"inertia");
                        var end=event(983,514,1);
                        panel.mouseClicked(event(983,120,1),false);panel.mouseDragged(end,0,390);panel.mouseReleased(end);
                        check(Math.abs(panel.scroll-panel.limit)<.1f,"scrollbar drag");
                        click(892,46);check(panel.query.isEmpty(),"clear query");search("no_results_zzz");}
                    case 124 -> {shot("empty");key(KEY_ESCAPE);check(panel.query.isEmpty(),"esc search");click(275,561);check(panel.confirm,"reset confirmation");}
                    case 131 -> {shot("dialog");click(520,360);check(!panel.confirm&&panel.cfg.get("bloom").equals(false),"cancel safe");}
                    case 139 -> {click(913,565);check(mc.gui.screen()==panel&&panel.closing,"animated close");}
                    case 148 -> {
                        check(mc.gui.screen()==opts,"return");
                        panel.appearance.set("game_text",true);
                        video=new VideoSettingsScreen(opts,mc,mc.options);mc.gui.setScreen(video);
                    }
                    case 154 -> {
                        var list=(OptionsList)video.children().stream().filter(o->o instanceof OptionsList).findFirst().orElseThrow();
                        check(list.findOption(panel.cfg.controls.get("path_tracing"))==null,"compact");
                        check(list.findOption(mc.options.entityShadows())!=null,"retained vanilla shadows");
                        shot("video");
                        ((Button)((ContainerEventHandler)((List<?>)list.children()).getFirst()).children().getFirst()).onPress(new KeyEvent(0,0,0));
                        panel=(PanelScreen)mc.gui.screen();
                        check(panel.cfg.get("bloom").equals(false),"retained");
                    }
                    case 164 -> {
                        key(KEY_SLASH);check(panel.search.isFocused(),"shortcut search");key(KEY_ESCAPE);
                        key(KEY_TAB);key(KEY_TAB);key(KEY_TAB);key(KEY_TAB);key(KEY_RETURN);
                        check(panel.menuOpen,"keyboard opens list");key(KEY_UP);key(KEY_RETURN);
                        check(((Enum<?>)panel.cfg.get("dlss_mode")).name().equals("PERFORMANCE"),"keyboard choice");
                        key(KEY_RETURN);key(KEY_DOWN);key(KEY_RETURN);
                        click(280,560);key(KEY_RETURN);check(!panel.confirm&&panel.cfg.get("bloom").equals(false),"keyboard default cancel");
                        nav(1);nav(5);nav(3);
                    }
                    case 173 -> {
                        check(panel.navPos==4&&panel.outgoing.isEmpty(),"rapid switch settles");
                        search("dlss_mode");panel.resize(panel.width,panel.height);
                        check(panel.cards.size()==1&&panel.search.getValue().equals("dlss_mode"),"resize keeps query");
                        key(KEY_ESCAPE);nav(0);mc.reloadResourcePacks();
                    }
                    case 199 -> {check(mc.gui.screen()==panel,"resource reload");shot("reload");key(KEY_ESCAPE);}
                    case 209 -> {check(mc.gui.screen()==video,"return video");System.out.println("PANEL_TEST_OK");}
                    case 212 -> mc.stop();
                }
            }catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}
        });
    }
}
