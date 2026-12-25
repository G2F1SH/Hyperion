package dev.hyperion.client.mixin;

import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets="net.minecraft.client.gui.Font$PreparedTextBuilder")
public interface BuilderAccess {
    @Invoker("accept") boolean hyperion$accept(int index,Style style,BakedGlyph glyph);
}
