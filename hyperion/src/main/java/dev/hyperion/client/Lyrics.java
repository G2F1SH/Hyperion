package dev.hyperion.client;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import net.fabricmc.loader.api.FabricLoader;

final class Lyrics {
    static final int MAX=2*1024*1024;
    private static final Pattern TAG=Pattern.compile("\\[(\\d{1,4}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET=Pattern.compile("(?i)\\[offset:\\s*([+-]?\\d{1,7})\\s*\\]");
    private static final Pattern WORD=Pattern.compile("<\\d{1,4}:\\d{1,2}(?:[.:]\\d{1,3})?>");
    private static final Pattern FILENAME=Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
    static final Lyrics EMPTY=new Lyrics(new TreeMap<>(),0);
    private final NavigableMap<Long,String> lines;
    private final int bias;
    private Lyrics(NavigableMap<Long,String> lines,int bias){this.lines=lines;this.bias=bias;}
    boolean empty(){return lines.isEmpty();}
    boolean usable(long durationSeconds){
        int count=0;
        for(var e:lines.entrySet()){
            if(durationSeconds>0&&e.getKey()>durationSeconds*1000+2500)break;
            if(!e.getValue().isBlank()&&++count>=2)return true;
        }
        return false;
    }
    static Lyrics current(String line){
        return line.isBlank()?EMPTY:new Lyrics(new TreeMap<>(Map.of(0L,line)),0);
    }
    String at(long position,int adjustment){
        var line=lines.floorEntry(position+bias+adjustment);
        return line==null?"":line.getValue();
    }
    static Path root(){
        return FabricLoader.getInstance().getConfigDir().resolve("hyperion/lyrics");
    }
    private static String key(String s){
        String value=FILENAME.matcher(Normalizer.normalize(s,Normalizer.Form.NFKC)).replaceAll("");
        return value.replaceAll("[\\s　_\\-·]+","").toLowerCase(Locale.ROOT);
    }
    static Path match(Path root,String artist,String title)throws IOException{
        if(!Files.isDirectory(root)||title.isBlank())return null;
        String t=key(title),a=key(artist);
        if(t.isEmpty())return null;
        Path candidate=null,alternate=null;
        String basic=key(OnlineLyrics.baseTitle(Normalizer.normalize(title,Normalizer.Form.NFKC)));
        String primary=key(OnlineLyrics.firstArtist(Normalizer.normalize(artist,Normalizer.Form.NFKC)));
        try(var paths=Files.newDirectoryStream(root)){
            int n=0;
            for(var path:paths){
                if(++n>12000)break;
                String name=path.getFileName().toString();
                if(!name.toLowerCase(Locale.ROOT).endsWith(".lrc")||!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))continue;
                String stem=key(name.substring(0,name.length()-4));
                if(stem.equals(a+t)||stem.equals(t+a))return path;
                if(stem.equals(t))candidate=path;
                else if(!basic.isEmpty()&&!primary.isEmpty()&&
                    (stem.equals(primary+basic)||stem.equals(basic+primary)))alternate=path;
            }
        }
        return candidate!=null?candidate:alternate;
    }
    static Lyrics read(Path file)throws IOException{
        if(file==null||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>MAX)return EMPTY;
        byte[] bytes;
        try(var input=Files.newInputStream(file)){bytes=input.readNBytes(MAX+1);}
        if(bytes.length>MAX)return EMPTY;
        String s;
        if(bytes.length>=2&&((bytes[0]==-1&&bytes[1]==-2)||(bytes[0]==-2&&bytes[1]==-1)))
            s=new String(bytes,StandardCharsets.UTF_16);
        else try{s=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();}
        catch(CharacterCodingException e){s=new String(bytes,Charset.forName("GB18030"));}
        return parse(s);
    }
    static Lyrics parse(String source){
        TreeMap<Long,String> map=new TreeMap<>();
        int offset=0;
        var shift=OFFSET.matcher(source);
        if(shift.find())offset=Integer.parseInt(shift.group(1));
        for(String line:source.split("\\R")){
            if(line.length()>4000||map.size()>30000)continue;
            var tag=TAG.matcher(line);
            ArrayList<Long> starts=new ArrayList<>();
            int end=0;
            while(tag.find()){
                int sec=Integer.parseInt(tag.group(2));
                if(sec>=60)continue;
                String fraction=tag.group(3);
                int millis=fraction==null?0:Integer.parseInt((fraction+"000").substring(0,3));
                starts.add((60L*Integer.parseInt(tag.group(1))+sec)*1000+millis);
                end=tag.end();
            }
            if(starts.isEmpty())continue;
            String content=WORD.matcher(line.substring(end)).replaceAll("").strip();
            if(content.length()>512)content=content.substring(0,content.offsetByCodePoints(0,240));
            for(long t:starts)map.putIfAbsent(t,content);
        }
        if(map.values().stream().allMatch(String::isBlank))return EMPTY;
        return new Lyrics(map,offset);
    }
    static boolean importFile(Path source)throws IOException{
        if(!source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".lrc")||read(source).empty())return false;
        Path root=Files.createDirectories(root());
        Path destination=root.resolve(source.getFileName());
        if(Files.exists(destination,LinkOption.NOFOLLOW_LINKS))return Files.isSameFile(source,destination);
        Files.copy(source,destination);
        return true;
    }
}
