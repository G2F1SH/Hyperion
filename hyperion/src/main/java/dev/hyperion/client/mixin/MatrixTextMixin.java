package dev.hyperion.client.mixin;

import dev.hyperion.client.GameText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(GuiTextRenderState.class)
abstract class MatrixTextMixin {
    @Redirect(method="ensurePrepared",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"))
    private Font.PreparedText hyperion$scaled(Font font,FormattedCharSequence text,float x,float y,int color,boolean shadow,boolean empty,int background){
        var previous=GameText.transform(((GuiTextRenderState)(Object)this).pose);
        try{return font.prepareText(text,x,y,color,shadow,empty,background);}
        finally{GameText.transform(previous);}
    }
}
