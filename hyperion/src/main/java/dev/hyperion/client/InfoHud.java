package dev.hyperion.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.*;
import static dev.hyperion.client.Canvas.*;
import static dev.hyperion.client.HudLayout.*;

/** The editor and the live HUD share collection, text measurement and hit boxes. */
final class InfoHud {
    private static final String[] LEVEL={"I","II","III","IV","V","VI","VII","VIII","IX","X"};
    private static final EquipmentSlot[] SLOTS={EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND,EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final String[] SLOT_NAMES={"hud.mainhand","hud.offhand","hud.head","hud.chest","hud.legs","hud.feet"};
    final Appearance settings;
    final MusicIsland music;
    HudLayout layout;
    private final LinkedHashMap<String,List<Row>> groups=new LinkedHashMap<>();
    private final List<MobEffectInstance> effects=new ArrayList<>();
    private record Row(String icon,Identifier sprite,String label,String tail,int color){}
    private long noticeEnd;
    private String notice="";
    private int freeSlots,heldCount;
    InfoHud(Appearance settings){
        this.settings=settings;layout=new HudLayout(settings);music=new MusicIsland(settings);
    }
    void register(){
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{
            music.source.close();
            ModernText.close();GameText.close();NativeType.close();
        });
        HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS,vanilla->(g,dt)->{
            Minecraft mc=Minecraft.getInstance();
            if(settings.enabled("effects")&&!(mc.gui.screen() instanceof LayoutScreen)
                    &&(!settings.enabled("detailed")||debug(mc)))vanilla.extractRenderState(g,dt);
        });
        for(var id:List.of(VanillaHudElements.SCOREBOARD,VanillaHudElements.CHAT,VanillaHudElements.PLAYER_LIST,
                VanillaHudElements.BOSS_BAR,VanillaHudElements.OVERLAY_MESSAGE,VanillaHudElements.TITLE_AND_SUBTITLE)){
            HudElementRegistry.replaceElement(id,vanilla->(g,dt)->{
                if(!settings.enabled("privacy"))vanilla.extractRenderState(g,dt);
            });
        }
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
            Identifier.fromNamespaceAndPath("hyperion","information"),(g,dt)->render(Minecraft.getInstance(),g));
    }
    void tick(Minecraft mc){
        GameText.tick(mc);XaeroHud.tick(mc);music.tick(mc);
        var p=mc.player;
        freeSlots=heldCount=0;
        if(p==null||p.isSpectator()||!settings.enabled("free_slots")&&!settings.enabled("held_count"))return;
        var main=p.getMainHandItem();
        boolean count=settings.enabled("held_count")&&main.isStackable();
        for(var stack:p.getInventory().getNonEquipmentItems()){
            if(stack.isEmpty())freeSlots++;
            else if(count&&ItemStack.isSameItemSameComponents(main,stack))heldCount+=stack.getCount();
        }
        if(count&&ItemStack.isSameItemSameComponents(main,p.getOffhandItem()))heldCount+=p.getOffhandItem().getCount();
    }
    void notifyUser(String message){notice=message;noticeEnd=System.nanoTime()+1_450_000_000L;}
    void dismiss(String message){if(message.equals(notice))noticeEnd=0;}
    private boolean debug(Minecraft mc){return mc.getDebugOverlay().showDebugScreen()&&!settings.enabled("privacy");}
    private void metric(String key,String icon,String label,String tail,int color){
        groups.computeIfAbsent(key,k->new ArrayList<>()).add(new Row(icon,null,label,tail,color));
    }
    private static String two(int i){return i<10?"0"+i:Integer.toString(i);}
    static String clock(int time){
        int mins=(time*60/1000+360)%1440;
        return two(mins/60)+":"+two(mins%60);
    }
    static String countdown(int time,float rate){
        int seconds=(int)Math.ceil((time<12000?12000-time:24000-time)/Math.max(.1f,rate));
        return two(seconds/60)+":"+two(seconds%60);
    }
    private void collect(Minecraft mc,boolean editing){
        groups.clear();effects.clear();
        var p=mc.player;
        int light=blend(settings.hue().rgb,WHITE,.28f);
        boolean world=p!=null&&mc.level!=null;
        boolean privacy=settings.enabled("privacy");
        boolean reveal=!privacy&&!mc.showOnlyReducedInfo();
        float rate=world?mc.level.tickRateManager().tickrate():20;
        if(settings.enabled("fps"))metric("fps","gauge",Integer.toString(mc.getFps()),"FPS",light);
        if(world&&reveal){
            if(settings.enabled("portal_coords")){
                var dim=mc.level.dimension();
                boolean toNether=dim==Level.OVERWORLD;
                if(toNether||dim==Level.NETHER){
                    int x=portalCoord(p.getX(),toNether),z=portalCoord(p.getZ(),toNether);
                    metric("portal_coords","portal",UiLang.tr(toNether?"hud.nether":"hud.overworld"),"X "+x+"   Z "+z,0xc7a7ff);
                }
            }
            if(settings.enabled("coordinates")){
                var b=p.blockPosition();
                metric("coordinates","pin",b.getX()+"   "+b.getY()+"   "+b.getZ(),"XYZ",light);
            }
            if(settings.enabled("facing")){
                String facing=switch(p.getDirection()){
                    case NORTH->UiLang.tr("hud.north");case SOUTH->UiLang.tr("hud.south");case EAST->UiLang.tr("hud.east");default->UiLang.tr("hud.west");
                };
                metric("facing","compass",facing,"",light);
            }
            if(settings.enabled("speed")){
                double speed=Math.hypot(p.getX()-p.xo,p.getZ()-p.zo)*rate;
                metric("speed","speedometer",Double.toString(Math.round(speed*10)/10.),"m/s",light);
            }
            if(settings.enabled("biome")){
                var id=mc.level.getBiome(p.blockPosition()).unwrapKey();
                if(id.isPresent()){
                    var loc=id.get().identifier();
                    var name=Component.translatableWithFallback(loc.toLanguageKey("biome"),loc.getPath().replace('_',' ')).getString();
                    metric("biome","biome",name,"",light);
                }
            }
        }
        if(!privacy&&settings.enabled("ping")&&world&&!mc.hasSingleplayerServer()&&mc.getConnection()!=null){
            var info=mc.getConnection().getPlayerInfo(p.getUUID());
            if(info!=null&&info.getLatency()>=0)metric("ping","signal",Integer.toString(info.getLatency()),"ms",light);
        }
        if(world){
            if(!p.isSpectator()&&p.isAlive()){
                if(settings.enabled("held_count")&&heldCount>0&&p.getMainHandItem().isStackable())
                    metric("held_count","boxes",p.getMainHandItem().getItem().getName(p.getMainHandItem()).getString(),"×"+heldCount,light);
                if(settings.enabled("free_slots"))
                    metric("free_slots","bag",UiLang.tr("hud.free_slots"),Integer.toString(freeSlots),freeSlots<=3?WARM:light);
                if(!p.isCreative()){
                    float total=p.getHealth()+p.getAbsorptionAmount();
                    if(settings.enabled("health_warn")&&total<=settings.percent("health_limit")*2)
                        metric("health_warn","heart",UiLang.tr("hud.health_warn"),UiLang.format("hud.health",(int)Math.ceil(total)),0xff818e);
                    int food=p.getFoodData().getFoodLevel();
                    if(settings.enabled("food_warn")&&food<=6)
                        metric("food_warn","food",UiLang.tr("hud.food_warn"),food+" / 20",0xffc276);
                    int air=Math.max(0,p.getAirSupply()),max=Math.max(1,p.getMaxAirSupply());
                    if(settings.enabled("air_warn")&&p.isUnderWater()&&air*4L<=max)
                        metric("air_warn","airWaves",UiLang.tr("hud.air_warn"),(int)Math.ceil(100d*air/max)+"%",0x87dbff);
                }
            }
            if(settings.enabled("durability")){
                var held=p.getMainHandItem();
                if(held.isDamaged()){
                    int max=held.getMaxDamage(),left=max-held.getDamageValue();
                    String factor=settings.enabled("unbreaking_factor")?Durability.factor(held):"";
                    metric("durability","pick",Integer.toString(left),"/ "+max+(factor.isEmpty()?"":"  "+factor),left*100L<=max*(long)settings.percent("gear_limit")?WARM:light);
                }
            }
            if(settings.enabled("vitals")&&!p.isSpectator()){
                int health=(int)Math.ceil(p.getHealth()+p.getAbsorptionAmount());
                metric("vitals","heart",UiLang.format("hud.health",health),UiLang.format("hud.food",p.getFoodData().getFoodLevel()),0xff99a4);
            }
            if(settings.enabled("clock")||settings.enabled("sunset")){
                int time=Math.floorMod(mc.level.getOverworldClockTime(),24000);
                boolean fixed=mc.level.dimensionType().hasFixedTime()||!mc.level.dimensionType().hasSkyLight();
                if(settings.enabled("clock"))metric("clock",time<12000?"sun":"moon",clock(time),fixed?UiLang.tr("hud.overworld"):"",light);
                if(settings.enabled("sunset")&&!fixed)
                    metric("sunset","sunset",time<12000?UiLang.tr("hud.sunset"):UiLang.tr("hud.sunrise"),countdown(time,rate),0xffc486);
            }
            if(settings.enabled("gear_warn")&&!p.isSpectator()){
                for(int i=0;i<SLOTS.length;i++){
                    var item=p.getItemBySlot(SLOTS[i]);
                    if(!item.isDamageableItem())continue;
                    int max=item.getMaxDamage(),left=max-item.getDamageValue();
                    if(max>0&&left*100L<=max*(long)settings.percent("gear_limit"))
                        metric("gear_warn","shield",UiLang.tr(SLOT_NAMES[i]),(int)Math.ceil(100d*left/max)+"%",WARM);
                }
            }
            if(mc.gui.screen()==null||!mc.gui.screen().showsActiveEffects()||editing){
                for(var e:p.getActiveEffects())if(e.showIcon()&&(e.isInfiniteDuration()||e.getDuration()>0))effects.add(e);
                effects.sort(Comparator.comparingInt(e->e.isInfiniteDuration()?Integer.MAX_VALUE:e.getDuration()));
                boolean detailed=settings.enabled("effects")&&settings.enabled("detailed");
                for(var e:effects){
                    var type=e.getEffect().value();
                    int n=e.getAmplifier();
                    String level=n>=0&&n<LEVEL.length?LEVEL[n]:Integer.toString(n+1);
                    String title=type.getDisplayName().getString()+" "+level;
                    String remaining=e.isInfiniteDuration()?"∞":MobEffectUtil.formatDuration(e,1f,rate).getString();
                    boolean soon=settings.enabled("effect_warn")&&!e.isInfiniteDuration()&&e.getDuration()<=rate*settings.percent("effect_limit");
                    if(detailed)groups.computeIfAbsent("effects",k->new ArrayList<>())
                        .add(new Row(null,Hud.getMobEffectSprite(e.getEffect()),title,remaining,soon?WARM:light));
                    if(soon)metric("effect_warn","bell",UiLang.format("hud.ends",title),remaining,0xffc276);
                }
            }
        }
        if(editing){
            for(var t:HudSettings.items){
                String k=t.key();
                if(!keys.contains(k)||!settings.enabled(k)||groups.containsKey(k))continue;
                if(k.equals("effects")&&!settings.enabled("detailed"))continue;
                if(!reveal&&Set.of("coordinates","facing","speed","biome").contains(k)||privacy&&k.equals("ping"))continue;
                metric(k,HudSettings.icons[HudSettings.items.indexOf(t)],t.name(),UiLang.tr("panel.preview"),light);
            }
            for(var t:Tools.items){
                String k=t.key();
                if(t.group()!=Tools.ASSIST||!keys.contains(k)||!settings.enabled(k)||groups.containsKey(k))continue;
                if(k.equals("portal_coords")&&!reveal)continue;
                metric(k,Tools.icon(t),t.name(),UiLang.tr("panel.preview"),k.endsWith("_warn")?WARM:light);
            }
            if(settings.enabled("gear_warn")&&!groups.containsKey("gear_warn"))metric("gear_warn","shield",UiLang.tr("hud.gear"),UiLang.tr("panel.preview"),WARM);
            if(settings.enabled("effect_warn")&&!groups.containsKey("effect_warn"))metric("effect_warn","bell",UiLang.tr("hud.expiring"),UiLang.tr("panel.preview"),0xffc276);
        }
    }

    static int portalCoord(double value,boolean toNether){return (int)Math.floor(toNether?value/8:value*8);}
    private float width(Canvas c,Row r){
        return Math.max(92,(float)Math.ceil(46+c.width(r.label,16,true)+(r.tail.isEmpty()?0:c.width(r.tail,14,true)+10)));
    }
    private record Block(Box box,List<Row> rows,boolean right){}
    private static void clearPinned(List<Block> blocks,HudLayout current,float width,float height){
        Box map=XaeroHud.bounds(width,height);
        if(current.pins.isEmpty()&&map==null)return;
        var fixed=new ArrayList<Box>();
        if(map!=null)fixed.add(map);
        // Keep manually placed elements ahead of automatically stacked rows.
        for(int pass=0;pass<2;pass++)for(int index=0;index<blocks.size();index++){
            Block block=blocks.get(index);
            Box box=block.box;
            boolean pin=current.pins.containsKey(box.key());
            if(pin!=(pass==0))continue;
            if(!pin||map!=null&&overlaps(box,map)){
                Box placed=available(box,fixed,width,height);
                if(placed!=box)blocks.set(index,new Block(placed,block.rows,block.right));
                box=placed;
            }
            fixed.add(box);
        }
    }
    private static boolean overlaps(Box b,Box other){
        return b.x()<other.right()+3&&b.right()+3>other.x()&&b.y()<other.bottom()+3&&b.bottom()+3>other.y();
    }
    private static boolean fits(Box box,List<Box> fixed){
        for(var other:fixed)if(overlaps(box,other))return false;
        return true;
    }
    private static Box available(Box box,List<Box> fixed,float width,float height){
        if(fits(box,fixed))return box;
        // First keep the same column, then try the other side of the obstruction.
        for(int pass=0;pass<3;pass++){
            Box best=null;
            float distance=Float.POSITIVE_INFINITY;
            for(var obstacle:fixed){
                float x=box.x(),y=box.y();
                if(pass==0)y=obstacle.bottom()+5;
                else if(pass==1)y=obstacle.y()-5-box.h();
                else x=obstacle.centerX()<width/2?obstacle.right()+5:obstacle.x()-box.w()-5;
                if(x<EDGE||y<EDGE||x+box.w()>width-EDGE+.01f||y+box.h()>height-EDGE+.01f)continue;
                var candidate=new Box(box.key(),x,y,box.w(),box.h(),box.zoom());
                float d=Math.abs(x-box.x())+Math.abs(y-box.y());
                if(d<distance&&fits(candidate,fixed)){
                    best=candidate;distance=d;
                }
            }
            if(best!=null)return best;
        }
        return box;
    }
    List<Box> paint(Minecraft mc,Canvas c,float w,float h,HudLayout current,boolean editing,String selected){
        collect(mc,editing);
        if(music.prepare(c,editing))groups.put("music",List.of());
        boolean right=settings.enabled("hud_right");
        var blocks=new ArrayList<Block>();
        float global=settings.percent("hud_scale")*.01f;
        float stack=EDGE,alerts=EDGE;
        float reserve=0;
        if(!settings.enabled("detailed")&&!effects.isEmpty())
            reserve=(effects.stream().anyMatch(e->!e.getEffect().value().isBeneficial())?52:27)/scale(mc);
        if(right)stack+=reserve;
        for(String key:keys){
            List<Row> rows=groups.get(key);
            if(rows==null)continue;
            boolean pinned=current.pins.containsKey(key);
            boolean island=key.equals("music"),warning=key.endsWith("_warn")||island;
            float base=island?1:warning?Math.min(1.25f,global):global;
            float zoom=base*current.percent(key)*.01f;
            float y=warning?alerts:stack;
            int cap=Math.max(1,(int)(((pinned?h-2*EDGE:h-y-EDGE)/zoom+5)/35));
            if(rows.size()>cap){
                int extra=rows.size()-cap+1;
                rows=new ArrayList<>(rows.subList(0,cap-1));
                rows.add(new Row("layers",null,"+"+extra,"",WHITE));
            }
            float fullW=0;
            for(var row:rows)fullW=Math.max(fullW,width(c,row));
            fullW=Math.min(355,fullW);
            float fullH=35*rows.size()-5;
            if(island){fullW=music.width();fullH=68;}
            boolean align=right;
            float x=warning?(w-fullW*zoom)/2:align?w-EDGE-fullW*zoom:EDGE;
            Box box=current.place(key,fullW,fullH,base,w,h,x,y);
            if(!pinned){
                if(warning)alerts+=island?(music.height()+7)*zoom:box.h()+5*zoom;
                else stack+=box.h()+5*zoom;
            }else align=current.pins.get(key).x()>.5f;
            blocks.add(new Block(box,rows,align));
        }
        clearPinned(blocks,current,w,h);
        if(selected!=null)blocks.sort(Comparator.comparing(b->selected.equals(b.box.key())));
        var boxes=new ArrayList<Box>(blocks.size());
        for(Block block:blocks){
            var b=block.box;
            boxes.add(b);
            c.translate(b.x(),b.y());c.g.pose().scale(b.zoom());
            float ww=b.w()/b.zoom();
            if(b.key().equals("music"))music.draw(c);
            else{
                int index=0;
                for(Row row:block.rows){
                    float width=Math.min(ww,width(c,row));
                    drawRow(c,row,block.right?ww-width:0,35*index++,width,b.key().endsWith("_warn"),editing);
                }
            }
            c.restore();
        }
        return boxes;
    }
    private void drawRow(Canvas c,Row row,float x,float y,float width,boolean warning,boolean editing){
        float tail=row.tail.isEmpty()?0:c.width(row.tail,14,true)+10;
        String name=c.fit(row.label,16,true,Math.max(14,width-tail-45));
        float opacity=settings.percent("hud_opacity")*.01f;
        if(editing)opacity=Math.max(.64f,opacity);
        if(warning)opacity=Math.max(.85f,opacity);
        if(warning){
            c.sliced("hudBg",x,y,width,30,9,0x38231e,opacity);
            c.sliced("hudRim",x,y,width,30,9,row.color,.58f*opacity);
        }else HudPlate.draw(c,x,y,width,30,opacity);
        if(row.sprite!=null){
            c.translate(x+7,y+5);
            c.g.blitSprite(RenderPipelines.GUI_TEXTURED,row.sprite,0,0,20,20);
            c.restore();
        }else{
            if(opacity<.5f)c.icon(row.icon,x+17,y+16.5f,18,0x141414,.90f);
            c.icon(row.icon,x+17,y+15,18,row.color);
        }
        if(opacity<.5f){
            c.text(name,x+34,y+16.5f,16,true,0x090909,.94f);
            if(tail>0)c.right(row.tail,x+width-11,y+16.5f,14,true,0x090909);
        }
        c.text(name,x+34,y+15,16,true,BODY);
        if(tail>0)c.right(row.tail,x+width-11,y+15,14,true,blend(row.color,WHITE,.18f));
    }
    private void render(Minecraft mc,GuiGraphicsExtractor g){
        if(mc.player==null||mc.level==null||mc.gui.hud.isHidden()||debug(mc)
                ||mc.gui.screen() instanceof LayoutScreen||XaeroHud.coversHud(mc.gui.screen()))return;
        float k=scale(mc),w=g.guiWidth()/k,h=g.guiHeight()/k;
        var c=new Canvas(g,mc.font);
        ModernText.beginFrame();
        g.pose().pushMatrix();
        try{
            g.pose().scale(k);
            HudPlate.remember(paint(mc,c,w,h,layout,false,null));
            if(noticeEnd>System.nanoTime()&&mc.gui.screen()==null){
                float ww=c.width(notice,16,true)+50;
                c.draw("hudBg",(w-ww)/2,h*.68f,ww,36,0x181818,.9f);
                c.icon("logo",(w-ww)/2+19,h*.68f+18,19,settings.hue().rgb);
                c.text(notice,(w-ww)/2+34,h*.68f+18,16,true,BODY);
            }
        }finally{
            g.pose().popMatrix();
            ModernText.flush();
        }
    }
}
