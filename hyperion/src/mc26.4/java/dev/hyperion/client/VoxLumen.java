package dev.hyperion.client;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.lang.reflect.*;
import net.fabricmc.loader.api.FabricLoader;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Keep renderer types out of Hyperion's class path until the optional mod is present. */
public final class VoxLumen {
    private static volatile Object preview;
    public static Object preview(){return preview;}
    static void clear(){preview=null;}

    private static final String NATIVE="dev.voxlumen.SettingsScreen";
    private static Screen nativeRequest;
    private static final String DESCRIPTION="assets/voxlumen/hyperion/settings.json";
    private static VoxSchema schema() throws ReflectiveOperationException,IOException {
        Class<?> config=Class.forName("dev.voxlumen.Config");
        var source=FabricLoader.getInstance().getModContainer("voxlumen").flatMap(m->m.findPath(DESCRIPTION));
        if(source.isEmpty()&&nativeAvailable()){
            var menus=VoxMenus.discover(config,nativeConstructor().getDeclaringClass());
            if(menus!=null)return menus;
        }
        // Read only from the owning mod, never from a resource pack supplied by a server.
        try(var in=source.isPresent()?Files.newInputStream(source.get()):
                VoxLumen.class.getResourceAsStream("/assets/hyperion/compat/voxlumen.json")){
            if(in==null)throw new FileNotFoundException(DESCRIPTION);
            var json=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            return new VoxSchema(config,json,source.isEmpty());
        }
    }
    static Catalog.Action action(){
        if(!nativeAvailable())try{schema();}
        catch(ReflectiveOperationException|IOException|LinkageError|RuntimeException error){
            HyperionClient.report(error);
            return null;
        }
        return parent->{
            Screen screen=open(parent,null);
            if(screen!=null)Minecraft.getInstance().gui.setScreen(screen);
            else openNative(parent);
        };
    }
    public static Screen open(Screen parent,Screen fallback){
        if(fallback!=null&&fallback==nativeRequest)return fallback;
        try{
            return new VoxPanel(parent,schema());
        }catch(ReflectiveOperationException|IOException|LinkageError|RuntimeException failure){
            HyperionClient.report(failure);
        }
        return fallback;
    }
    static boolean nativeAvailable(){
        try{nativeConstructor();return true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }
    private static Constructor<? extends Screen> nativeConstructor() throws ReflectiveOperationException {
        return Class.forName(NATIVE,false,VoxLumen.class.getClassLoader()).asSubclass(Screen.class)
            .getConstructor(Screen.class,net.minecraft.client.Options.class);
    }
    static void openNative(Screen parent) throws ReflectiveOperationException {
        var mc=Minecraft.getInstance();
        clear();
        try{
            nativeRequest=nativeConstructor().newInstance(parent,mc.options);
            mc.gui.setScreen(nativeRequest);
        }finally{nativeRequest=null;}
    }
    static String resolution(Object mode,int w,int h){
        if(mode!=null)try{
            Method estimate=mode.getClass().getDeclaredMethod("estimate",int.class,int.class);
            if(estimate.trySetAccessible()){
                Object size=estimate.invoke(mode,w,h);
                var type=estimate.getReturnType();
                return type.getMethod("width").invoke(size)+"×"+type.getMethod("height").invoke(size)+"  →  "+w+"×"+h;
            }
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        return w+"×"+h;
    }
    static void preview(VoxSchema api,Map<String,Object> values) throws ReflectiveOperationException {
        preview=api.compose(values);
    }
    static void save(VoxSchema api,Map<String,Object> changes) throws ReflectiveOperationException {
        Object before=preview;
        clear();
        try{api.save(changes);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError failure){preview=before;throw failure;}
    }
}
