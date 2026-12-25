package dev.hyperion.client;

import com.sun.jna.*;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.win32.StdCallLibrary;
import java.net.*;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only apply a manually configured Windows proxy to this provider. Never change JVM network settings. */
final class LyricsConnection {
    private static final URI PROVIDER=URI.create("https://lrclib.net");
    private interface WinHttp extends StdCallLibrary {
        boolean WinHttpGetIEProxyConfigForCurrentUser(Config config);
    }
    @Structure.FieldOrder({"detect","pac","proxy","except"})
    public static final class Config extends Structure {
        public int detect;
        public Pointer pac,proxy,except;
    }
    private static String text(Pointer p){return p==null?"":p.getWideString(0);}
    private static void free(Pointer p){if(p!=null)Kernel32.INSTANCE.GlobalFree(p);}
    static ProxySelector select(){
        try{
            if(!System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows"))return null;
            // Keep the launcher's proxy selection when it was explicitly configured.
            var existing=ProxySelector.getDefault();
            if(existing!=null&&existing.select(PROVIDER).stream().anyMatch(p->p.type()!=Proxy.Type.DIRECT))return null;
            if(System.getProperty("https.proxyHost")!=null||Boolean.getBoolean("java.net.useSystemProxies"))return null;
            WinHttp api=Native.load("winhttp",WinHttp.class);
            var cfg=new Config();
            if(!api.WinHttpGetIEProxyConfigForCurrentUser(cfg))return null;
            try{
                if(cfg.proxy==null||cfg.pac!=null)return null;
                InetSocketAddress address=parse(text(cfg.proxy),text(cfg.except));
                return address==null?null:ProxySelector.of(address);
            }finally{free(cfg.pac);free(cfg.proxy);free(cfg.except);}
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static InetSocketAddress parse(String list,String except){
        // Bypass rules can include wildcard hostnames, explicit ports and a scheme.
        for(String rule:except.toLowerCase(Locale.ROOT).split("[;\\s]+")){
            if(rule.isBlank()||rule.equals("<local>"))continue;
            String value=rule.replaceFirst("^https://","").replaceFirst(":443/?$","").replaceFirst("/$","");
            if(PROVIDER.getHost().matches(Pattern.quote(value).replace("*","\\E.*\\Q")))return null;
        }
        String endpoint="";
        for(String item:list.strip().split("[;\\s]+")){
            if(item.regionMatches(true,0,"https=",0,6)){endpoint=item.substring(6);break;}
            if(!item.contains("=")&&endpoint.isEmpty())endpoint=item;
        }
        if(endpoint.isEmpty()||endpoint.contains("@"))return null;
        try{
            URI uri=URI.create(endpoint.contains("://")?endpoint:"http://"+endpoint);
            if(!"http".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||
                    uri.getQuery()!=null||uri.getFragment()!=null||!uri.getPath().isEmpty())return null;
            int port=uri.getPort()==-1?80:uri.getPort();
            if(port<=0||port>65535)return null;
            return InetSocketAddress.createUnresolved(uri.getHost(),port);
        }catch(IllegalArgumentException ex){return null;}
    }
    private LyricsConnection(){}
}
