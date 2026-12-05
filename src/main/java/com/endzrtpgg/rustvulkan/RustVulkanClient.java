package com.endzrtpgg.rustvulkan;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RustVulkanClient implements ClientModInitializer {
    public static final String MOD_ID = "rustvulkan";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("Rust renderer prototype loaded for Minecraft 1.21.11.");
        LOGGER.info("Native Rust library loading is temporarily disabled while the settings screen is stabilized.");
    }
}
