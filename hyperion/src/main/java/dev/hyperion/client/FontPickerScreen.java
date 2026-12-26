package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.UiLang.tr;

/** Nested preview. Confirm returns a draft to Typography, which owns the disk transaction. */
final class FontPickerScreen extends Screen {
    private static final String[] FILTERS={"fonts.all","fonts.system","fonts.local","fonts.recent"};
    private static final String[] ICONS={"layers","font","folder","clock"};
    private static final int TOP=101,ROW=58,HEIGHT=406,LEFT=238,RIGHT=665;
    private final DetailScreen parent;
    private final PanelScreen panel;
    private final FontLibrary.Choice before=FontLibrary.snapshot();
    private final int oldMode=Detail.FONT.get();
    private final List<Path> recent;
    private final Set<Path> imports=new LinkedHashSet<>();
    private final LinkedHashMap<Path,FontCatalog.Entry> catalog=new LinkedHashMap<>();
    private final FontCatalog.Entry builtin=FontCatalog.Entry.of(Path.of("Hyperion"),tr("detail.font_default"),false);
    private final List<FontCatalog.Entry> visible=new ArrayList<>();
    private CompletableFuture<List<FontCatalog.Entry>> scan;
    private CompletableFuture<FontLibrary.Choice> reading;
    private Path pending;
    private String query="",preedit="",warning="";
    private EditBox search;
    private float k,ox,oy,scroll,goal,grab,hoverAlpha,offset;
    private long previousFrame,entered;
    private int filter,cursor=-1,hover=-1,anchor;
    private boolean dragBar,dragText,chooseOnReady,slash,revealAfterScan;

    FontPickerScreen(DetailScreen parent,PanelScreen panel){
        super(Component.translatable("hyperion.fonts.title"));
        this.parent=parent;this.panel=panel;
        recent=FontLibrary.recent(panel.appearance);
        addCurrent();
        refresh();
    }
    private void addCurrent(){
        var current=FontLibrary.active();
        if(current.path()!=null)catalog.putIfAbsent(current.path(),FontCatalog.Entry.of(current.path(),current.face().getFontName(),false));
    }
    private void refresh(){
        if(scan!=null)scan.cancel(false);
        var paths=new ArrayList<>(recent);
        paths.addAll(imports);
        scan=FontCatalog.discover(paths);
        revealAfterScan=true;
        filterRows(true);
    }
    @Override protected void init(){
        k=Math.min(width/1048f,height/644f);
        ox=(width-1000*k)/2;oy=(height-596*k)/2;
        search=addWidget(new EditBox(font,Math.round(ox+282*k),Math.round(oy+32*k),Math.max(4,Math.round(332*k)),
            Math.max(4,Math.round(24*k)),Component.translatable("hyperion.fonts.search")));
        search.setMaxLength(64);search.setBordered(false);search.setValue(query);
        search.setResponder(s->{query=s;offset=0;revealAfterScan=false;filterRows(false);});
        dragBar=dragText=false;preedit="";
        if(entered==0)entered=System.nanoTime();
        previousFrame=System.nanoTime();
    }
    @Override protected void setInitialFocus(){}
    private void filterRows(boolean reveal){
        String term=UiLang.fold(query.strip());
        visible.clear();
        if((filter==0||filter==2)&&(term.isEmpty()||builtin.search().contains(term)
                ||UiLang.fold(UiLang.searchLabels("@detail.font_default")).contains(term)))visible.add(builtin);
        if(filter==3){
            for(var path:recent){
                var entry=catalog.get(path);
                if(entry!=null&&entry.search().contains(term))visible.add(entry);
            }
        }else{
            for(var entry:catalog.values()){
                if(filter==1&&!entry.system()||filter==2&&entry.system())continue;
                if(entry.search().contains(term))visible.add(entry);
            }
        }
        cursor=-1;scroll=goal=0;hover=-1;
        if(reveal){
            for(int i=0;i<visible.size();i++)if(isActive(visible.get(i))){cursor=i;break;}
            if(cursor>=0)scroll=goal=Math.clamp((cursor-3)*ROW,0,max());
        }
    }
    private void setFilter(int next){
        filter=next;query="";search.setValue("");revealAfterScan=false;filterRows(false);
        warning="";
    }
    private boolean isActive(FontCatalog.Entry e){
        return e==builtin?FontLibrary.current()==null:e.path().equals(FontLibrary.path());
    }
    private int max(){return Math.max(0,visible.size()*ROW-HEIGHT);}
    private float thumb(){return Math.max(34,HEIGHT*(float)HEIGHT/(HEIGHT+max()));}
    private float barY(){return TOP+(HEIGHT-thumb())*scroll/Math.max(1,max());}
    private void scrollTo(float y){
        if(max()>0)scroll=goal=clamp((y-TOP-grab)/(HEIGHT-thumb()))*max();
    }
    private void moveCursor(int next){
        if(visible.isEmpty())return;
        cursor=Math.clamp(next,0,visible.size()-1);
        goal=Math.clamp(goal,(cursor+1)*ROW-HEIGHT,cursor*ROW);
        goal=Math.clamp(goal,0,max());
    }
    private void cancelLoad(){
        if(reading!=null)reading.cancel(false);
        reading=null;pending=null;chooseOnReady=false;
    }
    private void read(Path file,boolean choose){
        cancelLoad();warning="";
        if(!FontLibrary.accepts(file)){warning="detail.font_error";return;}
        pending=file.toAbsolutePath().normalize();
        reading=FontLibrary.request(pending);chooseOnReady=choose;
    }
    private void select(int index,boolean choose){
        if(index<0||index>=visible.size())return;
        var entry=visible.get(index);
        cursor=index;warning="";
        if(entry==builtin||isActive(entry)){
            cancelLoad();
            if(entry==builtin&&FontLibrary.current()!=null)FontLibrary.activate(FontLibrary.BUILTIN);
            if(choose)accept();
        }else if(entry.path().equals(pending))chooseOnReady|=choose;
        else read(entry.path(),choose);
    }
    @Override public void tick(){
        if(scan!=null&&scan.isDone()){
            try{
                catalog.clear();
                for(var e:scan.join())catalog.put(e.path(),e);
                addCurrent();filterRows(revealAfterScan);
            }catch(RuntimeException ex){warning="fonts.scan_error";}
            finally{scan=null;}
        }
        if(reading==null||!reading.isDone())return;
        boolean choose=chooseOnReady;
        try{
            var loaded=reading.join();
            boolean found=catalog.containsKey(loaded.path());
            FontLibrary.activate(loaded);
            if(!found||visible.stream().noneMatch(e->e.path().equals(loaded.path()))){
                if(!found)imports.add(loaded.path());
                addCurrent();setFilter(0);filterRows(true);
            }
            warning="";
        }catch(RuntimeException ex){warning="detail.font_error";choose=false;}
        finally{reading=null;pending=null;chooseOnReady=false;}
        if(choose)accept();
    }
    @Override public void onFilesDrop(List<Path> paths){
        if(paths.isEmpty())return;
        read(paths.stream().filter(FontLibrary::accepts).findFirst().orElse(paths.getFirst()),false);
    }
    void pickerFailed(){warning="fonts.dialog_error";}
    private void openFolder(){
        try{
            Path dir=Files.createDirectories(FontLibrary.DIRECTORY);
            if(System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows"))
                new ProcessBuilder("explorer.exe",dir.toString()).start();
            else java.awt.Desktop.getDesktop().open(dir.toFile());
        }catch(IOException|RuntimeException|java.awt.AWTError failure){warning="fonts.folder_error";}
    }
    private void accept(){
        if(reading!=null)return;
        parent.fontChosen();minecraft.gui.setScreen(parent);
    }
    @Override public void onClose(){
        cancelLoad();FontLibrary.restore(before);Detail.FONT.set(oldMode);GameText.invalidate();
        minecraft.gui.setScreen(parent);
    }
    @Override public void removed(){
        cancelLoad();if(scan!=null)scan.cancel(false);
        if(search!=null)setFocused(null);
        super.removed();
    }
    private static boolean inside(float x,float y,float left,float top,float w,float h){
        return x>=left&&x<left+w&&y>=top&&y<top+h;
    }
    private int rowAt(float x,float y){
        if(!inside(x,y,LEFT,TOP,RIGHT-LEFT,HEIGHT))return -1;
        int row=(int)((y-TOP+scroll)/ROW);
        return row>=visible.size()||(y-TOP+scroll)%ROW>=54?-1:row;
    }
    private int tabAt(float x,float y){
        if(!inside(x,y,19,102,180,216))return -1;
        int i=(int)((y-102)/54);
        return (y-102)%54<46?i:-1;
    }
    private void button(Canvas c,float x,float y,float w,String icon,String label,boolean primary,boolean over){
        if(over)c.g.requestCursor(CursorTypes.POINTING_HAND);
        int color=primary?WHITE:panel.style.light;
        c.sliced("dockButton",x,y,w,42,11,primary?panel.style.fill:WHITE,primary?(over?1:.93f):over?.145f:.073f);
        if(icon!=null)c.icon(icon,x+23,y+21,18,color);
        c.centered(label,x+w/2+(icon==null?0:11),y+21,16,true,primary?WHITE:BODY,w-(icon==null?16:48));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        long now=System.nanoTime();
        float dt=Math.clamp((now-previousFrame)*1e-9f,0,.1f);previousFrame=now;
        boolean motion=panel.appearance.enabled("motion");
        float ease=motion?1-(float)Math.exp(-22*dt):1;
        scroll+=(goal-scroll)*ease;
        if(Math.abs(goal-scroll)<.05f)scroll=goal;
        float x=(mx-ox)/k,y=(my-oy)/k;
        int over=rowAt(x,y);
        if(hover!=over){hover=over;hoverAlpha=0;}
        hoverAlpha+=(1-hoverAlpha)*ease;
        int accent=panel.style.light,fill=panel.style.fill;
        ModernText.beginFrame();var c=new Canvas(g,font);
        c.translate(ox,oy);g.pose().scale(k);
        try{
            panel.style.shell(c);c.wordmark(20,25,175);
            c.alpha=motion?PanelScreen.bezier((now-entered)/155_000_000f):1;
            searchField(c,x,y,now);
            c.bounded(getTitle().getString(),713,46,22,true,BODY,211);
            c.line(LEFT,85,730,1,WHITE,.13f);
            int tabOver=tabAt(x,y);
            if(tabOver>=0||over>=0)g.requestCursor(CursorTypes.POINTING_HAND);
            for(int i=0;i<FILTERS.length;i++){
                int top=102+i*54;
                if(i==filter||i==tabOver)c.sliced("dockButton",19,top,180,46,12,i==filter?fill:WHITE,i==filter?1:.07f);
                c.icon(ICONS[i],44,top+23,20,i==filter?WHITE:accent);
                c.bounded(tr(FILTERS[i]),65,top+23,16,true,i==filter?WHITE:SUB,124);
            }
            button(c,19,416,180,"folder",tr("fonts.folder"),false,inside(x,y,19,416,180,42));
            button(c,19,466,180,"plus",tr("fonts.browse"),true,inside(x,y,19,466,180,42));
            c.clip(LEFT,TOP,RIGHT,TOP+HEIGHT);
            try{
                int first=Math.max(0,(int)(scroll/ROW));
                for(int i=first;i<Math.min(visible.size(),first+8);i++){
                    var e=visible.get(i);
                    float top=TOP+i*ROW-scroll;
                    boolean active=isActive(e),hot=i==hover,loading=e.path().equals(pending);
                    float opacity=(active?.19f:i==cursor?.105f:.04f)+(hot?.07f*hoverAlpha:0);
                    c.sliced("dockButton",LEFT,top,RIGHT-LEFT,54,12,active||i==cursor?panel.style.accent:WHITE,opacity);
                    if(active)c.verticalRail(LEFT+8,top+16,3,22,accent,1);
                    c.bounded(e.label(),LEFT+21,top+17,17,true,active?accent:BODY,331);
                    String extra=e==builtin?"Hyperion Sans":e.filename();
                    c.bounded(extra,LEFT+21,top+38,13,false,SUB,326);
                    if(loading)c.center("…",RIGHT-31,top+26,18,true,accent);
                    else if(active)c.icon("check",RIGHT-31,top+27,21,accent);
                    else if(e!=builtin)c.center(e.format(),RIGHT-31,top+27,13,true,SUB);
                }
                if(visible.isEmpty())c.centered(tr(scan!=null?"fonts.scanning":query.isBlank()?"fonts.empty":"fonts.none"),
                        (LEFT+RIGHT)/2f,291,17,false,SUB,394);
            }finally{c.unclip();}
            if(max()>0){
                boolean overBar=inside(x,y,666,TOP,22,HEIGHT);
                if(overBar)g.requestCursor(CursorTypes.POINTING_HAND);
                c.verticalRail(673,TOP,4,HEIGHT,WHITE,.06f);
                c.verticalRail(673,barY(),4,thumb(),accent,dragBar||overBar?.96f:.57f);
            }
            c.line(692,101,1,406,WHITE,.1f);
            preview(c);
            boolean reload=inside(x,y,LEFT,543,118,42);
            if(reload)g.requestCursor(CursorTypes.POINTING_HAND);
            c.icon("reset",LEFT+14,564,18,reload?WHITE:accent);
            c.bounded(tr("fonts.refresh"),LEFT+31,564,15,true,BODY,85);
            String message=!warning.isEmpty()?tr(warning):reading!=null?tr("fonts.loading"):
                scan!=null?tr("fonts.scanning"):UiLang.format("fonts.count",visible.size());
            c.bounded(message,365,564,15,false,warning.isEmpty()?SUB:WARM,321);
            button(c,710,543,120,null,tr("panel.cancel"),false,inside(x,y,710,543,120,42));
            float alpha=c.alpha;
            if(reading!=null)c.alpha*=.55f;
            button(c,843,543,126,null,tr("fonts.use"),true,reading==null&&inside(x,y,843,543,126,42));
            c.alpha=alpha;
        }finally{c.restore();ModernText.flush();}
    }
    private void preview(Canvas c){
        int accent=panel.style.light;
        c.clip(705,100,975,510);
        try{
            c.bounded(tr("panel.preview"),713,120,15,true,accent,245);
            c.sliced("dockButton",710,146,260,207,14,WHITE,.05f);
            String[] sample={"Aa", "Hyperion  0123", "你好，世界  日本語", "Éé  Яя  العربية"};
            for(int i=0;i<sample.length;i++){
                float size=i==0?58:i==1?24:19;
                float y=switch(i){case 0->191;case 1->249;case 2->287;default->323;};
                String label=sample[i];
                float em=Math.min(size,232f*size/Math.max(1,ModernText.width(label,size,i==1)));
                float w=ModernText.width(label,em,i==1);
                ModernText.draw(c.g,label,840-w*.5f,y,em,i==1,0xff000000|(i==0?accent:BODY));
            }
            c.centered(FontLibrary.title(),840,387,18,true,BODY,253);
            Path path=FontLibrary.path();
            c.centered(path==null?"Hyperion Sans":path.getFileName().toString(),840,413,14,false,SUB,247);
            c.centered(tr(MteBridge.active()?"fonts.preview":"fonts.preview_only"),840,463,14,false,accent,249);
            c.centered(tr("fonts.drop"),840,489,14,false,SUB,251);
        }finally{c.unclip();}
    }
    private void searchField(Canvas c,float x,float y,long now){
        boolean inside=inside(x,y,LEFT,25,427,42);
        if(inside)c.g.requestCursor(CursorTypes.POINTING_HAND);
        c.sliced("dockButton",LEFT,25,427,42,11,search.isFocused()?panel.style.accent:WHITE,
            search.isFocused()?.19f:inside?.105f:.075f);
        c.icon("search",260,46,19,search.isFocused()?panel.style.light:SUB);
        if(query.isEmpty()&&preedit.isEmpty()&&!search.isFocused()){
            c.bounded(tr("fonts.search"),282,46,16,false,SUB,318);
            c.icon("slant",643,46,14,SUB);return;
        }
        int at=Math.clamp(search.getCursorPosition(),0,query.length());
        String left=query.substring(0,at),selection=search.getHighlighted();
        float caret=c.width(left,16,false),ime=c.width(preedit,16,false);
        offset=Math.clamp(offset,Math.max(0,caret+ime-329),Math.max(caret,caret+ime-329));
        float start=282-offset;
        c.clip(281,28,617,64);
        try{
            if(search.isFocused()&&!selection.isEmpty()){
                int begin=query.startsWith(selection,at)?at:Math.max(0,at-selection.length());
                c.line(start+c.width(query.substring(0,begin),16,false),35,c.width(selection,16,false),22,panel.style.fill,.75f);
            }
            float p=c.text(left,start,46,16,false,BODY);
            if(!preedit.isEmpty()){
                c.text(preedit,p,46,16,false,panel.style.light);c.line(p,57,ime,1,panel.style.light,1);p+=ime;
            }
            c.text(query.substring(at),p,46,16,false,BODY);
            if(search.isFocused()&&selection.isEmpty())c.line(p,36,1.7f,20,panel.style.light,
                panel.appearance.enabled("motion")?(float)(.62+.38*Math.cos(now*6.7e-9)):1);
        }finally{c.unclip();}
        if(!query.isEmpty())c.icon("x",643,46,17,BODY);
    }
    private int indexAt(float x){
        Canvas c=new Canvas(null,font);
        int left=0;
        float start=0;
        for(int i=0;i<query.length();){
            i+=Character.charCount(query.codePointAt(i));
            float end=c.width(query.substring(0,i),16,false);
            if(x-282+offset<(start+end)*.5f)return left;
            start=end;left=i;
        }
        return query.length();
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()!=MOUSE_BUTTON_LEFT)return false;
        float x=((float)e.x()-ox)/k,y=((float)e.y()-oy)/k;
        if(inside(x,y,LEFT,25,427,42)){
            setFocused(search);
            if(x>=620){search.setValue("");preedit="";}
            else if(twice){search.moveCursorToEnd(false);search.setHighlightPos(0);}
            else{anchor=indexAt(x);search.moveCursorTo(anchor,e.hasShiftDown());dragText=true;}
            return true;
        }
        setFocused(null);preedit="";
        int next=tabAt(x,y),row=rowAt(x,y);
        if(next>=0)setFilter(next);
        else if(row>=0)select(row,twice);
        else if(inside(x,y,666,TOP,22,HEIGHT)&&max()>0){
            grab=y>=barY()&&y<barY()+thumb()?y-barY():thumb()/2;
            dragBar=true;scrollTo(y);
        }else if(inside(x,y,19,416,180,42))openFolder();
        else if(inside(x,y,19,466,180,42))BackdropPicker.open(this);
        else if(inside(x,y,LEFT,543,118,42)){warning="";refresh();}
        else if(inside(x,y,710,543,120,42))onClose();
        else if(inside(x,y,843,543,126,42))accept();
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(dragBar)scrollTo(((float)e.y()-oy)/k);
        else if(dragText){search.moveCursorTo(indexAt(((float)e.x()-ox)/k),true);search.setHighlightPos(anchor);}
        else return false;
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){dragBar=dragText=false;return true;}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!dragBar&&inside((float)(x-ox)/k,(float)(y-oy)/k,LEFT,TOP,450,HEIGHT))
            goal=Math.clamp(goal-(float)dy*ROW*2,0,max());
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e){
        int key=e.key();
        slash=false;
        if(key==KEY_ESCAPE){onClose();return true;}
        if(key==KEY_F&&e.hasControlDown()||key==KEY_SLASH&&!search.isFocused()){
            slash=key==KEY_SLASH;setFocused(search);search.moveCursorToEnd(false);search.setHighlightPos(0);return true;
        }
        if(key==KEY_O&&e.hasControlDown()){BackdropPicker.open(this);return true;}
        if(key==KEY_F5){refresh();return true;}
        if(key==KEY_TAB){setFocused(null);preedit="";setFilter(Math.floorMod(filter+(e.hasShiftDown()?-1:1),4));return true;}
        if(key==KEY_UP||key==KEY_DOWN||key==KEY_PAGEUP||key==KEY_PAGEDOWN){
            setFocused(null);preedit="";
            int direction=key==KEY_UP||key==KEY_PAGEUP?-1:1;
            moveCursor(cursor<0?(direction>0?0:visible.size()-1):cursor+direction*(key==KEY_DOWN||key==KEY_UP?1:7));
            return true;
        }
        if(key==KEY_RETURN||key==KEY_NUMPADENTER){
            if(e.hasControlDown())accept();
            else if(!visible.isEmpty())select(cursor<0?0:cursor,true);
            return true;
        }
        if(search.isFocused())return search.keyPressed(e);
        if(key==KEY_SPACE){select(cursor<0?0:cursor,false);return true;}
        if(key==KEY_HOME||key==KEY_END){moveCursor(key==KEY_HOME?0:visible.size()-1);return true;}
        return super.keyPressed(e);
    }
    @Override public boolean charTyped(CharacterEvent e){
        if(!search.isFocused())return false;
        preedit="";
        if(slash){slash=false;if(e.codepoint()=='/')return true;}
        return search.charTyped(e);
    }
    @Override public boolean preeditUpdated(PreeditEvent e){
        if(!search.isFocused())return false;
        preedit=e==null?"":e.fullText();
        return search.preeditUpdated(e);
    }
}
