package dev.hyperion.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.tooltip.*;
import java.nio.file.Path;
import java.util.*;
import static com.mojang.blaze3d.platform.InputConstants.*;
import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.Detail.*;

/** Live preview with explicit commit and rollback, shared by typography and tooltips. */
final class DetailScreen extends Screen {
    private static final Detail[][] TIPS={{TOOLTIPS,CORNER,SHADOW,STRENGTH,SEPARATOR,CENTER,RARITY},
        {TIP_TOP,TIP_BOTTOM,EDGE_TOP,EDGE_BOTTOM,TIP_WIDTH,SPEED,RTL},
        {PAD_X,PAD_Y,MARGIN,FLOW,PERIOD,STROKE}};
    private static final String[] TIP_PAGES={"detail.look","detail.colors","detail.spacing"};
    private static final Detail[][] TEXT={{FONT,SIZE,BASELINE,GRID,RTL,BITMAP},{EMOJI,HINT,AA,MIPS,SDF}};
    private static final int[] BACKGROUNDS={0x27242c,0x17161b,0x171717,0x3a3835,0x2c2027,0x25332e,0x372e21,0x212936};
    private static final int[] EDGES={0xaaa0c6,0x5c5868,0xeeeeee,0x928f8b,0xff93af,0x76dbb9,0xffcb78,0x80c3ef};
    private static final String[] DIR={"detail.auto","detail.left","detail.right","detail.first"};
    private final PanelScreen parent;
    private final boolean tips;
    private final Detail[][] groups;
    private final EnumMap<Detail,Integer> saved=new EnumMap<>(Detail.class);
    private final FontLibrary.Choice oldFont=FontLibrary.snapshot();
    private java.util.concurrent.CompletableFuture<FontLibrary.Choice> pending;
    private String status="";
    private int tab,focus=-1;
    private Detail drag;
    float k,ox,oy;
    private boolean committed;
    DetailScreen(PanelScreen p,boolean tooltip){
        super(Component.translatable(tooltip?"hyperion.option.tip_edit":"hyperion.option.font_edit"));
        parent=p;tips=tooltip;groups=tips?TIPS:TEXT;
        if(!tips&&FontLibrary.unavailable())status=UiLang.tr("fonts.missing");
        for(Detail[] group:groups)for(Detail t:group)saved.put(t,t.get());
        if(!p.query.isBlank()){
            String query=UiLang.fold(p.query.strip());
            outer:for(int i=0;i<groups.length;i++)for(int j=0;j<groups[i].length;j++)
                if(UiLang.fold(UiLang.searchLabels("@"+groups[i][j].key)).contains(query)){tab=i;focus=j;break outer;}
        }
    }
    static String terms(String id){
        if(!id.equals("tip_edit")&&!id.equals("font_edit"))return "";
        StringBuilder s=new StringBuilder(id.equals("tip_edit")?"tooltip":"TTF OTF TTC HarfBuzz SDF emoji "+
                UiLang.searchLabels("@fonts.title")+" "+UiLang.searchLabels("@fonts.system"));
        for(Detail[] group:id.equals("tip_edit")?TIPS:TEXT)for(Detail t:group)s.append(' ').append(UiLang.searchLabels("@"+t.key));
        return s.toString();
    }
    @Override protected void init(){
        k=Math.min(width/1048f,height/644f);ox=(width-1000*k)/2;oy=(height-596*k)/2;
        drag=null;
    }
    private static int[] colors(Detail t){return t==EDGE_TOP||t==EDGE_BOTTOM?EDGES:BACKGROUNDS;}
    private static String value(Detail t){
        return switch(t){
            case FONT->FontLibrary.title();
            case RTL->UiLang.tr(DIR[t.get()]);
            case STRENGTH->t.get()+"%";
            case PERIOD->t.get()+" s";
            case STROKE->t.get()==0?UiLang.tr("detail.no_rim"):Float.toString(strokeWidth())+" px";
            case PAD_X,PAD_Y,MARGIN->t.get()+" px";
            case BASELINE->String.format(Locale.ROOT,"%+.2f",t.get()*.25);
            default->Integer.toString(t.get());
        };
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        var c=new Canvas(g,font);ModernText.beginFrame();
        float x=(mx-ox)/k,y=(my-oy)/k;
        int accent=parent.style.light,fill=parent.style.fill;
        c.translate(ox,oy);g.pose().scale(k);
        try{
            parent.style.shell(c);c.wordmark(20,25,175);
            c.bounded(getTitle().getString(),245,46,25,true,BODY,406);
            if(!tips){
                boolean live=MteBridge.active();
                c.icon("circle",746,47,7,live?accent:SUB);
                c.bounded(live?"Modern Text Engine":UiLang.tr("detail.vanilla_preview"),758,46,15,true,
                        live?BODY:SUB,211);
            }
            for(int i=0;i<groups.length;i++){
                float cy=125+i*54;
                String label=UiLang.tr(tips?TIP_PAGES[i]:i==0?"detail.layout":"detail.render");
                if(x>=18&&x<197&&Math.abs(y-cy)<=23)g.requestCursor(CursorTypes.POINTING_HAND);
                if(i==tab)c.sliced("dockButton",18,cy-23,179,46,12,fill,1);
                c.icon(i==2?"motion":i==0?(tips?"layers":"font"):(tips?"palette":"view"),44,cy,21,WHITE);
                c.bounded(label,66,cy,17,true,i==tab?WHITE:SUB,123);
            }
            c.line(245,85,725,1,WHITE,.13f);
            for(int i=0;i<groups[tab].length;i++){
                Detail t=groups[tab][i];
                int cy=121+i*58;
                boolean over=x>=245&&x<685&&Math.abs(y-cy)<26;
                if(over)g.requestCursor(CursorTypes.POINTING_HAND);
                c.sliced("dockButton",245,cy-25,440,50,10,focus==i?accent:WHITE,over?.115f:focus==i?.095f:.044f);
                c.bounded(UiLang.tr(t.key),260,cy,16,true,BODY,t.toggle()?330:193);
                if(t.toggle()){
                    if(parent.style.bedrock){c.translate(333,cy-35);BedrockStyle.toggle(c,t.get());c.restore();}
                    else{
                        c.draw("track",618,cy-14,50,28,t.on()?parent.style.toggle:0x626262,1);
                        c.draw("knob",616+t.get()*22,cy-16,32,32);
                    }
                }else if(t.swatch){
                    int[] palette=colors(t);
                    for(int n=0;n<palette.length;n++){
                        float pos=468+n*27;
                        c.icon("swatch",pos,cy,21,palette[n]);c.icon("swatchRim",pos,cy,21,WHITE);
                        if(palette[n]==t.get())c.icon("ring",pos,cy,25,accent);
                    }
                }else if(t==FONT){
                    c.sliced("dockButton",433,cy-18,239,36,10,accent,over?.21f:.12f);
                    c.icon("font",454,cy,17,accent);
                    c.bounded(value(t),472,cy,15,true,accent,164);
                    c.icon("next",652,cy,17,accent);
                }else if(t==RTL){
                    c.icon("minus",473,cy,16,SUB);c.icon("plus",657,cy,16,SUB);
                    c.centered(value(t),565,cy,15,true,accent,151);
                }else{
                    float v=(float)(t.get()-t.min)/(t.max-t.min);
                    c.rail(465,cy-3,139,6,0x656565,1);c.rail(465,cy-3,139*v,6,accent,1);
                    c.icon("circle",465+v*139,cy,16,WHITE);
                    c.center(value(t),642,cy,15,true,accent);
                }
            }
            c.line(705,99,1,400,WHITE,.1f);
            c.center(UiLang.tr("panel.preview"),845,121,16,true,accent);
            c.clip(712,144,978,475);
            if(tips){
                List<ClientTooltipComponent> sample=new ArrayList<>();
                for(var text:List.of(Component.translatable("item.minecraft.diamond_sword").withColor(0x81efcd),
                        Component.translatable("enchantment.minecraft.sharpness").append(" V"),
                        Component.translatable("enchantment.minecraft.unbreaking").append(" III"))){
                    sample.add(new ClientTextTooltip(text.getVisualOrderText()));
                }
                g.pose().pushMatrix();
                try{
                    int longest=sample.stream().mapToInt(row->row.getWidth(font)).max().orElse(1);
                    float zoom=Math.min(2.2f,256f/(longest+2*(padding(PAD_X.get())+SHADOW.get()+1)));
                    g.pose().translate(845,296).scale(zoom);
                    g.pose().translate(-g.guiWidth()/2f,-g.guiHeight()/2f);
                    g.tooltip(font,sample,0,0,(ww,hh,a,b,w,h)->new org.joml.Vector2i((ww-w)/2,(hh-h)/2),null,true);
                }finally{g.pose().popMatrix();}
            }else{
                String[] labels={"Hyperion", "Aa  0123  Éé  Яя", "你好  한글  日本語","العربية  עברית","हिन्दी  বাংলা  தமிழ்","\uD83D\uDE03  \u2764\uFE0F  \uD83C\uDF08"};
                for(int i=0;i<labels.length;i++){
                    var sample=Component.literal(labels[i]);
                    if(i==0)sample.withStyle(net.minecraft.ChatFormatting.BOLD);
                    float scale=Math.min(i==0?3.5f:2.5f,242f/Math.max(1,font.width(sample)));
                    g.pose().pushMatrix();g.pose().translate(845,174+i*45).scale(scale);
                    g.text(font,sample,-font.width(sample)/2,-4,-1,true);g.pose().popMatrix();
                }
            }
            c.unclip();
            if(tips&&tab==2)
                c.centered(UiLang.tr(!TOOLTIPS.on()?"detail.tips_off":STROKE.get()==0?"detail.no_rim":
                     FLOW.on()?"detail.flow_live":"detail.flow_still"),846,487,15,false,SUB,250);
            if(!tips){
                boolean over=x>=733&&x<958&&y>=464&&y<507;
                if(over)g.requestCursor(CursorTypes.POINTING_HAND);
                c.sliced("dockButton",733,464,225,43,11,accent,over?.18f:.09f);
                c.icon("folder",758,485,19,accent);
                c.centered(UiLang.tr("fonts.title"),858,485,16,true,accent,169);
            }
            if(!status.isEmpty())c.bounded(status,366,564,15,true,WARM,314);
            c.icon("reset",263,564,20,accent);
            c.bounded(UiLang.tr("detail.reset"),284,564,15,true,BODY,80);
            c.sliced("dockButton",711,544,120,40,12,WHITE,.09f);
            c.center(UiLang.tr("panel.cancel"),771,564,16,true,BODY);
            c.sliced("dockButton",844,544,126,40,12,fill,1);
            c.center(UiLang.tr("panel.done"),907,564,16,true,WHITE);
        }finally{c.restore();ModernText.flush();}
    }
    private void set(Detail t,int v){
        if(v==t.get())return;
        t.set(v);
        if((!tips||t==RTL)&&t!=GRID&&t!=BASELINE)GameText.invalidate();
    }
    private void change(Detail t,int n){
        if(t==FONT){openFonts();return;}
        if(t.swatch){
            var c=colors(t);int i=0;while(i<c.length&&c[i]!=t.get())i++;
            set(t,c[Math.floorMod(i+n,c.length)]);
        }else if(t.toggle()||t==RTL)set(t,Math.floorMod(t.get()+n,t.max+1));
        else set(t,t.get()+n);
    }
    private void slide(float x){set(drag,drag.min+Math.round(clamp((x-465)/139)*(drag.max-drag.min)));}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.buttonInfo().button()!=MOUSE_BUTTON_LEFT)return false;
        float x=((float)e.x()-ox)/k,y=((float)e.y()-oy)/k;status="";
        if(pending!=null)return true;
        if(!tips&&x>=733&&x<958&&y>=464&&y<507){openFonts();return true;}
        int page=Math.round((y-125)/54);
        if(x>=18&&x<197&&page>=0&&page<groups.length&&Math.abs(y-125-page*54)<=23){
            tab=page;focus=-1;drag=null;return true;
        }
        if(y>=544&&y<=584){
            if(x>=844&&x<=970)save();
            else if(x>=711&&x<=831)onClose();
            else if(x>=245&&x<=365)for(Detail t:groups[tab])set(t,t.initial);
            return true;
        }
        int i=Math.round((y-121)/58);
        if(x<245||x>=685||i<0||i>=groups[tab].length||Math.abs(y-121-i*58)>26)return false;
        focus=i;Detail t=groups[tab][i];
        if(t.toggle())change(t,1);
        else if(t.swatch){
            int n=Math.round((x-468)/27);
            if(n>=0&&n<8)set(t,colors(t)[n]);
        }else if(t==RTL||t==FONT)change(t,x<530?-1:1);
        else if(x>=451&&x<=617){drag=t;slide(x);}
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(drag==null)return false;
        slide(((float)e.x()-ox)/k);return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){drag=null;return true;}
    @Override public boolean keyPressed(KeyEvent e){
        if(pending!=null&&e.key()!=KEY_ESCAPE)return true;
        switch(e.key()){
            case KEY_TAB->{tab=Math.floorMod(tab+(e.hasShiftDown()?-1:1),groups.length);focus=-1;drag=null;}
            case KEY_UP,KEY_DOWN->focus=Math.floorMod(focus+(e.key()==KEY_UP?-1:1),groups[tab].length);
            case KEY_SPACE,KEY_LEFT,KEY_RIGHT->{if(focus>=0)change(groups[tab][focus],e.key()==KEY_LEFT?-1:1);}
            case KEY_RETURN,KEY_NUMPADENTER->{
                if(!tips&&tab==0&&focus==0)openFonts();else save();
            }
            case KEY_ESCAPE->onClose();
            default->{return super.keyPressed(e);}
        }
        return true;
    }
    void openFonts(){
        if(!tips&&pending==null)minecraft.gui.setScreen(new FontPickerScreen(this,parent));
    }
    void fontChosen(){tab=0;focus=-1;status="";}
    @Override public void onFilesDrop(List<Path> paths){
        if(tips||paths.isEmpty())return;
        if(pending!=null)pending.cancel(false);
        pending=FontLibrary.request(paths.stream().filter(FontLibrary::accepts).findFirst().orElse(paths.getFirst()));
        status=UiLang.tr("fonts.loading");
    }
    @Override public void tick(){
        if(pending==null||!pending.isDone())return;
        try{FontLibrary.activate(pending.join());fontChosen();}
        catch(RuntimeException ex){status=UiLang.tr("detail.font_error");}
        finally{pending=null;}
    }
    void save(){
        if(pending!=null)return;
        try{
            var changes=new LinkedHashMap<String,String>();
            saved.keySet().forEach(d->changes.put(d.key,Integer.toString(d.get())));
            if(!tips)FontLibrary.settings(parent.appearance,changes);
            parent.appearance.saveExtras(changes);
            if(!tips)FontLibrary.saved();
            committed=true;onClose();
        }catch(java.io.IOException|SecurityException e){status=UiLang.tr("layout.failed");}
    }
    @Override public void onClose(){
        if(pending!=null){pending.cancel(false);pending=null;}
        if(!committed){
            saved.forEach(Detail::set);FontLibrary.restore(oldFont);GameText.invalidate();
        }
        minecraft.gui.setScreen(parent);
    }
}
