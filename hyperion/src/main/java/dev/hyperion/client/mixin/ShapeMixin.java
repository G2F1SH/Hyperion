package dev.hyperion.client.mixin;

import dev.hyperion.client.MteBridge;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Font.class)
abstract class ShapeMixin {
    @Redirect(method="prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
        at=@At(value="INVOKE",target="Lnet/minecraft/util/FormattedCharSequence;accept(Lnet/minecraft/util/FormattedCharSink;)Z"))
    private boolean hyperion$shape(FormattedCharSequence text,FormattedCharSink sink){
        return MteBridge.draw(text,sink)||text.accept(sink);
    }
    @Redirect(method="prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
        at=@At(value="INVOKE",target="Lnet/minecraft/util/StringDecomposer;iterateFormatted(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z"))
    private boolean hyperion$plain(String text,Style style,FormattedCharSink sink){
        if(MteBridge.draw(text,style,sink))return true;
        var font=(Font)(Object)this;
        if(MteBridge.active()&&font.isBidirectional())text=font.bidirectionalShaping(text);
        return StringDecomposer.iterateFormatted(text,style,sink);
    }
    @Redirect(method="prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
        at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/Font;bidirectionalShaping(Ljava/lang/String;)Ljava/lang/String;"))
    private String hyperion$logicalOrder(Font font,String text){
        return MteBridge.active()?text:font.bidirectionalShaping(text);
    }
}
