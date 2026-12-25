package dev.hyperion.client;

import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.*;
import static org.lwjgl.system.MemoryUtil.*;

/** SDL may complete on a different thread. The filters and callback must outlive the call. */
final class BackdropPicker {
    private static final ByteBuffer label=memUTF8("Hyperion");
    private static final ByteBuffer extensions=memUTF8("mp4;webm;mov;m4v;mkv;avi;png;jpg;jpeg");
    private static final SDL_DialogFileFilter.Buffer filters=SDL_DialogFileFilter.calloc(1);
    private static final SDL_DialogFileCallback callback=SDL_DialogFileCallback.create(BackdropPicker::selected);
    private static volatile LayoutScreen pending;
    static {filters.get(0).set(label,extensions);}
    static void open(LayoutScreen screen){
        if(pending!=null)return;
        pending=screen;
        try{
            long window=Minecraft.getInstance().getWindow().handle();
            SDLDialog.SDL_ShowOpenFileDialog(callback,NULL,window,filters,(ByteBuffer)null,false);
        }catch(RuntimeException|LinkageError failed){
            pending=null;
            screen.pickerFailed();
        }
    }
    private static void selected(long data,long files,int filter){
        var screen=pending;
        if(screen==null)return;
        long first=files==NULL?NULL:memGetAddress(files);
        String filename=first==NULL?null:memUTF8(first);
        var mc=Minecraft.getInstance();
        mc.execute(()->{
            pending=null;
            if(mc.gui.screen()!=screen)return;
            if(files==NULL){screen.pickerFailed();return;}
            if(filename==null)return;
            try{screen.onFilesDrop(List.of(Path.of(filename)));}
            catch(InvalidPathException ignored){screen.pickerFailed();}
        });
    }
    private BackdropPicker(){}
}
