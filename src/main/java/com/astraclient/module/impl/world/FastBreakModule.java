package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

public final class FastBreakModule extends Module {

    // LB core: force-complete threshold
    private final NumberSetting breakDamage = setting(new NumberSetting("Break Damage", 0.8, 0.1, 1.0, 0.05, "Damage threshold to force complete break"));
    private final BoolSetting onlyTool = setting(new BoolSetting("Only Tool", false, "Only speeds up with proper tool"));

    // Enhanced speed options
    private final NumberSetting speedMultiplier = setting(new NumberSetting("Speed", 1.0, 1.0, 5.0, 0.25, "Mining speed multiplier"));
    private final BoolSetting noCooldown = setting(new BoolSetting("No Cooldown", true, "Removes delay between break ticks"));
    private final BoolSetting instant = setting(new BoolSetting("Instant", false, "Instantly completes block breaking"));

    public FastBreakModule() {
        super("FastBreak", "Breaks blocks faster.", Category.WORLD);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null || client.world == null) return;

        var interaction = client.interactionManager;

        // LB core: remove delay between break ticks and cooldown between blocks
        if (noCooldown.get()) {
            interaction.blockBreakingCooldown = 0;
        }

        // Only work with appropriate tools
        if (onlyTool.get() && interaction.currentBreakingPos != null) {
            var state = client.world.getBlockState(interaction.currentBreakingPos);
            if (!client.player.getMainHandStack().isSuitableFor(state)) {
                return;
            }
        }

        float progress = interaction.currentBreakingProgress;

        // Instant: always force to 1.0 once started
        if (instant.get()) {
            if (progress > 0) {
                interaction.currentBreakingProgress = 1.0f;
            }
            return;
        }

        // Speed multiplier: accelerate progress each tick
        if (speedMultiplier.get() > 1.0 && progress > 0) {
            float newProgress = progress * speedMultiplier.get().floatValue();
            interaction.currentBreakingProgress = Math.min(newProgress, 1.0f);
        }

        // LB core: force complete when past threshold
        if (progress > breakDamage.get()) {
            interaction.currentBreakingProgress = 1.0f;
        }
    }
}
