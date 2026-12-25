package dev.hyperion.client.mixin;

import dev.hyperion.client.GameText;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="net.minecraft.client.gui.Font$PreparedTextBuilder")
abstract class TextShadowMixin {
    @Inject(method="getShadowColor",at=@At("HEAD"),cancellable=true)
    private void hyperion$shadow(Style style,int color,CallbackInfoReturnable<Integer> result){
        if(!GameText.shadows())result.setReturnValue(0);
    }
}
