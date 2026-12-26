package dev.hyperion.client;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import net.fabricmc.loader.api.FabricLoader;

/** Only an explicit save writes font paths. Previews never copy or change the source font. */
final class FontLibrary {
    static final long MAX_BYTES=128L*1024*1024;
    private static final int RECENT=12;
    static final Path DIRECTORY=FabricLoader.getInstance().getConfigDir().resolve("hyperion/fonts").toAbsolutePath().normalize();
    record Choice(Font face,Path path,ByteBuffer bytes){}
    static final Choice BUILTIN=new Choice(null,null,null);
    private static volatile Choice selected=BUILTIN;
    private static boolean unavailable;
    private static final ExecutorService loader=Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon(true).name("Hyperion font loader").factory());

    static void load(Appearance preferences){
        selected=BUILTIN;
        unavailable=false;
        if(!Detail.FONT.on())return;
        try{
            selected=read(Path.of(preferences.extra("font.file","")));
        }catch(IOException|RuntimeException|LinkageError|java.awt.AWTError ex){
            Detail.FONT.set(0);
            unavailable=true;
        }
    }
    static boolean accepts(Path path){
        if(path==null||path.getFileName()==null)return false;
        String s=path.getFileName().toString().toLowerCase(Locale.ROOT);
        return s.endsWith(".ttf")||s.endsWith(".otf")||s.endsWith(".ttc");
    }
    private static Choice read(Path path)throws IOException{
        Path file=path.toAbsolutePath().normalize();
        if(!accepts(file)||!Files.isRegularFile(file)||Files.size(file)>MAX_BYTES)throw new IOException("Invalid font file");
        byte[] raw;
        try(var stream=Files.newInputStream(file)){raw=stream.readNBytes((int)MAX_BYTES+1);}
        if(raw.length<12||raw.length>MAX_BYTES)throw new IOException("Invalid font size");
        try{
            // Java and FreeType must use the exact same bytes, including face zero of collections.
            Font font=Font.createFont(Font.TRUETYPE_FONT,new ByteArrayInputStream(raw));
            if(font.getNumGlyphs()<2)throw new IOException("Empty font");
            return new Choice(font,file,ByteBuffer.allocateDirect(raw.length).put(raw).flip());
        }catch(FontFormatException ex){throw new IOException("Invalid font format",ex);}
    }
    static CompletableFuture<Choice> request(Path file){
        return CompletableFuture.supplyAsync(()->{
            try{return read(file);}
            catch(IOException ex){throw new CompletionException(ex);}
        },loader);
    }
    static void activate(Choice choice){
        selected=Objects.requireNonNull(choice);
        Detail.FONT.set(choice.face()==null?0:1);
        GameText.invalidate();
    }
    static Choice active(){return Detail.FONT.on()?selected:BUILTIN;}
    static Choice snapshot(){return selected;}
    static void restore(Choice choice){selected=choice;}
    static boolean unavailable(){return unavailable;}
    static Font current(){return active().face();}
    static Path path(){return active().path();}
    static String title(){
        Font f=current();
        return f==null?UiLang.tr("detail.font_default"):f.getFontName();
    }
    static List<Path> recent(Appearance prefs){
        LinkedHashSet<Path> paths=new LinkedHashSet<>();
        for(int i=-1;i<RECENT;i++){
            String saved=prefs.extra(i<0?"font.file":"font.recent."+i,"");
            if(saved.isBlank())continue;
            try{
                Path p=Path.of(saved).toAbsolutePath().normalize();
                if(accepts(p))paths.add(p);
            }catch(InvalidPathException ignored){}
        }
        return List.copyOf(paths);
    }
    static void settings(Appearance prefs,Map<String,String> updates){
        Path current=path();
        var paths=new LinkedHashSet<Path>();
        if(current!=null)paths.add(current);
        paths.addAll(recent(prefs));
        updates.put("font.file",current==null?null:current.toString());
        int index=0;
        for(var path:paths){
            if(index==RECENT)break;
            updates.put("font.recent."+index++,path.toString());
        }
        while(index<RECENT)updates.put("font.recent."+index++,null);
    }
    static void saved(){unavailable=false;}
    private FontLibrary(){}
}
