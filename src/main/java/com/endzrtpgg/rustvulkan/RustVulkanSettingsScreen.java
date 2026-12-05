package com.endzrtpgg.rustvulkan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RustVulkanSettingsScreen extends Screen {
    private final Screen parent;

    public RustVulkanSettingsScreen(Screen parent) {
        super(Component.literal("RustVulkan"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int buttonWidth = 120;
        this.addRenderableWidget(Button.builder(Component.literal("Zurück"), button ->
                Minecraft.getInstance().setScreen(this.parent))
            .bounds(this.width / 2 - buttonWidth / 2, this.height -  thirty(), buttonWidth, 20)
            .build());
    }

    private int thirty() {
        return 30;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(this.font, this.title, this.width / 2, 35, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
            Component.literal("Aktiver Renderer: OpenGL"), this.width / 2, 75, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Vulkan-Renderer: Noch nicht integriert"), this.width / 2, 95, 0xFFCC55);
        graphics.drawCenteredString(this.font,
            Component.literal(NativeBridge.isAvailable()
                ? "Rust-Bibliothek: geladen"
                : "Rust-Bibliothek: nicht geladen"), this.width / 2, 125, 0xE0E0E0);
        graphics.drawCenteredString(this.font,
            Component.literal("Diese Seite zeigt den aktuellen Entwicklungsstand."), this.width / 2, 155, 0xA0A0A0);
    }
}
