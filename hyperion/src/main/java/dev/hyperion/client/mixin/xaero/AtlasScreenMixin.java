package dev.hyperion.client.mixin.xaero;

import dev.hyperion.client.WorldMapStyle;
import dev.hyperion.client.XaeroHud;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xaero.map.gui.GuiMap",remap=false)
abstract class AtlasScreenMixin implements WorldMapStyle.Controls {
    @Shadow private Button settingsButton;
    @Shadow private Button exportButton;
    @Shadow private Button waypointsButton;
    @Shadow private Button renderWaypointsButton;
    @Shadow private Button playersButton;
    @Shadow private Button radarButton;
    @Shadow private Button claimsButton;
    @Shadow private Button zoomInButton;
    @Shadow private Button zoomOutButton;
    @Shadow private Button keybindingsButton;
    @Shadow private Button caveModeButton;
    @Shadow private Button dimensionToggleButton;
    @Shadow private Button hopButton;
    @Shadow private Button attachedCameraButton;
    @Override public String hyperion$icon(Button b){
        if(b==settingsButton)return "mapGear";
        if(b==exportButton)return "mapExport";
        if(b==waypointsButton)return "mapMarker";
        if(b==renderWaypointsButton)return "flag";
        if(b==playersButton)return "mapPlayers";
        if(b==radarButton)return "radar";
        if(b==claimsButton)return "mapArea";
        if(b==zoomInButton)return "plus";
        if(b==zoomOutButton)return "minus";
        if(b==keybindingsButton)return "keyboard";
        if(b==caveModeButton)return "mapMode";
        if(b==dimensionToggleButton)return "mapRoute";
        if(b==hopButton)return "mapHop";
        if(b==attachedCameraButton)return "mapCamera";
        if(b.getClass().getName().equals("xaero.map.gui.GuiMapSwitchingButton"))return "layers";
        return null;
    }
    @Inject(method="extractRenderState",at=@At("HEAD"))
    private void hyperion$begin(GuiGraphicsExtractor g,int mx,int my,float dt,CallbackInfo ci){
        WorldMapStyle.begin();
    }
    @Inject(method="extractRenderState",at=@At(value="INVOKE",target="Lxaero/lib/client/gui/ScreenBase;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
    private void hyperion$labels(GuiGraphicsExtractor g,int mx,int my,float dt,CallbackInfo ci){
        WorldMapStyle.finish(g);
    }
    @Redirect(method="extractRenderState",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
    private void hyperion$compass(GuiGraphicsExtractor g,RenderPipeline pipeline,Identifier id,int x,int y,
                                  float u,float v,int w,int h,int tw,int th){
        if(XaeroHud.atlas()&&w==32&&h==32)WorldMapStyle.compass(g,x+16,y+16);
        else g.blit(pipeline,id,x,y,u,v,w,h,tw,th);
    }
}
