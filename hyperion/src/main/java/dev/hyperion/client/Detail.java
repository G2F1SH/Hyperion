package dev.hyperion.client;

import java.util.Locale;

/** Advanced settings use the same atomically saved properties as the panel. */
enum Detail {
    TOOLTIPS(1), CORNER(0,12,7),SHADOW(0,14,5),STRENGTH(0,100,72),
    SEPARATOR(1),CENTER(1),RARITY(0),
    TIP_TOP(0x212936),TIP_BOTTOM(0x17161b),EDGE_TOP(0x76dbb9),EDGE_BOTTOM(0x5c5868),
    TIP_WIDTH(110,420,420),SPEED(5,70,17),
    PAD_X(2,20,5),PAD_Y(2,18,4),MARGIN(0,32,3),FLOW(1),PERIOD(2,16,10),STROKE(0,16,6),
    FONT(0,1,0),SIZE(6,14,9),BASELINE(-12,12,0),GRID(1),RTL(0,3,0),BITMAP(0),
    HINT(1),EMOJI(1),SDF(0),MIPS(1),AA(1);

    final String key;
    final int min,max,initial;
    final boolean swatch;
    private volatile int value;
    Detail(int v){this(0,v>1?0xffffff:1,v);}
    Detail(int min,int max,int initial){
        this.min=min;this.max=max;this.initial=initial;swatch=max==0xffffff;
        key="detail."+name().toLowerCase(Locale.ROOT);
        value=initial;
    }
    static void load(Appearance prefs){
        for(Detail d:values()){
            try{d.value=Math.clamp(Integer.parseInt(prefs.extra(d.key,Integer.toString(d.initial))),d.min,d.max);}
            catch(IllegalArgumentException ignored){d.value=d.initial;}
        }
    }
    void set(int next){value=Math.clamp(next,min,max);}
    void persist(Appearance prefs){prefs.extraValue(key,Integer.toString(value));}
    boolean on(){return value!=0;}
    int get(){return value;}
    static float strokeWidth(){return STROKE.get()*.25f;}
    static int padding(int requested){
        return Math.max(requested,(int)Math.ceil(strokeWidth())+1);
    }
    boolean toggle(){return this!=FONT&&max==1;}
    boolean rtl(){
        return switch(get()){
            case 1->false;
            case 2->true;
            default->net.minecraft.locale.Language.getInstance().isDefaultRightToLeft();
        };
    }
}
