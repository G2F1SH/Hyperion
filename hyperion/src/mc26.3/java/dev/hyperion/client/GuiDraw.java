package dev.hyperion.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

final class GuiDraw {
    static final RenderPipeline TEXTURED=RenderPipelines.GUI_TEXTURED;
    interface Solid extends GuiElementRenderState {
        @Override default RenderPipeline pipeline(){return RenderPipelines.GUI;}
    }
    interface Image extends GuiElementRenderState {
        @Override default RenderPipeline pipeline(){return TEXTURED;}
    }
    interface Premultiplied extends GuiElementRenderState {
        @Override default RenderPipeline pipeline(){return RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA;}
    }
}
