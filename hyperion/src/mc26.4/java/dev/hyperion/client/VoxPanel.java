package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import static dev.hyperion.client.Canvas.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import dev.hyperion.client.VoxSchema.Field;
import dev.hyperion.client.VoxSchema.Kind;
import dev.hyperion.client.VoxSchema.Menu;
import dev.hyperion.client.VoxSchema.Group;
import dev.hyperion.client.VoxSchema.Choice;

/** One layout for drawing, hit testing and keyboard traversal, including newly discovered options. */
final class VoxPanel extends ClientScreen {
    static final int W=332,H=600,TOP=99,BOTTOM=529,VIEW=BOTTOM-TOP;
    private static boolean left;
    private final Screen parent;
    private final VoxSchema api;
    private final Map<String,Object> initial,draft;
    private final boolean nativeAvailable=VoxLumen.nativeAvailable();
    private final Set<Group> collapsed=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<String,Float> positions=new HashMap<>();
    private int tab;
    private boolean folded,failed,peek,scrollDrag;
    private long start=System.nanoTime(),last=start,hoverStart;
    private float open,hide,scroll,target,limit,grab;
    private int outW,outH;
    private Object currentMode;
    private String resolution="";
    float ox,oy,k;
    enum Part { GROUP,ESTIMATE,LABEL,CHOICE,NUMBER,SWITCH,TAB,PREV,NEXT,NATIVE,SIDE,FOLD,RESET,CANCEL,SAVE }
    final class Control {
        final Part part;
        final Field field;
        final Object value;
        final int x,y,w,h;
        final boolean body;
        float hot,on;
        Control(Part part,Field field,Object value,int x,int y,int w,int h){
            this.part=part;this.field=field;this.value=value;this.x=x;this.y=y;this.w=w;this.h=h;
            body=switch(part){case GROUP,ESTIMATE,LABEL,CHOICE,NUMBER,SWITCH->true;default->false;};
        }
        boolean enabled(){return part!=Part.LABEL&&part!=Part.ESTIMATE&&!locked(field)&&!(part==Part.NATIVE&&dirty());}
        boolean hit(float mx,float my){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    }
    final List<Control> controls=new ArrayList<>();
    private Control pressed,focus,hover,drag;
    private Object beforeDrag;

    VoxPanel(Screen parent,VoxSchema api) throws ReflectiveOperationException {
        super(Component.literal("VoxLumen"));
        this.parent=parent;
        this.api=api;
        initial=api.read();
        draft=new LinkedHashMap<>(initial);

        rebuild();
    }
    private boolean changed(Group group){
        for(Field f:group.fields())if(!Objects.equals(initial.get(f.key()),draft.get(f.key())))return true;
        return false;
    }
    private boolean dirty(){return !initial.equals(draft);}
    private static String tr(String key){return UiLang.tr("vox."+key);}
    private static String local(String key,String fallback){
        return Language.getInstance().getOrDefault("voxlumen."+key,fallback);
    }
    private boolean locked(Field f){return f!=null&&f.item().titleOnly()&&minecraft!=null&&minecraft.level!=null;}
    private static String translated(String key,String fallback){
        return key.isEmpty()?fallback:Language.getInstance().getOrDefault(key,fallback);
    }
    private static String label(Field f){
        String fallback=f.key().replaceAll("([a-z0-9])([A-Z])","$1 $2").replace('_',' ');
        return translated(f.item().label(),local(f.key(),fallback)).replace("%s","").strip();
    }
    private static String display(Field f,Object value){
        if(value instanceof Choice c){
            if(!c.label().isEmpty())return translated(c.label(),String.valueOf(c.value()));
            value=c.value();
        }
        if(value instanceof Enum<?> item){
            String name=item.name().toLowerCase(Locale.ROOT);
            String fallback=item.name().replace('_',' ');
            if(f.key().equals("reconstruction")){
                String key=name.equals("ultra_performance")?"ultra":name;
                String translated=tr(key);
                return translated.equals("vox."+key)?local("mode."+name,fallback):translated;
            }
            return local(f.key()+"."+name,fallback);
        }
        if(f.key().equals("denoise")&&value instanceof Integer i&&i>=0&&i<=2)return tr("filter"+i);
        if(f.key().equals("shadowBlur")&&value instanceof Integer i&&i>=0&&i<=3)return tr("blur"+i);
        if(f.item().label().equals("hyperion.vox.range")&&f.item().unit().isEmpty())return UiLang.format("vox.chunks",value);
        return value+translated(f.item().unit(),f.item().unit());
    }
    private float state(Control b){
        if(b.part==Part.TAB)return tab==(int)b.value?1:0;
        if(b.field==null)return 0;
        Object value=draft.get(b.field.key());
        return switch(b.part){
            case CHOICE->b.field.selected(value,((Choice)b.value).value())?1:0;
            case SWITCH->Boolean.TRUE.equals(value)?1:0;
            default->0;
        };
    }
    private void add(Part part,Field f,Object v,int x,int y,int w,int h){
        Control b=new Control(part,f,v,x,y,w,h);
        b.on=state(b);
        controls.add(b);
    }
    private int row(Field f,int y,boolean ownTitle){
        if(f.kind()==Kind.CHOICE){
            List<Choice> values=f.choices();
            boolean inline=!ownTitle&&!f.multiple()&&values.size()<=3&&values.stream().allMatch(v->display(f,v).codePointCount(0,display(f,v).length())<=7);
            if(inline){
                add(Part.LABEL,f,null,18,y,108,35);
                int step=183/values.size();
                for(int i=0;i<values.size();i++)add(Part.CHOICE,f,values.get(i),131+step*i,y,step-2,35);
                return y+42;
            }
            if(!ownTitle){
                add(Part.LABEL,f,null,18,y,296,32);
                y+=34;
            }
            for(int i=0;i<values.size();i++)add(Part.CHOICE,f,values.get(i),18+i%2*151,y+i/2*39,145,35);
            y+=(values.size()+1)/2*39;
            if(f.key().equals("reconstruction")){
                add(Part.ESTIMATE,f,null,18,y,296,28);
                y+=29;
            }
            return y;
        }
        Part kind=f.kind()==Kind.NUMBER?Part.NUMBER:Part.SWITCH;
        int h=kind==Part.NUMBER?57:48;
        add(kind,f,null,18,y,296,h);
        return y+h;
    }
    private Menu menu(){return api.menus.get(tab);}
    private void tabs(){
        int size=api.menus.size();
        boolean paged=size>4;
        int count=paged?2:size;
        int start=paged?Math.min(tab/2*2,size-count):0;
        int stride=paged?113:300/count;
        if(paged)add(Part.PREV,null,null,15,57,33,33);
        for(int i=0;i<count;i++)add(Part.TAB,null,start+i,(paged?55:18)+i*stride,57,stride-4,33);
        if(paged)add(Part.NEXT,null,null,284,57,33,33);
    }
    private void rebuild(){
        controls.clear();
        drag=focus=hover=pressed=null;
        scrollDrag=false;
        int y=TOP+1;
        if(!folded){
            tabs();
            for(var group:menu().groups()){
                if(!group.label().isEmpty()&&(menu().groups().size()>1||!group.label().equals(menu().label()))){
                    add(Part.GROUP,null,group,18,y,296,36);
                    y+=37;
                    if(collapsed.contains(group))continue;
                }
                for(Field f:group.fields())y=row(f,y,group.fields().size()==1&&f.item().label().equals(group.label()));
                y+=3;
            }
            if(nativeAvailable)add(Part.NATIVE,null,null,204,12,34,34);
            add(Part.SIDE,null,null,242,12,34,34);
            add(Part.RESET,null,null,18,544,42,40);
            add(Part.CANCEL,null,null,83,544,99,40);
            add(Part.SAVE,null,null,190,544,124,40);
        }
        add(Part.FOLD,null,null,280,12,34,34);
        limit=Math.max(0,y-BOTTOM);
        target=scroll=Math.clamp(positions.getOrDefault(menu().id(),0f),0,limit);
    }
    private void remember(){
        if(!folded)positions.put(menu().id(),scroll);
    }
    private void switchTab(int index){
        if(folded||index==tab)return;
        boolean keyboard=focus!=null;
        remember();
        tab=Math.floorMod(index,api.menus.size());
        rebuild();
        if(keyboard)for(var c:controls)if(c.part==Part.TAB&&(int)c.value==tab)select(c);
    }
    @Override protected void init(){
        cancelDrag();
        peek=false;
        layout();
    }
    private void layout(){
        float margin=Math.max(36,height*.10f);
        k=Math.min((height-2*margin)/H,width*.39f/(W+24));
        k=Math.max(.01f,Math.min(k,1.55f/minecraft.getWindow().getGuiScale()));
        float gap=14+30*(open-1);
        ox=left?gap*k:width-(W+gap)*k;
        oy=(height-H*k)*.5f;
    }
    @Override void drawBackground(GuiGraphicsExtractor g,int mx,int my,float delta){
        if(minecraft.level==null)panorama(g,delta);
    }
    @Override boolean hidesInfoHud(){return true;}
    @Override public void removed(){VoxLumen.clear();}
    @Override public void onClose(){
        VoxLumen.clear();minecraft.gui.setScreen(parent);
    }
    private void failure(Throwable ex){failed=true;HyperionClient.report(ex);}
    private void preview(){
        failed=false;
        // Only fields explicitly allowed by the renderer participate in a live preview.
        if(minecraft.level==null){VoxLumen.clear();return;}
        var live=new LinkedHashMap<>(initial);
        for(Field f:api.fields)if(f.item().preview()&&!locked(f))live.put(f.key(),draft.get(f.key()));
        try{
            if(initial.equals(live))VoxLumen.clear();
            else VoxLumen.preview(api,live);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            VoxLumen.clear();failure(ex);
        }
    }
    private void apply(){
        try{
            var changes=new HashMap<String,Object>();
            draft.forEach((key,val)->{if(!Objects.equals(val,initial.get(key)))changes.put(key,val);});
            if(!changes.isEmpty())VoxLumen.save(api,changes);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){failure(ex);return;}
        onClose();
    }
    private void activate(Control b){
        if(!b.enabled())return;
        switch(b.part){
            case SIDE->{left=!left;start=System.nanoTime();layout();return;}
            case FOLD->{remember();folded=!folded;rebuild();return;}
            case TAB->{switchTab((int)b.value);return;}
            case PREV,NEXT->{switchTab(tab+(b.part==Part.NEXT?1:-1));return;}
            case GROUP->{
                var group=(Group)b.value;
                if(!collapsed.remove(group))collapsed.add(group);
                boolean keyboard=focus==b;
                remember();rebuild();
                if(keyboard)for(Control c:controls)if(c.value==group)select(c);
                return;
            }
            case RESET->{
                for(var group:menu().groups())for(var f:group.fields())if(!locked(f))draft.put(f.key(),f.reset());
            }
            case NATIVE->{
                if(!dirty())try{VoxLumen.openNative(parent);}
                catch(ReflectiveOperationException|RuntimeException|LinkageError ex){failure(ex);}
                return;
            }
            case CANCEL->{onClose();return;}
            case SAVE->{apply();return;}
            case CHOICE->draft.put(b.field.key(),b.field.choose(draft.get(b.field.key()),((Choice)b.value).value()));
            case SWITCH->draft.put(b.field.key(),!Boolean.TRUE.equals(draft.get(b.field.key())));
            default->{return;}
        }
        preview();
    }
    private void cancelDrag(){
        if(drag!=null)draft.put(drag.field.key(),beforeDrag);
        drag=pressed=null;scrollDrag=false;
    }
    private void move(double x){
        Field f=drag.field;
        float fraction=clamp((float)(((x-ox)/k-27)/278));
        draft.put(f.key(),f.at(fraction));
    }
    private void bump(Control b,int dir){
        if(!b.enabled())return;
        if(b.part==Part.TAB){switchTab(tab+dir);return;}
        if(b.part==Part.GROUP){
            if(collapsed.contains((Group)b.value)==(dir>0))activate(b);
            return;
        }
        Field f=b.field;
        if(b.part==Part.NUMBER){
            draft.put(f.key(),f.bump((Number)draft.get(f.key()),dir));
        }else if(b.part==Part.CHOICE){
            var choices=f.choices();
            var next=choices.get(Math.floorMod(choices.indexOf(b.value)+dir,choices.size()));
            if(!f.multiple())draft.put(f.key(),next.value());
            for(var c:controls)if(c.part==Part.CHOICE&&c.field==f&&c.value==next)select(c);
        }else if(b.part==Part.SWITCH)draft.put(f.key(),dir>0);
        else return;
        preview();
    }
    private Control hit(double screenX,double screenY){
        if(peek)return null;
        float x=(float)((screenX-ox)/k),y=(float)((screenY-oy)/k);
        for(var b:controls){
            if(b.body&&(y<TOP||y>=BOTTOM))continue;
            if(b.hit(x,b.body?y+scroll:y))return b;
        }
        return null;
    }
    private float thumb(){return Math.max(40,VIEW*VIEW/(VIEW+limit));}
    private float thumbY(){return TOP+scroll/Math.max(1,limit)*(VIEW-thumb());}
    private void scrollBar(double my){
        scroll=target=limit*clamp((float)(((my-oy)/k-TOP-grab)/(VIEW-thumb())));
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(drag!=null||scrollDrag||peek)return true;
        Control b=hit(e.x(),e.y());
        focus=null;
        float x=(float)((e.x()-ox)/k),y=(float)((e.y()-oy)/k);
        if(e.button()==MOUSE_BUTTON_RIGHT&&b!=null&&b.field!=null&&!locked(b.field)&&b.part!=Part.ESTIMATE){
            draft.put(b.field.key(),b.field.reset());preview();return true;
        }
        if(e.button()!=MOUSE_BUTTON_LEFT)return true;
        target=scroll;
        if(limit>0&&x>=315&&x<=331&&y>=TOP&&y<BOTTOM){
            scrollDrag=true;
            grab=y>=thumbY()&&y<=thumbY()+thumb()?y-thumbY():thumb()/2;
            scrollBar(e.y());return true;
        }
        if(b==null||!b.enabled())return true;
        if(b.part==Part.NUMBER){
            if(y+scroll-b.y<26)return true;
            drag=b;beforeDrag=draft.get(b.field.key());move(e.x());
        }else pressed=b;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(scrollDrag)scrollBar(e.y());
        else if(drag!=null)move(e.x());
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        if(e.button()!=MOUSE_BUTTON_LEFT)return true;
        Control b=pressed;
        pressed=null;scrollDrag=false;
        if(drag!=null){move(e.x());drag=null;preview();}
        else if(b!=null&&b==hit(e.x(),e.y()))activate(b);
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(drag!=null||scrollDrag||dy==0||peek||folded)return true;
        Control under=hit(x,y);
        if(under!=null&&under.part==Part.TAB){switchTab(tab-(int)Math.signum(dy));return true;}
        if(limit>0){
            target=Math.clamp(target-(float)dy*58,0f,limit);
            focus=pressed=null;
        }else{
            if(under!=null&&under.part==Part.NUMBER)bump(under,(int)Math.signum(dy));
        }
        return true;
    }
    private void select(Control b){
        focus=b;
        if(!b.body)return;
        if(b.y<target+TOP)target=b.y-TOP;
        else if(b.y+b.h>target+BOTTOM)target=b.y+b.h-BOTTOM;
        target=Math.clamp(target,0,limit);
    }
    @Override public boolean keyPressed(KeyEvent e){
        int key=e.key();
        if(drag!=null||scrollDrag){
            if(key==KEY_ESCAPE)cancelDrag();
            return true;
        }
        if(key==KEY_ESCAPE){onClose();return true;}
        if(key==KEY_P&&!e.hasControlDown()&&!e.hasAltDown()){peek=true;return true;}
        if(peek)return true;
        if(e.hasControlDown()&&key==KEY_S){apply();return true;}
        if(key==KEY_TAB&&e.hasControlDown()){
            switchTab(tab+(e.hasShiftDown()?-1:1));return true;
        }
        if(key==KEY_TAB||key==KEY_UP||key==KEY_DOWN){
            int dir=key==KEY_UP||key==KEY_TAB&&e.hasShiftDown()?-1:1;
            int i=focus==null?(dir==1?-1:0):controls.indexOf(focus);
            do{i=Math.floorMod(i+dir,controls.size());}while(!controls.get(i).enabled());
            select(controls.get(i));return true;
        }
        if(key==KEY_PAGEUP||key==KEY_PAGEDOWN||key==KEY_HOME||key==KEY_END){
            target=switch(key){
                case KEY_HOME->0;case KEY_END->limit;
                default->Math.clamp(target+(key==KEY_PAGEUP?-382:382),0,limit);
            };
            focus=null;return true;
        }
        if(key==KEY_LEFT||key==KEY_RIGHT){
            if(focus!=null)bump(focus,key==KEY_LEFT?-1:1);
            return true;
        }
        if(key==KEY_RETURN||key==KEY_NUMPADENTER||key==KEY_SPACE){
            if(focus!=null)activate(focus);
            else if(folded)activate(controls.getFirst());
            else if(key!=KEY_SPACE)apply();
            return true;
        }
        return super.keyPressed(e);
    }
    @Override public boolean keyReleased(KeyEvent e){
        if(e.key()==KEY_P){peek=false;return true;}
        return super.keyReleased(e);
    }
    @Override public void tick(){if(!minecraft.isWindowActive()){peek=false;cancelDrag();}}

    private String hint(Control b){
        return switch(b.part){
            case TAB->{
                var m=api.menus.get((int)b.value);
                yield translated(m.label(),m.id());
            }
            case PREV,NEXT->{
                var m=api.menus.get(Math.floorMod(tab+(b.part==Part.NEXT?1:-1),api.menus.size()));
                yield translated(m.label(),m.id());
            }
            case GROUP->tr(collapsed.contains((Group)b.value)?"expand":"fold");
            case SIDE->tr(left?"right":"left");
            case FOLD->tr(folded?"expand":"fold");
            case RESET->tr("reset");
            case NATIVE->dirty()?tr("pending"):tr("original");
            default->{
                if(b.field==null)yield "";
                if(locked(b.field))yield tr("titleOnly");
                String hint=translated(b.field.item().hint(),"");
                if(b.value instanceof Choice c){
                    if(c.value() instanceof Enum<?> option&&b.field.key().equals("reconstruction"))
                        hint=local("hint."+option.name().toLowerCase(Locale.ROOT),hint);
                    hint=translated(c.hint(),hint);
                    if(hint.isEmpty()&&display(b.field,c).length()>9)hint=display(b.field,c);
                }
                yield hint;
            }
        };
    }
    private void tooltip(Canvas c,Control b){
        if(b==null||drag!=null||scrollDrag)return;
        String msg=hint(b);
        if(msg.isBlank())return;
        float w=Math.clamp(c.width(msg,14,false)+26,55,291);
        var lines=c.wrap(msg,(int)w-24,4,14);
        int h=lines.size()*18+14;
        float x=Math.clamp(b.x+b.w/2f-w/2,18,314-w);
        float by=b.body?b.y-scroll:b.y;
        float y=by+b.h+h+6<H-10?by+b.h+6:by-h-6;
        c.sliced("hudBg",x,y,w,h,9,0x373738,1);
        c.sliced("hudRim",x,y,w,h,9,WHITE,.25f);
        for(int i=0;i<lines.size();i++)c.centered(lines.get(i),x+w/2,y+16+18*i,14,false,WHITE,w-16);
    }
    @Override void drawPage(GuiGraphicsExtractor g,int mx,int my){
        long now=System.nanoTime();
        float dt=Math.clamp((now-last)*1e-9f,0f,.1f);
        last=now;
        var prefs=HyperionClient.preferences;
        boolean motion=prefs.enabled("motion");
        float speed=motion?1-(float)Math.exp(-22*dt):1;
        hide+=((peek?1:0)-hide)*speed;
        open=motion?PanelScreen.out(clamp((now-start)/205000000f)):1;
        if(hide>.996f)return;
        layout();
        scroll+=(target-scroll)*(prefs.enabled("smooth_scroll")?speed:1);
        if(Math.abs(scroll-target)<.03f)scroll=target;
        Control next=hit(mx,my);
        if(next!=hover){hover=next;hoverStart=now;}
        if(hover!=null&&hover.enabled()||drag!=null||scrollDrag)g.requestCursor(CursorTypes.POINTING_HAND);
        int tint=prefs.hue().rgb,ink=blend(tint,WHITE,.53f),fill=prefs.hue().fill;
        var c=new Canvas(g,font);
        c.alpha=open*(1-hide);
        c.translate(ox,oy);g.pose().scale(k);
        int h=folded?58:H;
        for(int i=7;i>0;i--)c.sliced("hudBg",-i,3-i,W+2*i,h+2*i,9,0,.008f*(8-i));
        c.sliced("hudBg",0,0,W,h,9,0x181819,.978f-prefs.percent("transparency")*.0016f);
        c.sliced("hudRim",0,0,W,h,9,WHITE,.185f);
        c.sliced("tile",18,12,34,34,10,0xffbb69,.14f);
        c.icon("rays",35,29,22,0xffc683);
        boolean status=dirty()||minecraft.level!=null;
        c.text("VoxLumen",62,status?19:28,18,true,BODY);
        if(status){
            String fps=minecraft.level!=null?minecraft.getFps()+" FPS":"";
            String badge=dirty()?tr(VoxLumen.preview()==null?"modified":"preview"):"";
            if(!fps.isEmpty())c.bounded(fps,62,39,12,true,SUB,52);
            float x=fps.isEmpty()?62:62+Math.min(52,c.width(fps,12,true))+10;
            if(!badge.isEmpty())c.bounded(badge,x,39,12,true,ink,198-x);
        }
        if(!folded){
            c.line(19,96,294,1,WHITE,.09f);
            c.line(19,BOTTOM,294,1,WHITE,.09f);
            if(limit>0){
                c.verticalRail(320,TOP,4,VIEW,WHITE,.12f);
                c.verticalRail(320,thumbY(),4,thumb(),ink,scrollDrag?1:.65f);
            }
        }
        c.clip(0,TOP,W,BOTTOM);
        c.translate(0,-scroll);
        for(var b:controls)if(b.body&&b.y+b.h>TOP+scroll&&b.y<BOTTOM+scroll)paint(c,b,tint,ink,fill,speed);
        c.restore();c.unclip();
        for(var b:controls)if(!b.body)paint(c,b,tint,ink,fill,speed);
        if(failed&&!folded){
            c.sliced("hudBg",19,BOTTOM-38,294,36,9,0x432323,1);
            c.centered(tr("failed"),166,BOTTOM-20,14,true,WARM,275);
        }
        if(hover!=null&&now-hoverStart>(hover.body||hover.part==Part.TAB?550000000L:220000000L))tooltip(c,hover);
        else if(hover==null&&focus!=null&&!focus.body)tooltip(c,focus);
        c.restore();ModernText.flush();
    }
    private void paint(Canvas c,Control b,int tint,int ink,int fill,float speed){
        b.hot+=((b==hover||b==focus||b==drag?1:0)-b.hot)*speed;
        b.on+=(state(b)-b.on)*speed;
        Field f=b.field;
        Object value=f==null?null:draft.get(f.key());
        float cx=b.x+b.w*.5f,cy=b.y+b.h*.5f;
        float alpha=c.alpha;
        if(locked(f)){
            c.alpha*=.52f;
            c.icon("lock",207,b.y+15,14,SUB);
        }
        switch(b.part){
            case TAB->{
                Menu menu=api.menus.get((int)b.value);
                c.sliced("smallTab",b.x,b.y,b.w,b.h,11,WHITE,.035f+.06f*b.hot);
                c.sliced("smallTab",b.x,b.y,b.w,b.h,11,fill,.24f*b.on);
                c.centered(translated(menu.label(),menu.id()),cx,cy,15,true,blend(SUB,WHITE,b.on),b.w-10);
                c.rail(cx-12,b.y+b.h-3,24,2,ink,b.on);
                if(dirty())for(var group:menu.groups()){
                    if(changed(group)){c.icon("dot",b.x+b.w-5,b.y+5,5,ink);break;}
                }
            }
            case GROUP->{
                Group group=(Group)b.value;
                if(b.y>TOP+2)c.line(19,b.y,294,1,WHITE,.09f);
                c.bounded(translated(group.label(),group.id()),19,cy,16,true,blend(BODY,ink,b.hot),244);
                if(changed(group))c.icon("dot",280,cy,7,ink);
                c.icon(collapsed.contains(group)?"next":"chev",303,cy,17,blend(SUB,WHITE,b.hot));
            }
            case LABEL->{
                boolean title=b.w>120;
                c.bounded(label(f),19,cy,title?16:15,title,BODY,title?205:106);
            }
            case ESTIMATE->{
                var win=minecraft.getWindow();
                if(outW!=win.getWidth()||outH!=win.getHeight()||currentMode!=value){
                    outW=win.getWidth();outH=win.getHeight();currentMode=value;
                    resolution=VoxLumen.resolution(value,Math.max(1,outW),Math.max(1,outH));
                }
                c.bounded(tr("estimate"),19,cy,13,false,SUB,85);
                c.right(c.fit(resolution,13,true,204),313,cy,13,true,BODY);
            }
            case CHOICE->{
                boolean wide=b.w>=140;
                c.sliced("smallTab",b.x,b.y,b.w,b.h,11,WHITE,.055f+.055f*b.hot);
                c.sliced("smallTab",b.x,b.y,b.w,b.h,11,fill,.45f*b.on);
                c.sliced("hudRim",b.x,b.y,b.w,b.h,9,ink,.65f*b.on+.25f*b.hot);
                if(wide)c.icon("check",b.x+16,cy,15,ink,b.on);
                c.centered(display(f,b.value),cx+(wide?7*b.on:0),cy,14.5f,true,blend(0xd1d1d2,WHITE,b.on),
                    b.w-(wide?16+19*b.on:8));
            }
            case SWITCH->{
                c.bounded(label(f),19,cy,15,false,BODY,225);
                c.draw("track",263,cy-14,50,28,blend(0x575757,fill,b.on),1);
                c.draw("knob",261+b.on*22,cy-16,32,32);
            }
            case NUMBER->{
                float y=b.y+15;
                float amount=clamp((float)((((Number)value).doubleValue()-f.min())/(f.max()-f.min())));
                c.bounded(label(f),19,y,15,false,BODY,locked(f)?169:180);
                c.right(c.fit(display(f,value),15,true,105),313,y,15,true,ink);
                c.rail(27,y+24,278,5,0x535354,1);
                c.rail(27,y+24,278*amount,5,tint,1);
                float px=27+278*amount;
                c.icon("circle",px,y+26.5f,25,tint,b.hot*.28f);
                c.icon("circle",px,y+26.5f,15+b.hot*2,WHITE);
                c.icon("circle",px,y+26.5f,7,tint);
            }
            case PREV,NEXT,NATIVE,SIDE,RESET,FOLD->{
                String icon=switch(b.part){
                    case PREV->"back";case NEXT->"next";case NATIVE->"sliders";
                    case SIDE->"align";case RESET->"reset";default->folded?"plus":"minus";
                };
                c.sliced("dockButton",cx-17,cy-17,34,34,11,WHITE,.055f+.105f*b.hot);
                c.icon(icon,cx,cy,18,blend(SUB,WHITE,b.hot),b.enabled()?1:.45f);
            }
            case CANCEL,SAVE->{
                boolean save=b.part==Part.SAVE;
                c.sliced("dockButton",b.x,b.y,b.w,b.h,12,save?blend(fill,WHITE,.12f*b.hot):WHITE,
                    save?1:.07f+b.hot*.10f);
                c.centered(tr(save?"apply":"cancel"),cx,cy,15,true,WHITE,b.w-14);
            }
        }
        c.alpha=alpha;
        if(b==focus)c.sliced("hudRim",b.x-2,b.y-1,b.w+4,b.h+2,9,ink,.9f);
    }
}
