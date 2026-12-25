package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.concurrent.CompletableFuture;

public class NovaEdges implements ClientModInitializer {
    int tick;
    Minecraft mc;
    Screen title;
    CompletableFuture<Void> reload;
    void size(int n){mc.options.guiScale().set(n);mc.resizeGui();}
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    static class Chart extends Screen {
        Chart(){super(Component.literal("Glyph sampling"));}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
            g.fill(0,0,width,height,0xff707070);
            for(int i=0;i<8;i++){
                g.pose().pushMatrix();
                g.pose().translate(24f+.125f*i,12+26f*i+.125f*i);
                g.text(font,"多人游戏  单人游戏  选项  聊天  返回游戏   1/27  Hyperion 123",0,0,-1,true);
                g.text(font,"多人游戏  单人游戏  选项  聊天  返回游戏   1/27  Hyperion 123",0,12,-1,false);
                g.pose().popMatrix();
            }
        }
    }
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        Appearance a=HyperionClient.preferences;
        boolean modern=a.get("font_shadow")!=null;
        switch(++tick){
            case 10->{title=mc.gui.screen();size(4);}
            case 26->{shot("title4");size(3);}
            case 34->{shot("title3");size(2);}
            case 42->{shot("title2");size(1);}
            case 50->{shot("title1");size(4);mc.gui.setScreen(new Chart());}
            case 61->{shot("chart4");size(3);}
            case 69->{shot("chart3");size(2);}
            case 78->{shot("chart2");size(4);if(modern)a.set("font_shadow",false);}
            case 87->{shot("chart-off");mc.gui.setScreen(title);}
            case 105->{shot("title-off");if(modern)a.set("font_shadow",true);reload=mc.reloadResourcePacks();}
            case 123->{reload.join();mc.gui.setScreen(new Chart());}
            case 134->shot("reloaded");
            case 144->{System.out.println("HYPERION_EDGES_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(m->{
            mc=m;
            try{step();}catch(Throwable ex){System.out.println("TEST_FAIL");ex.printStackTrace();mc.stop();}
        });
    }
}
