package dev.hyperion.client;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class HudHooks {
    static void filter(Identifier id,BooleanSupplier visible){
        HudElementRegistry.replaceElement(id,vanilla->new HudElement(){
            @Override public void update(net.minecraft.client.DeltaTracker delta){vanilla.update(delta);}
            @Override public void extractRenderState(GuiGraphicsExtractor g){
                if(visible.getAsBoolean())vanilla.extractRenderState(g);
            }
        });
    }
    static void attach(Consumer<GuiGraphicsExtractor> render){
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
            Identifier.fromNamespaceAndPath("hyperion","information"),render::accept);
    }
}
