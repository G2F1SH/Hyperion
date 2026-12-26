package dev.hyperion.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hyperion.client.Chords;
import dev.hyperion.client.ItemAssist;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(KeyMapping.class)
abstract class ChordMixin {
    @Inject(method="lambda$click$0",at=@At("HEAD"),cancellable=true)
    private static void hyperion$click(KeyMapping key,CallbackInfo ci){
        if(!Chords.accepts(key,-1))ci.cancel();
    }
    @Inject(method="lambda$set$0",at=@At("HEAD"),cancellable=true)
    private static void hyperion$press(boolean down,KeyMapping key,CallbackInfo ci){
        if(down&&!Chords.accepts(key,-1))ci.cancel();
    }
    @Inject(method="setDown",at=@At("HEAD"),cancellable=true)
    private void hyperion$restore(boolean down,CallbackInfo ci){
        if(!down)ItemAssist.release((KeyMapping)(Object)this);
        if(down&&!Chords.accepts((KeyMapping)(Object)this,-1))ci.cancel();
    }
    @Inject(method="matches(Lnet/minecraft/client/input/KeyEvent;)Z",at=@At("RETURN"),cancellable=true)
    private void hyperion$key(KeyEvent e,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValueZ()&&!Chords.accepts((KeyMapping)(Object)this,e.modifiers()))cir.setReturnValue(false);
    }
    @Inject(method="matchesMouse",at=@At("RETURN"),cancellable=true)
    private void hyperion$mouse(MouseButtonEvent e,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValueZ()&&!Chords.accepts((KeyMapping)(Object)this,e.modifiers()))cir.setReturnValue(false);
    }
    @Inject(method="getTranslatedKeyMessage",at=@At("RETURN"),cancellable=true)
    private void hyperion$label(CallbackInfoReturnable<Component> cir){
        int mask=Chords.required((KeyMapping)(Object)this);
        if(mask!=0)cir.setReturnValue(Component.literal(Chords.prefix(mask)).append(cir.getReturnValue()));
    }
    @Inject(method="same",at=@At("RETURN"),cancellable=true)
    private void hyperion$conflict(KeyMapping other,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValueZ()&&Chords.required((KeyMapping)(Object)this)!=Chords.required(other))cir.setReturnValue(false);
    }
    @Inject(method="isDefault",at=@At("HEAD"),cancellable=true)
    private void hyperion$changed(CallbackInfoReturnable<Boolean> cir){
        if(Chords.required((KeyMapping)(Object)this)!=0)cir.setReturnValue(false);
    }
    @Inject(method="setKey",at=@At("HEAD"))
    private void hyperion$clear(InputConstants.Key binding,CallbackInfo ci){Chords.clear((KeyMapping)(Object)this);}
}
