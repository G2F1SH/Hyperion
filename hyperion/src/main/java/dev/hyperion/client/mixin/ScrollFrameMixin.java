package dev.hyperion.client.mixin;

import dev.hyperion.client.Scrolling;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
abstract class ScrollFrameMixin {
    @Inject(method="extractRenderState",at=@At("HEAD"))
    private void hyperion$animate(CallbackInfo ci){
        if((Object)this instanceof AbstractScrollArea area)Scrolling.frame(area);
    }
}
