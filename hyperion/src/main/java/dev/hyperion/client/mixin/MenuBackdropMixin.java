package dev.hyperion.client.mixin;

import dev.hyperion.client.MenuBackdrop;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class MenuBackdropMixin {
    @Unique private boolean hyperion$wallpaper;
    @Unique private boolean hyperion$baseMenu;

    @Inject(method="extractBackground",at=@At("HEAD"))
    private void hyperion$begin(GuiGraphicsExtractor g,int mx,int my,float dt,CallbackInfo ci){
        hyperion$wallpaper=false;
        hyperion$baseMenu=true;
    }
    @Inject(method="extractBackground",at=@At("RETURN"))
    private void hyperion$end(GuiGraphicsExtractor g,int mx,int my,float dt,CallbackInfo ci){
        hyperion$baseMenu=false;
    }
    @Inject(method="extractPanorama",at=@At("HEAD"),cancellable=true)
    private void hyperion$panorama(GuiGraphicsExtractor g,float dt,CallbackInfo ci){
        hyperion$wallpaper=MenuBackdrop.menu(g,(Screen)(Object)this);
        if(hyperion$wallpaper)ci.cancel();
    }
    @Inject(method={"extractBlurredBackground","extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"},
            at=@At("HEAD"),cancellable=true)
    private void hyperion$keepBackdrop(GuiGraphicsExtractor g,CallbackInfo ci){
        if(hyperion$baseMenu&&hyperion$wallpaper)ci.cancel();
    }
}
