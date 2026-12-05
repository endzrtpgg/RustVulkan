package com.endzrtpgg.rustvulkan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RustVulkanSettingsScreen extends Screen {
    private final Screen parent;
    private String nativeStatus = "Noch nicht geprüft";
    private Button renderDistanceButton;
    private Button entityDistanceButton;
    private Button targetFpsButton;
    private Button vsyncButton;

    public RustVulkanSettingsScreen(Screen parent) {
        super(Component.literal("Rust Renderer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        renderDistanceButton = this.addRenderableWidget(Button.builder(renderDistanceLabel(),
            button -> { RustVulkanConfig.stepRenderDistance(); refreshLabels(); })
            .bounds(center - 110, 75, 220, 20).build());
        entityDistanceButton = this.addRenderableWidget(Button.builder(entityDistanceLabel(),
            button -> { RustVulkanConfig.stepEntityDistance(); refreshLabels(); })
            .bounds(center - 110, 100, 220, 20).build());
        targetFpsButton = this.addRenderableWidget(Button.builder(targetFpsLabel(),
            button -> { RustVulkanConfig.stepTargetFps(); refreshLabels(); })
            .bounds(center - 110, 125, 220, 20).build());
        vsyncButton = this.addRenderableWidget(Button.builder(vsyncLabel(),
            button -> { RustVulkanConfig.toggleVsync(); refreshLabels(); })
            .bounds(center - 110, 150, 220, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Rust / JNI-Test ausführen"), button -> checkNativeCore())
            .bounds(center - 110, 185, 220, 20).build());
        this.addRenderableWidget(Button.builder(autoCheckLabel(), button -> {
            RustVulkanConfig.setCheckNativeCoreOnOpen(!RustVulkanConfig.checkNativeCoreOnOpen());
            button.setMessage(autoCheckLabel());
        }).bounds(center - 110, 210, 220, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), button ->
                Minecraft.getInstance().setScreen(this.parent))
            .bounds(center - 60, this.height - 30, 120, 20).build());

        if (RustVulkanConfig.checkNativeCoreOnOpen()) checkNativeCore();
    }

    private Component renderDistanceLabel() {
        return Component.literal("Render-Distanz: " + RustVulkanConfig.renderDistance() + " Chunks");
    }
    private Component entityDistanceLabel() {
        return Component.literal("Entity-Distanz: " + RustVulkanConfig.entityDistancePercent() + " %");
    }
    private Component targetFpsLabel() {
        return Component.literal("FPS-Limit: " + RustVulkanConfig.targetFps());
    }
    private Component vsyncLabel() {
        return Component.literal("VSync: " + (RustVulkanConfig.vsync() ? "AN" : "AUS"));
    }
    private Component autoCheckLabel() {
        return Component.literal("Native Prüfung beim Öffnen: "
            + (RustVulkanConfig.checkNativeCoreOnOpen() ? "AN" : "AUS"));
    }

    private void refreshLabels() {
        renderDistanceButton.setMessage(renderDistanceLabel());
        entityDistanceButton.setMessage(entityDistanceLabel());
        targetFpsButton.setMessage(targetFpsLabel());
        vsyncButton.setMessage(vsyncLabel());
    }

    private void checkNativeCore() {
        try {
            if (NativeBridge.isAvailable()) {
                long frameCount = NativeBridge.beginFrame();
                nativeStatus = NativeBridge.probe() + " | "
                    + RustVulkanConfig.verifyNativeSettings()
                    + " | JNI-Aufrufe: " + frameCount + " (kein GPU-Frame)";
            } else {
                nativeStatus = "Native Rust-Bibliothek nicht geladen";
            }
        } catch (LinkageError | RuntimeException error) {
            nativeStatus = "Native Prüfung fehlgeschlagen: " + error.getClass().getSimpleName();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 35, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
            Component.literal("Grafik-Backend: Minecraft / OpenGL ES nicht angebunden"),
            this.width / 2, 245, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Rust-Core: " + nativeStatus), this.width / 2, 263, 0xE0E0E0);
    }
}
