package dev.hyperion.client;

import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.PanelScreen.*;

final class BedrockStyle {
    static final int DARK=0x222324,EDGE=0x121313,ROW=0x333435,HEADER=0x47494a,GREEN=0x387d23;
    static void bevel(Canvas c,float x,float y,float w,float h,int color,float opacity){
        c.line(x,y,w,h,EDGE,opacity);
        c.line(x+2,y+2,w-4,h-4,blend(color,0x000000,.42f),opacity);
        c.line(x+2,y+2,w-4,h-8,color,opacity);
        c.line(x+2,y+2,w-4,2,WHITE,opacity*.46f);
        c.line(x+2,y+4,2,h-10,WHITE,opacity*.20f);
        c.line(x+w-4,y+4,2,h-10,WHITE,opacity*.20f);
    }
    static void shell(Canvas c){
        c.line(-3,-3,W+6,H+6,EDGE,.96f);
        c.line(0,0,W,H,DARK,1);
        c.line(0,0,215,H,0x2e3031,1);
        c.line(214,0,2,H,EDGE,1);
        c.line(0,84,W,2,0x626465,1);
        c.line(0,532,W,2,0x626465,1);
    }
    static void card(Canvas c,float hot,boolean focus){
        c.line(0,0,CW,CH,focus?WHITE:blend(EDGE,0xa9abae,hot),1);
        c.line(2,2,CW-4,CH-4,ROW,1);
        c.line(2,2,CW-4,57,blend(HEADER,0x5e6162,hot),1);
        c.line(2,59,CW-4,2,EDGE,1);
        c.line(2,CH-4,CW-4,2,0x424344,1);
    }
    static void toggle(Canvas c,float n){
        c.line(280,22,56,26,EDGE,1);
        c.line(282,24,52,22,blend(0x777879,GREEN,n),1);
        c.icon("check",293,35,16,WHITE,n);
        c.icon("x",322,35,13,WHITE,1-n);
        bevel(c,280+27*n,17,29,35,0xd6d7d8,1);
    }
    static void segment(Canvas c,float value){
        c.line(20,69,315,40,EDGE,1);
        bevel(c,20,69,158,40,blend(GREEN,0xd0d1d2,value),1);
        bevel(c,177,69,158,40,blend(0xd0d1d2,GREEN,value),1);
    }
    private BedrockStyle(){}
}
