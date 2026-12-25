package dev.hyperion.client;

import com.google.gson.JsonParser;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Resolve at display time so a language reload also updates existing UI models. */
final class UiLang {
    static String tr(String id){
        return Language.getInstance().getOrDefault("hyperion."+id,id);
    }
    static String format(String id,Object... args){
        return Component.translatable("hyperion."+id,args).getString();
    }
    static String label(String id){
        return id.startsWith("@")?tr(id.substring(1)):id;
    }
    static String searchLabels(String id){
        if(!id.startsWith("@"))return id;
        String key="hyperion."+id.substring(1);
        return label(id)+" "+SearchIndex.aliases.getOrDefault(key,"");
    }
    private static final class SearchIndex {
        static final Map<String,String> aliases=new HashMap<>();
        static {
            for(String locale:List.of("en_us","zh_cn")){
                try(var stream=UiLang.class.getResourceAsStream("/assets/hyperion/lang/"+locale+".json")){
                    if(stream==null)continue;
                    try(var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){
                        JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e->{
                            if(e.getKey().startsWith("hyperion."))aliases.merge(e.getKey(),e.getValue().getAsString(),(a,b)->a+" "+b);
                        });
                    }
                }catch(IOException|RuntimeException e){HyperionClient.report(e);}
            }
        }
    }
    // Strip Latin accents only. Cyrillic й and и must remain distinct.
    private static final Pattern ACCENTS=Pattern.compile("(?<=\\p{IsLatin})\\p{M}+");
    static String fold(String s){
        String lower=s.toLowerCase(Locale.ROOT).replace('ё','е').replace('’','\'').replace("œ","oe");
        return Normalizer.normalize(ACCENTS.matcher(Normalizer.normalize(lower,Normalizer.Form.NFD)).replaceAll(""),Normalizer.Form.NFC);
    }
    private UiLang(){}
}
