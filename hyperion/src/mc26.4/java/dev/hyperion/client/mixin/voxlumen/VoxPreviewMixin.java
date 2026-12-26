package dev.hyperion.client.mixin.voxlumen;

import dev.hyperion.client.VoxLumen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.voxlumen.Config",remap=false)
abstract class VoxPreviewMixin {
    @Inject(method="current()Ldev/voxlumen/Config;",at=@At("HEAD"),cancellable=true,require=0)
    private static void hyperion$preview(CallbackInfoReturnable<Object> cir){
        Object draft=VoxLumen.preview();
        if(draft!=null)cir.setReturnValue(draft);
    }
}
