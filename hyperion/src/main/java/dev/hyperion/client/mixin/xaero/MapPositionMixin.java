package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.XaeroHud;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="xaero.hud.minimap.render.MinimapPipRenderState",remap=false)
abstract class MapPositionMixin {
    @Inject(method="update(IIIIDFIIFLxaero/lib/client/graphics/XaeroBufferProvider;)Lxaero/hud/minimap/render/MinimapPipRenderState;",at=@At("RETURN"))
    private void hyperion$bounds(int x,int y,int width,int height,double scale,float mapScale,int size,int boxSize,
            float delta,@Coerce Object buffers,CallbackInfoReturnable<?> callback){
        XaeroHud.position(x,y,width,height,boxSize,(float)(mapScale/scale));
    }
}
