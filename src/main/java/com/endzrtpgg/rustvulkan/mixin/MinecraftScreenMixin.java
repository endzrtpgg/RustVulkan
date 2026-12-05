package com.endzrtpgg.rustvulkan.mixin;

import com.endzrtpgg.rustvulkan.RustVulkanSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void rustvulkan$replaceVideoSettings(Screen requestedScreen, CallbackInfo ci) {
        if (requestedScreen instanceof VideoSettingsScreen) {
            Minecraft minecraft = (Minecraft) (Object) this;
            Screen parent = minecraft.screen;
            ci.cancel();
            minecraft.setScreen(new RustVulkanSettingsScreen(parent));
        }
    }
}
