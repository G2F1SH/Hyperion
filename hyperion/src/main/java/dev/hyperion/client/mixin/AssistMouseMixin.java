package dev.hyperion.client.mixin;

import dev.hyperion.client.GameAssist;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(MouseHandler.class)
abstract class AssistMouseMixin {
    private static final String TURN="Lnet/minecraft/client/player/LocalPlayer;turn(DD)V";

    @ModifyArg(method="turnPlayer",at=@At(value="INVOKE",target=TURN),index=0)
    private double hyperion$zoomX(double dx){return dx*GameAssist.zoomScale();}

    @ModifyArg(method="turnPlayer",at=@At(value="INVOKE",target=TURN),index=1)
    private double hyperion$zoomY(double dy){return dy*GameAssist.zoomScale();}
}
