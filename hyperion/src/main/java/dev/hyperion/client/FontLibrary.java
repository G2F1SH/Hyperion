package dev.hyperion.client;

import java.awt.Font;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;

final class FontLibrary {
    private static volatile Font custom;
    private static Path source;
    private static boolean loaded;
    static synchronized void load(Appearance pref){
        if(loaded)return;
        loaded=true;
        String saved=pref.extra("font.file","");
        if(!saved.isEmpty())try{open(Path.of(saved));}catch(Exception ignored){Detail.FONT.set(0);}
    }
    static synchronized void open(Path path)throws Exception{
        String name=path.getFileName().toString().toLowerCase(Locale.ROOT);
        if(!name.endsWith(".ttf")&&!name.endsWith(".otf")||!Files.isRegularFile(path)||Files.size(path)>128L*1024*1024)
            throw new IOException("Font file");
        Font chosen;
        try(var in=Files.newInputStream(path)){chosen=Font.createFont(Font.TRUETYPE_FONT,in);}
        custom=chosen;source=path.toAbsolutePath().normalize();
    }
    record Choice(Font face,Path path){}
    static Choice snapshot(){return new Choice(custom,source);}
    static void restore(Choice choice){custom=choice.face;source=choice.path;}
    static void save(Appearance p){p.extraValue("font.file",source==null?null:source.toString());}
    static Font current(){return Detail.FONT.on()?custom:null;}
    static String title(){return current()==null?UiLang.tr("detail.font_default"):current().getFontName();}
    static Path path(){return current()==null?null:source;}
    private FontLibrary(){}
}
