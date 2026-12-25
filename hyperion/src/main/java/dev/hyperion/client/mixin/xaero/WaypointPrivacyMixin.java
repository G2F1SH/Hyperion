package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.HyperionClient;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xaero.hud.minimap.element.render.world.MinimapElementWorldRendererHandler",remap=false)
abstract class WaypointPrivacyMixin {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void hyperion$privacy(CallbackInfo callback){
        if(HyperionClient.privateMode())callback.cancel();
    }
}
