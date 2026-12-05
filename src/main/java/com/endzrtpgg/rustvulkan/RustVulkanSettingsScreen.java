package com.endzrtpgg.rustvulkan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RustVulkanSettingsScreen extends Screen {
    private final Screen parent;

    public RustVulkanSettingsScreen(Screen parent) {
        super(Component.literal("Rust Renderer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), button ->
                Minecraft.getInstance().setScreen(this.parent))
            .bounds(this.width / 2 - 60, this.height - 30, 120, 20)
            .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(this.font, this.title, this.width / 2, 35, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
            Component.literal("Renderer: Minecraft-Standard (OpenGL)"), this.width / 2, 75, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Rust-Rendering: noch nicht integriert"), this.width / 2, 98, 0xFFCC55);
        graphics.drawCenteredString(this.font,
            Component.literal(NativeBridge.isAvailable()
                ? "Rust-Core: geladen"
                : "Rust-Core: nicht geladen"), this.width / 2, 128, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Diese Version enthält noch keinen eigenen Grafik-Backend."), this.width / 2, 158, 0xA0A0A0);
    }
}
