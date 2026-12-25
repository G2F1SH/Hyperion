package dev.hyperion.client.mixin.jade;

import dev.hyperion.client.HudPlate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="snownee.jade.impl.ui.BoxElementImpl",remap=false)
abstract class JadeBoxMixin {
    @Inject(method="updateExpectedRect(Lsnownee/jade/api/ui/TooltipAnimation;)V",at=@At("RETURN"),require=0)
    private void hyperion$avoidNotices(@Coerce Object animation,CallbackInfo ci){
        if((Object)this instanceof JadeTagAccess tag)HudPlate.avoid(tag.hyperion$jadeTag(),animation);
    }
}
