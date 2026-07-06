package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.screen.ScreenHandler;

public final class LagRangeModule extends Module {
    private final IntSetting extraPingDelay = setting(new IntSetting("Extra Ping Delay", 200, 100, 1000, 10,
        "Simulated extra latency in milliseconds"));
    private final BoolSetting jitter = setting(new BoolSetting("Jitter", true,
        "Adds ±15ms random fluctuation to simulate natural noise"));
    private final BoolSetting combatDisengage = setting(new BoolSetting("Combat Disengage", true,
        "Flushes buffer instantly on damage or container open"));

    private static LagRangeModule instance;
    private float lastHealth;

    public LagRangeModule() {
        super("LagRange", "Delays outbound movement and interact packets to simulate higher ping in-game. Only affects Minecraft traffic.", Category.COMBAT);
        instance = this;
    }

    public static LagRangeModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        LagRangeHandler handler = LagRangeHandler.getInstance();
        handler.setTargetDelay(extraPingDelay.get());
        handler.setJitterEnabled(jitter.get());
        handler.setCombatDisengage(combatDisengage.get());
        handler.setActive(true);
        lastHealth = client.player != null ? client.player.getHealth() : 20f;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        LagRangeHandler handler = LagRangeHandler.getInstance();
        handler.setActive(false);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;

        LagRangeHandler handler = LagRangeHandler.getInstance();
        handler.setTargetDelay(extraPingDelay.get());
        handler.setJitterEnabled(jitter.get());
        handler.setCombatDisengage(combatDisengage.get());

        if (handler.isFlushing()) {
            handler.tick();
            return;
        }

        if (!handler.isActive()) return;

        handler.tick();

        handleDisengage(client, handler);
    }

    private void handleDisengage(MinecraftClient client, LagRangeHandler handler) {
        if (!combatDisengage.get()) return;

        float health = client.player.getHealth();
        if (health < lastHealth) {
            handler.disengage();
            lastHealth = health;
            return;
        }
        lastHealth = health;

        if (client.currentScreen != null && client.player.currentScreenHandler != null) {
            ScreenHandler sh = client.player.currentScreenHandler;
            if (sh.slots.size() > 36) {
                handler.disengage();
            }
        }
    }
}
