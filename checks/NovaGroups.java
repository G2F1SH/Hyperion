package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import java.nio.file.*;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.PanelScreen.*;

public final class NovaGroups implements ClientModInitializer {
    PanelScreen p;
    Minecraft mc;
    int tick;
    final Set<String> seen=new LinkedHashSet<>();
    void check(boolean result,String name){
        if(!result)throw new AssertionError(name);
        System.out.println("CHECK "+name);
    }
    void click(float x,float y){
        var evt=new MouseButtonEvent(p.screenX(x),p.screenY(y),new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        p.mouseClicked(evt,false);p.mouseReleased(evt);
    }
    void aim(float x,float y){
        var win=mc.getWindow();
        mc.mouseHandler.onMove(win.handle(),p.screenX(x)*win.getScreenWidth()/win.getGuiScaledWidth(),
            p.screenY(y)*win.getScreenHeight()/win.getGuiScaledHeight(),0,0);
    }
    void page(int id,int part){
        p.select(id);p.section(part);
        check(p.tab==id&&!p.cards.isEmpty()&&p.limit==0,"one screen "+id+"/"+part);
        for(var t:p.cards)if(t.ui()&&!p.catalog.entries.containsKey(t)){
            if(!seen.add(t.key())||p.read(t)==null||icon(t)==null)throw new AssertionError("duplicate or missing "+t.key());
        }
    }
    void shot(String file){
        Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});
    }
    void migrations()throws Exception{
        Path path=mc.gameDirectory.toPath().resolve("migration.properties");
        Files.writeString(path,"favorites=minimap,clock,aim_dot,music,crosshair,boom\nplace.minimap=0,0,200\nplace.fps=0.2,0.3,105\nmap_size=145\ncustomField=keep\ncrosshair=true\nhud_scale=86\n");
        var test=new Appearance(path);
        check(List.copyOf(test.favorites()).equals(List.of("clock","music","boom")),"filter removed keys only");
        test.set("clock",true);test.save();
        var again=new Appearance(path);
        check(again.percent("hud_scale")==86&&new HudLayout(again).percent("fps")==105
            &&again.extra("customField","").equals("keep")&&!Files.readString(path).contains("minimap")
            &&!Files.readString(path).contains("crosshair")&&!Files.readString(path).contains("map_size"),"preference migration");
        test.extraValue("favorites","crosshair,minimap,aim_width");
        check(test.favorites().isEmpty(),"retired favorites only");
        test.extraValue("favorites","menu_text,clock,game_text");
        check(List.copyOf(test.favorites()).equals(List.of("game_text","clock")),"menu favorite upgraded");
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
            try{step(++tick);}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}
        });
    }
    void step(int n)throws Exception{
        switch(n){
            case 14->{
                migrations();
                p=new PanelScreen(mc.gui.screen(),PrimePtConfig.discover(mc.options),mc,false);
                mc.gui.setScreen(p);
                check(p.tab==SAVED&&p.cards.size()==6,"favorites landing");
                check(p.favoriteItems().equals(new WheelScreen(mc).items),"wheel mirrors favorites");
            }
            case 16->aim(412,308);
            case 21->{shot("left");aim(780,308);}
            case 26->{shot("right");aim(510,46);}
            case 34->{shot("favorites");page(HUD,0);}
            case 35->{shot("basics");page(HUD,1);}
            case 44->{shot("world");page(HUD,2);}
            case 53->{shot("style");page(SURVIVAL,0);}
            case 62->{shot("gear");page(SURVIVAL,1);}
            case 71->{shot("effects");page(MUSIC,0);}
            case 80->{shot("music");page(APPEARANCE,0);}
            case 89->{shot("appearance");page(APPEARANCE,1);}
            case 92->page(APPEARANCE,2);
            case 94->{check(p.cards.size()==2,"map settings");shot("maps");page(APPEARANCE,3);check(p.cards.size()==4,"layout settings");}
            case 96->p.section(1);
            case 98->{
                shot("text");
                check(!seen.contains("gui_scale"),"GUI scale remains vanilla");
                check(seen.equals(Appearance.defaults.keySet()),"all "+seen.size()+" settings appear once");
                check(p.cards.size()==5&&p.cards.stream().anyMatch(i->i.key().equals("game_text")),"global font setting");
                p.appearance.set("motion",false);p.appearance.set("game_text",false);p.appearance.set("mini_style",false);
                click(280,560);
                check(p.confirm,"confirm reset");
            }
            case 104->{
                shot("reset");click(610,365);
                check(p.appearance.enabled("game_text")&&!p.appearance.enabled("motion")&&!p.appearance.enabled("mini_style"),"reset just one subpage");
                p.appearance.set("mini_style",true);
                p.appearance.set("motion",true);p.appearance.save();
                p.select(KEYS);
                check(p.bindings.visible.size()==mc.options.keyMappings.length,"all registered shortcuts");
            }
            case 115->{shot("bindings");click(612,44);check(p.bindings.visible.size()>=2&&p.bindings.visible.stream().allMatch(r->r.key.isUnbound()),"unbound shortcuts");}
            case 126->{
                shot("other");p.select(HUD);
                for(String title:List.of("准星","aim_gap","crosshair","map_radius")){
                    p.search.setValue(title);check(p.cards.isEmpty(),"not searchable "+title);
                }
                p.search.setValue("物品耐久");
                check(p.cards.size()==1&&p.cards.getFirst().key().equals("durability"),"old alias");
                p.search.setValue("命令");
                check(p.cards.size()==1&&p.cards.getFirst().key().equals("game_text"),"commands text");
                p.search.setValue("耐久数字");
                check(p.cards.size()==1&&p.cards.getFirst().key().equals("slot_numbers"),"durability numbers");
                p.search.setValue("药效");
                p.keyPressed(new KeyEvent(KEY_TAB,0,0));
            }
            case 136->{
                shot("search");
                p.search.setValue("");p.select(SAVED);
                p.favorites.clear();p.appearance.favorites(List.of());p.appearance.save();
                mc.gui.setScreen(p=new PanelScreen(p.parent,null,mc,false));
                check(p.cards.isEmpty(),"cleared favorites stay empty");
            }
            case 147->{
                shot("empty");click(610,371);check(p.tab==HUD,"empty state action");
                p.wheelAction(Tools.find("effect_limit"));
                check(p.tab==SURVIVAL&&p.cards.get(p.focus).key().equals("effect_limit"),"wheel opens right subsection");
            }
            case 158->{shot("focus");System.out.println("HYPERION_GROUPS_OK");mc.stop();}
        }
    }
}
