package dev.hyperion.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.options.controls.*;
import net.minecraft.client.input.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
public final class NovaScroll implements ClientModInitializer {
    Minecraft mc; PanelScreen p; int tick; AbstractScrollArea area; double step; boolean moved;
    void check(boolean test,String label){if(!test)throw new AssertionError(label);System.out.println("CHECK "+label);}
    void shot(String file){Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void frame(){
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 16->{
                check(mc.options.guiScale().get()==2,"original scale");
                HyperionClient.preferences.extraValue("favorites","fps,gui_scale");
                check(!HyperionClient.preferences.favorites().contains("gui_scale"),"removed scale favorite");
                p=new PanelScreen(mc.gui.screen(),null,mc,false);
                mc.gui.setScreen(p);p.select(PanelScreen.APPEARANCE);p.section(3);
            }
            case 26->{
                shot("layout");
                check(p.cards.size()==4&&p.allItems.stream().noneMatch(x->x.key().equals("gui_scale")),"layout without scale slider");
                for(int[] xy:new int[][]{{280,560},{610,365}}){
                    var click=new MouseButtonEvent(p.screenX(xy[0]),p.screenY(xy[1]),new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
                    p.mouseClicked(click,false);p.mouseReleased(click);
                }
            }
            case 36->{
                check(mc.getWindow().getGuiScale()==2&&mc.options.guiScale().get()==2,"layout reset leaves GUI scale unchanged");
                var screen=new KeyBindsScreen(p,mc.options);mc.gui.setScreen(screen);
                area=(AbstractScrollArea)screen.children().stream().filter(w->w instanceof AbstractScrollArea).findFirst().orElseThrow();
                area.setScrollAmount(0);
                p.appearance.set("smooth_scroll",false);
                area.mouseScrolled(0,0,0,-1);
                step=area.scrollAmount();check(step>0,"plain scroll "+step);
                area.setScrollAmount(0);
                p.appearance.set("smooth_scroll",true);
                area.mouseScrolled(0,0,0,-1);area.mouseScrolled(0,0,0,-1);
                check(area.scrollAmount()==0,"queued scroll");
            }
            case 37,38,39->{if(area.scrollAmount()>0&&area.scrollAmount()<2*step)moved=true;}
            case 45->{
                check(moved&&area.scrollAmount()==2*step,"smooth accumulation "+area.scrollAmount());
                area.mouseScrolled(0,0,0,1);
            }
            case 52->{
                check(area.scrollAmount()==step,"reverse");area.mouseScrolled(0,0,0,-1);area.setScrollAmount(125);
            }
            case 62->{
                check(area.scrollAmount()==125,"direct position");area.mouseScrolled(0,0,0,-1000);
            }
            case 72->{check(area.scrollAmount()==area.maxScrollAmount(),"bottom clamp");shot("bottom");}
            case 78->{System.out.println("HYPERION_SCROLL_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{frame();}catch(Throwable ex){ex.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});}
}
