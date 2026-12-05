package com.endzrtpgg.rustvulkan;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RustVulkanClient implements ClientModInitializer {
    public static final String MOD_ID = "rustvulkan";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        RustVulkanConfig.load();
        LOGGER.info("Rust renderer prototype loaded. Video settings are redirected to the Rust settings screen.");
        LOGGER.info("The Minecraft rendering backend is not replaced yet.");
    }
}
