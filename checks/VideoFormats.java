package dev.hyperion.client;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class VideoFormats {
    static final Path root=Path.of("fixtures");
    static final String exe=System.getProperty("hyperion.ffmpeg");
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    static void ffmpeg(String... args)throws Exception{
        ArrayList<String> params=new ArrayList<>(List.of(exe,"-nostdin","-loglevel","error","-y"));
        Collections.addAll(params,args);
        Process process=new ProcessBuilder(params).inheritIO().start();
        check(process.waitFor(30,TimeUnit.SECONDS)&&process.exitValue()==0,"test clip "+params);
    }
    static Path make(String name,String shape,String codec)throws Exception{
        Path file=root.resolve(name);
        ffmpeg("-f","lavfi","-i","testsrc2=size="+shape+":rate=20:duration=0.6","-an","-threads","2","-c:v",codec,"-pix_fmt","yuv420p",file.toString());
        return file;
    }
    static void read(Path file,int w,int h)throws Exception{
        MenuVideo.validate(file);
        long start=System.nanoTime(),first=0,end=0;
        int frames=0;
        var samples=new HashSet<Integer>();
        try(MenuVideo movie=new MenuVideo(file)){
            while(frames<38&&System.nanoTime()-start<12_000_000_000L){
                check(movie.error().isEmpty(),"decode error "+movie.error()+" "+file);
                var frame=movie.take();
                if(frame==null){Thread.sleep(1);continue;}
                if(first==0)first=System.nanoTime();
                check(frame.width()==w&&frame.height()==h,"geometry "+file+" got "+frame.width()+"x"+frame.height());
                check(frame.rgba().length==w*h*4,"frame size");
                int hash=0;
                for(int i=0;i<frame.rgba().length;i+=1204)hash=31*hash+frame.rgba()[i];
                samples.add(hash);
                movie.recycle(frame);
                frames++;
                end=System.nanoTime();
            }
        }
        check(frames==38&&samples.size()>4,"loop "+file+" "+frames+" "+samples.size());
        double fps=1e9*(frames-1)/(end-first);
        System.out.printf(Locale.ROOT,"PASS %s %dx%d %d unique, first %.0f ms, %.1f fps%n",file,w,h,samples.size(),(first-start)*1e-6,fps);
    }
    public static void main(String[] argv)throws Exception{
        Files.createDirectories(root);
        read(make("large.mp4","3840x2160","libx264"),1920,1080);
        read(make("phone.m4v","720x1280","libx264"),608,1080);
        read(make("wide.webm","960x360","libvpx-vp9"),960,360);
        read(make("short.mkv","480x270","libx264"),480,270);
        read(make("film.avi","320x240","mpeg4"),320,240);
        read(make("silent.mov","384x216","libx264"),384,216);
        Path rotated=root.resolve("rotated.mp4");
        ffmpeg("-display_rotation","90","-i",root.resolve("silent.mov").toString(),"-c","copy",rotated.toString());
        read(rotated,216,384);
        for(int pass=0;pass<4;pass++){
            var workers=new ArrayList<Thread>();
            var field=MenuVideo.class.getDeclaredField("worker");
            field.setAccessible(true);
            for(int i=0;i<10;i++)try(MenuVideo temporary=new MenuVideo(rotated)){
                workers.add((Thread)field.get(temporary));
                Thread.sleep(5+pass*15);
            }
            long start=System.nanoTime();
            // A just-closed worker can still be inside ProcessBuilder.start() on Windows.
            // Wait for that worker to finish its cleanup before checking the process tree.
            for(Thread worker:workers){
                long remaining=5_000_000_000L-(System.nanoTime()-start);
                if(remaining>0)worker.join(Math.max(1L,remaining/1_000_000L));
                check(!worker.isAlive(),"decoder worker still alive");
            }
            for(int i=0;i<250&&ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive);i++){
                if(i==10||i==100||i==249)ProcessHandle.current().children().forEach(p->System.out.println("waiting for "+p.pid()+" "+p.info().command()));
                Thread.sleep(20);
            }
            System.out.println("shutdown pass "+pass+" took "+(System.nanoTime()-start)/1000000+" ms");
            check(ProcessHandle.current().children().noneMatch(ProcessHandle::isAlive),"orphan decoder");
        }
        System.out.println("HYPERION_FORMATS_OK");
    }
}
