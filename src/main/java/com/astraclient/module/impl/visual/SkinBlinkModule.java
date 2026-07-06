package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import java.util.concurrent.ThreadLocalRandom;

public final class SkinBlinkModule extends Module {

    private final BoolSetting cape = setting(new BoolSetting("Cape", true, "Blink cape layer"));
    private final BoolSetting hat = setting(new BoolSetting("Jacket", true, "Blink jacket layer"));
    private final BoolSetting jacket = setting(new BoolSetting("Left Sleeve", true, "Blink left sleeve layer"));
    private final BoolSetting leftSleeve = setting(new BoolSetting("Right Sleeve", true, "Blink right sleeve layer"));
    private final BoolSetting rightSleeve = setting(new BoolSetting("Left Pants", true, "Blink left pants layer"));
    private final BoolSetting leftPants = setting(new BoolSetting("Right Pants", true, "Blink right pants layer"));
    private final BoolSetting rightPants = setting(new BoolSetting("Hat", true, "Blink hat layer"));

    private final ModeSetting phase = setting(new ModeSetting("Phase", "Show First",
        new String[]{"Show First", "Hide First"}, "Which state comes first in the blink cycle"));

    private final IntSetting minInterval = setting(new IntSetting("Min Interval", 2, 1, 80, "Minimum ticks between toggles"));
    private final IntSetting maxInterval = setting(new IntSetting("Max Interval", 5, 1, 80, "Maximum ticks between toggles"));

    private int currentDelay;
    private int tickCounter;
    private boolean partsHidden;

    private static SkinBlinkModule instance;

    public SkinBlinkModule() {
        super("SkinBlink", "Toggles skin layers on and off periodically.", Category.VISUAL);
        instance = this;
    }

    public static SkinBlinkModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        tickCounter = 0;
        currentDelay = randomDelay();
        partsHidden = "Hide First".equals(phase.get());
        sendSkinPacket(client);
    }

    @Override
    public void onDisable(MinecraftClient client) {
        partsHidden = false;
        sendSkinPacket(client);
    }

    @Override
    public void tick(MinecraftClient client) {
        tickCounter++;
        if (tickCounter < currentDelay) return;
        tickCounter = 0;
        currentDelay = randomDelay();
        partsHidden = !partsHidden;
        sendSkinPacket(client);
    }

    private int randomDelay() {
        int min = minInterval.get();
        int max = maxInterval.get();
        if (max <= min) return min;
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private void sendSkinPacket(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || player.networkHandler == null) return;

        int bitmask = 0;
        if (!(partsHidden && cape.get())) bitmask |= 0x01;
        if (!(partsHidden && hat.get())) bitmask |= 0x02;
        if (!(partsHidden && jacket.get())) bitmask |= 0x04;
        if (!(partsHidden && leftSleeve.get())) bitmask |= 0x08;
        if (!(partsHidden && rightSleeve.get())) bitmask |= 0x10;
        if (!(partsHidden && leftPants.get())) bitmask |= 0x20;
        if (!(partsHidden && rightPants.get())) bitmask |= 0x40;

        var options = client.options;
        SyncedClientOptions synced = new SyncedClientOptions(
            options.language,
            options.getViewDistance().getValue(),
            options.getChatVisibility().getValue(),
            options.getChatColors().getValue(),
            bitmask,
            options.getMainArm().getValue(),
            false,
            options.getAllowServerListing().getValue(),
            client.options.getParticles().getValue()
        );
        player.networkHandler.syncOptions(synced);
    }
}
