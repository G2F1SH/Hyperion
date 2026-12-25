package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.*;
import net.minecraft.network.chat.*;
import java.util.*;
import static dev.hyperion.client.Detail.*;

public class NovaTips implements ClientModInitializer {
    Minecraft mc;int tick;
    static class Sample extends Screen {
        int mode=0;
        Sample(){super(Component.literal("tips"));}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float d){
            g.fill(0,0,width,height,0x5a303030);
            List<ClientTooltipComponent> lines=new ArrayList<>();
            lines.add(new ClientTextTooltip(Component.translatable("item.minecraft.diamond_sword").withColor(0x82f5ce).getVisualOrderText()));
            lines.add(new ClientTextTooltip(Component.translatable("enchantment.minecraft.sharpness").append(" V").withColor(0xb9b9b9).getVisualOrderText()));
            lines.add(new ClientTextTooltip(Component.literal("123 · Lorem ipsum dolor sit amet et consectetur adipiscing elit. 一个用于演示段落折行与边缘处理的示例，保留原有颜色和样式。").withColor(0xeee9e3).getVisualOrderText()));
            lines.add(new ClientTextTooltip(Component.literal("العربية  abc  עברית").getVisualOrderText()));
            if(mode==2)for(int i=1;i<=30;i++)lines.add(new ClientTextTooltip(Component.literal("Line "+i+" · "+UiLang.tr("detail.sample")).getVisualOrderText()));
            g.tooltip(font,lines,width/4,mode==2?height-10:height/3,DefaultTooltipPositioner.INSTANCE,null,true);
        }
    }
    Sample sample;
    void shot(String file){Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void step(){
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 20->{mc.gui.setScreen(sample=new Sample());TIP_WIDTH.set(172);}
            case 32->{shot("tip");RTL.set(2);CENTER.set(0);RARITY.set(0);CORNER.set(9);SHADOW.set(11);STRENGTH.set(70);}
            case 40->{shot("rtl");CENTER.set(1);RTL.set(0);SPEED.set(70);sample.mode=2;}
            case 45->shot("top");
            case 90->shot("middle");
            case 111->shot("bottom");
            case 149->shot("return");
            case 155->{System.out.println("HYPERION_TIPS_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();}});}
}
