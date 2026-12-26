package dev.hyperion.client;

import dev.hyperion.vendor.icyllis.modernui.graphics.Rect;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.FontCollection;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.FontFamily;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.FontPaint;
import dev.hyperion.vendor.icyllis.modernui.graphics.text.OutlineFont;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.awt.Color;
import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/** Maps a ModernUI Core font to the same face and glyph indices in the Minecraft atlas. */
final class EngineFace extends OutlineFont {
    private static final String BOOK="/assets/hyperion/ui/book.ttf";
    private static final String HEAVY="/assets/hyperion/ui/semibold.ttf";
    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    private final String file;
    private final int style;
    private final boolean colorEmoji, heavy;
    private final boolean script;
    private volatile boolean noShape;
    private EngineFace(Font font, String file, int style, boolean heavy, boolean emoji, boolean script) {
        super(font);
        this.file=file;
        this.style=style;
        this.heavy=heavy;
        this.colorEmoji=emoji;
        this.script=script;
    }

    private static FontFamily family(Font regular, String path, Font bold, String boldPath, boolean emoji, boolean script) {
        EngineFace normal=new EngineFace(regular,path,0,false,emoji,script);
        if(emoji)return new FontFamily(normal,normal,normal,normal,true);
        Font weight=bold!=null?bold:regular.deriveFont(Font.BOLD);
        String strong=bold!=null?boldPath:path;
        return new FontFamily(normal,
            new EngineFace(weight,strong,Font.BOLD,bold!=null,false,script),
            new EngineFace(regular.deriveFont(Font.ITALIC),path,Font.ITALIC,false,false,script),
            new EngineFace(weight.deriveFont(weight.getStyle()|Font.ITALIC),strong,Font.BOLD|Font.ITALIC,bold!=null,false,script),
            false);
    }
    private static void system(List<FontFamily> families,String file,boolean emoji,boolean script){
        if(!Files.isRegularFile(NativeType.OS.resolve(file)))return;
        try{
            Font f=Font.createFont(Font.TRUETYPE_FONT,NativeType.OS.resolve(file).toFile());
            families.add(family(f,file,null,null,emoji,script));
        }catch(IOException|java.awt.FontFormatException ignored){}
    }
    private static FontCollection lastCollection;
    private static Font lastCustom;
    private static boolean lastEmoji;
    static FontCollection load(){
        var selection=FontLibrary.active();
        Font custom=selection.face();
        boolean emoji=Detail.EMOJI.on();
        if(lastCollection!=null && lastCustom==custom && lastEmoji==emoji)return lastCollection;
        ArrayList<FontFamily> families=new ArrayList<>(7);
        if(Detail.EMOJI.on())system(families,"seguiemj.ttf",true,false);
        if(custom!=null)families.add(family(ModernText.face(false),selection.path().toString(),null,null,false,true));
        families.add(family(ModernText.bundled(false),BOOK,ModernText.bundled(true),HEAVY,false,false));
        system(families,"Nirmala.ttc",false,true);
        system(families,"LeelawUI.ttf",false,true);
        system(families,"arial.ttf",false,true);
        // Composite logical fonts have a slot in the high byte of the glyph ID.
        // Render those through the JDK, never pass that ID to a different FreeType face.
        families.add(family(new Font(Font.DIALOG,Font.PLAIN,1),null,null,null,false,false));
        lastCustom=custom;
        lastEmoji=emoji;
        return lastCollection=new FontCollection(families.toArray(FontFamily[]::new));
    }

    @Override public int getStyle(){return style;}
    @Override public boolean isColorEmoji(){return colorEmoji;}
    @Override public boolean hasGlyph(int cp,int vs){
        if(colorEmoji && (vs==0xfe0e || !(vs==0xfe0f || cp>=0x1f000 && cp<=0x1faff
                || cp>=0x2600 && cp<=0x27bf || cp==0x20e3)))return false;
        return super.hasGlyph(cp,vs);
    }

    private static boolean useHarfBuzz(char[] text,int start,int end){
        for(int i=start;i<end;i++) if(text[i]>=0x590 && text[i]<=0xeff)return true;
        return false;
    }
    @Override public float doComplexLayout(char[] buf,int contextStart,int contextLimit,
            int start,int limit,boolean rtl,FontPaint paint,IntArrayList glyphs,FloatArrayList positions,
            float[] advances,int advanceOffset,Rect bounds,float x,float y) {
        if(!noShape && (colorEmoji || script && useHarfBuzz(buf,start,limit))){
            try{
                var face=NativeType.face(file);
                if(face!=null){
                    List<NativeType.Glyph> run=face.shape(new String(buf,start,limit-start),rtl);
                    boolean valid=!run.isEmpty();
                    for(var g:run)if(g.id()==0||g.cluster()<0||g.cluster()>=limit-start){valid=false;break;}
                    if(valid){
                        float pen=0, size=paint.getFontSize();
                        for(var glyph:run){
                            if(glyphs!=null)glyphs.add(glyph.id());
                            if(positions!=null){
                                positions.add(x+pen+glyph.x()*size);
                                positions.add(y+glyph.y()*size);
                            }
                            float width=glyph.advance()*size;
                            if(advances!=null)advances[start-advanceOffset+glyph.cluster()]+=width;
                            pen+=width;
                        }
                        return pen;
                    }
                }
            }catch(RuntimeException|LinkageError unavailable){noShape=true;}
        }
        return super.doComplexLayout(buf,contextStart,contextLimit,start,limit,rtl,paint,glyphs,
                positions,advances,advanceOffset,bounds,x,y);
    }

    TypeAtlas.Tile tile(int glyph,int px) {
        if(glyph==0xffff||glyph==0xfffe)return null;
        if(file!=null){
            var face=NativeType.face(file);
            if(face!=null) {
                var baked=TypeAtlas.get(face,glyph,px,(style&Font.BOLD)!=0&&!heavy,
                        (style&Font.ITALIC)!=0,colorEmoji);
                if(baked!=null)return baked;
            }
        }
        return TypeAtlas.get(this,glyph,px);
    }

    NativeType.Raster raster(int glyph,int resolution){
        var vector=chooseFont(resolution).createGlyphVector(FRC,new int[]{glyph});
        var box=vector.getPixelBounds(FRC,0,0);
        if(box.width<=0||box.height<=0||box.width>512||box.height>512)return null;
        BufferedImage image=new BufferedImage(box.width,box.height,BufferedImage.TYPE_BYTE_GRAY);
        var g=image.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setColor(Color.WHITE);
            g.drawGlyphVector(vector,-box.x,-box.y);
        }finally{g.dispose();}
        byte[] mask=((DataBufferByte)image.getRaster().getDataBuffer()).getData();
        int[] pixels=new int[mask.length];
        for(int i=0;i<mask.length;i++)pixels[i]=0x00ffffff|mask[i]<<24;
        return new NativeType.Raster(pixels,box.width,box.height,box.x,box.y,false,false);
    }
}
