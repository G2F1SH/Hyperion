package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.options.*;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.input.*;
import java.util.*;
import java.nio.file.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.system.MemoryUtil.*;

public class NovaVideo implements ClientModInitializer {
    Minecraft mc;
    int tick,stalls;
    Screen title;
    LayoutScreen editor;
    Appearance prefs;
    String clip,pic;
    long pid;
    void dialogResult(String file,boolean error)throws Exception{
        var pending=BackdropPicker.class.getDeclaredField("pending");pending.setAccessible(true);
        var callback=BackdropPicker.class.getDeclaredField("callback");callback.setAccessible(true);
        pending.set(null,editor);
        var fn=(SDL_DialogFileCallback)callback.get(null);
        try(var stack=MemoryStack.stackPush()){
            var list=stack.callocPointer(2);
            if(file!=null)list.put(0,stack.UTF8(file));
            fn.invoke(NULL,error?NULL:list.address(),0);
        }
    }
    Path path=Path.of("../clip341.mp4");
    void shot(String file){Screenshot.grab(mc.gameDirectory,file+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void require(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("CHECK "+name);}
    void click(int n){
        var e=new MouseButtonEvent((editor.w/2-196+n*88)*editor.k,(editor.h-35)*editor.k,new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        editor.mouseClicked(e,false);editor.mouseReleased(e);
    }
    long process(){
        return ProcessHandle.current().children().filter(p->p.info().command().orElse("").toLowerCase().contains("ffmpeg"))
            .mapToLong(ProcessHandle::pid).findFirst().orElse(0);
    }
    void waitFor(String label){
        if(stalls++>=240)throw new AssertionError(label+" "+MenuBackdrop.problem(editor.draft.picture));
        tick--;
    }
    void running(){
        require(MenuBackdrop.playing()&&pid!=0&&pid==process(),"same decoder on "+mc.gui.screen().getClass().getSimpleName());
    }
    void step()throws Exception{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        switch(++tick){
            case 20->{
                prefs=HyperionClient.preferences;
                title=mc.gui.screen();
                require(MenuBackdrop.resolve("../clip341.mp4")==null,"reject path outside library");
                mc.gui.setScreen(editor=new LayoutScreen(title,HyperionClient.hud,true));
                click(2);
            }
            case 32->{
                shot("drop");
                Path local=Path.of("example 影片.mp4");
                Files.copy(path,local,StandardCopyOption.REPLACE_EXISTING);
                dialogResult(null,false);
                require(editor.draft.picture.isEmpty(),"native cancel leaves draft intact");
                dialogResult(null,true);
                require(editor.draft.picture.isEmpty(),"native failure leaves draft intact");
                dialogResult(local.toAbsolutePath().toString(),false);
            }
            case 47->{
                if(!MenuBackdrop.playing()){waitFor("first video frame");return;}
                clip=editor.draft.picture;pid=process();
                require(MenuBackdrop.movie(clip)&&Files.mismatch(path,MenuBackdrop.resolve(clip))==-1,"unchanged local movie");
                running();shot("preview");
                click(3);editor.save();
            }
            case 62->{
                require(mc.gui.screen()==title&&clip.equals(new Appearance().extra("menu.image","")),"persist film");
                running();shot("video");
                mc.gui.setScreen(new OptionsScreen(title,mc.options));
            }
            case 77->{running();shot("options");mc.gui.setScreen(new SoundOptionsScreen(title,mc.options));}
            case 98->{running();shot("sound");mc.gui.setScreen(new JoinMultiplayerScreen(title));}
            case 113->{running();shot("multi");mc.gui.setScreen(new PanelScreen(title,null,mc,false));}
            case 128->{running();shot("panel");mc.gui.setScreen(title);}
            case 143->{running();shot("loop");mc.gui.setScreen(editor=new LayoutScreen(title,HyperionClient.hud,true));}
            case 153->{running();click(4);}
            case 164->{
                require(editor.draft.picture.isEmpty()&&!MenuBackdrop.playing()&&process()==0,"draft panorama stops video");
                shot("panorama");
                editor.keyPressed(new KeyEvent(KEY_Z,0,MOD_CONTROL));
            }
            case 178->{
                if(!MenuBackdrop.playing()){waitFor("undo");return;}
                require(clip.equals(editor.draft.picture),"undo to film");
                Path broken=Path.of("broken.mp4");
                Files.writeString(broken,"not media");
                editor.onFilesDrop(List.of(broken));
            }
            case 195->{
                shot("error");
                require(clip.equals(editor.draft.picture)&&MenuBackdrop.playing(),"invalid import keeps previous clip");
                editor.onFilesDrop(List.of(Path.of("screenshots/panorama.png")));
            }
            case 221->{
                if(MenuBackdrop.movie(editor.draft.picture)){waitFor("photo import");return;}
                pic=editor.draft.picture;
                require(!pic.isBlank()&&process()==0,"picture stops decoder");editor.save();
            }
            case 237->{shot("photo");mc.gui.setScreen(new OptionsScreen(title,mc.options));}
            case 249->{
                shot("photooptions");
                require(pic.equals(new Appearance().extra("menu.image","")),"picture persists");
                mc.gui.setScreen(editor=new LayoutScreen(title,HyperionClient.hud,true));click(2);
            }
            case 261->{
                if(!MenuBackdrop.playing()){waitFor("switch to video");return;}
                editor.onClose();
            }
            case 274->{
                require(!MenuBackdrop.playing()&&process()==0&&pic.equals(prefs.extra("menu.image","")),"cancel discards video preview");
                prefs.extraValue("menu.image","absent.mp4");mc.gui.setScreen(title);
            }
            case 285->{
                require(MenuBackdrop.problem("absent.mp4").equals("layout.missing_media"),"missing file fallback");
                shot("fallback");
                System.setProperty("hyperion.ffmpeg",Path.of("not-installed.exe").toAbsolutePath().toString());
                prefs.extraValue("menu.image",clip);
                mc.gui.setScreen(editor=new LayoutScreen(title,HyperionClient.hud,true));
            }
            case 297->{
                require(MenuBackdrop.problem(clip).equals("layout.no_decoder"),"missing decoder fallback");
                shot("decoder");System.clearProperty("hyperion.ffmpeg");
                click(2);editor.save();
            }
            case 313->{
                if(!MenuBackdrop.playing()){waitFor("retry after missing decoder");return;}
                prefs.set("custom_home",false);mc.gui.setScreen(title);
            }
            case 330->{
                require(!MenuBackdrop.playing()&&process()==0,"disabling custom menu stops playback");
                prefs.set("custom_home",true);mc.gui.setScreen(title);
            }
            case 348->{
                if(!MenuBackdrop.playing()){waitFor("re-enable");return;}
                System.out.println("HYPERION_VIDEO_OK "+process());mc.stop();
            }
        }
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(c->{mc=c;try{step();}catch(Throwable ex){ex.printStackTrace();System.out.println("TEST_FAIL");mc.stop();}});}
}
