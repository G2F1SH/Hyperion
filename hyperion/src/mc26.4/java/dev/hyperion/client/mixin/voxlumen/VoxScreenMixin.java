package dev.hyperion.client.mixin.voxlumen;

import dev.hyperion.client.VoxLumen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class VoxScreenMixin {
    @ModifyVariable(method="setScreen",at=@At("HEAD"),argsOnly=true)
    private Screen hyperion$sidePanel(Screen requested){
        if(requested!=null&&requested.getClass().getName().equals("dev.voxlumen.SettingsScreen")
                &&((Gui)(Object)this).screen() instanceof VideoSettingsScreen parent)
            return VoxLumen.open(parent,requested);
        return requested;
    }
}
