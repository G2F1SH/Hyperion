package dev.hyperion.api;

import net.minecraft.client.gui.screens.Screen;

/** Fabric client entrypoint "hyperion:pages". Construct the screen on demand. */
public interface HyperionPage {
    String title();
    String description();
    Screen create(Screen parent);
}
