package dev.hyperion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screens.Screen;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.PanelScreen.*;

public class NovaCompat implements ClientModInitializer {
    Minecraft mc;
    PanelScreen p;
    int tick;
    final boolean mini=has("xaerominimap"), world=has("xaeroworldmap"), jei=has("jei"), gui=has("mezz_config_gui");
    final String[] ids={"xaerominimap","xaeroworldmap","jei"};
    static boolean has(String id){return FabricLoader.getInstance().isModLoaded(id);}
    static void check(boolean ok,String s){
        if(!ok)throw new AssertionError(s);
        System.out.println("CHECK "+s);
    }
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void click(float x,float y){
        var e=new MouseButtonEvent(p.screenX(x),p.screenY(y),new MouseButtonInfo(MOUSE_BUTTON_LEFT,0));
        p.mouseClicked(e,false);
        p.mouseReleased(e);
    }
    void open(String id){
        var item=p.cards.stream().filter(t->t.key().equals(id)).findFirst().orElseThrow();
        int i=p.cards.indexOf(item);
        System.out.println("CHECK click "+id+" tick="+tick+" tab="+p.tab+" visible="+(mc.gui.screen()==p)
            +" closing="+p.closing+" peek="+p.peekMouse+"/"+p.peekKey+" recording="+(p.recording!=null)
            +" size="+p.width+"x"+p.height+" point="+p.screenX(cardX(i)+115)+","+p.screenY(p.cardY(i)+42));
        click(cardX(i)+115,p.cardY(i)+42);
        Screen cur=mc.gui.screen();
        if(cur==p)System.out.println("CHECK stayed tab="+p.tab+" message="+p.notice+" query="+p.query);
        if(id.equals("jei")&&!gui){
            check(cur==p&&p.tab==KEYS&&!p.bindings.visible.isEmpty()&&p.query.equals("JEI"),"JEI bindings fallback");
            return;
        }
        check(cur!=null&&cur!=p,"opened "+id+" "+cur);
        String type=cur.getClass().getName();
        check(type.startsWith(id.equals("jei")?(gui?"net.mezzdev.config.gui.":"net.minecraft.client.gui.screens.options.controls."):"xaero."),"native "+type);
    }
    @Override public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
            try{step(++tick);}catch(Throwable t){System.out.println("TEST_FAIL");t.printStackTrace();mc.stop();}
        });
    }
    void step(int n)throws Exception{
        if(n==15){
            var wheel=HyperionClient.wheel;
            var y=getKey("key.keyboard.y");
            var alternate=getKey("key.keyboard.k");
            var j=getKey("key.keyboard.j");
            check(wheel.matches(mini?alternate:y)&&wheel.temporary()==mini,"effective wheel key");
            check(wheel.saveString().equals(y.getName()),"preferred key preserved");
            if(mini){
                var mapKey=KeyMapping.get("gui.xaero_minimap_settings");
                mapKey.setKey(UNKNOWN);
                wheel.reconcile(mc.options);
                check(wheel.matches(y)&&!wheel.temporary(),"Y restored when available");
                mapKey.setKey(y);
                HyperionClient.layout.setKey(alternate);
                wheel.reconcile(mc.options);
                check(wheel.matches(j),"avoid occupied K");
                HyperionClient.layout.setKey(UNKNOWN);
                wheel.setKey(j);wheel.reconcile(mc.options);
                check(wheel.matches(j)&&!wheel.temporary()&&wheel.saveString().equals(j.getName()),"custom key preserved");
                wheel.setKey(UNKNOWN);wheel.reconcile(mc.options);
                check(wheel.isUnbound(),"unbound preserved");
                wheel.setKey(y);wheel.reconcile(mc.options);
                KeyMapping.resetMapping();
            }
            for(var k:mc.options.keyMappings){
                if(k.getName().startsWith("gui.xaero")||k.getName().contains("hyperion")||k.getName().contains("jei"))
                    System.out.println("MAPPING "+k.getName()+" "+k.getTranslatedKeyMessage().getString());
            }
            mc.gui.setScreen(p=new PanelScreen(mc.gui.screen(),null,mc,false));
            p.select(MODS);
            System.out.println("CHECK "+p.cards);
            for(var id:ids)check(p.cards.stream().filter(t->t.key().equals(id)).count()==(has(id)?1:0),"only installed "+id);
        }
        if(n==33)shot("mods");
        for(int i=0;i<ids.length;i++){
            var id=ids[i];
            if(!has(id))continue;
            int t=n-i*34;
            if(t==37)open(id);
            if(t==48)shot(id);
            if(t==50){
                if(id.equals("jei")&&!gui)p.select(MODS);
                else mc.gui.screen().keyPressed(new KeyEvent(KEY_ESCAPE,0,0));
            }
            if(t==59)check(mc.gui.screen()==p&&p.tab==MODS,"return "+id+" "+mc.gui.screen());
            if(!id.equals("jei")){
                if(t==60)open(id);
                if(t==64)mc.gui.screen().getClass().getMethod("goBack").invoke(mc.gui.screen());
                if(t==68)check(mc.gui.screen()==p&&p.tab==MODS,"back "+id);
            }
        }
        if(n==135){
            for(String q:List.of("小地图","Xaero's Minimap","世界地图","World Map","配方","just enough items")){
                p.search.setValue(q);
                String id=q.contains("小地图")||q.contains("Minimap")?ids[0]:q.contains("地图")||q.contains("Map")?ids[1]:ids[2];
                check(p.cards.stream().anyMatch(t->t.key().equals(id))==has(id),"search "+q);
            }
            p.search.setValue("");
            p.select(KEYS);
        }
        if(n==149){
            shot("keys");
            check(p.bindings.visible.size()==mc.options.keyMappings.length,"all bindings "+p.bindings.visible.size());
            p.search.setValue("Xaero");
            long count=Arrays.stream(mc.options.keyMappings).filter(k->k.getName().startsWith("gui.xaero_")).count();
            check(p.bindings.visible.size()==count,"map shortcuts "+count);
        }
        if(n==166){shot("maps");p.search.setValue("JEI");}
        if(n==181){shot("search");System.out.println("HYPERION_COMPAT_OK");mc.stop();}
    }
}
