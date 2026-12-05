package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.NativeBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(targets = "net.minecraft.client.renderer.GameRenderer")
public abstract class GameRendererMixin {
    private static final AtomicBoolean RUSTVULKAN$PROBED = new AtomicBoolean(false);
    private static volatile String rustvulkan$glesStatus = "GLES-Kontext noch nicht geprüft";

    /**
     * GameRenderer.render runs on Minecraft's render thread with its GL context
     * current. Probe only once; this does not issue draw calls or replace rendering.
     */
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void rustvulkan$probeCurrentGlesContext(CallbackInfo ci) {
        if (!RUSTVULKAN$PROBED.compareAndSet(false, true)) return;
        try {
            if (NativeBridge.isAvailable()) {
                rustvulkan$glesStatus = NativeBridge.glesInfo();
            } else {
                rustvulkan$glesStatus = "Native Rust-Bibliothek nicht geladen";
            }
        } catch (LinkageError | RuntimeException error) {
            rustvulkan$glesStatus = "GLES-Abfrage fehlgeschlagen: "
                + error.getClass().getSimpleName();
        }
    }

    public static String rustvulkan$getGlesStatus() {
        return rustvulkan$glesStatus;
    }
}
