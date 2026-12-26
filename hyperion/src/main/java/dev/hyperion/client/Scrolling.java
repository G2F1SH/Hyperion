package dev.hyperion.client;

import net.minecraft.client.gui.components.AbstractScrollArea;
import java.util.WeakHashMap;

/** Only wheel events animate. Direct positioning by scrollbars, focus or other mods wins. */
public final class Scrolling {
    private record Move(double start,double end,long time){}
    private static final WeakHashMap<AbstractScrollArea,Move> moves=new WeakHashMap<>();
    private static AbstractScrollArea advancing;
    private static boolean enabled(){
        var a=HyperionClient.preferences;
        return a!=null&&a.enabled("smooth_scroll")&&a.enabled("motion");
    }
    public static boolean wheel(AbstractScrollArea area,double delta){
        if(!enabled()||!ClientScreen.visible(area)||delta==0||!Double.isFinite(delta))return false;
        int max=area.maxScrollAmount();
        if(max<1)return false;
        double now=area.scrollAmount();
        Move previous=moves.get(area);
        double base=previous==null||Math.signum(previous.end-now)!=Math.signum(delta)?now:previous.end;
        double end=Math.clamp(base+delta,0d,(double)max);
        if(Math.abs(end-now)<.001)moves.remove(area);
        else moves.put(area,new Move(now,end,System.nanoTime()));
        return true;
    }
    public static void cancel(AbstractScrollArea area){
        if(advancing!=area&&!moves.isEmpty())moves.remove(area);
    }
    public static void frame(AbstractScrollArea area){
        if(moves.isEmpty())return;
        Move m=moves.get(area);
        if(m==null)return;
        double t=enabled()?Math.clamp((System.nanoTime()-m.time)/155_000_000d,0,1):1;
        double value=m.end+(m.start-m.end)*Math.pow(1-t,3);
        if(t==1||Math.abs(m.end-value)<.02){moves.remove(area);value=m.end;}
        advancing=area;
        try{area.setScrollAmount(value);}finally{advancing=null;}
    }
    private Scrolling(){}
}
