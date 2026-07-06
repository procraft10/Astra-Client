package com.astraclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class SilentInventoryScreen extends Screen {
    private static SilentInventoryScreen instance;

    private SilentInventoryScreen() {
        super(Text.empty());
    }

    public static SilentInventoryScreen getInstance() {
        if (instance == null) {
            instance = new SilentInventoryScreen();
            initFabricEvents();
        }
        return instance;
    }

    private static void initFabricEvents() {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null) return;
            instance.init(client, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        } catch (Exception ignored) {
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        return false;
    }

    @Override
    public boolean mouseReleased(Click click) {
        return false;
    }
}
