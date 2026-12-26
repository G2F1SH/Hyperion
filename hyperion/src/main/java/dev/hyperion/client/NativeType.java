package dev.hyperion.client;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.freetype.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import static org.lwjgl.util.freetype.FreeType.*;

/** The FreeType library bundled with the client also exposes HarfBuzz. Face size changes are serialized. */
final class NativeType {
    record Glyph(int id,int cluster,float advance,float x,float y){}
    record Raster(int[] argb,int w,int h,int left,int top,boolean color,boolean sdf){}
    static final Path OS=Path.of(System.getenv().getOrDefault("WINDIR","C:/Windows"),"Fonts");
    private static final Map<String,Face> faces=new HashMap<>();
    private static Face external;
    private static long library;
    private static boolean missing;
    private static final Set<String> unavailable=new HashSet<>();
    private static final class HB {
        static Function function(String name){
            long address=FreeType.getLibrary().getFunctionAddress("hb_"+name);
            if(address==0)throw new UnsatisfiedLinkError(name);
            return Function.getFunction(new Pointer(address));
        }
        static final Function create=function("ft_font_create_referenced"),destroy=function("font_destroy"),
            buffer=function("buffer_create"),release=function("buffer_destroy"),add=function("buffer_add_utf16"),
            guess=function("buffer_guess_segment_properties"),direction=function("buffer_set_direction"),
            shape=function("shape"),infos=function("buffer_get_glyph_infos"),positions=function("buffer_get_glyph_positions");
    }
    static final class Face {
        final ByteBuffer backing;
        final FT_Face ft;
        final String file;
        int size;
        Face(ByteBuffer data,FT_Face font,String name){backing=data;ft=font;file=name;}
        private boolean closed;
        synchronized int index(int cp){return closed?0:FT_Get_Char_Index(ft,cp);}
        private void size(int px){
            if(size==px)return;
            if(FT_Set_Pixel_Sizes(ft,0,px)!=0)throw new IllegalArgumentException("Font size "+px);
            size=px;
        }
        synchronized List<Glyph> shape(String text,boolean rtl){
            if(closed||text.isEmpty())return List.of();
            size(64);
            Pointer font=HB.create.invokePointer(new Object[]{new Pointer(ft.address())});
            Pointer buf=HB.buffer.invokePointer(new Object[0]);
            if(font==null||buf==null)throw new IllegalStateException("HarfBuzz font");
            try(var utf16=new Memory(2L*text.length());var count=new Memory(4)){
                for(int i=0;i<text.length();i++)utf16.setShort(i*2L,(short)text.charAt(i));
                HB.add.invokeVoid(new Object[]{buf,utf16,text.length(),0,text.length()});
                HB.direction.invokeVoid(new Object[]{buf,rtl?5:4});
                HB.guess.invokeVoid(new Object[]{buf});
                HB.shape.invokeVoid(new Object[]{font,buf,null,0});
                Pointer info=HB.infos.invokePointer(new Object[]{buf,count});
                int n=count.getInt(0);
                Pointer positions=HB.positions.invokePointer(new Object[]{buf,count});
                if(n<=0||n!=count.getInt(0)||n>text.length()*16||info==null||positions==null)return List.of();
                var out=new ArrayList<Glyph>(n);
                for(int i=0;i<n;i++){
                    long q=i*20L;
                    out.add(new Glyph(info.getInt(q),info.getInt(q+8),positions.getInt(q)/4096f,
                            positions.getInt(q+8)/4096f,-positions.getInt(q+12)/4096f));
                }
                return List.copyOf(out);
            }finally{
                HB.release.invokeVoid(new Object[]{buf});
                HB.destroy.invokeVoid(new Object[]{font});
            }
        }
        synchronized Raster render(int glyph,int px,boolean bold,boolean italic,boolean emoji,boolean sdf){
            if(closed)return null;
            size(px);
            int flags=Detail.HINT.on()?FT_LOAD_TARGET_LIGHT:FT_LOAD_NO_HINTING;
            if(emoji)flags|=FT_LOAD_COLOR;
            if(FT_Load_Glyph(ft,glyph,flags)!=0)return null;
            var slot=ft.glyph();
            if(!emoji){
                if(bold)FT_GlyphSlot_Embolden(slot);
                if(italic)FT_GlyphSlot_Oblique(slot);
            }
            boolean field=sdf&&!emoji;
            if(FT_Render_Glyph(slot,field?FT_RENDER_MODE_SDF:FT_RENDER_MODE_NORMAL)!=0){
                if(!field||FT_Load_Glyph(ft,glyph,flags)!=0||FT_Render_Glyph(slot,FT_RENDER_MODE_NORMAL)!=0)return null;
                field=false;
            }
            var bmp=slot.bitmap();
            int w=bmp.width(),h=bmp.rows(),stride=bmp.pitch();
            if(w<=0||h<=0||w>512||h>512||stride<=0)return null;
            boolean color=bmp.pixel_mode()==FT_PIXEL_MODE_BGRA;
            if(!color&&bmp.pixel_mode()!=FT_PIXEL_MODE_GRAY)return null;
            ByteBuffer data=bmp.buffer(h*stride);
            if(data==null)return null;
            int[] argb=new int[w*h];
            for(int j=0;j<h;j++)for(int i=0;i<w;i++){
                int p=stride*j+i*(color?4:1);
                if(color){
                    int a=data.get(p+3)&255;
                    argb[j*w+i]=a==0?0:(a<<24)|restore(data.get(p+2),a)<<16|restore(data.get(p+1),a)<<8|restore(data.get(p),a);
                }else argb[j*w+i]=0xffffff|data.get(p)<<24;
            }
            return new Raster(argb,w,h,slot.bitmap_left(),-slot.bitmap_top(),color,field);
        }
        private int restore(byte value,int a){return Math.min(255,((value&255)*255+a/2)/a);}
    }
    static synchronized Face face(String name){
        if(external!=null&&external.backing!=FontLibrary.active().bytes())releasePreviousFont();
        if(missing||unavailable.contains(name))return null;
        Face current=faces.get(name);
        if(current!=null)return current;
        try(var stack=MemoryStack.stackPush()){
            var out=stack.mallocPointer(1);
            if(library==0){
                if(FT_Init_FreeType(out)!=0){missing=true;return null;}
                library=out.get(0);
            }
            ByteBuffer storage;
            boolean local=!name.startsWith("/assets/")&&Path.of(name).isAbsolute();
            if(local){
                var choice=FontLibrary.active();
                if(choice.path()==null||!choice.path().toString().equals(name))return null;
                storage=choice.bytes();
            }else{
                byte[] data;
                if(name.startsWith("/assets/")){
                    try(var in=NativeType.class.getResourceAsStream(name)){if(in==null)throw new FileNotFoundException(name);data=in.readAllBytes();}
                }else{
                    Path path=OS.resolve(name);
                    if(!Files.isRegularFile(path)||Files.size(path)>FontLibrary.MAX_BYTES){unavailable.add(name);return null;}
                    data=Files.readAllBytes(path);
                }
                storage=ByteBuffer.allocateDirect(data.length).put(data).flip();
            }
            if(FT_New_Memory_Face(library,storage,0,out)!=0){unavailable.add(name);return null;}
            Face found=new Face(storage,FT_Face.create(out.get(0)),name);
            if(local)external=found;
            faces.put(name,found);return found;
        }catch(IOException|RuntimeException ex){unavailable.add(name);return null;}
        catch(LinkageError ex){missing=true;return null;}
    }
    /** Drop a preview after the layout and atlas caches have released its glyphs. */
    static synchronized void releasePreviousFont(){
        Face old=external;
        if(old!=null&&old.backing!=FontLibrary.active().bytes()){
            faces.remove(old.file);
            synchronized(old){old.closed=true;FT_Done_Face(old.ft);}
            external=null;
        }
        unavailable.removeIf(name->!name.startsWith("/assets/")&&Path.of(name).isAbsolute());
    }
    static synchronized void close(){
        missing=true;
        for(Face f:faces.values())synchronized(f){f.closed=true;FT_Done_Face(f.ft);}
        faces.clear();unavailable.clear();external=null;
        if(library!=0)FT_Done_FreeType(library);
        library=0;
    }
    private NativeType(){}
}
