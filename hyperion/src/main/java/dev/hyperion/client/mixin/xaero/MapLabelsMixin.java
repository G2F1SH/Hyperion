package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.XaeroHud;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="xaero.hud.minimap.info.render.compile.InfoDisplayCompiler",remap=false)
abstract class MapLabelsMixin {
    @Inject(method="compile",at=@At("RETURN"))
    private void hyperion$lines(@Coerce Object display,@Coerce Object session,int width,BlockPos pos,CallbackInfoReturnable<List<?>> callback){
        var lines=callback.getReturnValue();
        if(lines!=null&&!lines.isEmpty()&&XaeroHud.redundant(display)){
            // Xaero reuses this mutable buffer and clears it after rendering.
            lines.clear();
            return;
        }
        if(lines!=null)XaeroHud.labels(lines.size());
    }
}
