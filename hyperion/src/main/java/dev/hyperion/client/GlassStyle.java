package dev.hyperion.client;

import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.PanelScreen.*;

/** One style timeline per panel. No game settings are changed while previewing. */
final class GlassStyle {
    boolean bedrock;
    int accent,fill,light,rail,toggle,sub;
    float glass,transparency;
    private float x=285,y=120;
    private float time;
    private Appearance.Hue target;
    private int startAccent,startFill;

    GlassStyle(Appearance a){
        target=a.hue();
        accent=startAccent=target.rgb;
        fill=startFill=target.fill;
        glass=a.enabled("glass")?1:0;
        update(a,a.percent("transparency"),x,y,0);
    }
    void update(Appearance a,int opacityPreview,float mx,float my,float dt){
        bedrock=a.enabled("bedrock");
        boolean motion=a.enabled("motion");
        float ease=motion?1-(float)Math.exp(-dt*18):1;
        glass=bedrock?0:glass+((a.enabled("glass")?1:0)-glass)*ease;
        if(glass<.001f)glass=0;
        if(glass>.999f)glass=1;
        transparency=opacityPreview/100f;
        x+=(Math.clamp(motion?mx:285,0,W)-x)*ease;
        y+=(Math.clamp(motion?my:120,0,H)-y)*ease;
        if(target!=a.hue()){
            startAccent=accent;startFill=fill;time=0;
            target=a.hue();
        }
        time=motion?clamp(time+dt/.245f):1;
        accent=bedrock?0x81d652:blend(startAccent,target.rgb,bezier(time));
        fill=bedrock?BedrockStyle.GREEN:blend(startFill,target.fill,bezier(time));
        light=blend(accent,WHITE,.62f);
        rail=blend(accent,WHITE,.14f);
        toggle=blend(fill,accent,.70f);
        sub=blend(0xbdbdbd,0xf2f2f0,.22f*glass+.49f*transparency);
    }
    void shell(Canvas c){
        if(bedrock){BedrockStyle.shell(c);return;}
        c.draw("shadow",-50,-50,1100,696,WHITE,.90f-.24f*glass);
        // Keep a dark legibility floor even at maximum transparency on a snowfield.
        c.panel(BASE,1-transparency*(.52f+.22f*glass));
        c.draw("legibility",0,0,W,H,0x101010,.42f*smooth((transparency-.43f)/.57f));
        c.panel(GLAZE,glass);
        if(glass>0){
            float center=145+x*.71f;
            c.draw("streak",center-138,0,276,2.4f,WHITE,glass*(.85f-.52f*y/H));
            c.draw("streak",720-center*.68f,H-2,276,2,light,glass*(.25f+.52f*y/H));
        }
    }
    void card(Canvas c,float left,float top,float hot,boolean focused){
        if(bedrock){BedrockStyle.card(c,hot,focused);return;}
        c.draw("card",-7,-7,CW+14,CH+14,WHITE,1-transparency*(.46f+.15f*glass));
        if(glass>0){
            float u=clamp((x-left)/CW),v=clamp((y-top)/CH);
            float d=Math.max(Math.abs(x-left-CW*.5f)/CW,Math.abs(y-top-CH*.5f)/CH);
            float near=1-smooth(d-.22f);
            c.draw("cardGlass",0,0,CW,CH,WHITE,glass);
            if(near>.001f){
                c.draw("sheen",4+u*(CW-202),1,194,CH-2,light,.21f*near*glass);
                c.draw("streak",16+u*(CW-162),0,130,2,WHITE,glass*near*(1-v));
                c.draw("streak",16+u*(CW-162),CH-2,130,2,light,glass*near*v);
            }
        }
        c.draw("surface",0,0,CW,CH,accent,.114f*hot);
        c.draw("focus",0,0,CW,CH,light,focused?1:.56f*hot);
    }
}
