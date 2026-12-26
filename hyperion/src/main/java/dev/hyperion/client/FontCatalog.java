package dev.hyperion.client;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

/** Only scan font directories when the picker is opened. Do not initialize a rasterizer per file. */
final class FontCatalog {
    private static final ExecutorService scanner=Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon(true).name("Hyperion font index").factory());
    record Entry(Path path,String label,String search,boolean system){
        String filename(){return path.getFileName().toString();}
        String format(){
            String f=filename();
            return f.substring(f.lastIndexOf('.')+1).toUpperCase(Locale.ROOT);
        }
        static Entry of(Path path,String title,boolean system){
            return new Entry(path,title,UiLang.fold(title+" "+path.getFileName()),system);
        }
    }
    static CompletableFuture<List<Entry>> discover(List<Path> recent){
        return CompletableFuture.supplyAsync(()->{
            var results=new LinkedHashMap<Path,Entry>();
            scan(FontLibrary.DIRECTORY,1,false,results);
            String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);
            Path user=Path.of(System.getProperty("user.home","."));
            if(os.startsWith("windows")){
                scan(NativeType.OS,1,true,results);
                String local=System.getenv("LOCALAPPDATA");
                if(local!=null)scan(Path.of(local,"Microsoft","Windows","Fonts"),1,true,results);
            }else if(os.startsWith("mac")){
                for(var path:List.of(user.resolve("Library/Fonts"),Path.of("/System/Library/Fonts"),Path.of("/Library/Fonts")))
                    scan(path,3,true,results);
            }else{
                for(var path:List.of(user.resolve(".local/share/fonts"),user.resolve(".fonts"),Path.of("/usr/local/share/fonts"),Path.of("/usr/share/fonts")))
                    scan(path,6,true,results);
            }
            for(Path path:recent)add(path,false,results);
            return results.values().stream().sorted(Comparator.comparing(Entry::label,String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Entry::filename,String.CASE_INSENSITIVE_ORDER)).toList();
        },scanner);
    }
    private static void scan(Path directory,int depth,boolean system,Map<Path,Entry> results){
        if(!Files.isDirectory(directory))return;
        try(Stream<Path> files=Files.walk(directory,depth)){
            files.filter(FontLibrary::accepts).limit(4096).forEach(path->add(path,system,results));
        }catch(IOException|UncheckedIOException|SecurityException ignored){}
    }
    private static void add(Path file,boolean system,Map<Path,Entry> results){
        Path path=file.toAbsolutePath().normalize();
        if(results.containsKey(path))return;
        try{
            if(!Files.isRegularFile(path)||Files.size(path)>FontLibrary.MAX_BYTES)return;
            Entry entry=describe(path,system);
            if(entry!=null)results.put(path,entry);
        }catch(IOException|RuntimeException ignored){}
    }
    // Read the bounded OpenType name table, including localized full names and aliases.
    // The first face of a TTC matches both Font.createFont and FT_New_Memory_Face(..., 0).
    private static Entry describe(Path path,boolean system)throws IOException{
        try(var in=new RandomAccessFile(path.toFile(),"r")){
            int tag=in.readInt();
            if(tag==0x74746366){
                in.seek(12);
                long first=Integer.toUnsignedLong(in.readInt());
                in.seek(first);
                tag=in.readInt();
            }
            if(tag!=0x00010000&&tag!=0x4f54544f&&tag!=0x74727565)return null;
            int tables=in.readUnsignedShort();
            if(tables>512)return null;
            in.skipBytes(6);
            long base=-1,size=0;
            for(int i=0;i<tables;i++){
                if(in.readInt()!=0x6e616d65){in.skipBytes(12);continue;}
                in.skipBytes(4);
                base=Integer.toUnsignedLong(in.readInt());
                size=Integer.toUnsignedLong(in.readInt());
                break;
            }
            if(base<0||size<6||base+size>in.length())return null;
            in.seek(base+2);
            int count=Math.min(512,in.readUnsignedShort());
            long strings=base+in.readUnsignedShort();
            Set<String> aliases=new LinkedHashSet<>();
            int best=-1;
            String label=path.getFileName().toString();
            String locale=Locale.getDefault().getLanguage();
            int lang=switch(locale){case "zh"->0x804;case "ru"->0x419;case "fr"->0x40c;default->0x409;};
            for(int i=0;i<count&&6+(i+1)*12<=size;i++){
                in.seek(base+6L+i*12L);
                int platform=in.readUnsignedShort();
                in.skipBytes(2);
                int language=in.readUnsignedShort(),kind=in.readUnsignedShort();
                int length=in.readUnsignedShort();
                long offset=strings+in.readUnsignedShort();
                if((platform!=3&&platform!=0)||(kind!=1&&kind!=4&&kind!=6&&kind!=16)
                        ||length<2||length>384||(length&1)!=0||offset+length>base+size)continue;
                in.seek(offset);
                byte[] raw=new byte[length];
                in.readFully(raw);
                String name=new String(raw,StandardCharsets.UTF_16BE).strip();
                if(name.isBlank()||name.chars().anyMatch(Character::isISOControl))continue;
                int score=(kind==4?12:kind==6?0:4)+(language==lang?3:language==0x409?2:0);
                if(score>best){best=score;label=name;}
                if(aliases.size()<32||language==lang||language==0x409)aliases.add(name);
            }
            return new Entry(path,label,UiLang.fold(label+" "+path.getFileName()+" "+String.join(" ",aliases)),system);
        }
    }
    private FontCatalog(){}
}
