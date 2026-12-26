package dev.hyperion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class ClientScreen extends Screen {
    ClientScreen(Component title){super(title);}
    @Override public final void extractRenderState(GuiGraphicsExtractor g){
        drawPage(g,g.mouseX(),g.mouseY());
    }
    @Override public final void extractBackground(GuiGraphicsExtractor g){
        drawBackground(g,g.mouseX(),g.mouseY(),g.deltaTracker().getGameTimeDeltaPartialTick(false));
    }
    void drawBackground(GuiGraphicsExtractor g,int x,int y,float delta){super.extractBackground(g);}
    void panorama(GuiGraphicsExtractor g,float delta){extractPanorama(g);}
    static boolean visible(AbstractWidget w){return w.isVisible();}
    static void visible(AbstractWidget w,boolean value){w.setVisible(value);}
    static void widget(AbstractWidget w,GuiGraphicsExtractor g,int x,int y,float delta){w.extractRenderState(g);}
    static final int PREVIEW_TITLE=1;
    boolean hidesInfoHud(){return false;}
    abstract void drawPage(GuiGraphicsExtractor g,int mx,int my);
}
