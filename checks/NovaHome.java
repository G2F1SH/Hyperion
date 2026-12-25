package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.options.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class NovaHome implements ClientModInitializer {
    Minecraft mc;
    int tick;
    TitleScreen title;
    PanelScreen panel;
    LayoutScreen editor;
    final MouseButtonInfo primary=new MouseButtonInfo(MOUSE_BUTTON_LEFT,0);
    void shot(String s){Screenshot.grab(mc.gameDirectory,s+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void check(boolean ok,String s){if(!ok)throw new AssertionError(s);System.out.println("CHECK "+s);}
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 24->{
                title=(TitleScreen)mc.gui.screen();
                for(var w:title.children())if(w instanceof AbstractWidget widget)System.out.println("CHECK "+w.getClass()+" "+widget.getMessage().getString());
                panel=new PanelScreen(title,null,mc,false);
                mc.gui.setScreen(panel);panel.select(PanelScreen.APPEARANCE);panel.section(3);
            }
            case 35->{shot("layout");editor=new LayoutScreen(panel,HyperionClient.hud,true);mc.gui.setScreen(editor);}
            case 45->{
                shot("edit");
                check(editor.boxes.size()==HomeMenu.KEYS.size(),"menu boxes");
                var box=editor.boxes.stream().filter(b->b.key().equals("version")).findFirst().orElseThrow();
                editor.mouseClicked(new MouseButtonEvent(box.centerX()*editor.k,box.centerY()*editor.k,primary),false);
                var end=new MouseButtonEvent(editor.w*.6*editor.k,editor.h*.2*editor.k,primary);
                editor.mouseDragged(end,125,-68);editor.mouseReleased(end);
                check(editor.draft.pins.containsKey("version"),"drag");
                editor.keyPressed(new KeyEvent(KEY_DELETE,0,0));
                check(editor.draft.hidden.contains("version"),"hide");
                editor.keyPressed(new KeyEvent(KEY_Z,0,MOD_CONTROL));
                check(editor.draft.hidden.isEmpty(),"undo");
                editor.keyPressed(new KeyEvent(KEY_Z,0,MOD_CONTROL));
                editor.save();
            }
            case 56->{check(new Appearance().enabled("custom_home"),"menu persisted");mc.gui.setScreen(title);}
            case 75->{
                shot("title");
                var button=title.children().stream().filter(w->w instanceof AbstractWidget b&&b.getMessage().getString().equals(Component.translatable("menu.options").getString())).map(w->(AbstractWidget)w).findFirst().orElseThrow();
                check(button.getX()<title.width*.25f,"menu left");
                var event=new MouseButtonEvent(button.getX()+4,button.getY()+4,primary);
                title.mouseClicked(event,false);
                check(mc.gui.screen() instanceof OptionsScreen,"settings navigation");
                mc.gui.screen().onClose();
            }
            case 86->{check(mc.gui.screen()==title,"back to title");mc.gui.setScreen(panel);ModScreens.minimap().open(panel);}
            case 99->{shot("minimap");mc.gui.setScreen(panel);ModScreens.worldmap().open(panel);}
            case 113->{
                shot("worldmap");
                check(Component.translatable("gui.xaero_open_map").getString().equals("打开世界地图"),"Chinese world map");
                check(Component.translatable("gui.xaero_current_profile").getString().equals("当前配置"),"Chinese XaeroLib");
                mc.gui.setScreen(panel);panel.appearance.set("custom_home",false);panel.appearance.save();
                mc.gui.setScreen(title);
            }
            case 128->{shot("vanilla");System.out.println("HYPERION_HOME_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable ex){ex.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});}
}
