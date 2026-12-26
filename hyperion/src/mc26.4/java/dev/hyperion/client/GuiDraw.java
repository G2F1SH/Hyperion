package dev.hyperion.client;

import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

final class GuiDraw {
    static final GuiPipeline TEXTURED=GuiPipeline.TEXTURED;
    interface Solid extends GuiElementRenderState {
        @Override default GuiPipeline pipeline(){return GuiPipeline.DEFAULT;}
    }
    interface Image extends GuiElementRenderState {
        @Override default GuiPipeline pipeline(){return TEXTURED;}
    }
    interface Premultiplied extends GuiElementRenderState {
        @Override default GuiPipeline pipeline(){return GuiPipeline.TEXTURED_PREMULTIPLIED_ALPHA;}
    }
}
