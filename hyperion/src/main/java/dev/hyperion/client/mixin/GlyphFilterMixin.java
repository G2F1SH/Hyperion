package dev.hyperion.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.hyperion.client.GameText;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GlyphRenderState.class)
abstract class GlyphFilterMixin {
    @ModifyArg(method="textureSetup",index=1,at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/render/TextureSetup;singleTextureWithLightmap(Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;)Lnet/minecraft/client/gui/render/TextureSetup;"))
    private GpuSampler hyperion$filter(GpuSampler vanilla){
        var view=((GlyphRenderState)(Object)this).renderable().textureView();
        return GameText.owns(view)?GameText.sampler(view):vanilla;
    }
}
