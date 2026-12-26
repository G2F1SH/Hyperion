package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.WorldMapStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xaero.map.gui.GuiTexturedButton",remap=false)
abstract class AtlasButtonMixin {
    @Shadow protected int textureX;
    @Shadow protected int textureY;
    @Inject(method="extractContents",at=@At("HEAD"),cancellable=true)
    private void hyperion$button(GuiGraphicsExtractor g,int mx,int my,float delta,CallbackInfo ci){
        if(WorldMapStyle.button(g,(Button)(Object)this,textureX,textureY))ci.cancel();
    }
}
