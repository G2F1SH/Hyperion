package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.HyperionClient;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xaero.hud.minimap.module.MinimapRenderer",remap=false)
abstract class MapPrivacyMixin {
    @Inject(method="render(Lxaero/hud/minimap/module/MinimapSession;Lxaero/hud/render/module/ModuleRenderContext;Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V",at=@At("HEAD"),cancellable=true)
    private void hyperion$privacy(CallbackInfo callback){
        if(HyperionClient.privateMode())callback.cancel();
    }
}
