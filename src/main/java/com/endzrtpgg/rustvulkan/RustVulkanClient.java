package com.endzrtpgg.rustvulkan;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RustVulkanClient implements ClientModInitializer {
    public static final String MOD_ID = "rustvulkan";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("RustVulkan prototype loaded for Minecraft 1.21.11.");

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof VideoSettingsScreen) {
                Screens.getButtons(screen).add(Button.builder(Component.literal("RustVulkan"), button ->
                        client.setScreen(new RustVulkanSettingsScreen(screen)))
                    .bounds(scaledWidth / 2 - 50, scaledHeight - 52, 100, 20)
                    .build());
            }
        });

        if (NativeBridge.isAvailable()) {
            LOGGER.info("Rust native bridge: {}", NativeBridge.probe());
            LOGGER.info("Rust Vulkan probe:\\n{}", NativeBridge.vulkanProbe());
        } else {
            LOGGER.info("Rust native library is not available in this launcher process.");
            LOGGER.info("Running in bootstrap-only mode; Vulkan has not been tested.");
        }
    }
}
