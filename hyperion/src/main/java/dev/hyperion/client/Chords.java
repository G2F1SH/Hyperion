package dev.hyperion.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class Chords {
    private static final Map<KeyMapping,Integer> bindings=new IdentityHashMap<>();
    private static final Map<String,Integer> claimed=new HashMap<>();
    private static boolean loaded;
    private Chords(){}
    static int normalize(int mask){
        return ((mask&MOD_CONTROL)!=0?1:0)|((mask&MOD_SHIFT)!=0?2:0)|((mask&MOD_ALT)!=0?4:0)|((mask&MOD_SUPER)!=0?8:0);
    }
    static boolean modifier(int code){
        return switch(code){
            case KEY_LCONTROL,KEY_RCONTROL,KEY_LSHIFT,KEY_RSHIFT,KEY_LALT,KEY_RALT,KEY_LGUI,KEY_RGUI->true;
            default->false;
        };
    }
    public static String prefix(int bits){
        return ((bits&1)==0?"":"Ctrl+")+((bits&2)==0?"":"Shift+")+((bits&4)==0?"":"Alt+")+((bits&8)==0?"":"Super+");
    }
    public static int required(KeyMapping k){return bindings.getOrDefault(k,0);}
    private static void rebuild(){
        claimed.clear();
        bindings.forEach((key,bits)->claimed.merge(key.saveString(),1<<bits,(a,b)->a|b));
    }
    static void load(Options options){
        if(loaded)return;
        var prefs=HyperionClient.preferences;
        for(var k:options.keyMappings){
            if(k.isUnbound()||k.getName().startsWith("key.jei."))continue;
            String value=prefs.extra("chord."+k.getName(),"");
            int pos=value.indexOf('|');
            if(pos<=0||!value.substring(pos+1).equals(k.saveString()))continue;
            try{
                int bits=Integer.parseInt(value.substring(0,pos));
                if(bits>0&&bits<16)bindings.put(k,bits);
            }catch(NumberFormatException ignored){}
        }
        rebuild();loaded=true;
    }
    static void assign(KeyMapping key,InputConstants.Key binding,int modifiers){
        int bits=binding.equals(UNKNOWN)?0:normalize(modifiers);
        key.setKey(binding);
        key.setDown(false);
        while(key.consumeClick()){}
        if(bits!=0)bindings.put(key,bits);
        else bindings.remove(key);
        HyperionClient.preferences.extraValue("chord."+key.getName(),bits==0?null:bits+"|"+key.saveString());
        rebuild();
    }
    public static void clear(KeyMapping k){
        if(!loaded||bindings.remove(k)==null)return;
        HyperionClient.preferences.extraValue("chord."+k.getName(),null);
        rebuild();
    }
    private static int held(){
        return (isKeyDown(KEY_LCONTROL)||isKeyDown(KEY_RCONTROL)?1:0)
            |(isKeyDown(KEY_LSHIFT)||isKeyDown(KEY_RSHIFT)?2:0)
            |(isKeyDown(KEY_LALT)||isKeyDown(KEY_RALT)?4:0)
            |(isKeyDown(KEY_LGUI)||isKeyDown(KEY_RGUI)?8:0);
    }
    public static boolean accepts(KeyMapping k,int modifiers){
        if(bindings.isEmpty())return true;
        Integer variants=claimed.get(k.saveString());
        if(variants==null||k.getName().startsWith("key.jei."))return true;
        int actual=modifiers<0?held():normalize(modifiers);
        int want=required(k);
        return want!=0?actual==want:(variants&(1<<actual))==0;
    }
    public static void releaseMissing(){
        if(bindings.isEmpty())return;
        int now=held();
        for(var entry:bindings.entrySet())if(entry.getValue()!=now&&entry.getKey().isDown())entry.getKey().setDown(false);
    }
}
