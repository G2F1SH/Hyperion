package dev.hyperion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import java.util.*;

class ClientTexture {
    // ExternalTextureProvider retains the same handle on reload. The owner must free it.
    private static final Map<Identifier,ClientTexture> live=new HashMap<>();
    private NativeImage pixels;
    final GpuTexture texture;
    final GpuTextureView textureView;
    GpuSampler sampler;
    ClientTexture(String name,int width,int height,boolean clear){
        this(name,width,height,1);
        pixels=new NativeImage(width,height,clear);
    }
    ClientTexture(String name,int width,int height,int levels){
        var device=RenderSystem.getDevice();
        texture=device.createTexture(()->name,GpuTexture.USAGE_COPY_DST|GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM,width,height,1,levels);
        textureView=device.createTextureView(texture);
        sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST,levels>1);
    }
    NativeImage getPixels(){return pixels;}
    GpuTexture getTexture(){return texture;}
    static void write(GpuTexture target,NativeImage image,int x,int y){
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(target,image.getPixelBytes(),
            0,0,x,y,image.getWidth(),image.getHeight());
    }
    void upload(){write(texture,pixels,0,0);}
    void register(Identifier id){
        var resources=new TextureResources(texture,textureView,sampler);
        Minecraft.getInstance().getTextureManager().registerProvider(id,new ExternalTextureProvider(resources));
        var previous=live.put(id,this);
        if(previous!=null&&previous!=this)previous.close();
    }
    private void close(){
        textureView.close();
        texture.close();
        if(pixels!=null)pixels.close();
    }
    static void release(Identifier id){
        var value=live.remove(id);
        if(value==null)return;
        Minecraft.getInstance().getTextureManager().release(id);
        value.close();
    }
    static void shutdown(){
        for(var id:List.copyOf(live.keySet()))release(id);
    }
}
