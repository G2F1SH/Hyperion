package dev.hyperion.client;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.*;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import static dev.hyperion.client.Detail.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class NovaRim implements ClientModInitializer {
    Minecraft mc;
    int tick;
    PanelScreen parent;
    DetailScreen edit;
    Chart chart;
    static final class Chart extends Screen {
        boolean grid;
        Chart(){super(Component.literal("Hyperion"));}
        public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
            g.fill(0,0,width,height,0xff48464c);
            if(grid){
                int previous=STROKE.get(),r=CORNER.get();
                try{
                    for(int i=0;i<3;i++){
                        STROKE.set(new int[]{2,6,12}[i]);CORNER.set(new int[]{0,5,8}[i]);
                        int cx=(i+1)*width/4;
                        tip(g,cx);
                    }
                }finally{STROKE.set(previous);CORNER.set(r);}
            }else tip(g,width/2);
        }
        void tip(GuiGraphicsExtractor g,int cx){
            List<ClientTooltipComponent> list=new ArrayList<>();
            String[] lines={"金剑","锋利 IV","抢夺 III"," ","在主手时:"," 4 攻击伤害"," 1.6 攻击速度"};
            int[] colors={0x64eff9,0xc0c0c0,0xc0c0c0,0,0xbcbcbc,0x52de74,0x52de74};
            for(int i=0;i<lines.length;i++)list.add(new ClientTextTooltip(Component.literal(lines[i]).withColor(colors[i]).getVisualOrderText()));
            g.tooltip(font,list,0,0,(a,b,c,d,w,h)->new org.joml.Vector2i(cx-w/2,(b-h)/2),null,true);
        }
    }
    void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("RIM_CHECK "+name);}
    void snap(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void click(float x,float y){
        var b=new MouseButtonEvent(edit.ox+x*edit.k,edit.oy+y*edit.k,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        edit.mouseClicked(b,false);edit.mouseReleased(b);
    }
    void size(int scale){mc.options.guiScale().set(scale);mc.resizeGui();}
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        var a=HyperionClient.preferences;
        ++tick;
        switch(tick){
            case 13->{
                a.set("motion",false);a.set("glass",false);a.set("font_shadow",false);
                a.set("accent",Appearance.Hue.BLUE);
                TOOLTIPS.set(1);FLOW.set(1);PERIOD.set(2);CORNER.set(0);RARITY.set(0);
                EDGE_TOP.set(0x80c3ef);EDGE_BOTTOM.set(0xff93af);PAD_X.set(5);PAD_Y.set(4);MARGIN.set(3);
                TIP_TOP.set(0x212936);TIP_BOTTOM.set(0x17161b);SHADOW.set(5);STRENGTH.set(71);
                mc.gui.setScreen(parent=new PanelScreen(mc.gui.screen(),null,mc,false));
                parent.select(PanelScreen.APPEARANCE);parent.search.setValue("边框线宽");
                check(parent.cards.stream().anyMatch(i->i.key().equals("tip_edit")),"search by stroke width");
                mc.gui.setScreen(edit=new DetailScreen(parent,true));
            }
            case 22->{
                click(465,411);check(STROKE.get()==0,"slider minimum");
                click(604,411);check(STROKE.get()==16&&strokeWidth()==4,"slider maximum");
                edit.keyPressed(new KeyEvent(KEY_LEFT,0,0));check(strokeWidth()==3.75f,"quarter step");
                click(551.9f,411);check(strokeWidth()==2.5f,"slider preview");
            }
            case 31->{snap("settings");edit.save();STROKE.set(0);Detail.load(new Appearance());check(strokeWidth()==2.5f,"saved stroke");mc.gui.setScreen(edit=new DetailScreen(parent,true));}
            case 35->{click(260,564);check(strokeWidth()==1,"reset");edit.onClose();check(strokeWidth()==2.5f,"cancel");mc.gui.setScreen(chart=new Chart());}
            case 42->{snap("active1");}
            case 54->{snap("active2");FLOW.set(0);}
            case 58->snap("static1");
            case 68->{snap("static2");STROKE.set(0);}
            case 72->{snap("zero");STROKE.set(2);}
            case 76->{snap("thin");STROKE.set(4);}
            case 80->{snap("one");STROKE.set(8);}
            case 84->{snap("two");STROKE.set(16);}
            case 88->{snap("four");CORNER.set(1);}
            case 92->{snap("tight");CORNER.set(10);RARITY.set(1);FLOW.set(1);}
            case 99->snap("rarity1");
            case 111->{snap("rarity2");size(1);STROKE.set(1);CORNER.set(3);RARITY.set(0);}
            case 117->{snap("quarter1");size(2);STROKE.set(6);}
            case 123->{snap("scale2");size(3);chart.grid=true;}
            case 135->{snap("three");}
            case 189->{check(!a.enabled("motion")&&FLOW.on(),"independent flow");System.out.println("HYPERION_RIM_OK");mc.stop();}
        }
        if(tick>=140&&tick<184)snap(String.format(Locale.ROOT,"frame-%02d",tick-140));
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable e){e.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});
    }
}
