package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.*;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Detail.*;

public class NovaFlow implements ClientModInitializer {
    Minecraft mc;
    DetailScreen ui;
    PanelScreen parent;
    int tick;
    static class Sample extends Screen {
        boolean huge;
        Sample(){super(Component.literal("border"));}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float dt){
            g.fill(0,0,width,height,0xff555252);
            List<ClientTooltipComponent> rows=new ArrayList<>();
            rows.add(new ClientTextTooltip(Component.translatable("item.minecraft.diamond_sword").withColor(0xffcc44).getVisualOrderText()));
            for(int i=0;i<(huge?64:1);i++)rows.add(new ClientTextTooltip(Component.translatable("enchantment.minecraft.sharpness").append(" V").getVisualOrderText()));
            g.tooltip(font,rows,width-1,height-1,(a,b,c,d,w,h)->new org.joml.Vector2i(huge?a-w:(a-w)/2,huge?b-h:(b-h)/2),null,true);
        }
    }
    Sample sample;
    void snap(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void check(boolean v,String s){if(!v)throw new AssertionError(s);System.out.println("CHECK "+s);}
    void click(float x,float y){
        var evt=new MouseButtonEvent(ui.ox+x*ui.k,ui.oy+y*ui.k,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        ui.mouseClicked(evt,false);ui.mouseReleased(evt);
    }
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 18->{
                mc.gui.setScreen(parent=new PanelScreen(mc.gui.screen(),null,mc,false));
                parent.select(PanelScreen.APPEARANCE);parent.search.setValue(UiLang.tr("detail.pad_x"));
                check(parent.cards.stream().anyMatch(c->c.key().equals("tip_edit")),"padding search");
                mc.gui.setScreen(ui=new DetailScreen(parent,true));
            }
            case 32->{
                snap("spacing");click(605,121);click(605,179);click(605,237);click(465,353);
                check(PAD_X.get()==20&&PAD_Y.get()==18&&MARGIN.get()==32&&PERIOD.get()==2,"max spacing");
                click(629,295);check(!FLOW.on(),"disable flow");click(629,295);
                ui.keyPressed(new KeyEvent(KEY_TAB,0,0));ui.keyPressed(new KeyEvent(KEY_TAB,0,MOD_SHIFT));
                click(465,121);check(PAD_X.get()==2,"reverse tab");click(605,121);
            }
            case 46->{
                snap("max");ui.save();
                PAD_X.set(2);Detail.load(new Appearance());
                check(PAD_X.get()==20&&FLOW.on()&&PERIOD.get()==2,"live settings persisted");
                mc.gui.setScreen(sample=new Sample());
            }
            case 56->snap("a");
            case 70->{snap("b");FLOW.set(0);}
            case 78->snap("still");
            case 91->{snap("still2");FLOW.set(1);HyperionClient.preferences.set("motion",false);}
            case 99->{snap("global");HyperionClient.preferences.set("motion",true);sample.huge=true;RTL.set(2);SPEED.set(70);}
            case 105->snap("huge");
            case 139->{snap("scroll");sample.huge=false;PAD_X.set(2);PAD_Y.set(2);MARGIN.set(0);CORNER.set(0);}
            case 149->{snap("small");mc.gui.setScreen(ui=new DetailScreen(parent,true));click(260,564);}
            case 156->{
                check(PAD_X.get()==6&&PAD_Y.get()==6,"reset page");
                ui.onClose();check(PAD_X.get()==2&&PAD_Y.get()==2,"cancel after reset");
                System.out.println("HYPERION_FLOW_OK");mc.stop();
            }
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable ex){ex.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});}
}
