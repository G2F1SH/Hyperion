package dev.hyperion.client.mixin.jade;

import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="snownee.jade.api.ui.Element",remap=false)
public interface JadeTagAccess {
    @Accessor("tag") Identifier hyperion$jadeTag();
}
