package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.ChunkMeshBridge;
import com.endzrtpgg.rustvulkan.NativeBridge;
import com.mojang.blaze3d.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import com.mojang.blaze3d.textures.GpuSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsToRenderMixin {
    @Inject(method = "renderGroup", at = @At("TAIL"), require = 0)
    private void rustvulkan$drawRustMeshes(ChunkSectionLayerGroup group,
                                           GpuSampler sampler,
                                           CallbackInfo ci) {
        if (group == ChunkSectionLayerGroup.OPAQUE) {
            try {
                Minecraft minecraft = Minecraft.getInstance();
                int atlas = ((GlTexture) minecraft.getTextureManager()
                    .getTexture(TextureAtlas.LOCATION_BLOCKS).getTexture()).glId();
                int lightmap = ((GlTexture) minecraft.gameRenderer.lightTexture()
                    .getTextureView().texture()).glId();
                NativeBridge.setTextureIds(atlas, lightmap);
            } catch (LinkageError | RuntimeException ignored) {
                // The native renderer waits until the GL backend exposes both textures.
            }
            ChunkMeshBridge.renderVisibleSections();
        }
    }
}
