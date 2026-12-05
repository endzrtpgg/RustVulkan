package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.ChunkMeshBridge;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"), require = 0)
    private void rustvulkan$captureProjection(GraphicsResourceAllocator allocator,
                                               DeltaTracker deltaTracker,
                                               boolean renderOutline,
                                               Camera camera,
                                               Matrix4f modelViewMatrix,
                                               Matrix4f projectionMatrix,
                                               Matrix4f projectionMatrixForCulling,
                                               GpuBufferSlice terrainFog,
                                               Vector4f fogColor,
                                               boolean shouldRenderSky,
                                               CallbackInfo ci) {
        ChunkMeshBridge.setProjection(projectionMatrix);
    }

    @Inject(method = "prepareChunkRenders", at = @At("TAIL"), require = 0)
    private void rustvulkan$rememberChunkView(Matrix4fc modelViewMatrix,
                                               double cameraX, double cameraY, double cameraZ,
                                               CallbackInfo ci) {
        ChunkMeshBridge.setView(modelViewMatrix, cameraX, cameraY, cameraZ);
    }
}
