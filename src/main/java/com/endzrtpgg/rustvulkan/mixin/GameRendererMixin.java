package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.NativeBridge;
import com.endzrtpgg.rustvulkan.GlesDiagnostics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(targets = "net.minecraft.client.renderer.GameRenderer")
public abstract class GameRendererMixin {
    private static final AtomicBoolean RUSTVULKAN$PROBED = new AtomicBoolean(false);

    /**
     * GameRenderer.render runs on Minecraft's render thread with its GL context
     * current. Probe only once; this does not issue draw calls or replace rendering.
     */
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void rustvulkan$probeCurrentGlesContext(CallbackInfo ci) {
        if (!RUSTVULKAN$PROBED.compareAndSet(false, true)) return;
        try {
            if (NativeBridge.isAvailable()) {
                GlesDiagnostics.setStatus(NativeBridge.glesInfo());
            } else {
                GlesDiagnostics.setStatus("Native Rust-Bibliothek nicht geladen");
            }
        } catch (LinkageError | RuntimeException error) {
            GlesDiagnostics.setStatus("GLES-Abfrage fehlgeschlagen: "
                + error.getClass().getSimpleName());
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "render", at = @org.spongepowered.asm.mixin.injection.At("TAIL"), require = 0)
    private void rustvulkan$drawRustTriangle(CallbackInfo ci) {
        try {
            if (NativeBridge.isAvailable()) NativeBridge.drawDiagnosticTriangle();
        } catch (LinkageError | RuntimeException ignored) {
            // Rendering diagnostics must never crash Minecraft.
        }
    }

}
