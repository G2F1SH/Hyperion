package dev.hyperion.client.mixin;

import dev.hyperion.client.Tooltips;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.inventory.tooltip.*;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
abstract class TooltipMixin {
    @Shadow @Final private GuiRenderState guiRenderState;
    @Inject(method="tooltip",at=@At("HEAD"),cancellable=true)
    private void hyperion$tip(Font font,List<ClientTooltipComponent> lines,int x,int y,ClientTooltipPositioner at,
                              Identifier style,boolean title,CallbackInfo ci){
        if(Tooltips.draw((GuiGraphicsExtractor)(Object)this,guiRenderState,font,lines,x,y,at,title?1:0))ci.cancel();
    }
}
