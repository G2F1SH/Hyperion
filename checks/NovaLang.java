package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import java.util.*;
import static dev.hyperion.client.PanelScreen.*;

public class NovaLang implements ClientModInitializer {
    String[] codes={"zh_cn","fr_fr","ru_ru","en_gb","en_us","zh_cn"};
    String[] titles={"我的收藏","Favoris","Избранное","Favourites","Favorites","我的收藏"};
    String[] queries={"耐久数字","transparence","прозрачность","accent colour","accent color","耐久数字"};
    int n,i;
    Minecraft mc;
    PanelScreen p;
    java.util.concurrent.CompletableFuture<?> reload;
    void require(boolean ok,String name){if(!ok)throw new AssertionError(codes[i]+" "+name);}
    void shot(String file){Screenshot.grab(mc.gameDirectory,codes[i]+"-"+file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void step(){
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null||reload!=null&&!reload.isDone())return;
        if(reload!=null){reload.join();reload=null;}
        switch(++n){
            case 17->{
                require(!UiLang.tr("nav.color").startsWith("nav."),"color key");
                if(i==3)require(UiLang.tr("nav.color").equals("Colour"),"British spelling");
                if(i==4)require(UiLang.tr("nav.color").equals("Color"),"US spelling");
                require(tabTitle(SAVED).equals(titles[i]),tabTitle(SAVED)+" expected "+titles[i]);
                p=new PanelScreen(mc.gui.screen(),PrimePtConfig.discover(mc.options),mc,false);
                mc.gui.setScreen(p);
                for(Item a:p.allItems){
                    for(String v:List.of(a.name(),a.hint())){
                        require(!v.startsWith("option.")&&!v.startsWith("@")&&!v.isBlank(),"missing label "+v);
                        if(!codes[i].equals("zh_cn"))require(!v.matches(".*\\p{IsHan}.*"),v);
                    }
                }
                require(!Component.translatable("key.hyperion.open").getString().startsWith("key."),"raw hotkey");
                System.out.println("CHECK "+codes[i]+" "+titles[i]+" "+p.allItems.size()+" settings "+HomeMenu.label("edit"));
            }
            case 30->{shot("saved");p.select(APPEARANCE);}
            case 41->{shot("style");p.section(3);}
            case 52->{shot("layout");p.select(SURVIVAL);}
            case 63->{shot("gear");p.confirm=true;}
            case 72->{shot("confirm");p.confirm=false;p.select(KEYS);}
            case 84->{
                shot("keys");require(p.bindings.visible.size()==mc.options.keyMappings.length,"bindings");
                p.search.setValue(UiLang.tr("bind.wheel"));require(p.bindings.visible.stream().anyMatch(r->r.key==HyperionClient.wheel),"wheel query");
                p.search.setValue("JEI Ctrl+F");
                require(p.bindings.visible.stream().anyMatch(r->r.key.getName().equals("key.jei.focusSearch")),"localized JEI chord");
                p.search.setValue("JEI CTRL + F");
                require(p.bindings.visible.stream().anyMatch(r->r.key.getName().equals("key.jei.focusSearch")),"spaced JEI chord");
                p.search.setValue("");p.select(HUD);
                for(String term:List.of("耐久数字","Durability digits",queries[i])){
                    p.search.setValue(term);require(!p.cards.isEmpty(),"query "+term);
                }
                if(i==1){p.search.setValue("deFilement");require(p.cards.stream().anyMatch(a->a.key().equals("smooth_scroll")),"accent folding");}
                if(i==2){p.search.setValue("игровое время");require(p.cards.stream().anyMatch(a->a.key().equals("clock")),"Cyrillic");}
            }
            case 96->{shot("search");p.search.setValue("");if(p.cfg!=null){p.select(PRIME);require(p.cfg.controls.size()==23,"Prime PT count");}}
            case 106->{if(p.cfg!=null)shot("prime");mc.gui.setScreen(new LayoutScreen(p,HyperionClient.hud,true));}
            case 115->{shot("home");mc.gui.setScreen(p);p.search.setValue(UiLang.tr("detail.corner"));
                require(p.cards.stream().anyMatch(a->a.key().equals("tip_edit")),"translated advanced search");
                mc.gui.setScreen(new DetailScreen(p,true));}
            case 125->{shot("tips");mc.gui.setScreen(new DetailScreen(p,false));}
            case 135->{
                shot("font");
                mc.gui.setScreen(p);p.select(SAVED);p.search.setValue("");
                p.appearance.set("modern_text",false);
            }
            case 147->{
                require(!ModernText.active(),"static preview");
                shot("static");p.appearance.set("modern_text",true);mc.gui.setScreen(p.parent);
            }
            case 150->{
                if(++i==codes.length){System.out.println("HYPERION_LANG_OK");mc.stop();return;}
                String code=codes[i];
                mc.getLanguageManager().setSelected(code);
                mc.options.languageCode=code;
                reload=mc.reloadResourcePacks();
                n=0;
            }
        }
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}});
    }
}
