package dev.hyperion.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.hyperion.client.GameAssist;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class AssistZoomMixin {
    @Shadow public abstract boolean isPanoramicMode();

    @ModifyReturnValue(method="calculateFov",at=@At("RETURN"))
    private float hyperion$zoom(float degrees){
        float scale=GameAssist.updateZoom(isPanoramicMode());
        if(scale==1)return degrees;
        // Scale the projected image by four, independent of the configured FOV.
        return (float)Math.toDegrees(2*Math.atan(Math.tan(Math.toRadians(degrees)*.5)*scale));
    }
}
