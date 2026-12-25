package dev.hyperion.client;

import com.sun.jna.*;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.ptr.*;
import com.sun.jna.win32.StdCallLibrary;
import java.util.Locale;
import java.util.concurrent.locks.LockSupport;

/**
 * Read-only SMTC bridge for Windows 10 1809 and later. Keep all WinRT references
 * on a single background MTA thread. ABI slots follow Windows.Media.Control.h,
 * Windows.Storage.Streams.h and AsyncInfo.h in the Windows SDK.
 */
final class WindowsMedia implements MusicSource.Reader {
    private interface Runtime extends StdCallLibrary {
        Runtime API=Native.load("combase",Runtime.class);
        int RoInitialize(int mode);
        void RoUninitialize();
        int RoGetActivationFactory(Pointer name,GUID iid,PointerByReference result);
        int WindowsCreateString(WString text,int length,PointerByReference result);
        int WindowsDeleteString(Pointer handle);
        Pointer WindowsGetStringRawBuffer(Pointer handle,IntByReference length);
    }
    private static final String MANAGER="Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
    private static final String STATICS="2050c4ee 11a0 57de aed7 c97c70338245".replace(' ','-');
    private static final String READER="d7527847 57da 4e15 914c 06806699a098".replace(' ','-');
    private static final String STREAM="905a0fe1 bc53 11df 8c49 001e4fc686da".replace(' ','-');
    private static final String ASYNC="00000036 0000 0000 C000 000000000046".replace(' ','-');
    private final Ref manager;
    private String lastArt="";
    private byte[] cover;
    private long retry;
    record Track(String id,String title,String artist,String subtitle,boolean playing,long positionMs,long totalMs,
                 double rate,long sampledAt,byte[] art){}
    WindowsMedia(){
        check(Runtime.API.RoInitialize(1));
        try(var factory=activate(MANAGER,STATICS)){
            manager=factory.await(6);
        }catch(Throwable e){Runtime.API.RoUninitialize();throw e;}
    }
    @Override public void close(){
        manager.close();
        Runtime.API.RoUninitialize();
    }
    private static void check(int hr){
        if(hr<0)throw new IllegalStateException("SMTC HRESULT "+Integer.toHexString(hr));
    }
    private static Ref activate(String name,String iid){
        var h=new PointerByReference();
        check(Runtime.API.WindowsCreateString(new WString(name),name.length(),h));
        try{
            var result=new PointerByReference();
            check(Runtime.API.RoGetActivationFactory(h.getValue(),new GUID(iid),result));
            return new Ref(result.getValue());
        }finally{Runtime.API.WindowsDeleteString(h.getValue());}
    }
    private static final class Ref implements AutoCloseable {
        private Pointer ptr;
        Ref(Pointer ptr){this.ptr=ptr;}
        boolean empty(){return ptr==null;}
        private int call(int index,Object... args){
            if(ptr==null)throw new IllegalStateException("No interface");
            var vtable=ptr.getPointer(0);
            Function method=Function.getFunction(vtable.getPointer(index*(long)Native.POINTER_SIZE),Function.ALT_CONVENTION);
            Object[] argv=new Object[args.length+1];
            System.arraycopy(args,0,argv,1,args.length);
            argv[0]=ptr;
            return method.invokeInt(argv);
        }
        void run(int index,Object... args){check(call(index,args));}
        Ref get(int index,Object... args){
            var out=new PointerByReference();
            Object[] argv=new Object[args.length+1];
            System.arraycopy(args,0,argv,0,args.length);
            argv[args.length]=out;
            run(index,argv);return new Ref(out.getValue());
        }
        Ref as(String iid){return get(0,new GUID(iid));}
        int number(int index){var n=new IntByReference();run(index,n);return n.getValue();}
        long ticks(int index){var n=new LongByReference();run(index,n);return n.getValue();}
        String string(int index){
            var h=new PointerByReference();run(index,h);
            if(h.getValue()==null)return "";
            try{
                var len=new IntByReference();
                Pointer p=Runtime.API.WindowsGetStringRawBuffer(h.getValue(),len);
                return p==null?"":new String(p.getCharArray(0,Math.min(512,Math.max(0,len.getValue())))).strip();
            }finally{Runtime.API.WindowsDeleteString(h.getValue());}
        }
        private void ready(){
            try(var info=as(ASYNC)){
                long deadline=System.nanoTime()+1_500_000_000L;
                int status;
                while((status=info.number(7))==0){
                    if(Thread.currentThread().isInterrupted()||System.nanoTime()>=deadline){
                        info.run(9);throw new IllegalStateException("Media query timeout");
                    }
                    LockSupport.parkNanos(4_000_000L);
                }
                if(status!=1)throw new IllegalStateException("Media query canceled");
            }
        }
        Ref await(int slot){
            try(var operation=get(slot)){
                operation.ready();return operation.get(8);
            }
        }
        @Override public void close(){
            if(ptr!=null){call(2);ptr=null;}
        }
    }
    private static byte[] readArt(Ref props){
        try(var thumb=props.get(15)){
            if(thumb.empty())return null;
            try(var data=thumb.await(6);var stream=data.as(STREAM)){
                long size=stream.ticks(6);
                if(size<=0||size>6*1024*1024)return null;
                try(var input=stream.get(8,0L);var factory=activate("Windows.Storage.Streams.DataReader",READER);
                    var reader=factory.get(6,input.ptr);var load=reader.get(29,(int)size)){
                    load.ready();
                    int length=load.number(8);
                    if(length<=0||length>size)return null;
                    byte[] bytes=new byte[length];
                    reader.run(14,length,bytes);
                    return bytes;
                }
            }
        }catch(RuntimeException ex){return null;}
    }
    static boolean known(String app){
        String s=app.toLowerCase(Locale.ROOT);
        return s.contains("qqmusic")||s.contains("cloudmusic")||s.contains("netease")||s.contains("kugou")
            ||s.contains("kuwo")||s.contains("spotify")||s.contains("applemusic")||s.contains("yesplaymusic")
            ||s.contains("musicplayer")||s.contains("foobar2000")||s.contains("musicbee");
    }
    @Override public Track read(boolean wantArt,boolean includePaused){
        if(!wantArt){lastArt="";cover=null;}
        try(var sessions=manager.get(7)){
            int count=Math.min(sessions.number(7),32),choice=-1,score=-1;
            for(int i=0;i<count;i++){
                try(var session=sessions.get(6,i);var playback=session.get(9)){
                    boolean playing=playback.number(7)==4;
                    if(!playing&&!includePaused)continue;
                    String app=session.string(6);
                    boolean music=known(app);
                    if(!music)try(var type=playback.get(8)){if(type.empty()||type.number(6)!=1)continue;}
                    int weight=(playing?4:0)+(music?2:0);
                    if(weight>score){score=weight;choice=i;}
                }catch(IllegalStateException ignored){}
            }
            if(choice<0)return null;
            try(var session=sessions.get(6,choice);var playback=session.get(9);var props=session.await(7);
                var time=session.get(8);var speed=playback.get(10)){
                String title=props.string(6),artist=props.string(9);
                if(title.isBlank())return null;
                if(artist.isBlank())artist=props.string(8);
                String id=session.string(6)+"\n"+title+"\n"+artist+"\n"+props.string(10);
                boolean playing=playback.number(7)==4;
                double rate=1;
                if(!speed.empty()){
                    var r=new DoubleByReference();speed.run(6,r);
                    if(r.getValue()>.05&&r.getValue()<=8)rate=r.getValue();
                }
                long pos=Math.max(0,time.ticks(10)/10000);
                long length=Math.max(0,time.ticks(7)/10000);
                long stamp=time.ticks(11)/10000-11644473600000L;
                long delta=System.currentTimeMillis()-stamp;
                if(playing&&delta>0&&delta<86_400_000)pos+=Math.round(delta*rate);
                if(length>0)pos=Math.min(pos,length);
                long now=System.nanoTime();
                if(wantArt&&(!id.equals(lastArt)||cover==null&&now>=retry)){
                    cover=readArt(props);lastArt=id;retry=now+8_000_000_000L;
                }
                return new Track(id,title,artist,props.string(7),playing,pos,length,rate,now,cover);
            }
        }
    }
}
