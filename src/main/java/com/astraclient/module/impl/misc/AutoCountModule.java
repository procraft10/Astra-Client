package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;

import java.text.NumberFormat;

public final class AutoCountModule extends Module {
    private final IntSetting delay = setting(new IntSetting("Delay", 3, 1, 100, "Seconds between each count"));
    private int currentCount;
    private int tickCounter;
    private boolean running;
    private boolean countDown;

    public AutoCountModule() {
        super("AutoCount", "Automatically counts up or down in chat with configurable delay.", Category.MISC);
    }

    public int getDelay() { return delay.get(); }

    public void setDelay(int seconds) { delay.set(seconds); }

    public boolean isRunning() { return running; }

    public boolean isCountDown() { return countDown; }

    public void start() {
        start(1, false);
    }

    public void start(int startValue, boolean countDown) {
        this.currentCount = startValue;
        this.countDown = countDown;
        this.tickCounter = 0;
        this.running = true;
    }

    public void stop() {
        running = false;
        currentCount = 0;
        tickCounter = 0;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        stop();
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!running || client.player == null || client.getNetworkHandler() == null) return;

        tickCounter++;
        if (tickCounter >= delay.get() * 20) {
            tickCounter = 0;
            String formatted = NumberFormat.getIntegerInstance().format(currentCount);
            client.player.networkHandler.sendChatMessage(formatted);
            if (countDown) {
                currentCount--;
            } else {
                currentCount++;
            }
        }
    }
}
