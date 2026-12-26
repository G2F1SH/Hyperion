package dev.hyperion.client.mixin;

import dev.hyperion.client.GameAssist;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class AssistOptionsMixin {
    @Shadow public abstract GameRenderState gameRenderState();

    @Inject(method="extractOptions",at=@At("TAIL"))
    private void hyperion$assist(CallbackInfo ci){
        GameAssist.extract(gameRenderState().optionsRenderState);
    }
}
