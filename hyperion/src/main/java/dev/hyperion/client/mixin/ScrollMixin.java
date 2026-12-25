package dev.hyperion.client.mixin;

import dev.hyperion.client.Scrolling;
import net.minecraft.client.gui.components.AbstractScrollArea;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(AbstractScrollArea.class)
abstract class ScrollMixin {
    @Shadow protected abstract double scrollRate();
    @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
    private void hyperion$wheel(double x,double y,double dx,double dy,CallbackInfoReturnable<Boolean> result){
        if(Scrolling.wheel((AbstractScrollArea)(Object)this,-dy*scrollRate()))result.setReturnValue(true);
    }
    @Inject(method="setScrollAmount",at=@At("HEAD"))
    private void hyperion$stop(double amount,CallbackInfo ci){
        Scrolling.cancel((AbstractScrollArea)(Object)this);
    }
}
