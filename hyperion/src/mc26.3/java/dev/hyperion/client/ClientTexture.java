package dev.hyperion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

class ClientTexture extends DynamicTexture {
    ClientTexture(String name,int width,int height,boolean clear){super(name,width,height,clear);}
    void register(Identifier id){Minecraft.getInstance().getTextureManager().register(id,this);}
    static void release(Identifier id){Minecraft.getInstance().getTextureManager().release(id);}
    static void write(GpuTexture target,NativeImage image,int x,int y){
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(target,image,0,0,x,y);
    }
    static void shutdown(){} // The texture manager closes textures it owns.
}
