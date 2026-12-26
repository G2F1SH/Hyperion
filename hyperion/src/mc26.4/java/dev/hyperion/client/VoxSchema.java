package dev.hyperion.client;

import com.google.gson.*;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Only bind controls to a component by name. The canonical constructor retains every other value. */
final class VoxSchema {
    enum Kind { SWITCH, NUMBER, CHOICE }
    record Menu(String id,String label,List<Group> groups){}
    record Group(String id,String label,List<Field> fields){}
    record Item(String key,String label,String hint,String unit,boolean preview,boolean titleOnly){}
    record Choice(Object value,String label,String hint){}
    record Field(Item item,Class<?> type,Object reset,Kind kind,List<Choice> choices,
                 double min,double max,double step){
        String key(){return item.key();}
        boolean multiple(){return Collection.class.isAssignableFrom(type);}
        boolean selected(Object value,Object option){
            return multiple()?((Collection<?>)value).contains(option):Objects.equals(value,option);
        }
        Object choose(Object value,Object option){
            if(!multiple())return option;
            var next=new LinkedHashSet<Object>((Collection<?>)value);
            if(!next.remove(option))next.add(option);
            return type==List.class?List.copyOf(next):Collections.unmodifiableSet(next);
        }
        Object typed(double n){
            if(!Double.isFinite(n))throw new IllegalArgumentException("Non-finite value for "+key());
            BigDecimal origin=BigDecimal.valueOf(min),stride=BigDecimal.valueOf(step);
            BigDecimal value=BigDecimal.valueOf(Math.clamp(n,min,max));
            if(n>min&&n<max){
                BigDecimal ticks=value.subtract(origin).divide(stride,0,RoundingMode.HALF_UP);
                value=origin.add(ticks.multiply(stride)).min(BigDecimal.valueOf(max));
            }
            return numericValue(type,value);
        }
        Object at(double fraction){
            if(fraction<=0)return typed(min);
            if(fraction>=1)return typed(max);
            return typed(min+fraction*(max-min));
        }
        Object bump(Number value,int dir){
            double n=value.doubleValue();
            if(dir<0&&n>=max)return typed(min+(Math.ceil((max-min)/step-1e-9)-1)*step);
            return typed(n+dir*step);
        }
    }

    final List<Menu> menus;
    final List<Field> fields;
    private final Branch root;
    private record Branch(Constructor<?> constructor,RecordComponent[] parts,Map<String,Branch> children){
        void read(String prefix,Object source,Map<String,Object> data) throws ReflectiveOperationException {
            for(var part:parts){
                String name=part.getName();
                Object v=part.getAccessor().invoke(source);
                if(children.containsKey(name))children.get(name).read(prefix+name+".",v,data);
                else data.put(prefix+name,v);
            }
        }
        Object compose(String prefix,Map<String,Object> values) throws ReflectiveOperationException {
            var args=new Object[parts.length];
            for(int i=0;i<parts.length;i++){
                String name=parts[i].getName();
                Branch child=children.get(name);
                args[i]=child!=null?child.compose(prefix+name+".",values):values.get(prefix+name);
            }
            return constructor.newInstance(args);
        }
    }
    private Branch bind(String prefix,Class<?> type,Object base,int depth) throws ReflectiveOperationException {
        RecordComponent[] parts=type.getRecordComponents();
        var children=new HashMap<String,Branch>();
        var constructor=type.getConstructor(Arrays.stream(parts).map(RecordComponent::getType).toArray(Class<?>[]::new));
        for(var p:parts){
            String key=prefix+p.getName();
            Object v=p.getAccessor().invoke(base);
            if(depth<4&&v!=null&&p.getType().isRecord()&&Modifier.isPublic(p.getType().getModifiers()))
                children.put(p.getName(),bind(key+".",p.getType(),v,depth+1));
            else byKey.put(key,p);
        }
        return new Branch(constructor,parts,children);
    }
    private final Method current,apply,parse;
    private final Map<String,RecordComponent> byKey=new LinkedHashMap<>();
    private final Map<String,Object> defaults;
    private final Set<String> bound=new HashSet<>();

    VoxSchema(Class<?> config,JsonObject spec,boolean legacy) throws ReflectiveOperationException {
        if(!config.isRecord())throw new NoSuchMethodException("VoxLumen Config must be a record");
        current=config.getMethod("current");
        Method factory=config.getMethod("defaults");
        apply=config.getMethod("apply",config);
        Method parser=null;
        try{parser=config.getMethod("parse",Properties.class);}catch(NoSuchMethodException ignored){}
        parse=parser!=null&&Modifier.isStatic(parser.getModifiers())&&parser.getReturnType()==config?parser:null;
        if(!Modifier.isStatic(current.getModifiers())||!Modifier.isStatic(factory.getModifiers())
                ||!Modifier.isStatic(apply.getModifiers())||current.getReturnType()!=config||factory.getReturnType()!=config)
            throw new NoSuchMethodException("Unsupported VoxLumen configuration API");
        Object base=factory.invoke(null);
        root=bind("",config,base,0);
        defaults=values(base);
        if(spec.get("version").getAsInt()!=1)throw new IllegalArgumentException("Unsupported VoxLumen menu format");
        List<Menu> result=new ArrayList<>();
        var ids=new HashSet<String>();
        for(JsonElement row:spec.getAsJsonArray("menus")){
            var menu=row.getAsJsonObject();
            String id=required(menu,"id");
            if(!ids.add(id))throw new IllegalArgumentException("Duplicate VoxLumen menu "+id);
            var groups=new ArrayList<Group>();
            Set<String> groupIds=new HashSet<>();
            for(JsonElement child:menu.getAsJsonArray("groups")){
                var group=child.getAsJsonObject();
                String groupId=required(group,"id");
                if(!groupIds.add(groupId))throw new IllegalArgumentException("Duplicate VoxLumen group "+groupId);
                var controls=new ArrayList<Field>();
                for(JsonElement option:group.getAsJsonArray("options")){
                    try{
                        if(!option.isJsonObject())continue;
                        var desc=option.getAsJsonObject();
                        String key=required(desc,"id");
                        if(!legacy&&!byKey.containsKey(key)&&desc.has("property"))key=path(desc);
                        var part=byKey.get(key);
                        if(part==null||bound.contains(key))continue;
                        Field f=describe(key,part,desc,legacy);
                        if(f!=null){controls.add(f);bound.add(key);}
                    }catch(ReflectiveOperationException|RuntimeException ignored){
                        // An incompatible option must never be written or prevent unrelated controls loading.
                    }
                }
                if(!controls.isEmpty())groups.add(new Group(groupId,text(group,"label",groupId),List.copyOf(controls)));
            }
            if(!groups.isEmpty())result.add(new Menu(id,text(menu,"label",id),List.copyOf(groups)));
        }
        // Older renderers have no menu description. Surface new, safely inferable settings automatically.
        if(legacy){
            Map<String,List<Field>> detected=new LinkedHashMap<>();
            for(String key:byKey.keySet())if(!bound.contains(key)){
                Field f=describe(key,byKey.get(key),new JsonObject(),true);
                if(f==null)continue;
                int end=key.lastIndexOf('.');
                String group=end<0?"_other":key.substring(0,end);
                detected.computeIfAbsent(group,k->new ArrayList<>()).add(f);
            }
            if(!detected.isEmpty())result.add(new Menu("_other","hyperion.vox.other",
                    detected.entrySet().stream().map(e->new Group(e.getKey(),e.getKey().equals("_other")
                            ?"hyperion.vox.extra":"voxlumen.group."+e.getKey(),List.copyOf(e.getValue()))).toList()));
        }
        if(result.isEmpty())throw new NoSuchFieldException("No compatible VoxLumen settings");
        menus=List.copyOf(result);
        fields=menus.stream().flatMap(m->m.groups().stream()).flatMap(g->g.fields().stream()).toList();
    }
    private String path(JsonObject desc) throws ReflectiveOperationException {
        if(parse==null)return "";
        String key=desc.get("property").getAsString();
        var variants=new ArrayList<String>();
        switch(required(desc,"type")){
            case "toggle"->variants.addAll(List.of("true","false"));
            case "slider"->{
                if(!desc.has("min")||!desc.has("max"))return "";
                variants.add(desc.get("min").getAsString());
                variants.add(desc.get("max").getAsString());
            }
            case "choice"->{
                if(!desc.has("values"))return "";
                for(var v:desc.getAsJsonArray("values"))
                    variants.add((v.isJsonObject()?v.getAsJsonObject().get("value"):v).getAsString());
            }
        }
        Set<String> changed=new HashSet<>();
        for(String v:variants){
            var p=new Properties();
            p.setProperty(key,v);
            var data=values(parse.invoke(null,p));
            for(var e:data.entrySet())if(!Objects.equals(e.getValue(),defaults.get(e.getKey())))changed.add(e.getKey());
        }
        return changed.size()==1?changed.iterator().next():"";
    }
    private static String required(JsonObject desc,String name){
        String value=text(desc,name,"");
        if(value.isBlank())throw new IllegalArgumentException("Missing "+name);
        return value;
    }
    private static String text(JsonObject desc,String name,String fallback){
        return desc.has(name)?desc.get(name).getAsString():fallback;
    }
    private static boolean floating(Class<?> type){
        return type==float.class||type==Float.class||type==double.class||type==Double.class;
    }
    private static Object numericValue(Class<?> type,BigDecimal n){
        if(type==float.class||type==Float.class){
            if(!Float.isFinite(n.floatValue()))throw new IllegalArgumentException("Float overflow");
            return n.floatValue();
        }
        if(type==double.class||type==Double.class){
            if(!Double.isFinite(n.doubleValue()))throw new IllegalArgumentException("Double overflow");
            return n.doubleValue();
        }
        if(type==long.class||type==Long.class)return n.longValueExact();
        if(type==int.class||type==Integer.class)return n.intValueExact();
        if(type==short.class||type==Short.class)return n.shortValueExact();
        if(type==byte.class||type==Byte.class)return n.byteValueExact();
        throw new IllegalArgumentException("Unsupported number");
    }
    private static Class<?> elementType(RecordComponent part){
        var type=part.getType();
        if(type!=List.class&&type!=Set.class)return type;
        if(part.getGenericType() instanceof ParameterizedType p&&p.getActualTypeArguments()[0] instanceof Class<?> c)
            return c;
        throw new IllegalArgumentException("Untyped collection");
    }
    private static Object decode(Class<?> type,JsonElement value){
        if(type==String.class)return value.getAsString();
        if(type.isEnum()){
            for(Object obj:type.getEnumConstants())if(((Enum<?>)obj).name().equals(value.getAsString()))return obj;
            throw new IllegalArgumentException("Unknown enum constant");
        }
        return numericValue(type,value.getAsBigDecimal());
    }
    private Field describe(String key,RecordComponent part,JsonObject desc,boolean legacy){
        Class<?> type=part.getType();
        Object reset=defaults.get(key);
        if(reset==null)return null;
        Item item=new Item(key,text(desc,"label","voxlumen.option."+key),text(desc,"hint","voxlumen.hint."+key),
                text(desc,"unit",""),desc.has("preview")&&desc.get("preview").getAsBoolean(),
                desc.has("titleOnly")&&desc.get("titleOnly").getAsBoolean());
        String kind=text(desc,"type",legacy?"auto":"");
        if(reset instanceof Boolean&&(kind.equals("toggle")||kind.equals("auto")))
            return new Field(item,type,reset,Kind.SWITCH,List.of(),0,1,1);
        if(kind.equals("choice")||kind.equals("auto")&&type.isEnum()){
            Class<?> element=elementType(part);
            var choices=new ArrayList<Choice>();
            if(desc.has("values")){
                Set<Object> seen=new HashSet<>();
                for(JsonElement entry:desc.getAsJsonArray("values")){
                    JsonObject obj=entry.isJsonObject()?entry.getAsJsonObject():new JsonObject();
                    var raw=entry.isJsonObject()?obj.get("value"):entry;
                    if(raw==null||!raw.isJsonPrimitive())return null;
                    Object v=decode(element,raw);
                    if(seen.add(v))choices.add(new Choice(v,text(obj,"label",""),text(obj,"hint","")));
                }
            }else if(element.isEnum()){
                for(Object v:element.getEnumConstants())choices.add(new Choice(v,"",""));
            }else if(legacy&&reset instanceof Number number){
                return infer(item,part,number,desc,true);
            }
            if(choices.isEmpty())return null;
            var supported=choices.stream().map(Choice::value).toList();
            if(reset instanceof Collection<?> c?!supported.containsAll(c):!supported.contains(reset))return null;
            return new Field(item,type,reset,Kind.CHOICE,List.copyOf(choices),0,0,1);
        }
        if(reset instanceof Number n&&(kind.equals("slider")||kind.equals("auto"))){
            if(desc.has("min")&&desc.has("max")&&desc.has("step"))
                return slider(item,type,n,desc.get("min").getAsDouble(),desc.get("max").getAsDouble(),desc.get("step").getAsDouble());
            if(legacy)return infer(item,part,n,desc,false);
        }
        return null;
    }
    private static Field slider(Item item,Class<?> type,Number reset,double lo,double hi,double step){
        double base=reset.doubleValue();
        if(!Double.isFinite(hi-lo)||hi<=lo||!Double.isFinite(step)||step<=0||step>hi-lo
                ||lo+step<=lo||!Double.isFinite(base)||base<lo||base>hi
                ||Math.max(Math.abs(lo),Math.abs(hi))>9007199254740991L)return null;
        numericValue(type,BigDecimal.valueOf(lo));
        numericValue(type,BigDecimal.valueOf(hi));
        if(!floating(type)&&step!=Math.rint(step))return null;
        return new Field(item,type,reset,Kind.NUMBER,List.of(),lo,hi,step);
    }

    private Object parsed(String id,String key,String raw) throws ReflectiveOperationException {
        var p=new Properties();
        p.setProperty(key,raw);
        return values(parse.invoke(null,p)).get(id);
    }
    private Field infer(Item item,RecordComponent part,Number reset,JsonObject desc,boolean discrete){
        if(parse==null)return null;
        String key=item.key();
        String snake=key.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);
        var names=new LinkedHashSet<>(List.of(text(desc,"property",key),key,snake,snake.replace('_','-'),snake.replace('.','_')));
        if(key.contains(".")){
            int dot=key.lastIndexOf('.');
            String name=key.substring(0,dot);
            String suffix=Character.toUpperCase(key.charAt(dot+1))+key.substring(dot+2);
            names.add(name+suffix);
            if(name.endsWith("s"))names.add(name.substring(0,name.length()-1)+suffix);
        }
        for(String prop:names)try{
            var type=part.getType();
            double lo=((Number)parsed(key,prop,"-2147483648")).doubleValue();
            double hi=((Number)parsed(key,prop,"2147483647")).doubleValue();
            if(!Double.isFinite(hi-lo)||hi<=lo||lo<=Integer.MIN_VALUE||hi>=Integer.MAX_VALUE
                    ||lo>reset.doubleValue()||hi<reset.doubleValue())continue;
            if(!floating(type)&&hi-lo<=64){
                Set<Object> choices=new LinkedHashSet<>();
                for(int n=(int)lo;n<=hi;n++)choices.add(parsed(key,prop,Integer.toString(n)));
                if(choices.size()<2)continue;
                if(discrete||choices.size()<=3||choices.size()!=hi-lo+1)
                    return new Field(item,type,reset,Kind.CHOICE,choices.stream().map(v->new Choice(v,"","")).toList(),lo,hi,1);
            }
            double step=floating(type)?Math.pow(10,Math.floor(Math.log10((hi-lo)/100))):1;
            if(desc.has("step"))step=desc.get("step").getAsDouble();
            return slider(item,type,reset,lo,hi,step);
        }catch(ReflectiveOperationException|RuntimeException ignored){
            // Parsers in older releases may reject unrecognised property names or out-of-range numbers.
        }
        return null;
    }
    private Map<String,Object> values(Object source) throws ReflectiveOperationException {
        var data=new LinkedHashMap<String,Object>();
        root.read("",source,data);
        return data;
    }
    Map<String,Object> read() throws ReflectiveOperationException {
        return values(current.invoke(null));
    }
    Object compose(Map<String,Object> values) throws ReflectiveOperationException {
        return root.compose("",values);
    }
    void save(Map<String,Object> changes) throws ReflectiveOperationException {
        Map<String,Object> data=read();
        for(Field f:fields)if(changes.containsKey(f.key()))data.put(f.key(),changes.get(f.key()));
        Object result=apply.invoke(null,compose(data));
        if(Boolean.FALSE.equals(result))throw new IllegalStateException("VoxLumen rejected the configuration");
    }
}
