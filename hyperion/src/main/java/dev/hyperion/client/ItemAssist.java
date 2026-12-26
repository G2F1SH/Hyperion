package dev.hyperion.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Local input guards. Never replace a stack or send an action on the player's behalf. */
public final class ItemAssist {
    private ItemAssist(){}
    private record Drop(LocalPlayer owner,int slot,ItemStack stack,boolean all,long expires) {
        boolean valid(LocalPlayer player,long now){
            return owner==player&&now<expires&&player.isAlive()&&player.getInventory().getSelectedSlot()==slot
                &&ItemStack.matches(stack,player.getMainHandItem());
        }
    }
    private static Drop pending;
    private static boolean released;
    private static long lastMiningNotice;
    private static String prompt;

    static void tick(Minecraft mc){
        if(pending==null)return;
        if(!GameAssist.enabled("drop_confirm")||mc.gui.screen()!=null||mc.gui.overlay()!=null
                ||!pending.valid(mc.player,System.nanoTime())){
            clear();
        }else if(!mc.options.keyDrop.isDown())released=true;
    }
    private static void clear(){
        pending=null;
        released=false;
        if(prompt!=null)HyperionClient.hud.dismiss(prompt);
        prompt=null;
    }
    public static void release(KeyMapping key){
        if(pending!=null&&key==Minecraft.getInstance().options.keyDrop)released=true;
    }
    public static boolean allowDrop(LocalPlayer player,boolean all){
        if(!GameAssist.enabled("drop_confirm")||player.getMainHandItem().isEmpty()){
            if(pending!=null)clear();
            return true;
        }
        long now=System.nanoTime();
        if(pending!=null&&pending.valid(player,now)&&pending.all==all){
            if(!released)return false;
            clear();
            return true;
        }
        var stack=player.getMainHandItem();
        pending=new Drop(player,player.getInventory().getSelectedSlot(),stack.copy(),all,now+1_500_000_000L);
        released=!Minecraft.getInstance().options.keyDrop.isDown();
        prompt=all?UiLang.format("hud.drop_stack",stack.getCount()):UiLang.tr("hud.drop_one");
        HyperionClient.hud.notifyUser(prompt);
        return false;
    }
    public static boolean stopMining(LocalPlayer p){
        if(!GameAssist.enabled("mining_guard")||p==null||p.hasInfiniteMaterials()||p.isSpectator())return false;
        ItemStack held=p.getMainHandItem();
        var tool=held.get(DataComponents.TOOL);
        if(!held.isDamageableItem()||tool==null||tool.damagePerBlock()<=0)return false;
        int left=held.getMaxDamage()-held.getDamageValue();
        if(left>HyperionClient.preferences.percent("mining_limit")&&left>tool.damagePerBlock())return false;
        long now=System.nanoTime();
        if(lastMiningNotice==0||now-lastMiningNotice>1_250_000_000L){
            lastMiningNotice=now;
            HyperionClient.hud.notifyUser(UiLang.format("hud.mining_guard",left));
        }
        return true;
    }
}
