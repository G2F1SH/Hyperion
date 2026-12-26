package dev.hyperion.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class ClientScreen extends Screen {
    ClientScreen(Component title){super(title);}
    @Override public final void extractRenderState(GuiGraphicsExtractor g,int x,int y,float delta){
        drawPage(g,x,y);
    }
    @Override public final void extractBackground(GuiGraphicsExtractor g,int x,int y,float delta){
        drawBackground(g,x,y,delta);
    }
    void drawBackground(GuiGraphicsExtractor g,int x,int y,float delta){super.extractBackground(g,x,y,delta);}
    void panorama(GuiGraphicsExtractor g,float delta){extractPanorama(g,delta);}
    static boolean visible(AbstractWidget w){return w.visible;}
    static void visible(AbstractWidget w,boolean value){w.visible=value;}
    static void widget(AbstractWidget w,GuiGraphicsExtractor g,int x,int y,float delta){w.extractRenderState(g,x,y,delta);}
    static final boolean PREVIEW_TITLE=true;
    boolean hidesInfoHud(){return false;}
    abstract void drawPage(GuiGraphicsExtractor g,int mx,int my);
}
