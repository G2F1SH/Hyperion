package dev.hyperion.client.mixin;

import dev.hyperion.client.HomeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleLayoutMixin extends Screen {
    @Unique private HomeMenu hyperion$page;
    protected TitleLayoutMixin(Component title){super(title);}
    @Inject(method="init",at=@At("TAIL"))
    private void hyperion$attach(CallbackInfo ci){hyperion$page=HomeMenu.attach((TitleScreen)(Object)this);}
    @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
    private void hyperion$layout(GuiGraphicsExtractor g,CallbackInfo ci){
        if(hyperion$page==null)return;
        extractPanorama(g);
        hyperion$page.render(g,g.mouseX(),g.mouseY(),g.deltaTracker().getGameTimeDeltaPartialTick(false),width,height);
        ci.cancel();
    }
}
