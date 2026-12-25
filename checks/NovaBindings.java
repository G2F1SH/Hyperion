package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.PanelScreen.*;

public class NovaBindings implements ClientModInitializer {
    Minecraft mc;
    PanelScreen p;
    BindingList list;
    int tick;
    void check(boolean ok,String s){
        if(!ok)throw new AssertionError(s);
        System.out.println("CHECK "+s);
    }
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void press(int key,int modifiers){p.keyPressed(new KeyEvent(key,0,modifiers));}
    void key(int key){press(key,0);}
    MouseButtonEvent button(float x,float y,int b){
        return new MouseButtonEvent(p.screenX(x),p.screenY(y),new MouseButtonInfo(b,0));
    }
    void click(float x,float y){
        var e=button(x,y,MOUSE_BUTTON_LEFT);p.mouseClicked(e,false);p.mouseReleased(e);
    }
    void query(String text){p.search.setValue(text);}
    BindingList.Row find(String name){return list.visible.stream().filter(r->r.key.getName().equals(name)).findFirst().orElseThrow();}
    void click(String name,boolean reset){
        var row=find(name);
        float y=BindingList.START+row.top+BindingList.ROW/2-p.scroll;
        check(y>=CLIP_TOP&&y<CLIP_BOTTOM,"visible "+name);
        click(reset?930:776,y);
    }
    void step(int t){
        switch(t){
            case 14->{
                mc.gui.setScreen(p=new PanelScreen(mc.gui.screen(),null,mc,false));
                p.select(KEYS);
                list=p.bindings;
                check(list.all.size()==mc.options.keyMappings.length&&list.visible.size()>100,"complete "+list.visible.size());
                check(find("key.right").conflict.isEmpty()&&find("key.debug.clearChat").value.equals("F3+D"),"D distinct from F3+D");
                check(list.visible.stream().filter(r->r.top+BindingList.ROW<=BindingList.END-BindingList.START).count()>=11,"at least eleven full rows");
                check(find("key.jump").top+BindingList.ROW<=BindingList.END-BindingList.START,"jump fits on first page");
                for(var r:list.visible)System.out.println("BIND "+r.category+" / "+r.name+" = "+r.value+" / "+r.conflict);
            }
            case 29->{
                shot("list");key(KEY_SLASH);p.charTyped(new CharacterEvent('/'));
                check(p.search.isFocused()&&p.query.isEmpty(),"slash opens search");
                key(KEY_SLASH);p.charTyped(new CharacterEvent('/'));
                check(p.query.equals("/")&&find("key.command")!=null,"slash typed as a key");
                key(KEY_ESCAPE);press(KEY_F,MOD_CONTROL);check(p.search.isFocused(),"focus");
                "跳跃".codePoints().forEach(c->p.charTyped(new CharacterEvent(c)));
            }
            case 39->{
                shot("jump");check(find("key.jump")!=null,"Chinese search");
                query("space");check(find("key.jump")!=null,"english key");
                query("move forward");check(find("key.forward")!=null,"english action");
                query("鼠标1");check(find("key.attack")!=null,"mouse alias");
                query("JEI Ctrl + F");check(find("key.jei.focusSearch")!=null,"spaced chord");
                query("Xaero's Minimap");check(find("gui.xaero_minimap_settings")!=null,"minimap name");
                query("打开世界地图");check(find("gui.xaero_open_map")!=null,"Chinese map");
                query("open world map");check(find("gui.xaero_open_map")!=null,"English map");
                key(KEY_ESCAPE);query("F8");check(find("key.hyperion.open")!=null,"F8 search");
                query("Xaero");check(list.visible.size()>=20,"map search "+list.visible.size());
            }
            case 50->{shot("maps");query("JEI");check(list.visible.size()>10,"JEI search "+list.visible.size());}
            case 61->{shot("jei");query("JEI ctrl+f");check(find("key.jei.focusSearch")!=null,"JEI combination search");query("key.jei.focusSearch");}
            case 70->{
                click("key.jei.focusSearch",false);
                check(list.capturing(),"capture");
                press(KEY_LCONTROL,MOD_CONTROL);
                check(list.capturing(),"wait for chord");
                press(KEY_K,MOD_CONTROL);
                check(find("key.jei.focusSearch").value.equalsIgnoreCase("ctrl+k"),"Ctrl+K");
            }
            case 78->{
                shot("combo");click("key.jei.focusSearch",true);
                check(find("key.jei.focusSearch").value.equalsIgnoreCase("ctrl+f"),"JEI reset Ctrl+F");
                query("Hyperion");
            }
            case 83->{
                click("key.hyperion.privacy",false);
                press(KEY_LCONTROL,MOD_CONTROL);press(KEY_LSHIFT,MOD_CONTROL|MOD_SHIFT);
                check(list.capturing(),"waiting for primary");
                press(KEY_F8,MOD_CONTROL|MOD_SHIFT);
                var combo=find("key.hyperion.privacy");
                check(combo.value.equalsIgnoreCase("Ctrl+Shift+F8")&&combo.conflict.isEmpty(),"custom chord label "+combo.value);
                var event=new KeyEvent(KEY_F8,0,MOD_SHIFT|MOD_CONTROL);
                check(combo.key.matches(event)&&!HyperionClient.open.matches(event)&&!combo.key.matches(new KeyEvent(KEY_F8,0,0)),"exact chord precedence");
                check(new Appearance().extra("chord.key.hyperion.privacy","").equals("3|key.keyboard.f8"),"persistent chord");
                query("ctrl+shift+f8");check(list.visible.size()==1,"chord search");
            }
            case 86->{
                shot("multi");query("Hyperion");
                click("key.hyperion.privacy",true);
                click("key.hyperion.privacy",false);
                press(KEY_LALT,MOD_ALT);
                var extra=new MouseButtonEvent(p.screenX(660),p.screenY(200),new MouseButtonInfo(4,MOD_ALT));
                p.mouseClicked(extra,false);p.mouseReleased(extra);
                check(HyperionClient.privacy.matchesMouse(extra)&&!HyperionClient.privacy.matchesMouse(button(660,200,4)),"alt mouse chord");
                click("key.hyperion.privacy",true);
                check(new Appearance().extra("chord.key.hyperion.privacy","").isEmpty(),"chord reset");
            }
            case 88->{
                click("key.hyperion.privacy",false);key(KEY_ESCAPE);
                check(HyperionClient.privacy.isUnbound()&&!list.capturing(),"cancel");
                click("key.hyperion.privacy",false);key(KEY_F8);
                check(!find("key.hyperion.privacy").conflict.isEmpty(),"show conflict");
                query("");click(535,45);
                check(list.visible.size()>=2&&list.visible.stream().allMatch(r->!r.conflict.isEmpty()),"filter conflict");
            }
            case 102->{
                shot("conflicts");query("Hyperion");click("key.hyperion.privacy",true);
                check(HyperionClient.privacy.isUnbound(),"single reset");
                click(615,45);check(list.visible.size()==2,"filter + query");
                click(453,45);query("Hyperion");click("key.hyperion.layout",false);
                var extra=button(610,255,4);
                p.mouseClicked(extra,false);p.mouseReleased(extra);
                check(HyperionClient.layout.matchesMouse(extra),"mouse binding");
                query("鼠标 4");check(find("key.hyperion.layout")!=null,"mouse side search");
                query("Mouse 4");check(find("key.hyperion.layout")!=null,"mouse side alias");query("Hyperion");
                click("key.hyperion.layout",false);key(KEY_DELETE);
                check(HyperionClient.layout.isUnbound(),"unbind");
                query("");
            }
            case 115->{
                shot("restored");key(KEY_TAB);key(KEY_DOWN);key(KEY_RETURN);
                check(list.capturing(),"keyboard-only capture");key(KEY_ESCAPE);
                check(!list.capturing(),"keyboard-only cancel");key(KEY_END);
            }
            case 131->{
                var last=list.visible.getLast();
                check(Math.abs(p.scroll-p.limit)<1,"End reaches bottom");
                check(last.top+BindingList.START-p.scroll+BindingList.ROW<=CLIP_BOTTOM,"last row visible");
                shot("end");
                key(KEY_HOME);
            }
            case 146->{
                var a=button(984,101,MOUSE_BUTTON_LEFT);
                var b=button(984,527,MOUSE_BUTTON_LEFT);
                p.mouseClicked(a,false);p.mouseDragged(b,0,b.y()-a.y());p.mouseReleased(b);
                check(p.scroll==p.limit&&p.limit>0,"scroll thumb drag to bottom");
                query("NoSuchActionString");check(list.visible.isEmpty(),"empty");
            }
            case 156->{shot("empty");query("");click(620,46);}
            case 166->{shot("unbound");click(710,564);check(mc.gui.screen()!=p,"vanilla screen");mc.gui.screen().onClose();}
            case 178->{check(mc.gui.screen()==p&&p.tab==KEYS&&!list.visible.isEmpty(),"back from vanilla");System.out.println("HYPERION_BINDINGS_OK");mc.stop();}
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
            try{step(++tick);}catch(Throwable t){System.out.println("TEST_FAIL");t.printStackTrace();mc.stop();}
        });
    }
}
