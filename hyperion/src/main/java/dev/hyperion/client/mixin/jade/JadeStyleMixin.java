package dev.hyperion.client.mixin.jade;

import dev.hyperion.client.HudPlate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave layout, child boxes, icons, pinning and the break-progress overlay to Jade. */
@Pseudo
@Mixin(targets="snownee.jade.api.ui.BoxStyle",remap=false)
abstract class JadeStyleMixin {
    @Inject(method="render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lsnownee/jade/impl/ui/StyledElement;FFFFF)V",
            at=@At("HEAD"),cancellable=true,require=0)
    private void hyperion$plate(GuiGraphicsExtractor graphics,@Coerce Object element,
                                 float x,float y,float width,float height,float alpha,CallbackInfo ci){
        if(element instanceof JadeTagAccess tag&&
           HudPlate.jade(graphics,tag.hyperion$jadeTag(),x,y,width,height,alpha))ci.cancel();
    }
}
