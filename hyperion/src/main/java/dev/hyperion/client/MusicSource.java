package dev.hyperion.client;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

interface MusicSource extends AutoCloseable {
    record Song(String title,String artist,long position,long duration,double rate,long observed,
                int[] cover,Lyrics lyrics,OnlineLyrics.Status status){
        Song(String title,String artist,long position,long duration,double rate,long observed,int[] cover,Lyrics lyrics){
            this(title,artist,position,duration,rate,observed,cover,lyrics,
                    lyrics.empty()?OnlineLyrics.Status.OFFLINE:OnlineLyrics.Status.LOCAL);
        }
        long positionAt(long now){
            long p=position+Math.max(0,Math.round((now-observed)*rate/1_000_000.0));
            return duration>0?Math.min(p,duration):p;
        }
    }
    void configure(boolean active,boolean art,boolean lyrics);
    default void configure(boolean active,boolean art,boolean lyrics,boolean online){configure(active,art,lyrics);}
    Song current();
    @Override void close();
    interface Reader extends AutoCloseable {
        WindowsMedia.Track read(boolean artwork,boolean includePaused);
        @Override void close();
    }

    /** A single worker owns WinRT, file I/O and image decoding. No playback commands. */
    final class Local implements MusicSource {
        static final int SIDE=96;
        private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->
            Thread.ofPlatform().daemon(true).name("Hyperion media").unstarted(r));
        private volatile boolean enabled,art,sync;
        private volatile Song snapshot;
        private final OnlineLyrics online=new OnlineLyrics();
        private OnlineLyrics.Query query;
        private boolean musicApp;
        private boolean started,closed,reported;
        private final java.util.function.Supplier<? extends Reader> factory;
        private Reader backend;
        private PublishedLyrics published;
        private byte[] previousArt;
        private int[] cover;
        private Lyrics lyrics=Lyrics.EMPTY;
        private Path path;
        private String last="";
        private long checkFiles,fileStamp,retry;
        Local(){this(WindowsMedia::new);}
        Local(java.util.function.Supplier<? extends Reader> factory){this.factory=factory;}
        @Override public void configure(boolean active,boolean artwork,boolean wantLyrics){
            configure(active,artwork,wantLyrics,false);
        }
        @Override public void configure(boolean active,boolean artwork,boolean wantLyrics,boolean allowNetwork){
            if(closed)return;
            enabled=active;art=artwork;sync=wantLyrics;
            online.enable(active&&wantLyrics&&allowNetwork);
            if(!active)snapshot=null;
            if(active&&!started&&System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows")){
                started=true;
                worker.scheduleWithFixedDelay(this::poll,0,380,TimeUnit.MILLISECONDS);
            }
        }
        @Override public Song current(){
            Song s=snapshot;
            return enabled&&s!=null&&System.nanoTime()-s.observed()<4_000_000_000L?s:null;
        }
        private void release(){
            if(backend!=null){backend.close();backend=null;}
            last="";cover=null;previousArt=null;lyrics=Lyrics.EMPTY;path=null;fileStamp=checkFiles=0;
            snapshot=null;published=null;query=null;online.stop();
        }
        private void poll(){
            try{
                if(!enabled){if(backend!=null)release();return;}
                long now=System.nanoTime();
                if(now<retry)return;
                if(backend==null)backend=factory.get();
                var t=backend.read(art,false);
                if(!enabled||t==null||!t.playing()){snapshot=null;online.stop();return;}
                if(!t.id().equals(last)){
                    online.stop();query=null;
                    last=t.id();checkFiles=fileStamp=0;path=null;lyrics=Lyrics.EMPTY;
                    cover=null;previousArt=null;
                    int appEnd=last.indexOf('\n');
                    musicApp=appEnd>0&&WindowsMedia.known(last.substring(0,appEnd));
                }
                if(!art){previousArt=null;cover=null;}
                else if(t.art()!=previousArt){previousArt=t.art();cover=decode(previousArt);}
                if(!sync){
                    checkFiles=0;lyrics=Lyrics.EMPTY;path=null;
                }else if(now>=checkFiles){
                    checkFiles=now+2_400_000_000L;
                    try{
                        var match=Lyrics.match(Lyrics.root(),t.artist(),t.title());
                        long stamp=match==null?0:Files.getLastModifiedTime(match).toMillis();
                        if(match==null){path=null;lyrics=Lyrics.EMPTY;}
                        else if(!match.equals(path)||stamp!=fileStamp){
                            lyrics=Lyrics.read(match);path=match;fileStamp=stamp;
                        }
                    }catch(IOException|SecurityException ex){lyrics=Lyrics.EMPTY;path=null;}
                }
                Lyrics visible=lyrics;
                OnlineLyrics.Status status=OnlineLyrics.Status.LOCAL;
                if(sync&&lyrics.empty()&&enabled){
                    if(published==null)published=new PublishedLyrics();
                    visible=Lyrics.current(published.line(t));
                    if(!visible.empty()){online.stop();status=OnlineLyrics.Status.PLAYER;}
                    else if(!musicApp){online.stop();status=OnlineLyrics.Status.META;}
                    else if(t.totalMs()<=0&&t.positionMs()<=0){online.stop();status=OnlineLyrics.Status.TIME;}
                    else{
                        if(query==null||query.seconds()!=Math.round(t.totalMs()*.001))
                            query=OnlineLyrics.Query.of(t.title(),t.artist(),t.totalMs());
                        var result=online.lookup(query);
                        visible=result.lines();status=result.status();
                    }
                }else online.stop();
                if(enabled)snapshot=new Song(clean(t.title()),clean(t.artist()),t.positionMs(),t.totalMs(),t.rate(),
                    t.sampledAt(),art?cover:null,sync?visible:Lyrics.EMPTY,status);
            }catch(RuntimeException|LinkageError ex){
                if(!reported){HyperionClient.report(ex);reported=true;}
                retry=System.nanoTime()+10_000_000_000L;
                release();
            }
        }
        private static String clean(String name){
            return name.replaceAll("[\\p{Cntrl}]+"," ").strip();
        }
        static int[] decode(byte[] bytes){
            if(bytes==null||bytes.length==0||bytes.length>6*1024*1024)return null;
            try(var stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))){
                var list=ImageIO.getImageReaders(stream);
                if(!list.hasNext())return null;
                var reader=list.next();
                BufferedImage img;
                try{
                    reader.setInput(stream,true,true);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    if(w<=0||h<=0||w>8192||h>8192)return null;
                    int step=Math.max(1,Math.min(w,h)/SIDE);
                    var options=reader.getDefaultReadParam();
                    options.setSourceSubsampling(step,step,0,0);
                    img=reader.read(0,options);
                }finally{reader.dispose();}
                var tile=new BufferedImage(SIDE,SIDE,BufferedImage.TYPE_INT_ARGB);
                Graphics2D g=tile.createGraphics();
                try{
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    int w=img.getWidth(),h=img.getHeight(),s=Math.min(w,h);
                    g.drawImage(img,0,0,SIDE,SIDE,(w-s)/2,(h-s)/2,(w+s)/2,(h+s)/2,null);
                }finally{g.dispose();}
                int[] rgba=tile.getRGB(0,0,SIDE,SIDE,null,0,SIDE);
                for(int i=0;i<rgba.length;i++){
                    double x=Math.max(0,Math.abs(i%SIDE+.5-48)-18);
                    double y=Math.max(0,Math.abs(i/SIDE+.5-48)-18);
                    int alpha=(int)Math.round(Math.clamp(30.5-Math.hypot(x,y),0,1)*(rgba[i]>>>24));
                    rgba[i]=(rgba[i]&0xffffff)|(alpha<<24);
                }
                return rgba;
            }catch(IOException|RuntimeException|LinkageError e){return null;}
        }
        @Override public void close(){
            if(closed)return;
            closed=true;enabled=false;online.close();
            worker.execute(this::release);
            worker.shutdown();
        }
    }
}
