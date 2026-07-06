package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.List;

public final class AutoBlockModule extends Module {

    private static AutoBlockModule instance;

    private final ModeSetting mode = setting(new ModeSetting("Mode", "Basic",
        new String[]{"Off", "Vanilla", "Basic"},
        "Vanilla: auto-raises shield when enemy is in range. Basic: only lowers shield during attacks if you're already holding it up, then re-raises."));
    private final NumberSetting range = setting(new NumberSetting("Range", 5.0, 1.0, 10.0, 0.5,
        "Maximum distance for Vanilla mode auto-blocking"));

    private boolean wasBlocking;
    private int unblockTicks;

    public AutoBlockModule() {
        super("AutoBlock", "Manages shield blocking around attacks. Vanilla auto-raises; Basic only unblocks/reblocks on hit.", Category.COMBAT);
        instance = this;
    }

    public static AutoBlockModule getInstance() {
        return instance;
    }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;

        String m = mode.get();
        if ("Off".equals(m)) {
            releaseBlock(client);
            return;
        }

        boolean hasShield = player.getMainHandStack().isOf(Items.SHIELD)
            || player.getOffHandStack().isOf(Items.SHIELD);
        if (!hasShield) {
            releaseBlock(client);
            return;
        }

        if ("Vanilla".equals(m)) {
            tickVanilla(client, player);
            return;
        }

        // Basic: purely passive — never auto-raises.
        // If player is holding right-click and attack happens, onAttack() lowers shield
        // for a few ticks then Basic re-raises if player is still holding.
        tickBasic(client, player);
    }

    private void tickVanilla(MinecraftClient client, ClientPlayerEntity player) {
        LivingEntity target = findTarget(client);

        if (target == null || player.distanceTo(target) > range.get()) {
            releaseBlock(client);
            return;
        }

        if (unblockTicks > 0) {
            unblockTicks--;
            releaseBlock(client);
            return;
        }

        if (!wasBlocking && !player.isUsingItem()) {
            client.options.useKey.setPressed(true);
            wasBlocking = true;
        }
    }

    private void tickBasic(MinecraftClient client, ClientPlayerEntity player) {
        if (unblockTicks > 0) {
            unblockTicks--;
            if (wasBlocking) {
                client.options.useKey.setPressed(false);
                wasBlocking = false;
            }
            return;
        }

        // After cooldown, if player is still holding right-click, re-raise
        if (client.options.useKey.isPressed() && !wasBlocking && !player.isUsingItem()) {
            client.options.useKey.setPressed(true);
            wasBlocking = true;
        } else if (!client.options.useKey.isPressed() && wasBlocking) {
            client.options.useKey.setPressed(false);
            wasBlocking = false;
        }
    }

    public void onAttack() {
        if (wasBlocking) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;
            client.options.useKey.setPressed(false);
            wasBlocking = false;
            unblockTicks = 2;
        }
    }

    private void releaseBlock(MinecraftClient client) {
        if (wasBlocking) {
            client.options.useKey.setPressed(false);
            wasBlocking = false;
        }
    }

    private LivingEntity findTarget(MinecraftClient client) {
        World world = client.world;
        ClientPlayerEntity player = client.player;
        if (world == null || player == null) return null;

        double rangeVal = range.get();
        Box searchBox = player.getBoundingBox().expand(rangeVal);

        List<LivingEntity> entities = world.getEntitiesByClass(
            LivingEntity.class, searchBox,
            e -> e != player && e.isAlive() && e instanceof PlayerEntity
                && player.distanceTo(e) <= rangeVal
        );

        if (entities.isEmpty()) return null;

        return entities.stream().min(
            java.util.Comparator.comparingDouble(e -> e.distanceTo(player))
        ).orElse(null);
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        releaseBlock(client);
        unblockTicks = 0;
    }
}
