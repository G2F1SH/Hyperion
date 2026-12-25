package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import static dev.hyperion.client.Canvas.*;

final class MusicIsland {
    private static final Identifier COVER=Identifier.fromNamespaceAndPath("hyperion","dynamic/album");
    private static final class Album extends DynamicTexture {
        Album(){
            super("Hyperion album",96,96,true);
            sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
    private final Appearance a;
    MusicSource source=new MusicSource.Local();
    private Album texture;
    private int[] uploaded;
    private MusicSource.Song current;
    private String headline="",previous="",subtitle="",lastSong="";
    private long lastFrame,now,changed;
    private float progress,open,width=340;
    private boolean preview,art;
    MusicIsland(Appearance settings){this.a=settings;}
    void tick(Minecraft mc){
        boolean active=mc.level!=null&&mc.player!=null&&a.enabled("music")&&!a.enabled("privacy");
        source.configure(active,a.enabled("album"),a.enabled("lyrics"),a.enabled("online_lyrics"));
        if(!active||!a.enabled("album"))releaseArt(mc);
        if(!active){current=null;open=0;clear();}
    }
    private void releaseArt(Minecraft mc){
        if(texture!=null){mc.getTextureManager().release(COVER);texture=null;}
        uploaded=null;
    }
    private void clear(){headline=previous=subtitle=lastSong="";progress=0;}
    private void upload(int[] pixels){
        if(uploaded==pixels&&texture!=null&&!texture.getPixels().isClosed())return;
        if(texture==null||texture.getPixels().isClosed()){
            texture=new Album();
            Minecraft.getInstance().getTextureManager().register(COVER,texture);
        }
        var target=texture.getPixels();
        for(int y=0;y<96;y++)for(int x=0;x<96;x++)target.setPixel(x,y,pixels[y*96+x]);
        texture.upload();uploaded=pixels;
    }
    boolean playing(){return source.current()!=null;}
    boolean hasLyrics(){var song=source.current();return song!=null&&!song.lyrics().empty();}
    String lyricStatus(){
        if(a.enabled("privacy"))return UiLang.tr("panel.hidden");
        var song=source.current();
        return song==null?UiLang.tr("panel.wait"):song.status().label();
    }
    float height(){return 68*open;}
    float width(){return width;}
    boolean prepare(Canvas c,boolean editing){
        if(!a.enabled("music")||a.enabled("privacy"))return false;
        now=System.nanoTime();
        float dt=Math.clamp((now-lastFrame)*1e-9f,0,.12f);
        lastFrame=now;
        boolean motion=a.enabled("motion")&&!editing;
        MusicSource.Song song=source.current();
        preview=song==null&&editing;
        boolean show=song!=null||preview;
        open=motion?Math.clamp(open+(show?5:-6)*dt,0f,1f):show?1:0;
        if(open<=.005f){current=null;clear();releaseArt(Minecraft.getInstance());return false;}
        if(song!=null)current=song;
        art=a.enabled("album")&&(preview||current!=null&&current.cover()!=null);
        if(!show&&current==null)return false;
        String next,identity;
        if(preview){
            next=UiLang.tr("option.music");subtitle=UiLang.tr("hud.playback");progress=.42f;identity="";
        }else{
            long position=current.positionAt(now);
            boolean synced=a.enabled("lyrics")&&(current.status()!=OnlineLyrics.Status.ONLINE||a.enabled("online_lyrics"));
            String line=synced?current.lyrics().at(position,a.percent("lyric_shift")*100):"";
            String title=current.title(),artist=current.artist();
            next=line.isBlank()?title:line;
            subtitle=line.isBlank()?artist:artist.isBlank()?title:title+"   ·   "+artist;
            progress=current.duration()>0?clamp(position/(float)current.duration()):0;
            identity=title+"\n"+artist;
            if(art)upload(current.cover());
        }
        if(!next.equals(headline)||!lastSong.equals(identity)){
            previous=lastSong.equals(identity)&&motion?headline:"";
            changed=now;headline=next;lastSong=identity;
        }
        float target=editing?368:Math.clamp(Math.max(c.width(headline,18,true),c.width(subtitle,13,false))+(art?126:88),art?302:268,492);
        width+=(target-width)*(motion?1-(float)Math.exp(-dt*10):1);
        if(Math.abs(width-target)<.05f)width=target;
        return true;
    }
    void draw(Canvas c){
        float old=c.alpha,t=PanelScreen.bezier(open);
        c.alpha*=PanelScreen.smooth(open);
        c.save(width/2,0,.79f+.21f*t);
        c.draw("island",-12,-12,width+24,92,WHITE,1);
        if(art){
            if(preview){
                c.draw("albumTile",11,10,48,48,a.hue().fill,.76f);
                c.icon("music",35,34,25,WHITE);
            }else{
                c.translate(11,10);
                c.g.pose().scale(.5f);
                c.g.blit(RenderPipelines.GUI_TEXTURED,COVER,0,0,0f,0f,96,96,96,96,0xffffff|(Math.round(255*c.alpha)<<24));
                c.restore();
            }
            c.draw("albumRim",11,10,48,48,WHITE,.21f);
        }
        float x=art?73:26,room=width-x-53;
        int accent=a.hue().rgb;
        for(int i=0;i<5;i++){
            double wave=a.enabled("motion")?.5+.5*Math.sin(now*6.7e-9+i*1.75):.45;
            float h=5+(float)wave*(i==0||i==4?9:17);
            c.draw("bar",width-42+i*4.6f,33-h/2,2.6f,h,accent,.98f);
        }
        float f=previous.isEmpty()?1:PanelScreen.bezier((now-changed)/270_000_000f);
        float y=subtitle.isBlank()?31:22;
        float size=Math.clamp(18*room/Math.max(1,c.width(headline,18,true)),15,18);
        if(f<1)c.text(c.fit(previous,size,true,room),x,y-7*f,size,true,BODY,1-f);
        c.text(c.fit(headline,size,true,room),x,y+7*(1-f),size,true,BODY,f);
        if(!subtitle.isBlank())c.text(c.fit(subtitle,13,false,room),x,42,13,false,SUB);
        if(a.enabled("music_progress")&&progress>0){
            c.rail(x,54,room,2,WHITE,.15f);
            c.rail(x,54,Math.max(2,room*progress),2,accent,.95f);
        }
        c.restore();c.alpha=old;
    }
}
