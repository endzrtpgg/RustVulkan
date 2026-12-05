package com.endzrtpgg.rustvulkan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RustVulkanSettingsScreen extends Screen {
    private final Screen parent;
    private String nativeStatus = "Noch nicht geprüft";

    public RustVulkanSettingsScreen(Screen parent) {
        super(Component.literal("Rust Renderer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        this.addRenderableWidget(Button.builder(Component.literal("Rust-Core jetzt prüfen"), button -> checkNativeCore())
            .bounds(center - 110, 150, 220, 20)
            .build());
        this.addRenderableWidget(Button.builder(autoCheckLabel(), button -> {
            RustVulkanConfig.setCheckNativeCoreOnOpen(!RustVulkanConfig.checkNativeCoreOnOpen());
            button.setMessage(autoCheckLabel());
        }).bounds(center - 110, 178, 220, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), button ->
                Minecraft.getInstance().setScreen(this.parent))
            .bounds(center - 60, this.height - 30, 120, 20)
            .build());

        if (RustVulkanConfig.checkNativeCoreOnOpen()) {
            checkNativeCore();
        }
    }

    private Component autoCheckLabel() {
        return Component.literal("Native Prüfung beim Öffnen: "
            + (RustVulkanConfig.checkNativeCoreOnOpen() ? "AN" : "AUS"));
    }

    private void checkNativeCore() {
        try {
            if (NativeBridge.isAvailable()) {
                nativeStatus = NativeBridge.probe();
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
            Component.literal("Grafik-Backend: Minecraft / OpenGL"), this.width / 2, 70, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Rust-Rendering: noch nicht in Minecrafts Renderpfad eingebunden"),
            this.width / 2, 92, 0xFFCC55);
        graphics.drawCenteredString(this.font,
            Component.literal("Rust-Core: " + nativeStatus), this.width / 2, 120, 0xE0E0E0);
    }
}
