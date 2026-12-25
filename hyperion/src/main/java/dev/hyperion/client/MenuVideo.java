package dev.hyperion.client;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

/** A decoder owns its subprocess and three buffers. Only the render thread takes a frame. */
final class MenuVideo implements AutoCloseable {
    static final int FPS=30;
    static final class MissingDecoder extends IOException {}
    record Frame(int width,int height,byte[] rgba){}
    private final ArrayBlockingQueue<Frame> spare=new ArrayBlockingQueue<>(3);
    private final AtomicReference<Frame> latest=new AtomicReference<>();
    private final Thread worker;
    private volatile boolean closed;
    private volatile Process process;
    private volatile long heartbeat=System.nanoTime();
    private volatile String error="";

    MenuVideo(Path file){
        worker=Thread.ofPlatform().daemon().name("Hyperion video").unstarted(()->decode(file));
        worker.start();
    }
    String error(){
        if(!closed&&error.isEmpty()&&System.nanoTime()-heartbeat>12_000_000_000L){
            error="layout.bad_video";
            close();
        }
        return error;
    }
    Frame take(){return latest.getAndSet(null);}
    void recycle(Frame f){if(f!=null)spare.offer(f);}
    @Override public void close(){
        closed=true;
        Process p=process;
        if(p!=null)p.destroyForcibly();
        worker.interrupt();
        latest.set(null);
    }

    private static Path executable()throws MissingDecoder{
        String override=System.getProperty("hyperion.ffmpeg",System.getenv("HYPERION_FFMPEG"));
        if(override!=null&&!override.isBlank()){
            try{
                Path p=Path.of(override);
                if(p.isAbsolute()&&Files.isRegularFile(p)&&Files.isExecutable(p))return p;
            }catch(InvalidPathException ignored){}
            throw new MissingDecoder();
        }
        boolean windows=File.separatorChar=='\\';
        for(String dir:System.getenv().getOrDefault("PATH","").split(File.pathSeparator)){
            try{
                Path p=Path.of(dir.replace("\"","")).resolve(windows?"ffmpeg.exe":"ffmpeg");
                if(p.isAbsolute()&&Files.isRegularFile(p)&&Files.isExecutable(p))return p;
            }catch(InvalidPathException ignored){}
        }
        if(windows){
            String local=System.getenv("LOCALAPPDATA");
            if(local!=null){
                Path root=Path.of(local,"Programs","Python");
                if(Files.isDirectory(root))try(var installs=Files.newDirectoryStream(root,"Python3*")){
                    for(Path install:installs){
                        Path bin=install.resolve("Lib/site-packages/imageio_ffmpeg/binaries");
                        if(Files.isDirectory(bin))try(var binaries=Files.newDirectoryStream(bin,"ffmpeg-win-*.exe")){
                            for(Path exe:binaries)if(Files.isRegularFile(exe)&&Files.isExecutable(exe))return exe;
                        }
                    }
                }catch(IOException ignored){}
            }
        }
        throw new MissingDecoder();
    }
    static String container(String name){
        int dot=name.lastIndexOf('.');
        if(dot<0)return "";
        return switch(name.substring(dot).toLowerCase(Locale.ROOT)){
            case ".mp4",".mov",".m4v"->"mov";
            case ".mkv",".webm"->"matroska";
            case ".avi"->"avi";
            default->"";
        };
    }
    private static Process launch(Path file,boolean probe)throws IOException{
        String format=container(file.getFileName().toString());
        if(format.isEmpty()||!Files.isRegularFile(file))throw new IOException("Invalid video");
        var args=new ArrayList<>(List.of(executable().toString(),"-nostdin","-hide_banner","-loglevel","error",
            "-protocol_whitelist","file","-threads","2","-max_pixels","36000000","-f",format));
        if(!probe)Collections.addAll(args,"-stream_loop","-1");
        Collections.addAll(args,"-i",file.toAbsolutePath().toString(),"-map","0:V:0","-an","-sn","-dn",
            "-filter_threads","1","-threads","1");
        if(probe)Collections.addAll(args,"-frames:v","1","-abort_on","empty_output","-f","null","-");
        else Collections.addAll(args,"-vf","fps="+FPS+",scale=w='max(1,round(min(min(1920,iw*sar),1080*dar)))'"
            +":h='max(1,round(min(min(1080,ih),1920/dar)))':flags=bilinear,setsar=1",
            "-pix_fmt","rgba","-c:v","pam","-f","image2pipe","pipe:1");
        return new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }
    static void validate(Path file)throws IOException,InterruptedException{
        Process p=launch(file,true);
        try{
            if(!p.waitFor(12,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("No video frames");
        }finally{p.destroyForcibly();}
    }
    private void decode(Path file){
        try{
            Process p=process=launch(file,false);
            if(closed)return;
            try(var in=new BufferedInputStream(p.getInputStream(),65536)){
                int width=0,height=0;
                long next=0;
                byte[] header=new byte[256];
                while(!closed){
                    // PAM records are self-delimiting, including after FFmpeg applies rotation.
                    int len=0;
                    for(int lines=0;lines<7;){
                        int b=in.read();
                        if(b<0||len==header.length)throw new EOFException("Incomplete PAM header");
                        header[len++]=(byte)b;
                        if(b=='\n')lines++;
                    }
                    String[] parts=new String(header,0,len,StandardCharsets.US_ASCII).split("\n");
                    if(!parts[0].equals("P7")||!parts[3].equals("DEPTH 4")||!parts[4].equals("MAXVAL 255")
                            ||!parts[5].equals("TUPLTYPE RGB_ALPHA")||!parts[6].equals("ENDHDR"))throw new IOException("Invalid PAM");
                    int w=Integer.parseInt(parts[1].substring(6)),h=Integer.parseInt(parts[2].substring(7));
                    if(w<1||w>1920||h<1||h>1080)throw new IOException("Invalid video size");
                    if(width==0){
                        width=w;height=h;
                        for(int i=0;i<3;i++)spare.add(new Frame(w,h,new byte[w*h*4]));
                    }else if(w!=width||h!=height)throw new IOException("Video dimensions changed");
                    Frame f=spare.take();
                    // Oversized reads on Windows allocate a frame-sized temporary for every short pipe read.
                    for(int offset=0;offset<f.rgba.length;){
                        int n=in.read(f.rgba,offset,Math.min(65536,f.rgba.length-offset));
                        if(n<0)throw new EOFException("Incomplete frame");
                        offset+=n;
                    }
                    long wait;
                    while(!closed&&(wait=next-System.nanoTime())>0)LockSupport.parkNanos(wait);
                    if(closed)return;
                    heartbeat=System.nanoTime();
                    next=(next==0?heartbeat:Math.max(next,heartbeat-50_000_000L))+1_000_000_000L/FPS;
                    recycle(latest.getAndSet(f));
                }
            }
        }catch(MissingDecoder missing){error="layout.no_decoder";}
        catch(IOException|InterruptedException|RuntimeException ex){if(!closed)error="layout.bad_video";}
        finally{
            Process p=process;
            if(p!=null)p.destroyForcibly();
            process=null;
        }
    }
}
