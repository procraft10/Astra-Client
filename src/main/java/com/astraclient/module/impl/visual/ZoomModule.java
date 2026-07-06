package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

public final class ZoomModule extends Module {
    private static ZoomModule instance;

    private final IntSetting zoomFactor = setting(new IntSetting("Zoom Factor", 4, 2, 20, "Zoom magnification level"));
    private final NumberSetting smoothness = setting(new NumberSetting("Smoothness", 0.5, 0.1, 1.0, 0.1, "Zoom transition smoothness"));
    private final BoolSetting scrollZoom = setting(new BoolSetting("Scroll Zoom", true, "Use scroll wheel to adjust zoom level"));

    private double currentZoom = 1.0;
    private double targetZoom = 1.0;
    private long lastUpdate;
    private int scrollZoomLevel;
    private boolean scrollInitialized;

    public ZoomModule() {
        super("Zoom", "Zooms the camera in.", Category.VISUAL);
        instance = this;
        setKeybindHold(true);
    }

    public static ZoomModule getInstance() { return instance; }

    public boolean shouldHandleScroll() {
        return enabled() && scrollZoom.get();
    }

    public void onScroll(double vertical) {
        if (keybind().isSet() && keybind().isPressed()) {
            if (!scrollInitialized) {
                scrollZoomLevel = zoomFactor.get();
                scrollInitialized = true;
            }
            int delta = vertical > 0 ? 1 : -1;
            scrollZoomLevel = Math.max(zoomFactor.min(), Math.min(zoomFactor.max(), scrollZoomLevel + delta));
            zoomFactor.set(scrollZoomLevel);
        }
    }

    @Override
    public void onEnable(MinecraftClient client) {
        targetZoom = 1.0;
        currentZoom = 1.0;
        scrollInitialized = false;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        targetZoom = 1.0;
        currentZoom = 1.0;
        scrollInitialized = false;
    }

    public float getZoomFactor(float tickDelta) {
        if (!enabled()) return 1.0f;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return 1.0f;

        targetZoom = keybind().isSet() && keybind().isPressed() ? zoomFactor.get() : 1.0;

        long now = System.currentTimeMillis();
        if (lastUpdate == 0) lastUpdate = now;
        float dt = (now - lastUpdate) / 1000.0f;
        lastUpdate = now;

        if (dt > 0.05f) dt = 0.05f;
        float factor = (float) (1.0 - Math.pow(1.0 - smoothness.get(), dt * 60.0));
        currentZoom += (targetZoom - currentZoom) * factor;

        if (Math.abs(currentZoom - targetZoom) < 0.01) {
            currentZoom = targetZoom;
        }

        return (float) currentZoom;
    }
}
