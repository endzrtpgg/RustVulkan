package com.endzrtpgg.rustvulkan;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RustVulkanClient implements ClientModInitializer {
    public static final String MOD_ID = "rustvulkan";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("RustVulkan prototype loaded for Minecraft 1.21.11.");

        if (NativeBridge.isAvailable()) {
            LOGGER.info("Rust native bridge: {}", NativeBridge.probe());
            LOGGER.info("Rust Vulkan probe:\n{}", NativeBridge.vulkanProbe());
        } else {
            LOGGER.info("Rust native library is not available in this launcher process.");
            LOGGER.info("Running in bootstrap-only mode; Vulkan has not been tested.");
        }
    }
}
