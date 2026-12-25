package dev.hyperion.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

public final class Durability {
    private Durability(){}
    static String factor(ItemStack stack){
        var enchantments=stack.getEnchantments();
        for(var enchantment:enchantments.keySet()){
            if(!enchantment.is(Enchantments.UNBREAKING))continue;
            int level=enchantments.getLevel(enchantment);
            if(level<=0)break;
            if(!stack.is(ItemTags.ARMOR_ENCHANTABLE))return "×"+(level+1);
            // Vanilla armor skips 2L / (5L + 5) of individual durability losses.
            int hundredths=Math.round(500f*(level+1)/(3*level+5));
            return "×"+hundredths/100+"."+(hundredths%10==0?Integer.toString(hundredths/10%10):
                (hundredths%100<10?"0":"")+hundredths%100);
        }
        return "";
    }
    static String label(ItemStack stack,boolean showFactor){
        return Integer.toString(Math.max(0,stack.getMaxDamage()-stack.getDamageValue()))+(showFactor?factor(stack):"");
    }
    public static void render(GuiGraphicsExtractor g,Font font,ItemStack stack,int x,int y){
        var a=HyperionClient.preferences;
        if(a==null||!a.enabled("slot_numbers")||!stack.isDamaged())return;
        int remaining=Math.max(0,stack.getMaxDamage()-stack.getDamageValue());
        String line=label(stack,a.enabled("unbreaking_factor"));
        int ink=remaining*100L<=stack.getMaxDamage()*(long)a.percent("gear_limit")?0xffff9987:0xffffffff;
        if(SlotDigits.draw(g,line,x,y,ink,a.enabled("font_shadow")))return;
        var label=net.minecraft.network.chat.Component.literal(line).withStyle(net.minecraft.ChatFormatting.BOLD);
        int width=font.width(label);
        if(width<=0)return;
        float scaleX=Math.min(.56f,14.7f/width);
        float scaleY=Math.min(.56f,scaleX*1.34f);
        var pose=g.pose();
        pose.pushMatrix();
        try{
            float w=width*scaleX,top=12.8f-8.7f*scaleY;
            pose.translate(x+8-w*.5f,y+top);
            pose.scale(scaleX,scaleY);
            g.text(font,label,0,0,ink,a.enabled("font_shadow"));
        }finally{pose.popMatrix();}
    }
}
