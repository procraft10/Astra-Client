package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public final class AutoFishModule extends Module {

    private final NumberSetting minReaction = setting(new NumberSetting("Min Reaction", 150.0, 0.0, 1000.0, 10.0, "Min delay before reeling after bite (ms)"));
    private final NumberSetting maxReaction = setting(new NumberSetting("Max Reaction", 300.0, 0.0, 1000.0, 10.0, "Max delay before reeling after bite (ms)"));
    private final BoolSetting holdSneak = setting(new BoolSetting("Hold Sneak While Fishing", false, "Sneaks when fishing"));
    private final BoolSetting smartPathfinding = setting(new BoolSetting("Smart Pathfinding", false, "Pathfind to nearest water if not near one"));
    private final BoolSetting autoWiggle = setting(new BoolSetting("Auto Wiggle", false, "Random micro-movements to prevent AFK kick"));

    private static AutoFishModule instance;
    private boolean hadBobber;

    public AutoFishModule() {
        super("AutoFish", "Automatically catches and rethrows fish with humanized delays.", Category.PLAYER);
        instance = this;
    }

    public static AutoFishModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        AutoFishHandler handler = AutoFishHandler.getInstance();
        handler.setActive(true);
        handler.setReactionRange(minReaction.get().longValue(), maxReaction.get().longValue());
        handler.setHoldSneak(holdSneak.get());
        handler.setAutoWiggle(autoWiggle.get());
        handler.setSmartPathfinding(smartPathfinding.get());
        hadBobber = client.player != null && client.player.fishHook != null && client.player.fishHook.isAlive();

        if (hadBobber) {
            handler.onCastLine();
        } else {
            Hand hand = rodHand(client);
            if (hand != null) {
                client.interactionManager.interactItem(client.player, hand);
            }
        }
    }

    private Hand rodHand(MinecraftClient client) {
        Hand hand = client.player.getMainHandStack().isOf(Items.FISHING_ROD) ? Hand.MAIN_HAND : Hand.OFF_HAND;
        if (client.player.getStackInHand(hand).isOf(Items.FISHING_ROD)) {
            return hand;
        }
        return null;
    }

    @Override
    public void onDisable(MinecraftClient client) {
        AutoFishHandler handler = AutoFishHandler.getInstance();
        handler.setActive(false);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;

        AutoFishHandler handler = AutoFishHandler.getInstance();
        handler.setReactionRange(minReaction.get().longValue(), maxReaction.get().longValue());
        handler.setHoldSneak(holdSneak.get());
        handler.setAutoWiggle(autoWiggle.get());
        handler.setSmartPathfinding(smartPathfinding.get());

        boolean hasBobber = client.player.fishHook != null && client.player.fishHook.isAlive();
        if (hasBobber && !hadBobber) {
            handler.onCastLine();
        }
        hadBobber = hasBobber;

        handler.tick(client);
    }
}
