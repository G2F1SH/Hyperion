package dev.hyperion.client;
public class MediaTest {
    public static void main(String[] args)throws Exception{
        try(var api=new WindowsMedia()){
            var meta=api.read(true,true);
            if(meta==null){System.out.println("NO_SESSION");return;}
            System.out.println("Session: QQMusic="+meta.id().toLowerCase().contains("qqmusic")+" playing="+meta.playing()+" timeline="+(meta.totalMs()>0)+" title="+!meta.title().isBlank()+" artist="+!meta.artist().isBlank());
            if(meta.art()!=null){
                var im=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(meta.art()));
                System.out.println("Artwork "+im.getWidth()+"x"+im.getHeight());
            }
            for(int i=0;i<20;i++){
                var check=api.read(false,true);
                if(check!=null&&check.art()!=null)throw new AssertionError("cover disabled");
            }
            System.out.println("ART_OFF_OK");
        }
    }
}
