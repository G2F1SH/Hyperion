package dev.hyperion.client.mixin;

import dev.hyperion.client.ItemAssist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class AssistItemsMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract void stopDestroyBlock();

    @Inject(method={"startDestroyBlock","continueDestroyBlock"},at=@At("HEAD"),cancellable=true)
    private void hyperion$guard(CallbackInfoReturnable<Boolean> cir){
        if(ItemAssist.stopMining(minecraft.player)){
            stopDestroyBlock();
            cir.setReturnValue(false);
        }
    }
}
