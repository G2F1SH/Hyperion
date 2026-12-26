package dev.hyperion.client.mixin.prime;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.hyperion.client.GameAssist;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only adjust the value sent to the renderer, leaving the exposure control and file intact. */
@Pseudo
@Mixin(targets="dev.laser.primept.ClientSession",remap=false)
abstract class PrimeExposureMixin {
    @ModifyExpressionValue(method="forwardFrame",at=@At(value="INVOKE",
        target="Ldev/laser/primept/PtSettings;exposureEv()F"),require=0)
    private static float hyperion$exposure(float ev){
        return GameAssist.primeExposure(ev);
    }
}
