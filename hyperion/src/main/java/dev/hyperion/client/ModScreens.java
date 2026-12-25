package dev.hyperion.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import java.util.Map;

/** Resolve the same optional screen factories without a dependency on Mod Menu. */
final class ModScreens {
    private ModScreens(){}
    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name,false,ModScreens.class.getClassLoader());
    }
    private static void show(Object result){
        if(!(result instanceof Screen screen))throw new IllegalStateException("Missing config screen");
        Minecraft.getInstance().gui.setScreen(screen);
    }
    private static java.lang.reflect.Field clientContext() throws ReflectiveOperationException {
        return type("xaero.lib.client.gui.config.context.BuiltInEditConfigScreenContexts").getField("CLIENT");
    }
    static Catalog.Action minimap() throws ReflectiveOperationException {
        var client=clientContext();
        var instance=type("xaero.common.HudMod").getField("INSTANCE");
        var create=type("xaero.common.gui.GuiMinimapMain").asSubclass(Screen.class)
            .getConstructor(type("xaero.common.IXaeroMinimap"),Screen.class,Screen.class,boolean.class,client.getType());
        // Xaero handles the Back button and Escape separately.
        return parent->show(create.newInstance(instance.get(null),parent,parent,true,client.get(null)));
    }
    static Catalog.Action worldmap() throws ReflectiveOperationException {
        var client=clientContext();
        var create=type("xaero.map.gui.GuiWorldMapSettings").asSubclass(Screen.class)
            .getConstructor(Screen.class,Screen.class,client.getType());
        return parent->show(create.newInstance(parent,parent,client.get(null)));
    }
    static Catalog.Action jade() throws ReflectiveOperationException {
        var create=type("snownee.jade.gui.HomeConfigScreen").asSubclass(Screen.class).getConstructor(Screen.class);
        return parent->show(create.newInstance(parent));
    }
    static Catalog.Action jei() throws ReflectiveOperationException {
        if(!FabricLoader.getInstance().isModLoaded("mezz_config_gui"))return null;
        // Reuse the initialized registry so JEI's key modifiers and GUI plugins remain active.
        var registry=type("net.mezzdev.config.gui.fabric.ConfigGuiFabricClient")
            .getDeclaredMethod("getScreenFactoryRegistry");
        if(!registry.trySetAccessible())return null;
        var factories=(Map<?,?>)registry.getReturnType().getMethod("getFactories").invoke(registry.invoke(null));
        var factory=factories.get("jei");
        if(factory==null)return null;
        var create=type("net.mezzdev.config.gui.api.IConfigScreenFactory").getMethod("create",Screen.class);
        return parent->show(create.invoke(factory,parent));
    }
}
