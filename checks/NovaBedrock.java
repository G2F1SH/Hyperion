package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
public final class NovaBedrock implements ClientModInitializer {
    int tick;Minecraft mc;PanelScreen p;
    void check(boolean v){if(!v)throw new AssertionError();}
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void toggle(){
        int i=p.cards.indexOf(p.cards.stream().filter(a->a.key().equals("bedrock")).findFirst().orElseThrow());
        var e=new MouseButtonEvent(p.screenX(PanelScreen.GRID_X+i%2*370+309),p.screenY(95+i/2*143+35),new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        p.mouseClicked(e,false);p.mouseReleased(e);
    }
    void step(){
        switch(++tick){
            case 18->{p=new PanelScreen(mc.gui.screen(),null,mc,false);mc.gui.setScreen(p);p.select(PanelScreen.APPEARANCE);p.section(3);}
            case 32->{shot("layout");toggle();}
            case 43->{check(p.style.bedrock&&p.style.glass==0);shot("bedrock");p.select(PanelScreen.SURVIVAL);}
            case 55->{shot("gear");p.section(1);}
            case 68->{shot("effects");p.select(PanelScreen.APPEARANCE);p.section(3);}
            case 79->{toggle();}
            case 95->{check(!p.style.bedrock&&p.style.glass>.95f);shot("glass");}
            case 104->{System.out.println("HYPERION_BEDROCK_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;try{step();}catch(Throwable ex){ex.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});}
}
