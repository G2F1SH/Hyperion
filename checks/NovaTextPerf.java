package dev.hyperion.client;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.IntUnaryOperator;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Offline benchmark. No network, no gameplay, no frame-rate claims. */
public class NovaTextPerf implements ClientModInitializer {
    static final com.sun.management.ThreadMXBean threads =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static volatile long sink;
    static boolean sustained;
    static final String[] texts={
            "Hyperion • 字体与排版   1920 × 1080",
            "生命恢复 II  0:32 / 急迫 II  2:19",
            "Java Edition 26.3  /  Game Menu",
            "Overworld   X -121.58   Y 70   Z 392.0",
            "天空之城  |  Twilight Forest  144 FPS",
            "Key Bindings   Ctrl + Shift + P",
            "常用设置   收藏快捷开关   搜索功能",
            "Test 3.14   Français   Русский  1234"};
    static final String[] multi={"हिन्दी தமிழ் বাংলা ไทย 👩‍💻","你好 👋 2026 🌄!","אבג العربية   Hello 🌟", "École  中文  café  🎁 🐈"};
    static final String[] numbers=new String[8192];
    static final Component[] rich=new Component[8];
    static final FormattedCharSequence[] visual=new FormattedCharSequence[8];
    static int tick;
    static void run(String name,int count,IntUnaryOperator op){
        if(sustained)count*=8;
        int runs=sustained?15:11;
        int warmup=sustained?12:6;
        double[] wall=new double[runs],alloc=new double[runs];
        long id=Thread.currentThread().threadId();
        for(int r=-warmup;r<runs;r++){
            long total=0;
            long a=threads.getThreadAllocatedBytes(id), t=System.nanoTime();
            for(int i=0;i<count;i++)total+=op.applyAsInt(i+(r+warmup)*count);
            long d=System.nanoTime()-t, bytes=threads.getThreadAllocatedBytes(id)-a;
            sink+=total;
            if(r>=0){wall[r]=d/(double)count;alloc[r]=bytes/(double)count;}
        }
        Arrays.sort(wall);Arrays.sort(alloc);
        System.out.printf(Locale.ROOT,"BENCH %s median_ns=%.2f p90_ns=%.2f alloc_B=%.1f iters=%d%n",
                name,wall[runs/2],wall[runs-2],alloc[runs/2],count);
    }
    static void bench(Minecraft mc){
        for(int i=0;i<8192;i++)numbers[i]="XYZ " + (i-4096) + " / 73 / " + (i*3+100);
        for(int i=0;i<8;i++){
            rich[i]=Component.literal(texts[i]).withColor(0xe4c670).append(Component.literal("  ● 在线").withColor(0xabbccc));
            visual[i]=rich[i].getVisualOrderText();
        }
        var font=mc.font;
        for(int i=0;i<4096;i++){
            sink+=font.prepareText(visual[i&7],i&15,8,-1,true,false,0).bounds().width();
            sink+=font.width(rich[i&7])+font.width(texts[i&7])+font.width(multi[i&3]);
        }
        run("plain",20000,i->font.width(texts[i&7]));
        run("rich",10000,i->font.width(rich[i&7]));
        run("visual",10000,i->font.width(visual[i&7]));
        run("complex",3500,i->font.width(multi[i&3]));
        run("prepare",2200,i->font.prepareText(visual[i&7],i&15,8,-1,true,false,0).bounds().width());
        run("split",850,i->font.split(rich[i&7],68).size());
        // Do not measure the compiler's first tier or initial glyph uploads.
        for(int i=0;i<65536;i++)sink+=font.width(numbers[i&8191]);
        run("dynamic",8192,i->font.width(numbers[i&8191]));
        run("dynamicPrepare",1800,i->font.prepareText(numbers[i&8191],i&15,8,-1,true,0).bounds().width());
        run("ui",32000,i->(int)ModernText.width(texts[i&7],14f,false));
        for(int i=0;i<32768;i++)sink+=(int)ModernText.width(numbers[i&8191],14f,false);
        run("uiDynamic",3000,i->(int)ModernText.width(numbers[i&8191],14f,false));
        System.out.println("HYPERION_PERF_OK "+sink+" pages="+TypeAtlas.pageCount()+" glyphs="+GameText.cached());
    }
    public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(mc->{
        if(!mc.isGameLoadFinished()||mc.gui.overlay()!=null||++tick!=39)return;
        try{bench(mc);}catch(Throwable e){System.out.println("TEST_FAIL");e.printStackTrace();}finally{mc.stop();}
    });}
}
