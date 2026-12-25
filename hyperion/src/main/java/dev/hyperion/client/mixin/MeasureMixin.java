package dev.hyperion.client.mixin;

import dev.hyperion.client.MteBridge;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Font.class)
abstract class MeasureMixin {
    @Redirect(method="<init>",at=@At(value="NEW",target="net/minecraft/client/StringSplitter"))
    private StringSplitter hyperion$modernSplitter(StringSplitter.WidthProvider provider) {
        return new MteBridge.Splitter(provider);
    }
}
