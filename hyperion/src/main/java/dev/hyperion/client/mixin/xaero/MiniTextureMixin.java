package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.MapFrame;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PictureInPictureRenderer.class)
abstract class MiniTextureMixin {
    @Shadow private GpuTextureView textureView;
    @Inject(method="blitTexture",at=@At("HEAD"),cancellable=true)
    private void hyperion$crop(PictureInPictureRenderState state,GuiRenderState gui,CallbackInfo ci){
        if(MapFrame.composite(state,gui,textureView))ci.cancel();
    }
}
