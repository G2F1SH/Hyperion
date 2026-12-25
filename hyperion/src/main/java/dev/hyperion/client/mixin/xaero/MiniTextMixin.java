package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.MapFrame;
import dev.hyperion.client.XaeroHud;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="xaero.hud.minimap.info.render.InfoDisplayRenderer",remap=false)
abstract class MiniTextMixin {
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
    private void hyperion$clear(GuiGraphicsExtractor g,int x0,int y0,int x1,int y1,int color){
        if(!XaeroHud.mini())g.fill(x0,y0,x1,y1,color);
    }
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"))
    private void hyperion$text(GuiGraphicsExtractor g,Font font,Component label,int x,int y,int color,boolean shadow){
        if(XaeroHud.mini())MapFrame.info(g,font,label,x,y,color);
        else g.text(font,label,x,y,color,shadow);
    }
}
