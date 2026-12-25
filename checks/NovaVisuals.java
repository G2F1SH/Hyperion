package dev.hyperion.client;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class NovaVisuals implements ClientModInitializer {
    Minecraft mc;
    Appearance a;
    int stage,tick,loaded,units,base;
    long start=System.nanoTime();
    ChatScreen screen;
    EditBox input;
    CommandSuggestions suggestions;
    CompletableFuture<Void> reload;
    static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("WORLD_VISUAL "+label);
    }
    static Object field(Class<?> owner,Object obj,String name)throws Exception{
        var f=owner.getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    void shot(String name){Screenshot.grab(mc.gameDirectory,name+".png",mc.gameRenderer.mainRenderTarget(),1,msg->{});}
    void cmd(String s){mc.getConnection().sendCommand(s);}
    void openChat(String s)throws Exception{
        screen=new ChatScreen("",false);
        mc.gui.setScreen(screen);
        input=(EditBox)field(ChatScreen.class,screen,"input");
        suggestions=(CommandSuggestions)field(ChatScreen.class,screen,"commandSuggestions");
        input.setValue(s);
        suggestions.setAllowSuggestions(true);
        suggestions.showSuggestions(false);
    }
    void verifyChat()throws Exception{
        check(mc.gui.screen()==screen,"chat open");
        String s=input.getValue();
        int anchor=input.getScreenX(0);
        for(int i=0;i<=s.length();i++)if(Math.abs(input.getScreenX(i)-anchor-mc.font.width(s.substring(0,i)))>1)
            throw new AssertionError("cursor "+s+" "+i+" "+input.getScreenX(i)+" "+anchor+" "+mc.font.width(s.substring(0,i)));
        check(field(CommandSuggestions.class,suggestions,"suggestions")!=null,"autocomplete visible "+s);
        check(input.getCursorPosition()==s.length(),"cursor at end "+s);
    }
    void tools(){
        Item[] items={Items.STONE_PICKAXE,Items.IRON_PICKAXE,Items.DIAMOND_PICKAXE,Items.NETHERITE_PICKAXE,Items.IRON_HELMET,Items.DIAMOND_BOOTS,Items.NETHERITE_CHESTPLATE,Items.DIAMOND_SWORD,Items.SHIELD};
        int[] levels={0,1,2,3,1,2,3,0,0};
        int[] values={123,123,920,1782,46,25,481,1561,110};
        String[] factors={"","×2","×3","×4","×1.25","×1.36","×1.43","",""};
        var unbreaking=mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        for(int i=0;i<items.length;i++){
            ItemStack stack=new ItemStack(items[i]);
            stack.setDamageValue(stack.getMaxDamage()-values[i]);
            if(levels[i]>0)stack.enchant(unbreaking,levels[i]);
            if(i==8)stack.set(DataComponents.UNBREAKABLE,net.minecraft.util.Unit.INSTANCE);
            if(!loadedTools){
                check(Durability.label(stack,true).equals(values[i]+factors[i]),"slot "+i+" "+Durability.label(stack,true));
                check(Durability.label(stack,false).equals(""+values[i]),"factor off "+i);
                check(stack.isDamageableItem()==(i!=8),"can wear "+i);
                check(stack.isDamaged()==(i!=7&&i!=8),"hide full and unbreakable "+i);
            }
            mc.player.getInventory().setItem(i,stack);
            mc.player.getInventory().setItem(i+9,stack.copy());
        }
        loadedTools=true;
    }
    boolean loadedTools;
    void typography()throws Exception{
        var source=mc.font.getClass().getDeclaredMethod("getGlyphSource",net.minecraft.network.chat.FontDescription.class);
        source.setAccessible(true);
        var global=(GameText)source.invoke(mc.font,net.minecraft.network.chat.FontDescription.DEFAULT);
        var symbol=new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.withDefaultNamespace("alt"));
        check(!(source.invoke(mc.font,symbol) instanceof GameText),"special fonts preserved");
        check(global.getGlyph(0xe000)==global.original().getGlyph(0xe000),"private use preserved");
        check(global.getGlyph(0x10ffff)==global.original().getGlyph(0x10ffff),"unsupported preserved");
        check(GameText.shadows(),"shadow enabled");a.set("font_shadow",false);
        check(!GameText.shadows(),"shadow disabled");a.set("font_shadow",true);
        var event=new net.minecraft.network.chat.ClickEvent.SuggestCommand("/gamemode creative");
        var linked=Component.literal("可点击ABC").withStyle(s->s.withClickEvent(event).withColor(0x55ffff).withUnderlined(true));
        var prepared=mc.font.prepareText(linked.getVisualOrderText(),0,0,-1,true,true,0);
        int[] visited={0,0};
        prepared.visit(new net.minecraft.client.gui.Font.GlyphVisitor(){
            public void acceptGlyph(net.minecraft.client.gui.font.TextRenderable.Styled glyph){
                if(!GameText.owns(glyph.textureView())||!event.equals(glyph.style().getClickEvent())
                    ||glyph.activeRight()<=glyph.activeLeft()||glyph.activeBottom()<=glyph.activeTop())
                    throw new AssertionError("rich component lost active region");
                visited[0]++;
            }
            public void acceptEffect(net.minecraft.client.gui.font.TextRenderable effect){visited[1]++;}
        });
        check(visited[0]==6&&visited[1]>0,"styled glyphs, click metadata, underline "+Arrays.toString(visited));
        var mixed=Component.literal("命令 /gamemode 123 中文换行 测试𠮷龘 العربية עברית");
        var parts=mc.font.split(mixed,68);
        check(parts.size()>1&&parts.stream().allMatch(row->mc.font.width(row)<=69),"mixed-language line width");
        var complex=Component.literal("हिन्दी தமிழ் বাংলা ไทย 👩‍💻").withColor(0xddeeff);
        check(mc.font.width("👩‍💻")<mc.font.width("👩💻"),"joined emoji");
        check(mc.font.width(complex)==mc.font.width(complex.getVisualOrderText()),"shaped widths");
        int before=GameText.cached();
        List<CompletableFuture<Integer>> tasks=new ArrayList<>();
        for(int j=0;j<8;j++)tasks.add(CompletableFuture.supplyAsync(()->mc.font.width(complex)));
        for(var task:tasks)if(task.join()!=mc.font.width(complex))throw new AssertionError("parallel width");
        check(TypeAtlas.pageCount()>0&&GameText.cached()==before,"concurrent layout without texture writes");
        int async=CompletableFuture.supplyAsync(()->mc.font.width("后台测量新字形 淼")).get();
        check(async==mc.font.width("后台测量新字形 淼")&&GameText.cached()==before,"off-thread metrics do not upload");
        mc.gui.hud.getChat().addClientSystemMessage(linked.append(Component.literal("  生僻字 龘  ·  123.45").setStyle(net.minecraft.network.chat.Style.EMPTY.withUnderlined(false))));
    }
    class Inventory extends InventoryScreen {
        Inventory(){super(mc.player);}
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
            super.extractRenderState(g,leftPos+8+18+6,topPos+84+8,partial);
        }
    }
    void size(int s){mc.options.guiScale().set(s);mc.resizeGui();}
    void step()throws Exception{
        if(System.nanoTime()-start>225_000_000_000L)throw new AssertionError("timeout "+mc.gui.screen());
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null)return;
        tick++;
        if(stage==0&&tick>15){
            stage=1;shot("menu");
            var level=new LevelSettings("Hyperion",GameType.SURVIVAL,LevelSettings.DifficultySettings.DEFAULT,true,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("visual",level,new WorldOptions(276455L,false,false),WorldPresets::createNormalWorldDimensions,mc.gui.screen());
            return;
        }
        if(stage==1&&mc.player!=null&&mc.level!=null&&mc.gui.screen()==null&&++loaded>=45){
            stage=2;tick=0;a=HyperionClient.preferences;
            for(String key:List.of("coordinates","fps","slot_numbers","unbreaking_factor"))a.set(key,true);
            a.set("music",false);a.set("accent",Appearance.Hue.BLUE);a.set("glass",false);
            units=mc.getWindow().getGuiScale();
            cmd("gamerule minecraft:send_command_feedback false");
            cmd("time set 8800");
            cmd("fill 71 103 15 79 103 23 minecraft:smooth_stone");
            cmd("tp @s 75.5 104 19.5 0 2");
            cmd("summon minecraft:text_display 75.5 105.7 22.5 {text:{text:'主世界 · Hyperion 26.3',color:'aqua'},billboard:'center',shadow:1b}");
            return;
        }
        if(stage==2)switch(tick){
            case 24->{
                tools();
                base=mc.font.width("iMW长城 ABC def 123");
                check(GameText.cached()>0,"glyphs "+GameText.cached()+" width "+base);
                check(mc.font.width("iiii")<mc.font.width("WWWW"),"proportional");
                typography();
                var message=Component.literal("Hyperion  ").withStyle(ChatFormatting.AQUA,ChatFormatting.BOLD)
                    .append(Component.literal("主世界").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("  坐标 75, 104, 19").withStyle(ChatFormatting.GOLD));
                mc.gui.hud.getChat().addClientSystemMessage(message);
                mc.gui.hud.getChat().addClientSystemMessage(Component.literal("已将自己的游戏模式设置为生存模式"));
            }
            case 38->{shot("world");openChat("/gamemode crea");}
            case 48->{verifyChat();shot("suggest");screen.keyPressed(new KeyEvent(KEY_TAB,0,0));}
            case 54->{
                check(input.getValue().equals("/gamemode creative"),"tab completes "+input.getValue());
                shot("complete");
                input.setValue("/gamemode ");suggestions.showSuggestions(false);
            }
            case 65->{verifyChat();shot("list");input.setValue("选择 Hyperion 中文文字 123");input.moveCursorTo(3,false);input.moveCursorTo(11,true);}
            case 74->{shot("selection");check(input.getHighlighted().equals("Hyperion"),"selection "+input.getHighlighted());mc.gui.setScreen(null);}
            case 80->{tools();mc.gui.setScreen(new Inventory());}
            case 93->{shot("items");a.set("unbreaking_factor",false);}
            case 102->{shot("numbers");a.set("slot_numbers",false);}
            case 111->{shot("off");a.set("slot_numbers",true);a.set("unbreaking_factor",true);size(2);}
            case 124->{shot("scale2");mc.gui.setScreen(null);size(units);a.set("game_text",false);}
            case 132->{
                check(base!=mc.font.width("iMW长城 ABC def 123"),"vanilla width "+mc.font.width("iMW长城 ABC def 123"));
                openChat("/gamemode crea");
            }
            case 142->{
                verifyChat();shot("original");
                mc.gui.setScreen(null);a.set("game_text",true);
                check(base==mc.font.width("iMW长城 ABC def 123"),"font restored");
                a.set("modern_text",false);
                check(base!=mc.font.width("iMW长城 ABC def 123"),"master switch");
                a.set("modern_text",true);
            }
            case 150->{reload=mc.reloadResourcePacks();stage=3;tick=0;}
        }
        if(stage==3&&reload.isDone()&&tick>12){
            reload.join();
            check(base==mc.font.width("iMW长城 ABC def 123"),"width after reload");
            typography();
            openChat("/gamemode crea");stage=4;tick=0;
        }
        if(stage==4&&tick==20){
            verifyChat();shot("reload");mc.gui.setScreen(null);
            System.out.println("WORLD_VISUAL post-reload glyphs "+GameText.cached());
            stage=5;tick=0;mc.disconnectWithSavingScreen();
        }
        if(stage==5&&tick>18){
            check(mc.level==null,"disconnected");System.out.println("WORLD_VISUAL_OK");mc.stop();stage=6;
        }
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(client->{
            mc=client;
            try{step();}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();mc.stop();stage=6;}
        });
    }
}
