package dev.hyperion.client;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.geom.AffineTransform;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** At 2x GUI scale a digit often has only three pixels of ink. Rasterize at that exact size. */
final class SlotDigits {
    private static final String SET="0123456789×.";
    private static final Identifier ID=Identifier.fromNamespaceAndPath("hyperion","dynamic/durability");
    private static final int SIDE=256;
    private static boolean ready,failed;
    static void invalidate(){ready=false;failed=false;}
    private SlotDigits(){}
    private static int height(int step){return Math.min(19,Math.round(step*1.52f));}
    private static int advance(int step,char ch){return ch=='.'?(step+1)/2:step;}
    private static void prepare(){
        var font=ModernText.face(true);
        var frc=new FontRenderContext(null,true,true);
        var mask=new BufferedImage(SIDE,SIDE,BufferedImage.TYPE_BYTE_GRAY);
        var paint=mask.createGraphics();
        try{
            paint.setColor(Color.WHITE);
            paint.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            var start=paint.getTransform();
            for(int i=0;i<SET.length();i++){
                char ch=SET.charAt(i);
                var shape=font.createGlyphVector(frc,new char[]{ch}).getOutline();
                var rect=shape.getBounds2D();
                for(int step=4;step<=14;step++){
                    float h=height(step),w=step-Math.max(1,step*.12f),top=0;
                    if(ch=='×'){top=(h-w)/2;h=w;}
                    if(ch=='.'){w=Math.max(1,Math.round(step*.23f));top=h-w;h=w;}
                    paint.setTransform(start);
                    float weight=ch=='.'?0:Math.max(.32f,step*.092f);
                    paint.translate(i*16+Math.floor((advance(step,ch)-w)*.5)+weight/2,(step-4)*22+top+weight/2);
                    var tf=AffineTransform.getScaleInstance((w-weight)/rect.getWidth(),(h-weight)/rect.getHeight());
                    tf.translate(-rect.getX(),-rect.getY());
                    var outline=tf.createTransformedShape(shape);
                    paint.fill(outline);
                    if(weight>0){
                        paint.setStroke(new BasicStroke(weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                        paint.draw(outline);
                    }
                }
            }
        }finally{paint.dispose();}
        var texture=new DynamicTexture("Hyperion durability",SIDE,SIDE,true);
        var pixels=((DataBufferByte)mask.getRaster().getDataBuffer()).getData();
        for(int i=0;i<pixels.length;i++)texture.getPixels().setPixelABGR(i%SIDE,i/SIDE,0xffffff|(pixels[i]<<24));
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(ID,texture);
        ready=true;
    }
    static boolean draw(GuiGraphicsExtractor g,String text,int x,int y,int ink,boolean shadow){
        if(!ModernText.active()||failed)return false;
        float px=Math.abs(g.pose().m00())*Minecraft.getInstance().getWindow().getGuiScale();
        if(px<1.9f||Math.abs(px-Math.round(px))>.01f)return false;
        int step=Math.min(14,Math.round(px*2.55f)),width;
        do{
            if(step<4)return false;
            width=0;
            for(int i=0;i<text.length();i++)width+=advance(step,text.charAt(i));
            if(width<=px*15)break;
            step--;
        }while(true);
        if(!ready)try{prepare();}catch(RuntimeException|LinkageError|java.awt.AWTError ex){
            failed=true;HyperionClient.report(ex);return false;
        }
        int height=height(step);
        g.pose().pushMatrix();
        try{
            g.pose().translate(x,y+13);
            g.pose().scale(1/px);
            int origin=Math.round((16*px-width+1)/2),pad=Math.max(1,Math.round(px*.52f));
            for(int pass=shadow?1:0;pass>=0;pass--){
                int offset=pass*pad,left=origin+offset,yy=-height-pad-1+offset;
                for(int i=0;i<text.length();i++){
                    char ch=text.charAt(i);
                    int size=advance(step,ch);
                    g.blit(RenderPipelines.GUI_TEXTURED,ID,left,yy,SET.indexOf(ch)*16f,(step-4)*22f,size,height,SIDE,SIDE,pass==1?0xd9000000:ink);
                    left+=size;
                }
            }
        }finally{g.pose().popMatrix();}
        return true;
    }
}
