package dev.hyperion.client.mixin;

import dev.hyperion.client.GameAssist;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(GameRenderer.class)
abstract class AssistCameraMixin {
    @Shadow public abstract GameRenderState gameRenderState();

    @Inject(method="extractOptions",at=@At("TAIL"))
    private void hyperion$assist(CallbackInfo ci){
        GameAssist.extract(gameRenderState().optionsRenderState);
    }

    @Inject(method="nightVisionScale",at=@At("HEAD"),cancellable=true)
    private static void hyperion$nightVision(LivingEntity entity,float delta,CallbackInfoReturnable<Float> result){
        if(GameAssist.enabled("steady_vision")&&entity.hasEffect(MobEffects.NIGHT_VISION))result.setReturnValue(1f);
    }
}
