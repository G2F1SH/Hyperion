package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.MapFrame;
import dev.hyperion.client.XaeroHud;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="xaero.common.minimap.render.MinimapRenderer",remap=false)
abstract class MiniFrameMixin {
    @Redirect(method="renderMinimap",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=0),
        slice=@Slice(from=@At(value="FIELD",target="Lxaero/hud/minimap/common/config/option/MinimapProfiledConfigOptions;SHAPE:Lxaero/lib/common/config/option/RangeConfigOption;")))
    private int hyperion$shape(Integer shape){
        MapFrame.circle(shape==1);
        return shape;
    }
    @Redirect(method="renderMinimap",at=@At(value="INVOKE",target="Ljava/lang/Integer;intValue()I",ordinal=0),
        slice=@Slice(from=@At(value="FIELD",target="Lxaero/hud/minimap/common/config/option/MinimapProfiledConfigOptions;FRAME:Lxaero/lib/common/config/option/RangeConfigOption;")))
    private int hyperion$frame(Integer value){
        return XaeroHud.mini()?3:value;
    }
}
