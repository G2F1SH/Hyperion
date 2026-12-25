package dev.hyperion.client.mixin;

import dev.hyperion.client.GameText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class GameFontMixin {
    @Unique private GameText hyperion$source;

    // StringSplitter and prepared GUI and world text all use this same lookup.
    @Inject(method="getGlyphSource",at=@At("RETURN"),cancellable=true)
    private void hyperion$glyphs(FontDescription description,CallbackInfoReturnable<GlyphSource> result){
        if(!GameText.handles(description))return;
        var original=result.getReturnValue();
        var wrapper=hyperion$source;
        if(wrapper==null||wrapper.original()!=original)hyperion$source=wrapper=new GameText(original);
        result.setReturnValue(wrapper);
    }
}
