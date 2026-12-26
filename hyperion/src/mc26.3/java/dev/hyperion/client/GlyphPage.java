package dev.hyperion.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.resources.Identifier;

final class GlyphPage extends FontTexture {
    final Identifier id;
    final GpuTextureView view;
    GlyphPage(Identifier id){
        super(id::toString,GlyphRenderTypes.createForColorTexture(id),true);
        this.id=id;
        var manager=Minecraft.getInstance().getTextureManager();
        sampler=com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(
            com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
        manager.register(id,this);
        view=getTextureView();
        var target=getTexture();
        // Keep the gaps between bilinearly sampled glyphs transparent white.
        try(var clear=new NativeImage(target.getWidth(0),target.getHeight(0),true)){
            clear.fillRect(0,0,clear.getWidth(),clear.getHeight(),0x00ffffff);
            ClientTexture.write(target,clear,0,0);
        }
    }
    void release(){Minecraft.getInstance().getTextureManager().release(id);}
}
