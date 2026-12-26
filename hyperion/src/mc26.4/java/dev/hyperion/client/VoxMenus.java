package dev.hyperion.client;

import com.google.gson.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Read the renderer's own page tree on the client thread, without installing a screen or firing a button. */
final class VoxMenus {
    private static final String PAGE="voxlumen.page.";
    private final Constructor<? extends Screen> page;
    private final Properties initial;

    static VoxSchema discover(Class<?> config,Class<? extends Screen> screen) throws ReflectiveOperationException {
        Constructor<? extends Screen> ctor;
        Method properties;
        try{
            ctor=screen.getDeclaredConstructor(Screen.class,Options.class,String.class,Properties.class);
            properties=config.getDeclaredMethod("properties");
        }catch(NoSuchMethodException oldVersion){return null;}
        ctor.setAccessible(true);
        properties.setAccessible(true);
        var menu=new VoxMenus(ctor,(Properties)properties.invoke(config.getMethod("defaults").invoke(null)));
        var spec=new JsonObject();
        spec.addProperty("version",1);
        spec.add("menus",menu.menus());
        return new VoxSchema(config,spec,false);
    }

    private VoxMenus(Constructor<? extends Screen> page,Properties initial){
        this.page=page;
        this.initial=initial;
    }
    private List<AbstractWidget> widgets(String id) throws ReflectiveOperationException {
        var mc=Minecraft.getInstance();
        var screen=page.newInstance(null,mc.options,id,initial.clone());
        screen.init(mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
        var result=new ArrayList<AbstractWidget>();
        for(var child:screen.children())if(child instanceof OptionsList list)
            for(Object row:list.children())if(row instanceof ContainerEventHandler entry)
                for(var element:entry.children())if(element instanceof AbstractWidget w)result.add(w);
        return result;
    }
    private static String key(Component c){
        return c.getContents() instanceof TranslatableContents t?t.getKey():"";
    }
    private static Object field(Class<?> type,Object obj,String name) throws ReflectiveOperationException {
        var member=type.getDeclaredField(name);
        member.setAccessible(true);
        return member.get(obj);
    }
    private static JsonObject node(String id,String label,String children){
        var node=new JsonObject();
        node.addProperty("id",id);
        node.addProperty("label",label);
        node.add(children,new JsonArray());
        return node;
    }
    private JsonArray menus() throws ReflectiveOperationException {
        var menus=new JsonArray();
        for(var button:widgets("")){
            String title=key(button.getMessage());
            if(!title.startsWith(PAGE))continue;
            String id=title.substring(PAGE.length());
            var menu=node(id,title,"groups");
            var groups=menu.getAsJsonArray("groups");
            JsonArray direct=null;
            for(var w:widgets(id)){
                String name=key(w.getMessage());
                if(name.startsWith(PAGE)){
                    direct=null;
                    var group=node(name.substring(PAGE.length()),name,"options");
                    for(var option:widgets(name.substring(PAGE.length())))
                        append(group.getAsJsonArray("options"),option);
                    groups.add(group);
                }else{
                    // Preserve runs of inline controls on either side of a submenu.
                    if(direct==null){
                        var group=node("@direct/"+groups.size(),"","options");
                        groups.add(group);
                        direct=group.getAsJsonArray("options");
                    }
                    append(direct,w);
                }
            }
            menus.add(menu);
        }
        return menus;
    }

    private void append(JsonArray options,AbstractWidget widget){
        if(!(widget instanceof AbstractCycleButton<?>||widget instanceof AbstractSliderButton))return;
        try{options.add(describe(widget));}
        catch(ReflectiveOperationException|RuntimeException unavailable){
            // A renamed or unbound widget should not hide the renderer's other settings.
            HyperionClient.report(unavailable);
        }
    }

    @SuppressWarnings("unchecked")
    private JsonObject describe(AbstractWidget widget) throws ReflectiveOperationException {
        var desc=new JsonObject();
        String id,label;
        if(widget instanceof AbstractCycleButton<?> button){
            Class<?> type=AbstractCycleButton.class;
            label=key((Component)field(type,button,"name"));
            if(!label.startsWith("voxlumen."))throw new IllegalArgumentException("Unbound button "+label);
            id=label.substring("voxlumen.".length());
            if(id.equals("mode")&&button.getValue() instanceof Enum<?>)id="reconstruction";
            if(button.getValue() instanceof Boolean)desc.addProperty("type","toggle");
            else{
                desc.addProperty("type","choice");
                var values=(AbstractCycleButton.ValueListSupplier<?>)field(type,button,"values");
                var format=(Function<Object,Component>)field(type,button,"valueStringifier");
                var choices=new JsonArray();
                for(var value:values.getDefaultList()){
                    var choice=new JsonObject();
                    choice.addProperty("value",value instanceof Enum<?> e?e.name():value.toString());
                    var translation=key(format.apply(value));
                    if(!translation.isEmpty()&&!id.equals("reconstruction"))choice.addProperty("label",translation);
                    choices.add(choice);
                }
                desc.add("values",choices);
            }
        }else if(widget instanceof AbstractSliderButton){
            Class<?> type=widget.getClass();
            id=(String)field(type,widget,"key");
            label="voxlumen."+id;
            desc.addProperty("type","slider");
            for(String name:List.of("min","max","step"))desc.addProperty(name,(Number)field(type,widget,name));
            desc.addProperty("unit",(String)field(type,widget,"unit"));
        }else throw new IllegalArgumentException("Unsupported VoxLumen widget: "+widget.getClass().getName());
        if(!initial.containsKey(id))throw new IllegalArgumentException("Unknown VoxLumen property "+id);
        desc.addProperty("id",id);
        desc.addProperty("label",label);
        desc.addProperty("hint","voxlumen.hint."+id);
        desc.addProperty("preview",true);
        desc.addProperty("property",id);
        return desc;
    }
}
