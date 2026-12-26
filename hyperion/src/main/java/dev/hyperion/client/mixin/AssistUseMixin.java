package dev.hyperion.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.hyperion.client.GameAssist;
import dev.hyperion.client.ItemAssist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class AssistUseMixin {
    @Unique private boolean hyperion$repeat;

    @WrapWithCondition(method="handleKeybinds",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V"))
    private boolean hyperion$drop(MultiPlayerGameMode mode,LocalPlayer player,boolean all){
        return ItemAssist.allowDrop(player,all);
    }

    // Only the second call is the held-button repeat. Leave each discrete click intact.
    @WrapOperation(method="handleKeybinds",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/Minecraft;startUseItem()V",ordinal=1))
    private void hyperion$heldUse(Minecraft mc,Operation<Void> use){
        hyperion$repeat=GameAssist.enabled("single_place");
        try{use.call(mc);}
        finally{hyperion$repeat=false;}
    }

    @WrapOperation(method="startUseItem",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult hyperion$place(MultiPlayerGameMode mode,LocalPlayer player,InteractionHand hand,
                                             BlockHitResult hit,Operation<InteractionResult> use){
        if(hyperion$repeat&&!player.isSpectator()&&player.getItemInHand(hand).getItem() instanceof BlockItem)
            return InteractionResult.FAIL;
        return use.call(mode,player,hand,hit);
    }
}
