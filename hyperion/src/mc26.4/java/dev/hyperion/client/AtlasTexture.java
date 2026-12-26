package dev.hyperion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.resources.Identifier;

class AtlasTexture extends ClientTexture {
    AtlasTexture(Identifier id,int size,int levels){
        super(id.toString(),size,size,levels);
        sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR,levels>1);
        register(id);
    }
}
