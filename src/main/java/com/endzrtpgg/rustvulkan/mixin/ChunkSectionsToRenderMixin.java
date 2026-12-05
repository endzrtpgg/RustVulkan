package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.ChunkMeshBridge;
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
            ChunkMeshBridge.renderVisibleSections();
        }
    }
}
