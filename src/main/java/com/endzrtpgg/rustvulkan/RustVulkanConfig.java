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
    private static int renderDistance = 8;
    private static int entityDistancePercent = 100;
    private static int targetFps = 60;
    private static boolean vsync = true;

    private RustVulkanConfig() {}

    public static void load() {
        if (Files.exists(FILE)) {
            Properties properties = new Properties();
            try (Reader reader = Files.newBufferedReader(FILE)) {
                properties.load(reader);
                checkNativeCoreOnOpen = Boolean.parseBoolean(properties.getProperty("checkNativeCoreOnOpen", "true"));
                renderDistance = clamp(parseInt(properties, "renderDistance", 8), 2, 32);
                entityDistancePercent = clamp(parseInt(properties, "entityDistancePercent", 100), 50, 500);
                targetFps = clamp(parseInt(properties, "targetFps", 60), 30, 500);
                vsync = Boolean.parseBoolean(properties.getProperty("vsync", "true"));
            } catch (IOException exception) {
                RustVulkanClient.LOGGER.warn("Could not read RustVulkan config", exception);
            }
        }
        applyToNative();
        save();
    }

    private static int parseInt(Properties properties, String key, int fallback) {
        try { return Integer.parseInt(properties.getProperty(key, Integer.toString(fallback))); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }

    public static boolean checkNativeCoreOnOpen() { return checkNativeCoreOnOpen; }
    public static int renderDistance() { return renderDistance; }
    public static int entityDistancePercent() { return entityDistancePercent; }
    public static int targetFps() { return targetFps; }
    public static boolean vsync() { return vsync; }

    public static void stepRenderDistance() {
        renderDistance = renderDistance >= 32 ? 2 : Math.min(32, renderDistance + 2);
        changed();
    }

    public static void stepEntityDistance() {
        entityDistancePercent = entityDistancePercent >= 500 ? 50 : Math.min(500, entityDistancePercent + 50);
        changed();
    }

    public static void stepTargetFps() {
        targetFps = targetFps >= 500 ? 30 : Math.min(500, targetFps + 30);
        changed();
    }

    public static void toggleVsync() { vsync = !vsync; changed(); }

    public static void setCheckNativeCoreOnOpen(boolean enabled) {
        checkNativeCoreOnOpen = enabled;
        save();
    }

    private static void changed() { applyToNative(); save(); }

    public static void applyToNative() {
        if (!NativeBridge.isAvailable()) return;
        try {
            NativeBridge.setRenderDistance(renderDistance);
            NativeBridge.setEntityDistancePercent(entityDistancePercent);
            NativeBridge.setTargetFps(targetFps);
            NativeBridge.setVsync(vsync);
        } catch (LinkageError | RuntimeException error) {
            RustVulkanClient.LOGGER.warn("Could not apply settings to native Rust core", error);
        }
    }

    public static String verifyNativeSettings() {
        if (!NativeBridge.isAvailable()) return "Native Rust-Bibliothek nicht geladen";
        try {
            boolean matches = NativeBridge.renderDistance() == renderDistance
                && NativeBridge.entityDistancePercent() == entityDistancePercent
                && NativeBridge.targetFps() == targetFps
                && NativeBridge.vsync() == vsync;
            return matches ? "JNI-Einstellungen stimmen mit Java überein"
                : "JNI-Abgleich fehlgeschlagen: Werte weichen ab";
        } catch (LinkageError | RuntimeException error) {
            return "JNI-Abgleich fehlgeschlagen: " + error.getClass().getSimpleName();
        }
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("checkNativeCoreOnOpen", Boolean.toString(checkNativeCoreOnOpen));
        properties.setProperty("renderDistance", Integer.toString(renderDistance));
        properties.setProperty("entityDistancePercent", Integer.toString(entityDistancePercent));
        properties.setProperty("targetFps", Integer.toString(targetFps));
        properties.setProperty("vsync", Boolean.toString(vsync));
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
