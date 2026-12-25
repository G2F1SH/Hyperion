package dev.hyperion.client;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import java.lang.reflect.*;
import java.util.*;

final class PrimePtConfig {
    private final Object live;
    private final Method reset;
    static PrimePtConfig discover(Options options){
        var pt=FabricLoader.getInstance().getModContainer("prime_pt");
        if(pt.isEmpty()||!pt.get().getMetadata().getVersion().getFriendlyString().equals("0.1.1"))return null;
        try{return new PrimePtConfig(options);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){HyperionClient.report(e);return null;}
    }
    void resetAll(){
        try{reset.invoke(live);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    final Map<String,OptionInstance<?>> controls=new LinkedHashMap<>();
    final Map<String,Object> defaults=new HashMap<>();
    PrimePtConfig(Options options)throws ReflectiveOperationException{
        Class<?> type=Class.forName("dev.laser.primept.PtSettings");
        live=type.getMethod("of",Options.class).invoke(null,options);
        reset=type.getMethod("resetAll");
        for(Field f:type.getDeclaredFields()){
            if(!f.getType().getSimpleName().equals("Control"))continue;
            f.setAccessible(true);
            Object r=f.get(live);
            String name=(String)read(r,"key");
            controls.put(name,(OptionInstance<?>)read(r,"widget"));
            defaults.put(name,read(r,"fallback"));
        }
        if(controls.size()!=PanelScreen.items.size())throw new IllegalStateException("Prime PT control mismatch");
        for(var t:PanelScreen.items)if(!controls.containsKey(t.key()))throw new IllegalStateException(t.key());
    }
    private static Object read(Object r,String accessor)throws ReflectiveOperationException{
        Method m=r.getClass().getDeclaredMethod(accessor);
        m.setAccessible(true);
        return m.invoke(r);
    }
    Object get(String key){return controls.get(key).get();}
    @SuppressWarnings("unchecked")
    void set(String key,Object value){
        OptionInstance<Object> option=(OptionInstance<Object>)controls.get(key);
        if(!option.get().equals(value))option.set(value);
    }
}
