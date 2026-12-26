package dev.hyperion.client;

import com.google.gson.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

/** Opt-in LRCLIB client. No file names, album, player ID, artwork or listening history leave the machine. */
final class OnlineLyrics implements AutoCloseable {
    enum Status {
        LOCAL, PLAYER, OFFLINE, SEARCH, ONLINE, ERROR, PLAIN, INSTRUMENTAL, MISS, TIME, META;
        String label(){return UiLang.tr("panel.lyric_"+name().toLowerCase(Locale.ROOT));}
    }
    record Result(Status status,Lyrics lines) {
        Result(Status status){this(status,Lyrics.EMPTY);}
    }
    private static final Result OFF=new Result(Status.OFFLINE), SEARCH=new Result(Status.SEARCH),
            ERROR=new Result(Status.ERROR), MISSING=new Result(Status.MISS), META=new Result(Status.META);
    record Query(String title,String artist,long seconds){
        static Query of(String title,String artist,long ms){
            return new Query(clean(title),clean(artist),Math.max(0,Math.round(ms*.001)));
        }
        boolean valid(){
            return !title.isBlank()&&!artist.isBlank()&&title.length()<=200&&artist.length()<=160&&
                seconds<=4*3600&&!PRIVATE.matcher(title).find()&&!PRIVATE.matcher(artist).find()&&
                !UNKNOWN.contains(artist.toLowerCase(Locale.ROOT));
        }
    }
    record Reply(int code,String body,String retryAfter){}
    interface Transport { Reply fetch(URI uri) throws IOException,InterruptedException; }
    private static final class Web implements Transport {
        private volatile HttpClient client;
        @Override public Reply fetch(URI uri)throws IOException,InterruptedException{
            if(client==null){
                var builder=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                        .version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.NEVER);
                var proxy=LyricsConnection.select();
                if(proxy!=null)builder.proxy(proxy);
                client=builder.build();
            }
            String agent="Hyperion/"+HyperionClient.MOD_VERSION+" (Minecraft "+HyperionClient.GAME_VERSION+" Fabric; Music Island)";
            var req=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                .header("User-Agent",agent).header("Accept","application/json")
                .header("Accept-Encoding","gzip").GET().build();
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            var future=client.sendAsync(req,HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(),2L<<20));
            HttpResponse<byte[]> response;
            try{response=future.get(9,TimeUnit.SECONDS);}
            catch(TimeoutException|ExecutionException e){
                client.shutdownNow();client=null;
                throw new IOException("Lyrics request failed",e);
            }
            finally{if(!future.isDone())future.cancel(true);}
            byte[] data=response.body();
            if("gzip".equalsIgnoreCase(response.headers().firstValue("Content-Encoding").orElse(""))){
                try(var in=new GZIPInputStream(new ByteArrayInputStream(data))){
                    data=in.readNBytes((2<<20)+1);
                    if(data.length>2<<20)throw new IOException("Lyrics response too large");
                }
            }
            return new Reply(response.statusCode(),new String(data,StandardCharsets.UTF_8),
                    response.headers().firstValue("Retry-After").orElse(""));
        }
        void close(){if(client!=null)client.shutdownNow();}
    }

    private static final Pattern PRIVATE=Pattern.compile("(?i)://|(?:^|\\s)[a-z]:[/\\\\]|\\\\\\\\|@\\S+\\.|[\\r\\n\\x00]");
    private static final Pattern SPACES=Pattern.compile("[\\p{Z}\\s]+");
    private static final Pattern NONWORD=Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern SPLIT=Pattern.compile("(?i)\\s*(?:/|&|、|,|;|\\bfeat\\.?\\s+|\\bft\\.?\\s+)\\s*");
    private static final Pattern SUFFIX=Pattern.compile("(?i)\\s*(?:[（(【\\[][^）)】\\]]{1,100}[）)】\\]]|[-–—]\\s*(?:电影|电视剧|动画|游戏|网剧|主题曲|插曲|片头曲|片尾曲|OST).+)$");
    private static final Pattern VERSION=Pattern.compile("(?i)\\blive\\b|\\bremix\\b|\\bacoustic\\b|\\bcover\\b|\\bdemo\\b|\\binstrumental\\b|伴奏|纯音乐|现场|演唱会|翻唱|变速|加速|降调|慢速|混音|重混|不插电|合唱|粤语版|国语版|中文版|英文版");
    private static final Set<String> UNKNOWN=Set.of("未知歌手","未知艺术家","unknown","unknown artist","佚名","<unknown>");
    private static final long SECOND=1_000_000_000L;
    private static final int CACHE=32;
    private record Entry(Result result,long expires){}
    private final LinkedHashMap<Query,Entry> cache=new LinkedHashMap<>(16,.75f,true);
    private final ExecutorService worker=Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon(true).name("Hyperion lyrics").factory());
    private final Transport web;
    private boolean enabled,closed;
    private Query active;
    private Future<?> task;
    private long generation,earliest;
    private volatile long blockedUntil;
    private long nextRequest;
    OnlineLyrics(){this(new Web());}
    OnlineLyrics(Transport transport){web=transport;}
    synchronized void enable(boolean on){
        if(closed||enabled==on)return;
        enabled=on;
        if(!on){stop();cache.clear();}
    }
    synchronized void stop(){
        active=null;
        generation++;
        if(task!=null){task.cancel(true);task=null;}
    }
    /** Called only by the media worker. Debounce skipping and never return another song's result. */
    synchronized Result lookup(Query key){
        if(!enabled||closed)return OFF;
        if(!key.valid()){if(active!=null)stop();return META;}
        long now=System.nanoTime();
        if(!key.equals(active)){
            stop();active=key;earliest=now+450_000_000L;
        }
        Entry hit=cache.get(key);
        if(hit!=null&&now-hit.expires<0)return hit.result;
        if(now-blockedUntil<0)return ERROR;
        if(task==null&&now-earliest>=0){
            long token=++generation;
            task=worker.submit(()->resolve(key,token));
        }
        return SEARCH;
    }
    private synchronized boolean valid(long token){return !closed&&enabled&&generation==token;}
    private void resolve(Query key,long token){
        Result answer;
        try{answer=search(key,token);}
        catch(InterruptedException ex){Thread.currentThread().interrupt();answer=ERROR;}
        catch(IOException|RuntimeException|LinkageError ex){answer=ERROR;}
        synchronized(this){
            if(!valid(token))return;
            long lifetime=switch(answer.status){
                case ONLINE->3600;
                case ERROR->45;
                default->600;
            };
            cache.put(key,new Entry(answer,System.nanoTime()+lifetime*SECOND));
            if(cache.size()>CACHE)cache.pollFirstEntry();
            task=null;
        }
    }
    private Result search(Query song,long token)throws IOException,InterruptedException{
        String title=baseTitle(song.title),first=firstArtist(song.artist);
        var urls=new LinkedHashSet<URI>();
        URI exact=uri(song.title,song.artist);
        urls.add(URI.create(exact.toASCIIString().replace("/api/search?","/api/get?")));
        urls.add(exact);
        if(!first.isBlank())urls.add(uri(title,first));
        if(song.seconds>0)urls.add(uri(title,""));
        Result best=MISSING;
        int failures=0,attempt=0;
        for(var url:urls){
            if(++attempt>3)break;
            if(!valid(token))throw new InterruptedException();
            long wait=nextRequest-System.nanoTime();
            if(wait>0)TimeUnit.NANOSECONDS.sleep(wait);
            if(!valid(token)||Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(System.nanoTime()-blockedUntil<0)return ERROR;
            Reply reply;
            try{reply=web.fetch(url);}
            catch(IOException e){if(++failures>=2)throw e;continue;}
            finally{nextRequest=System.nanoTime()+600_000_000L;}
            if(reply.code==429||reply.code==503&&!reply.retryAfter.isBlank()){
                long secs=retrySeconds(reply.retryAfter);
                blockedUntil=System.nanoTime()+secs*SECOND+ThreadLocalRandom.current().nextLong(250_000_000L,SECOND);
                return ERROR;
            }
            if(reply.code==404||reply.code==400&&url.getPath().endsWith("/get"))continue;
            if(reply.code>=500&&++failures<2)continue;
            if(reply.code!=200)return ERROR;
            Result match=choose(song,reply.body);
            if(match.status==Status.ONLINE)return match;
            if(match.status!=Status.MISS)best=match;
        }
        return failures>0&&best==MISSING?ERROR:best;
    }
    static long retrySeconds(String raw){
        try{return Math.clamp(Long.parseLong(raw.strip()),1,Long.MAX_VALUE/SECOND/4);}
        catch(RuntimeException ignored){
            try{return Math.max(1,Duration.between(Instant.now(),ZonedDateTime.parse(raw,
                    DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).getSeconds()+1);}
            catch(RuntimeException e){return 60;}
        }
    }
    private static URI uri(String title,String artist){
        String q="https://lrclib.net/api/search?track_name="+URLEncoder.encode(title,StandardCharsets.UTF_8);
        if(!artist.isBlank())q+="&artist_name="+URLEncoder.encode(artist,StandardCharsets.UTF_8);
        return URI.create(q);
    }
    private static String clean(String s){
        if(s==null)return "";
        String clean=Normalizer.normalize(s,Normalizer.Form.NFKC).strip();
        return PRIVATE.matcher(clean).find()?"":SPACES.matcher(clean).replaceAll(" ");
    }
    static String key(String s){
        return NONWORD.matcher(clean(s).toLowerCase(Locale.ROOT)).replaceAll("");
    }
    static String baseTitle(String s){
        var m=SUFFIX.matcher(s);
        if(!m.find()||VERSION.matcher(m.group()).find())return s;
        String shorter=s.substring(0,m.start()).strip();
        return shorter.isEmpty()?s:shorter;
    }
    static String firstArtist(String s){
        var names=SPLIT.split(s,2);
        return baseTitle(names[0]).strip();
    }
    private static String field(JsonObject record,String name){
        var v=record.get(name);
        return v==null||!v.isJsonPrimitive()?"":v.getAsString();
    }
    private record Candidate(int score,String lrc){}
    static Result choose(Query song,String json){
        JsonElement parsed=JsonParser.parseString(json);
        if(parsed.isJsonObject()){JsonArray single=new JsonArray();single.add(parsed);parsed=single;}
        if(!parsed.isJsonArray())throw new JsonParseException("Expected a list");
        String title=key(song.title),artist=key(song.artist),primary=key(firstArtist(song.artist));
        String shorter=key(baseTitle(song.title));
        if(title.isEmpty()||artist.isEmpty())return META;
        var choices=new ArrayList<Candidate>();
        boolean plain=false,instrumental=false;
        int n=0;
        for(JsonElement node:parsed.getAsJsonArray()){
            if(++n>32)break;
            if(!node.isJsonObject())continue;
            JsonObject entry=node.getAsJsonObject();
            String t=clean(field(entry,"trackName")),a=clean(field(entry,"artistName"));
            boolean exactName=key(t).equals(title),exactArtist=key(a).equals(artist);
            if(!exactName&&!key(baseTitle(t)).equals(shorter))continue;
            if(!exactArtist&&(primary.isBlank()||!key(firstArtist(a)).equals(primary)))continue;
            double seconds;
            try{seconds=Double.parseDouble(field(entry,"duration"));}
            catch(NumberFormatException e){seconds=0;}
            if(!Double.isFinite(seconds)||seconds<0)continue;
            boolean timed=song.seconds>0&&seconds>0;
            double delta=timed?Math.abs(song.seconds-seconds):0;
            if(delta>4||(!exactName||!exactArtist)&&(!timed||delta>2))continue;
            if(Boolean.parseBoolean(field(entry,"instrumental"))){instrumental=true;continue;}
            if(!field(entry,"plainLyrics").isBlank())plain=true;
            String value=field(entry,"syncedLyrics");
            if(value.isBlank()||value.length()>128*1024)continue;
            int score=(timed?80-(int)Math.round(12*delta):0)+(exactName?25:0)+(exactArtist?22:0);
            choices.add(new Candidate(score,value));
        }
        choices.sort(Comparator.comparingInt(Candidate::score).reversed());
        for(Candidate c:choices){
            Lyrics lines=Lyrics.parse(c.lrc);
            if(lines.usable(song.seconds))return new Result(Status.ONLINE,lines);
        }
        return plain?new Result(Status.PLAIN):instrumental?new Result(Status.INSTRUMENTAL):MISSING;
    }
    @Override public synchronized void close(){
        enable(false);closed=true;worker.shutdownNow();
        if(web instanceof Web http)http.close();
    }
}
