package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** One local image or silent loop shared across menu screens. Texture access stays on the client. */
public final class MenuBackdrop {
    static final Path DIR=FabricLoader.getInstance().getConfigDir().resolve("hyperion/backgrounds");
    private static final Identifier ID=Identifier.fromNamespaceAndPath("hyperion","dynamic/menu");
    private static String loaded="";
    private static String error="";
    private static DynamicTexture texture;
    private static MenuVideo video;
    private static long lastDraw;
    private static int iw,ih;
    static boolean movie(String file){return !MenuVideo.container(file).isEmpty();}
    static boolean valid(Path p){
        if(p.getFileName()==null)return false;
        String n=p.getFileName().toString().toLowerCase(Locale.ROOT);
        return Files.isRegularFile(p)&&(n.endsWith(".png")||n.endsWith(".jpg")||n.endsWith(".jpeg")||movie(n));
    }
    static Path resolve(String file){
        try{
            Path p=DIR.resolve(file).normalize();
            if(!file.isBlank()&&DIR.equals(p.getParent())&&valid(p))return p;
        }catch(InvalidPathException ignored){}
        return null;
    }
    static BufferedImage decode(Path path)throws IOException{
        if(!valid(path)||Files.size(path)>48*1024*1024)throw new IOException("Unsupported image");
        try(var stream=ImageIO.createImageInputStream(path.toFile())){
            var readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())throw new IOException("Unknown image format");
            var reader=readers.next();
            try{
                reader.setInput(stream,true,true);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if(w<=0||h<=0||(long)w*h>72_000_000)throw new IOException("Unsupported dimensions");
                var param=reader.getDefaultReadParam();
                int skip=Math.max(1,Math.max(w,h)/3072);
                param.setSourceSubsampling(skip,skip,0,0);
                var src=reader.read(0,param);
                if(Math.max(src.getWidth(),src.getHeight())<=4096)return src;
                float s=4096f/Math.max(w,h);
                var out=new BufferedImage(Math.max(1,Math.round(w*s)),Math.max(1,Math.round(h*s)),BufferedImage.TYPE_INT_ARGB);
                var g=out.createGraphics();
                try{
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.drawImage(src,0,0,out.getWidth(),out.getHeight(),null);
                }finally{g.dispose();}
                return out;
            }finally{reader.dispose();}
        }
    }
    static String importMedia(Path p)throws IOException,InterruptedException{
        if(!valid(p))throw new IOException("Unsupported media");
        Files.createDirectories(DIR);
        String name=p.getFileName().toString();
        boolean clip=movie(name);
        if(clip)MenuVideo.validate(p);
        if(DIR.equals(p.toAbsolutePath().normalize().getParent())){
            if(!clip)decode(p);
            return name;
        }
        String suffix=clip?name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT):".png";
        Path tmp=Files.createTempFile(DIR,clip?"video-":"wallpaper-",".part");
        try{
            if(clip){
                try(var in=Files.newInputStream(p);var out=Files.newOutputStream(tmp)){
                    byte[] block=new byte[1024*1024];
                    for(int size;(size=in.read(block))>=0;){
                        if(Thread.interrupted())throw new InterruptedException();
                        out.write(block,0,size);
                    }
                }
            }else if(!ImageIO.write(decode(p),"png",tmp.toFile()))throw new IOException("PNG");
            if(Thread.interrupted())throw new InterruptedException();
            Path dest=tmp.resolveSibling(tmp.getFileName().toString().replace(".part",suffix));
            Files.move(tmp,dest);
            return dest.getFileName().toString();
        }finally{Files.deleteIfExists(tmp);}
    }
    static void invalidate(){
        if(video!=null){video.close();video=null;}
        if(texture!=null){
            Minecraft.getInstance().getTextureManager().release(ID);
            texture=null;
        }
        iw=ih=0;loaded="";error="";
    }
    static String problem(String name){return loaded.equals(name)?error:"";}
    static boolean playing(){return video!=null&&iw>0&&error.isEmpty();}
    private static DynamicTexture create(int width,int height){
        return new DynamicTexture("Hyperion menu",width,height,false){
            {sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);}
        };
    }
    private static void register(DynamicTexture tx,int width,int height){
        tx.upload();
        Minecraft.getInstance().getTextureManager().register(ID,tx);
        texture=tx;iw=width;ih=height;
    }
    static void tick(Minecraft mc){
        if(loaded.isEmpty())return;
        boolean preview=mc.gui.screen() instanceof LayoutScreen editor&&editor.draft.menu;
        if(!preview&&(mc.level!=null||!HyperionClient.preferences.enabled("custom_home")||
                !loaded.equals(HyperionClient.preferences.extra("menu.image","")))||
                System.nanoTime()-lastDraw>3_000_000_000L)invalidate();
    }
    private static void open(String name){
        invalidate();
        loaded=name;
        Path p=resolve(name);
        if(p==null){error="layout.missing_media";return;}
        if(movie(name)){video=new MenuVideo(p);return;}
        try{
            var pic=decode(p);
            int width=pic.getWidth(),height=pic.getHeight();
            var tx=create(width,height);
            var dst=tx.getPixels();
            int[] row=new int[width];
            for(int y=0;y<height;y++){
                pic.getRGB(0,y,width,1,row,0,width);
                for(int x=0;x<width;x++)dst.setPixel(x,y,row[x]);
            }
            register(tx,width,height);
        }catch(IOException|RuntimeException e){error="layout.bad_image";}
    }
    private static void upload(){
        error=video.error();
        if(!error.isEmpty()){video.close();video=null;return;}
        var frame=video.take();
        if(frame==null)return;
        try{
            var tx=texture==null?create(frame.width(),frame.height()):texture;
            tx.getPixels().getPixelBytes().put(frame.rgba());
            if(texture==null)register(tx,frame.width(),frame.height());
            else tx.upload();
        }finally{video.recycle(frame);}
    }
    static boolean draw(GuiGraphicsExtractor g,String name,int w,int h){
        if(name.isEmpty()){
            if(!loaded.isEmpty())invalidate();
            return false;
        }
        lastDraw=System.nanoTime();
        if(!loaded.equals(name))open(name);
        if(video!=null)upload();
        if(iw==0||!error.isEmpty())return false;
        float k=Math.max(w/(float)iw,h/(float)ih);
        int vw=Math.max(1,Math.round(w/k)),vh=Math.max(1,Math.round(h/k));
        g.blit(RenderPipelines.GUI_TEXTURED,ID,0,0,(iw-vw)*.5f,(ih-vh)*.5f,w,h,vw,vh,iw,ih);
        return true;
    }
    public static boolean menu(GuiGraphicsExtractor g,net.minecraft.client.gui.screens.Screen screen){
        var a=HyperionClient.preferences;
        if(a==null||!a.enabled("custom_home")||Minecraft.getInstance().level!=null||
                screen instanceof LayoutScreen editor&&editor.draft.menu)return false;
        if(!draw(g,a.extra("menu.image",""),screen.width,screen.height))return false;
        if(!(screen instanceof net.minecraft.client.gui.screens.TitleScreen)){
            int shade=HudLayout.shade(a);
            g.fill(0,0,screen.width,screen.height,(Math.round(1.65f*shade)<<24)|0x09080d);
        }
        return true;
    }
}
