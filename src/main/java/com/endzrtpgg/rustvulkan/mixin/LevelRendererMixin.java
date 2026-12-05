package com.endzrtpgg.rustvulkan.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "prepareChunkRenders", at = @At("TAIL"), require = 0)
    private void rustvulkan$rememberChunkView(Matrix4fc modelViewMatrix,
                                               double cameraX, double cameraY, double cameraZ,
                                               CallbackInfo ci) {
        com.endzrtpgg.rustvulkan.ChunkMeshBridge.setView(
            modelViewMatrix, RenderSystem.getProjectionMatrix(), cameraX, cameraY, cameraZ);
    }
}
