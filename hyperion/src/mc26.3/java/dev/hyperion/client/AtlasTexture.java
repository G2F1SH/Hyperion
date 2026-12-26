package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

class AtlasTexture extends AbstractTexture {
    AtlasTexture(Identifier id,int size,int levels){
        var device=RenderSystem.getDevice();
        texture=device.createTexture(id::toString,GpuTexture.USAGE_COPY_DST|GpuTexture.USAGE_TEXTURE_BINDING,
            GpuFormat.RGBA8_UNORM,size,size,1,levels);
        textureView=device.createTextureView(texture);
        sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR,levels>1);
        Minecraft.getInstance().getTextureManager().register(id,this);
    }
}
