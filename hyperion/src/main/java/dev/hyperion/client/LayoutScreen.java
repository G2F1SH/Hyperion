package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.HudLayout.*;

final class LayoutScreen extends Screen {
    final Screen parent;
    final InfoHud hud;
    final HudLayout draft;
    List<Box> boxes=List.of();
    String selected;
    private final ArrayDeque<HudLayout> undo=new ArrayDeque<>();
    private float offsetX,offsetY,guideX=-1,guideY=-1;
    private boolean dragging,snap=true,saveError,topDock;
    float k,w,h;
    private record Tool(int x,int width){
        boolean contains(float mx,float my){
            return Math.abs(mx-x)<=width*.5f&&Math.abs(my-29)<=20;
        }
    }
    private static final Tool[] tools={new Tool(29,42),new Tool(75,42),new Tool(121,42),
        new Tool(211,114),new Tool(299,42),new Tool(345,42),new Tool(424,90)};
    private int pressed=-1;
    private final float[] glow=new float[tools.length];
    private float knob=1;
    private long lastFrame;
    private float statusWidth;
    private Thread importing;
    private static final String[] tips={"panel.cancel","layout.undo","layout.reset","layout.snap","layout.shrink","layout.grow","layout.commit"};

    LayoutScreen(Screen parent,InfoHud hud){
        this(parent,hud,false);
    }
    LayoutScreen(Screen parent,InfoHud hud,boolean menu){
        super(Component.literal(UiLang.tr(menu?"layout.menu":"layout.edit")));
        this.parent=parent;this.hud=hud;
        draft=menu?new HudLayout(hud.settings,true):new HudLayout(hud.layout);
    }
    @Override protected void init(){
        k=scale(minecraft);w=width/k;h=height/k;
        dragging=false;guideX=guideY=-1;pressed=-1;
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(draft.menu){
            if(!HomeMenu.background(g,draft,width,height))extractPanorama(g,delta);
        }else{
            if(minecraft.level==null)extractPanorama(g,delta);
            g.fill(0,0,width,height,0x73000000);
        }
    }
    private float left(){return w/2-239;}
    private float top(){return topDock?27:h-134;}
    private float statusY(){return topDock?87:-29;}
    private boolean overDock(float x,float y){
        if(draft.menu&&extras(x,y)>=0)return true;
        x-=left();y-=top();
        return x>=0&&x<=478&&y>=0&&y<=58||
            Math.abs(x-239)<=statusWidth/2&&Math.abs(y-statusY())<=18;
    }
    private boolean disabled(int i){
        if(i==6&&importing!=null)return true;
        if(i==1)return undo.isEmpty();
        if(i==4||i==5)return selected==null||find(selected)==null||
            (i==4?draft.percent(selected)<=50:draft.percent(selected)>=200);
        return false;
    }
    private int button(float x,float y){
        x-=left();y-=top();
        for(int i=0;i<tools.length;i++)if(tools[i].contains(x,y))return i;
        return -1;
    }
    private Box find(String key){
        for(Box b:boxes)if(b.key().equals(key))return b;
        return null;
    }
    private Box hit(float x,float y){
        for(var box:boxes.reversed())if(box.hit(x,y))return box;
        return null;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        ModernText.beginFrame();
        var c=new Canvas(g,font);
        float x=mx/k,y=my/k;
        var win=minecraft.getWindow();
        double sx=minecraft.mouseHandler.getScaledXPos(win),sy=minecraft.mouseHandler.getScaledYPos(win);
        if(Math.abs(mx-sx)<1.1&&Math.abs(my-sy)<1.1){x=(float)sx/k;y=(float)sy/k;}
        int accent=hud.settings.hue().rgb;
        c.translate(0,0);
        g.pose().scale(k);
        try{
            if(snap){
                for(float i=w/2%40;i<w;i+=40)c.line(i,0,1,h,WHITE,.045f);
                for(float i=h/2%40;i<h;i+=40)c.line(0,i,w,1,WHITE,.045f);
                c.line(w/2,0,1,h,WHITE,.14f);
                c.line(0,h/2,w,1,WHITE,.14f);
            }
            if(draft.menu)boxes=HomeMenu.paint(c,w,h,draft,null,x,y);
            var map=draft.menu?null:XaeroHud.bounds(w,h);
            if(map!=null)mapFrame(c,map);
            if(guideX>=0)c.line(guideX,0,1.2f,h,accent,.92f);
            if(guideY>=0)c.line(0,guideY,w,1.2f,accent,.92f);
            if(!draft.menu)boxes=hud.paint(minecraft,c,w,h,draft,true,selected);
            if(selected!=null&&find(selected)==null)selected=null;
            var hover=dragging||overDock(x,y)||pressed>=0?null:hit(x,y);
            for(var box:boxes){
                boolean active=box.key().equals(selected);
                if(active||box==hover){
                    float xx=box.x()-4,yy=box.y()-4,ww=box.w()+8,hh=box.h()+8;
                    int color=active?accent:WHITE;
                    c.sliced("editFrame",xx,yy,ww,hh,11,color,active?.96f:.54f);
                    if(active)for(float px:new float[]{xx,xx+ww})for(float py:new float[]{yy,yy+hh}){
                        c.icon("circle",px,py,8,0x161616);
                        c.icon("circle",px,py,5.5f,color);
                    }
                }
            }
            if(boxes.isEmpty())c.center(UiLang.tr("layout.empty"),w/2,h/2,20,true,BODY);
            if(hover!=null||dragging)g.requestCursor(CursorTypes.RESIZE_ALL);
            int hot=dragging?-1:button(x,y);
            if(hot>=0&&!disabled(hot))g.requestCursor(CursorTypes.POINTING_HAND);
            if(!dragging){
                toolbar(c,hot,accent);
                if(draft.menu)menuTools(c,x,y);
            }
            else if(selected!=null){
                Box b=find(selected);
                if(b!=null){
                    String pos=Math.round(b.x())+" , "+Math.round(b.y());
                    float px=Math.clamp(b.centerX(),74,w-74),py=b.y()>52?b.y()-26:b.bottom()+26;
                    c.sliced("hudBg",px-60,py-15,120,30,9,0x181818,.93f);
                    c.center(pos,px,py,15,true,BODY);
                }
            }
        }finally{c.restore();ModernText.flush();}
    }
    private void mapFrame(Canvas c,Box map){
        float x=Math.max(6,map.x()+4),y=Math.max(6,map.y()+4);
        float width=Math.min(w-6,map.right()-4)-x,height=Math.min(h-6,map.bottom()-4)-y;
        if(width<32||height<32)return;
        int mint=0x83dfc4;
        c.sliced("hudBg",x,y,width,height,9,0x142e26,.34f);
        c.sliced("editFrame",x,y,width,height,11,mint,.53f);
        float cx=x+width/2,cy=y+height/2;
        boolean label=width>=114&&height>=74;
        c.icon("radar",cx,label?cy-12:cy,24,mint);
        if(label)c.center(UiLang.tr("option.xaerominimap"),cx,cy+15,15,true,BODY);
    }
    private void toolbar(Canvas c,int hot,int accent){
        c.translate(left(),top());
        c.draw("toolRail",-14,-14,506,86);
        long now=System.nanoTime();
        float dt=Math.clamp((now-lastFrame)*1e-9f,0,.12f);
        lastFrame=now;
        float ease=hud.settings.enabled("motion")?1-(float)Math.exp(-dt*24):1;
        knob+=((snap?1:0)-knob)*ease;
        for(int i=0;i<tools.length;i++){
            int x=tools[i].x;
            boolean disabled=disabled(i),over=hot==i&&!disabled,down=pressed==i&&over;
            glow[i]+=((over?1:0)-glow[i])*ease;
            int color=disabled?0x797979:blend(0xe5e5e5,WHITE,glow[i]);
            float width=tools[i].width;
            int fill=i==6?blend(hud.settings.hue().fill,WHITE,glow[i]*.1f):WHITE;
            c.sliced("dockButton",x-width/2,9,width,40,12,fill,i==6?(down?.8f:1):down?.16f:.09f*glow[i]);
            if(i==6){
                c.icon("check",x-20,29,19,WHITE);
                c.bounded(UiLang.tr("layout.save"),x-5,29,16,true,WHITE,41);
            }else if(i==3){
                c.icon("snap",x-39,29,18,blend(color,accent,knob));
                c.bounded(UiLang.tr("layout.snap"),x-25,29,16,true,color,37);
                c.draw("track",x+16,20,32,18,blend(0x616161,hud.settings.hue().fill,knob),1);
                c.draw("knob",x+14.75f+knob*14,18.75f,20.5f,20.5f);
            }else c.icon(switch(i){case 0->"x";case 1->"undo";case 2->"reset";case 4->"minus";default->"plus";},x,29,19,color);
        }
        float cy=statusY();
        String status=saveError?UiLang.tr("layout.failed"):hot==3?(snap?UiLang.tr("layout.snap_off"):UiLang.tr("layout.snap_on")):
            hot>=0&&!disabled(hot)?UiLang.tr(tips[hot]):selected==null?(draft.menu?UiLang.tr("layout.menu"):UiLang.tr("layout.edit")):title(selected)+"    "+draft.percent(selected)+"%";
        float width=statusWidth=c.width(status,16,true)+58;
        c.sliced("hudBg",239-width/2,cy-18,width,36,9,0x161616,.94f);
        c.icon("layout",239-width/2+21,cy,18,accent);
        c.text(status,239-width/2+39,cy,16,true,saveError?WARM:BODY);
        c.restore();
    }
    private String title(String key){
        if(draft.menu)return HomeMenu.label(key);
        for(var t:HudSettings.items)if(t.key().equals(key))return t.name();
        return Tools.find(key).name();
    }

    private void remember(){
        if(undo.size()>=48)undo.removeFirst();
        undo.addLast(new HudLayout(draft));
    }
    private void undo(){
        if(undo.isEmpty())return;
        draft.restore(undo.removeLast());
        dragging=false;guideX=guideY=-1;
    }
    private void resize(Box b,int amount){
        if(b==null)return;
        int old=draft.percent(b.key()),next=Math.clamp(old+amount,50,200);
        if(next==old)return;
        remember();
        float bw=b.w()*next/old,bh=b.h()*next/old;
        var resized=new Box(b.key(),0,0,bw,bh,0);
        float left=b.centerX()-bw/2,top=b.centerY()-bh/2;
        draft.pins.put(b.key(),resized.move(left,top,w,h,next));
    }
    private void move(float x,float y,boolean magnetic){
        Box b=find(selected);if(b==null)return;
        guideX=guideY=-1;
        if(magnetic){
            float thresholdX=7,thresholdY=7;
            float xx=x,yy=y;
            for(int n=-1;n<boxes.size();n++){
                Box other=n<0?null:boxes.get(n);
                if(other==b)continue;
                float[] xs=n<0?new float[]{EDGE,w/2,w-EDGE}:new float[]{other.x(),other.centerX(),other.right()};
                float[] ys=n<0?new float[]{EDGE,h/2,h-EDGE}:new float[]{other.y(),other.centerY(),other.bottom()};
                for(int i=0;i<3;i++){
                    float dx=xs[i]-b.w()*i/2-x,dy=ys[i]-b.h()*i/2-y;
                    if(Math.abs(dx)<thresholdX){thresholdX=Math.abs(dx);xx=x+dx;guideX=xs[i];}
                    if(Math.abs(dy)<thresholdY){thresholdY=Math.abs(dy);yy=y+dy;guideY=ys[i];}
                }
            }
            x=xx;y=yy;
        }
        draft.pins.put(selected,b.move(x,y,w,h,draft.percent(selected)));
        if(x+b.w()>left()-12&&x<left()+490){
            if(y+b.h()>h-194)topDock=true;
            else if(y<175)topDock=false;
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        float x=(float)e.x()/k,y=(float)e.y()/k;
        if(dragging||pressed>=0)return true;
        if(draft.menu&&e.button()==MOUSE_BUTTON_LEFT&&extras(x,y)>=0){
            menuAction(extras(x,y));return true;
        }
        if(overDock(x,y)){
            int i=button(x,y);
            if(i>=0&&!disabled(i)&&e.button()==MOUSE_BUTTON_LEFT)pressed=i;
            return true;
        }
        var b=hit(x,y);
        selected=b==null?null:b.key();
        if(b!=null){
            if(e.button()==MOUSE_BUTTON_RIGHT){remember();draft.pins.remove(selected);}
            else if(e.button()==MOUSE_BUTTON_LEFT){
                remember();dragging=true;
                offsetX=x-b.x();offsetY=y-b.y();
            }
        }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dragging&&e.button()==MOUSE_BUTTON_LEFT)
            move((float)e.x()/k-offsetX,(float)e.y()/k-offsetY,snap&&!e.hasAltDown());
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(pressed>=0&&e.button()==MOUSE_BUTTON_LEFT){
            int i=pressed;pressed=-1;
            if(button((float)e.x()/k,(float)e.y()/k)==i&&!disabled(i))switch(i){
                case 0->onClose();
                case 1->undo();
                case 2->{remember();draft.pins.clear();draft.hidden.clear();selected=null;topDock=false;}
                case 3->snap=!snap;
                case 4,5->resize(find(selected),i==4?-5:5);
                case 6->save();
            }
            return true;
        }
        if(dragging&&e.button()==MOUSE_BUTTON_LEFT){
            if(!undo.isEmpty()&&undo.getLast().pins.equals(draft.pins))undo.removeLast();
            dragging=false;guideX=guideY=-1;
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!dragging&&pressed<0&&dy!=0&&!overDock((float)x/k,(float)y/k)){
            var b=hit((float)x/k,(float)y/k);
            if(b!=null){selected=b.key();resize(b,dy>0?5:-5);}
        }
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e){
        int code=e.key();
        if(pressed>=0){if(code==KEY_ESCAPE)pressed=-1;return true;}
        if(code==KEY_ESCAPE){if(dragging)undo();else onClose();return true;}
        if(code==KEY_Z&&e.hasControlDown()){undo();return true;}
        if(dragging)return true;
        if(code==KEY_RETURN||code==KEY_NUMPADENTER){save();return true;}
        if(code==KEY_TAB&&!boxes.isEmpty()){
            var list=draft.elements().stream().filter(t->find(t)!=null).toList();
            int n=list.indexOf(selected==null?"":selected);
            selected=list.get(Math.floorMod(n+(e.hasShiftDown()?-1:1),list.size()));
        }
        if(selected!=null){
            var b=find(selected);if(b==null)return true;
            if(code==KEY_BACKSPACE){remember();draft.pins.remove(selected);}
            if(code==KEY_DELETE&&draft.menu)menuAction(0);
            float dx=code==KEY_LEFT?-1:code==KEY_RIGHT?1:0,dy=code==KEY_UP?-1:code==KEY_DOWN?1:0;
            if(dx!=0||dy!=0){
                remember();int step=e.hasShiftDown()?10:1;
                move(b.x()+dx*step,b.y()+dy*step,false);
            }
        }
        return true;
    }
    void save(){
        if(importing!=null)return;
        var original=draft.menu?new HudLayout(hud.settings,true):hud.layout;
        boolean enabled=hud.settings.enabled("custom_home");
        draft.save(hud.settings);
        if(draft.menu)hud.settings.set("custom_home",true);
        try{
            hud.settings.save();
            if(!draft.menu)hud.layout=new HudLayout(draft);
            onClose();
        }catch(IOException|SecurityException ex){
            original.save(hud.settings);hud.settings.set("custom_home",enabled);
            saveError=true;HyperionClient.report(ex);
        }
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
    @Override public void removed(){
        if(importing!=null){importing.interrupt();importing=null;}
        super.removed();
    }
    private int extras(float x,float y){
        float start=w/2-238,top=topDock?138:h-53;
        if(y<top||y>top+36||x<start||x>=start+476)return -1;
        if(x>=start+440)return 5;
        return (x-start)%88<84?(int)((x-start)/88):-1;
    }
    private String status="";
    private void menuTools(Canvas c,float mx,float my){
        float top=topDock?138:h-53;
        String[] labels={selected!=null&&draft.hidden.contains(selected)?UiLang.tr("layout.show"):UiLang.tr("layout.hide"),
            UiLang.tr("layout.picture"),UiLang.tr("layout.video"),UiLang.format("layout.dim",draft.shade+"%"),UiLang.tr("layout.default")};
        int over=extras(mx,my);
        int active=draft.picture.isEmpty()?4:MenuBackdrop.movie(draft.picture)?2:1;
        for(int i=0;i<labels.length;i++){
            float x=w/2-238+88*i;
            boolean enabled=i==0?selected!=null&&!selected.equals("edit"):i==3||importing==null;
            boolean hot=i==over&&enabled;
            c.sliced("hudBg",x,top,84,36,9,hot?hud.settings.hue().fill:0x1a1a1a,.94f);
            c.centered(labels[i],x+42,top+18,15,true,!enabled?0x838383:i==active&&!hot?hud.settings.hue().rgb:WHITE,76);
            if(hot)c.g.requestCursor(CursorTypes.POINTING_HAND);
        }
        boolean pick=over==5&&importing==null;
        c.sliced("hudBg",w/2+202,top,36,36,9,pick?hud.settings.hue().fill:0x1a1a1a,.94f);
        c.icon("plus",w/2+220,top+18,19,importing==null?WHITE:0x838383);
        if(pick)c.g.requestCursor(CursorTypes.POINTING_HAND);
        String hint=importing!=null?"layout.importing":pick?"layout.pick":!status.isEmpty()?status:MenuBackdrop.problem(draft.picture);
        if(hint.isEmpty()&&(over==1||over==2))hint=over==1?"layout.drop":"layout.drop_video";
        if(hint.isEmpty()&&active==2&&!MenuBackdrop.playing())hint="layout.loading_video";
        if(!hint.isEmpty()){
            hint=UiLang.tr(hint);
            float extent=Math.min(w-28,c.width(hint,16,false)+38);
            float yy=topDock?h-68:32;
            c.sliced("hudBg",w/2-extent/2,yy,extent,36,9,0x181818,.97f);
            c.centered(hint,w/2,yy+18,16,false,BODY,extent-24);
        }
    }
    private void menuAction(int i){
        status="";
        switch(i){
            case 0->{
                if(selected!=null&&!selected.equals("edit")){
                    remember();
                    if(!draft.hidden.add(selected))draft.hidden.remove(selected);
                }
            }
            case 1,2->{
                if(importing!=null)return;
                try{
                    java.nio.file.Files.createDirectories(MenuBackdrop.DIR);
                    try(var entries=java.nio.file.Files.list(MenuBackdrop.DIR)){
                        var list=entries.filter(MenuBackdrop::valid).map(p->p.getFileName().toString())
                                .filter(s->MenuBackdrop.movie(s)==(i==2)).sorted().toList();
                        if(list.isEmpty()){status=i==2?"layout.drop_video":"layout.drop";return;}
                        String next=list.get((list.indexOf(draft.picture)+1)%list.size());
                        if(!next.equals(draft.picture)){remember();draft.picture=next;}
                        else if(!MenuBackdrop.problem(next).isEmpty())MenuBackdrop.invalidate();
                    }
                }catch(IOException e){status=i==2?"layout.bad_video":"layout.bad_image";}
            }
            case 3->{remember();draft.shade=draft.shade>=90?0:10*(draft.shade/10+1);}
            case 4->{if(importing==null&&!draft.picture.isEmpty()){remember();draft.picture="";}}
            case 5->{if(importing==null)BackdropPicker.open(this);}
        }
    }
    void pickerFailed(){status="layout.unsupported";}
    @Override public void onFilesDrop(List<java.nio.file.Path> paths){
        if(!draft.menu||paths.isEmpty()||importing!=null)return;
        var file=paths.getFirst();
        if(!MenuBackdrop.valid(file)){status="layout.unsupported";return;}
        importing=Thread.ofPlatform().daemon().name("Hyperion background import").unstarted(()->{
            Thread task=Thread.currentThread();
            try{
                String name=MenuBackdrop.importMedia(file);
                minecraft.execute(()->finishImport(task,name,""));
            }catch(InterruptedException ignored){Thread.currentThread().interrupt();}
            catch(IOException|RuntimeException ex){
                String reason=ex instanceof MenuVideo.MissingDecoder?"layout.no_decoder":
                    MenuBackdrop.movie(file.toString())?"layout.bad_video":"layout.bad_image";
                minecraft.execute(()->finishImport(task,"",reason));
            }
        });
        importing.start();
    }
    private void finishImport(Thread task,String name,String reason){
        if(importing!=task)return;
        importing=null;status=reason;
        if(!name.isEmpty()){
            remember();draft.picture=name;
            MenuBackdrop.invalidate();
        }
    }
}
