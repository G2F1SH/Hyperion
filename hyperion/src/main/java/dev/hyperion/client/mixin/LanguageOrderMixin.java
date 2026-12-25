package dev.hyperion.client.mixin;

import dev.hyperion.client.MteBridge;
import dev.hyperion.vendor.icyllis.modernui.mc.text.FormattedTextWrapper;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep logical order until ICU has resolved the complete paragraph, including style boundaries. */
@Mixin(ClientLanguage.class)
abstract class LanguageOrderMixin {
    @Inject(method="getVisualOrder(Lnet/minecraft/network/chat/FormattedText;)Lnet/minecraft/util/FormattedCharSequence;",
            at=@At("HEAD"),cancellable=true)
    private void hyperion$order(FormattedText text, CallbackInfoReturnable<FormattedCharSequence> result){
        if(MteBridge.active())result.setReturnValue(new FormattedTextWrapper(text));
    }
}
