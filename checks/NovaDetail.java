package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import java.nio.file.Path;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Detail.*;

public class NovaDetail implements ClientModInitializer {
    Minecraft mc;int tick;
    PanelScreen parent;DetailScreen page;
    void check(boolean ok,String what){if(!ok)throw new AssertionError(what);System.out.println("CHECK "+what);}
    void shot(String file){Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void click(float x,float y){
        var evt=new MouseButtonEvent(page.ox+x*page.k,page.oy+y*page.k,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        page.mouseClicked(evt,false);page.mouseReleased(evt);
    }
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 19->{
                parent=new PanelScreen(mc.gui.screen(),null,mc,false);mc.gui.setScreen(parent);
                parent.select(PanelScreen.APPEARANCE);parent.section(1);
                check(parent.cards.size()==5,"font group");
            }
            case 31->{
                shot("group");parent.search.setValue("圆角半径");check(parent.cards.size()==1,"tip search");
                var item=parent.cards.getFirst();
                parent.catalog.entries.get(item).action().open(parent);
                page=(DetailScreen)mc.gui.screen();
            }
            case 41->{shot("tips");click(586,179);check(CORNER.get()>=10,"radius slider");click(105,178);}
            case 51->{shot("colors");click(576,121);check(TIP_TOP.get()!=TIP_TOP.initial,"choose color");click(765,566);}
            case 56->{
                check(mc.gui.screen()==parent&&CORNER.get()==CORNER.initial&&TIP_TOP.get()==TIP_TOP.initial,"cancel restores");
                parent.search.setValue("TTF");check(parent.cards.size()==1,"font search");
                mc.gui.setScreen(page=new DetailScreen(parent,false));
            }
            case 67->{
                shot("type");page.onFilesDrop(List.of(Path.of("C:/Windows/Fonts/arial.ttf")));
                check(FontLibrary.current()!=null,"font load");
            }
            case 79->{
                shot("custom");page.onClose();check(FontLibrary.current()==null,"font rollback");
                mc.gui.setScreen(page=new DetailScreen(parent,false));click(115,180);
            }
            case 93->{
                shot("render");click(118,126);click(652,295);check(!GRID.on(),"toggle");
                page.keyPressed(new KeyEvent(KEY_RETURN,0,0));
            }
            case 100->{
                check(mc.gui.screen()==parent&&"0".equals(new Appearance().extra("detail.grid","")),"save and reload");
                System.out.println("HYPERION_DETAIL_OK");mc.stop();
            }
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}});}
}
