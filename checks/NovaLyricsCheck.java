package dev.hyperion.client;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.*;
import static dev.hyperion.client.OnlineLyrics.*;

public class NovaLyricsCheck {
    static final String TITLE="测试曲",ART="Test 群星";
    static final String LRC="[00:01.00]第一行\\n[00:02.30]第二行\\n[00:04.10]第三行";
    static String json(String title,String artist,int duration,String lyrics){
        return "{\"trackName\":\""+title+"\",\"artistName\":\""+artist+"\",\"duration\":"+duration+
            ",\"syncedLyrics\":\""+lyrics+"\",\"plainLyrics\":\"\",\"instrumental\":false}";
    }
    static void check(boolean test,String what){
        if(!test)throw new AssertionError(what);
        System.out.println("CHECK "+what);
    }
    static Result await(OnlineLyrics lookup,Query key)throws Exception{
        long start=System.nanoTime();
        Result answer;
        do{
            answer=lookup.lookup(key);
            if(answer.status()!=Status.SEARCH)return answer;
            Thread.sleep(60);
        }while(System.nanoTime()-start<34_000_000_000L);
        Thread.getAllStackTraces().forEach((t,stack)->{if(t.getName().startsWith("Hyperion")||t.getName().startsWith("HttpClient")){
            System.err.println(t.getName()+" "+t.getState());for(var e:stack)System.err.println(e);
        }});
        for(var f:OnlineLyrics.class.getDeclaredFields()){
            if(f.getName().equals("task")){f.setAccessible(true);var job=(Future<?>)f.get(lookup);
                System.err.println("job="+job);
                if(job!=null&&job.isDone())job.get();}
        }
        throw new AssertionError("timed out");
    }
    static void offline()throws Exception{
        check(LyricsConnection.parse("http=localhost:8080;https=127.0.0.1:1234","<local>;*.test").getPort()==1234,"manual HTTPS proxy");
        check(LyricsConnection.parse("localhost:1234","lrclib.net")==null&&LyricsConnection.parse("localhost:1234","*.net:443")==null,"respect proxy bypass list");
        check(LyricsConnection.parse("socks=127.0.0.1:9090","")==null,"ignore unsupported proxy schemes");
        Query song=Query.of(TITLE,ART,270500);
        String correct=json(TITLE,ART,271,LRC);
        String incorrect=json(TITLE,ART,263,LRC);
        String performer=json(TITLE,"other",271,LRC);
        String live=json(TITLE+" (Live)",ART,271,LRC);
        String wrong=json("OTHER",ART,271,LRC);
        check(choose(song,"["+incorrect+","+performer+","+live+","+wrong+"]").status()==Status.MISS,"reject wrong mix, artist, title and duration");
        check(choose(song,"["+correct+"]").lines().at(2300,0).equals("第二行"),"synced matching and position");
        check(choose(Query.of(TITLE+"（电影主题曲）",ART+" / 嘉宾",271000),"["+correct+"]").status()==Status.ONLINE,"OST and multiple artists");
        check(choose(song,"["+correct.replace(LRC,"").replace("\"plainLyrics\":\"\"","\"plainLyrics\":\"test\"")+"]").status()==Status.PLAIN,"plain only");
        check(choose(song,"["+correct.replace("false","true")+"]").status()==Status.INSTRUMENTAL,"instrumental");
        check(choose(song,"["+correct.replace(LRC,"[00:04]\\n[00:18]")+"]").status()==Status.MISS,"blank timeline");
        check(choose(song,"["+correct.replace(LRC,"[06:30]too late\\n[06:45]too late")+"]").status()==Status.MISS,"timestamps outside duration");
        check(!Query.of("C:\\Music\\song.mp3",ART,123000).valid()&&!Query.of("https://example.org",ART,10000).valid()&&!Query.of("test","",1000).valid(),"no paths, URLs or missing artist");
        AtomicInteger hits=new AtomicInteger();
        try(var client=new OnlineLyrics(uri->{
            hits.incrementAndGet();
            if(!uri.getHost().equals("lrclib.net")||uri.getRawQuery().contains("duration")||uri.getRawQuery().contains("album"))throw new AssertionError("endpoint");
            return new Reply(200,"["+correct+"]","");
        })){
            check(client.lookup(song).status()==Status.OFFLINE&&hits.get()==0,"no network without opt in");
            client.enable(true);
            check(client.lookup(song).status()==Status.SEARCH&&hits.get()==0,"debounce");
            check(await(client,song).status()==Status.ONLINE&&hits.get()==1,"worker completes");
            client.stop();check(client.lookup(song).status()==Status.ONLINE&&hits.get()==1,"repeat plays use cache");
            client.enable(false);check(client.lookup(song).status()==Status.OFFLINE,"privacy");
            client.enable(true);check(client.lookup(song).status()==Status.SEARCH,"cache cleared");
        }
        CountDownLatch began=new CountDownLatch(1),cancelled=new CountDownLatch(1);
        try(var client=new OnlineLyrics(uri->{
            if(uri.getQuery().contains("Slow")){
                began.countDown();
                try{Thread.sleep(15000);}catch(InterruptedException e){cancelled.countDown();throw e;}
                return new Reply(200,"["+json("Slow",ART,271,LRC)+"]","");
            }
            return new Reply(200,"["+correct+"]","");
        })){
            client.enable(true);
            Query slow=Query.of("Slow",ART,271000);
            client.lookup(slow);Thread.sleep(520);client.lookup(slow);
            check(began.await(3,TimeUnit.SECONDS),"started old request");
            check(client.lookup(song).status()==Status.SEARCH&&cancelled.await(2,TimeUnit.SECONDS),"skip cancels request");
            check(await(client,song).status()==Status.ONLINE,"latest track wins");
        }
        hits.set(0);
        try(var client=new OnlineLyrics(uri->{hits.incrementAndGet();return new Reply(429,"","20");})){
            client.enable(true);
            check(await(client,song).status()==Status.ERROR,"rate limited");
            check(client.lookup(Query.of("Another",ART,271000)).status()==Status.ERROR&&hits.get()==1,"honor server retry");
        }
        try(var client=new OnlineLyrics(uri->new Reply(200,"invalid json",""))){
            client.enable(true);check(await(client,song).status()==Status.ERROR,"malformed response");
        }
        System.out.println("HYPERION_LYRICS_OFFLINE_OK");
    }
    static void network()throws Exception{
        try(var client=new OnlineLyrics()){
            client.enable(true);
            int n=0;
            for(Query sample:List.of(Query.of("晴天","周杰伦",270000),Query.of("起风了","买辣椒也用券",326000),
                       Query.of("富士山下","陈奕迅",259000),Query.of("Yellow","Coldplay",267000),
                       Query.of("孤勇者","陈奕迅",256000))){
                long begin=System.nanoTime();
                var result=await(client,sample);
                Set<String> seen=new HashSet<>();
                for(int s=0;s<sample.seconds();s++){
                    var row=result.lines().at(s*1000L,0);
                    if(!row.isBlank())seen.add(row);
                }
                System.out.printf("ONLINE %s status=%s unique=%d total_ms=%d%n",sample.title(),result.status(),seen.size(),(System.nanoTime()-begin)/1000000);
                if(result.status()==Status.ONLINE&&seen.size()>=8)n++;
            }
            check(n>=4,"real LRCLIB synchronized results "+n+"/5");
        }
        System.out.println("HYPERION_LYRICS_NETWORK_OK");
    }
    public static void main(String[] args)throws Exception{
        offline();
        if(Arrays.asList(args).contains("--network"))network();
    }
}
