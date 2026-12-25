package dev.hyperion.client;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.ptr.IntByReference;
import java.nio.file.Path;
import java.util.*;

/** Optional source for players that publish a changing SMTC subtitle or a plain desktop lyric caption. */
final class PublishedLyrics {
    private String song="",initialSubtitle="";
    private boolean liveSubtitle;
    private HWND window;
    private long nextScan;
    private final char[] buffer=new char[512];

    String line(WindowsMedia.Track track){
        String id=track.id();
        String subtitle=clean(track.subtitle(),track);
        if(!song.equals(id)){
            song=id;initialSubtitle=subtitle;liveSubtitle=false;window=null;nextScan=0;
        }
        if(!subtitle.isEmpty()&&!initialSubtitle.equals(subtitle))liveSubtitle=true;
        if(liveSubtitle&&!subtitle.isEmpty())return subtitle;
        String app=id.substring(0,id.indexOf('\n')).toLowerCase(Locale.ROOT);
        String exe=app.contains("qqmusic")?"qqmusic.exe":app.contains("cloudmusic")||app.contains("netease")?"cloudmusic.exe":"";
        if(exe.isBlank())return "";
        try{
            User32 api=User32.INSTANCE;
            if(window!=null&&(!api.IsWindowVisible(window)||!belongsTo(window,exe)))window=null;
            if(window==null&&System.nanoTime()>=nextScan){
                nextScan=System.nanoTime()+3_000_000_000L;
                api.EnumWindows((h,data)->{
                    if(!api.IsWindowVisible(h))return true;
                    String clazz=className(h).toLowerCase(Locale.ROOT);
                    boolean lyric=clazz.contains("lyric")||clazz.contains("desklrc")||clazz.contains("desktoplrc");
                    if(!lyric&&!clazz.contains("txgui")&&!clazz.contains("cloudmusic")&&!clazz.contains("qt")&&!clazz.contains("chrome_widgetwin"))return true;
                    if(!belongsTo(h,exe))return true;
                    String title=caption(h);
                    if(lyric||title.contains("桌面歌词")||title.toLowerCase(Locale.ROOT).contains("desktop lyrics")){
                        window=h;return false;
                    }
                    return true;
                },null);
            }
            if(window==null)return "";
            String text=clean(caption(window),track);
            if(!text.isBlank())return text;
            String[] current={""};
            api.EnumChildWindows(window,(child,data)->{
                if(!api.IsWindowVisible(child))return true;
                String clazz=className(child).toLowerCase(Locale.ROOT);
                if((clazz.contains("lyric")||clazz.equals("static")||clazz.contains("text"))&&belongsTo(child,exe)){
                    String val=clean(caption(child),track);
                    if(!val.isBlank()){current[0]=val;return false;}
                }
                return true;
            },null);
            return current[0];
        }catch(RuntimeException|LinkageError ex){window=null;return "";}
    }
    private static boolean belongsTo(HWND h,String name){
        var pid=new IntByReference();
        User32.INSTANCE.GetWindowThreadProcessId(h,pid);
        return ProcessHandle.of(Integer.toUnsignedLong(pid.getValue())).flatMap(p->p.info().command())
            .map(path->Path.of(path).getFileName().toString().equalsIgnoreCase(name)).orElse(false);
    }
    private String caption(HWND h){
        int len=User32.INSTANCE.GetWindowText(h,buffer,buffer.length);
        return len<=0?"":new String(buffer,0,len);
    }
    private String className(HWND h){
        int len=User32.INSTANCE.GetClassName(h,buffer,buffer.length);
        return len<=0?"":new String(buffer,0,len);
    }
    static String clean(String value,WindowsMedia.Track track){
        if(value==null)return "";
        String s=value.strip();
        if(s.isBlank()||s.length()>180||s.contains("桌面歌词")||s.toLowerCase(Locale.ROOT).contains("desktop lyrics")
            ||s.equals(track.title())||s.equals(track.artist())||s.equals("QQ音乐")||s.equals("网易云音乐")
            ||s.equals(track.title()+" - "+track.artist())||s.equals(track.artist()+" - "+track.title()))return "";
        return s.lines().findFirst().orElse("").strip();
    }
}
