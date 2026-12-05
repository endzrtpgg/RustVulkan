package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.ChunkMeshBridge;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(SectionRenderDispatcher.RenderSection.class)
public abstract class RenderSectionMixin {
    @Shadow public abstract BlockPos getRenderOrigin();

    @Inject(method = "upload", at = @At("HEAD"), require = 0)
    private void rustvulkan$captureCompiledSection(Map<ChunkSectionLayer, MeshData> meshes,
                                                    CompiledSectionMesh compiled,
                                                    CallbackInfo ci) {
        ChunkMeshBridge.capture(getRenderOrigin(), meshes);
    }

    @Inject(method = "reset", at = @At("HEAD"), require = 0)
    private void rustvulkan$removeReleasedSection(CallbackInfo ci) {
        ChunkMeshBridge.remove(getRenderOrigin());
    }
}
