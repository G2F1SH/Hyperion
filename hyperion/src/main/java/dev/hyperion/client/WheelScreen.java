package dev.hyperion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.util.List;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Canvas.*;

final class WheelScreen extends Screen {
    final PanelScreen panel;
    final List<PanelScreen.Item> items;
    final int pages;
    private final float[] hot=new float[8];
    private final long start=System.nanoTime();
    private long last=start;
    private int page,hover=-1;
    private boolean finished;
    float scale;
    WheelScreen(Minecraft mc){
        super(Component.literal(UiLang.tr("bind.wheel")));
        panel=new PanelScreen(null,PrimePtConfig.discover(mc.options),mc,false);
        items=panel.favoriteItems();
        pages=Math.max(1,(items.size()+7)/8);
    }
    @Override protected void init(){
        scale=Math.min(Math.min(width,height)/512f,HudLayout.scale(minecraft)*1.2f);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0x5a000000);
    }
    private int count(){return Math.min(8,items.size()-page*8);}
    int index(double mx,double my){
        double x=(mx-width*.5)/scale,y=(my-height*.5)/scale;
        if(Math.hypot(x,y)<85||count()==0)return -1;
        double angle=Math.atan2(x,-y);
        return Math.floorMod((int)Math.round(angle*count()/(2*Math.PI)),count());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        ModernText.beginFrame();
        long now=System.nanoTime();
        boolean motion=panel.appearance.enabled("motion");
        float dt=Math.clamp((now-last)*1e-9f,0,.1f);last=now;
        float ease=motion?PanelScreen.bezier((now-start)/178_000_000f):1;
        var c=new Canvas(g,font);
        c.alpha=ease;
        c.translate(width/2f,height/2f);
        c.g.pose().scale(scale*(.91f+.09f*ease));
        int accent=panel.appearance.hue().rgb;
        hover=index(mx,my);
        c.icon("wheelRing",0,0,311,WHITE,.32f);
        c.icon("wheelCore",0,0,176,WHITE);
        var selected=hover>=0?items.get(page*8+hover):null;
        c.icon(selected==null?"wheel":PanelScreen.icon(selected),0,-24,27,accent);
        String title=selected!=null?selected.name():UiLang.tr(items.isEmpty()?"panel.empty":"bind.wheel");
        c.centered(title,0,8,16,true,BODY,134);
        c.centered(pages>1?(page+1)+" / "+pages:selected==null?"Hyperion":panel.actionLabel(selected),0,34,13,true,SUB,116);
        for(int i=0;i<count();i++){
            double angle=i*2*Math.PI/count();
            var t=items.get(page*8+i);
            boolean active=hover==i;
            hot[i]+=( (active?1:0)-hot[i])*(motion?1-(float)Math.exp(-24*dt):1);
            float u=hot[i],r=160+u*6;
            c.translate((float)Math.sin(angle)*r,-(float)Math.cos(angle)*r);
            c.g.pose().scale(1+u*.055f);
            c.draw("slot",-59,-53,118,106);
            c.draw("slotMask",-47,-41,94,82,accent,u*.22f);
            c.draw("slotFocus",-47,-41,94,82,accent,u);
            c.icon(PanelScreen.icon(t),0,-16,23,blend(accent,WHITE,u*.65f));
            String name=switch(t.key()){
                case "fps"->UiLang.tr("wheel.fps");
                case "privacy"->UiLang.tr("wheel.privacy");
                case "gear_warn"->UiLang.tr("wheel.gear");
                case "effect_warn"->UiLang.tr("wheel.effects");
                case "modern_text"->UiLang.tr("wheel.text");
                case "saturation_adjustment"->UiLang.tr("wheel.saturation");
                case "dlss_rr"->UiLang.tr("wheel.dlss");
                default->t.name();
            };
            c.centered(name,0,9,14,true,BODY,82);
            Object v=panel.read(t);
            if(v instanceof Boolean b)c.rail(-9,26,18,4,b?MINT:0x797979,1);
            else c.center(c.fit(panel.value(t,v),12,true,80),0,28,12,true,SUB);
            c.restore();
        }
        c.restore();ModernText.flush();
    }
    private void commit(){
        if(finished||minecraft.gui.screen()!=this)return;
        finished=true;
        minecraft.gui.setScreen(null);
        if(hover>=0&&hover<count()){
            try{panel.wheelAction(items.get(page*8+hover));}
            catch(RuntimeException|LinkageError ex){HyperionClient.report(ex);}
        }
    }
    @Override public boolean keyReleased(KeyEvent e){
        if(HyperionClient.wheel.matches(e)){commit();return true;}
        return super.keyReleased(e);
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(HyperionClient.wheel.matchesMouse(e)){hover=index(e.x(),e.y());commit();return true;}
        return super.mouseReleased(e);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==MOUSE_BUTTON_RIGHT)onClose();
        else if(e.button()==MOUSE_BUTTON_LEFT){
            hover=index(e.x(),e.y());
            if(items.isEmpty()){finished=true;minecraft.gui.setScreen(panel);panel.select(PanelScreen.SAVED);}
            else commit();
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(dy!=0)page=Math.floorMod(page+(dy>0?-1:1),pages);
        hover=-1;return true;
    }
    @Override public void tick(){
        if(!minecraft.isWindowActive()||minecraft.player==null||minecraft.player.isDeadOrDying())onClose();
    }
    @Override public void onClose(){
        finished=true;
        if(minecraft.gui.screen()==this)minecraft.gui.setScreen(null);
    }
}
