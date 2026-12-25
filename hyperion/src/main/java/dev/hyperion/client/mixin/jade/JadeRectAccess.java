package dev.hyperion.client.mixin.jade;

import dev.hyperion.client.HudPlate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="snownee.jade.api.ui.Rect2f",remap=false)
public interface JadeRectAccess extends HudPlate.Rect {
    @Accessor("xPos") float hyperion$x();
    @Accessor("yPos") float hyperion$y();
    @Accessor("width") float hyperion$width();
    @Accessor("height") float hyperion$height();
    @Accessor("yPos") void hyperion$y(float top);
}
