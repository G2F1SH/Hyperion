package dev.hyperion.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.hyperion.client.GameAssist;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class AssistLightmapMixin {
    @Shadow private boolean needsUpdate;
    @Unique private int hyperion$gamma=-1;
    @Unique private boolean hyperion$steadyLight,hyperion$steadyVision;

    @Inject(method="extract",at=@At("HEAD"))
    private void hyperion$refresh(LightmapRenderState state,float delta,CallbackInfo ci){
        int gamma=GameAssist.gamma();
        boolean light=GameAssist.enabled("steady_light"),vision=GameAssist.enabled("steady_vision");
        // Slider previews, cancellation and restoring defaults also work in a paused world.
        if(gamma!=hyperion$gamma||light!=hyperion$steadyLight||vision!=hyperion$steadyVision){
            hyperion$gamma=gamma;
            hyperion$steadyLight=light;
            hyperion$steadyVision=vision;
            needsUpdate=true;
        }
    }

    // Supply gamma before Minecraft applies the Darkness effect.
    @ModifyExpressionValue(method="extract",
        slice=@Slice(from=@At(value="INVOKE",target="Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;"),
                     to=@At(value="INVOKE",target="Lnet/minecraft/client/Options;darknessEffectScale()Lnet/minecraft/client/OptionInstance;")),
        at=@At(value="INVOKE",target="Ljava/lang/Double;floatValue()F"))
    private float hyperion$brightness(float vanilla){
        return hyperion$gamma<0?vanilla:Math.min(100,hyperion$gamma)/100f;
    }

    @Inject(method="extract",at=@At("TAIL"))
    private void hyperion$lighting(LightmapRenderState state,float delta,CallbackInfo ci){
        if(hyperion$steadyLight)state.blockFactor=1.4f;
        if(hyperion$gamma>100){
            // Avoid extrapolating the lightmap shader's gamma mix past white.
            float extra=hyperion$gamma-100;
            float lift=extra/(2000f+extra)*state.brightness;
            state.ambientColor=new Vector3f(state.ambientColor).mul(1-lift).add(lift,lift,lift);
        }
    }
}
