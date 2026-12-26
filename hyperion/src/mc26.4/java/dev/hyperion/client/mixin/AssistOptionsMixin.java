package dev.hyperion.client.mixin;

import dev.hyperion.client.GameAssist;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class AssistOptionsMixin {
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void hyperion$assist(OptionsRenderState options,CallbackInfo ci){
        GameAssist.extract(options);
    }
}
