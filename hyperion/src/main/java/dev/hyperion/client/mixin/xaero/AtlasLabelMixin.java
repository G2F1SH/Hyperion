package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.WorldMapStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xaero.map.graphics.MapRenderHelper",remap=false)
abstract class AtlasLabelMixin {
    @Inject(method="drawCenteredStringWithBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIFFFF)V",at=@At("HEAD"),cancellable=true)
    private static void hyperion$label(GuiGraphicsExtractor g,Font font,String s,int x,int y,int color,float r,float green,float blue,float a,CallbackInfo ci){
        if(WorldMapStyle.label(g,Component.literal(s),x,y,color))ci.cancel();
    }
    @Inject(method="drawCenteredStringWithBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIFFFF)V",at=@At("HEAD"),cancellable=true)
    private static void hyperion$rich(GuiGraphicsExtractor g,Font font,Component s,int x,int y,int color,float r,float green,float blue,float a,CallbackInfo ci){
        if(WorldMapStyle.label(g,s,x,y,color))ci.cancel();
    }
}
