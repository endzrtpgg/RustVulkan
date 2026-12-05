package com.endzrtpgg.rustvulkan;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class RustVulkanConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("rustvulkan.properties");
    private static boolean checkNativeCoreOnOpen = true;

    private RustVulkanConfig() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(FILE)) {
            properties.load(reader);
            checkNativeCoreOnOpen = Boolean.parseBoolean(
                properties.getProperty("checkNativeCoreOnOpen", "true"));
        } catch (IOException exception) {
            RustVulkanClient.LOGGER.warn("Could not read RustVulkan config", exception);
        }
    }

    public static boolean checkNativeCoreOnOpen() {
        return checkNativeCoreOnOpen;
    }

    public static void setCheckNativeCoreOnOpen(boolean enabled) {
        checkNativeCoreOnOpen = enabled;
        save();
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("checkNativeCoreOnOpen", Boolean.toString(checkNativeCoreOnOpen));
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                properties.store(writer, "Rust renderer prototype settings");
            }
        } catch (IOException exception) {
            RustVulkanClient.LOGGER.warn("Could not save RustVulkan config", exception);
        }
    }
}
