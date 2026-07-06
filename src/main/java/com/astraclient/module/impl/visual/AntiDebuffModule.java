package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffects;

public final class AntiDebuffModule extends Module {
    private final BoolSetting blindness = setting(new BoolSetting("Blindness", true, "Remove blindness effect"));
    private final BoolSetting darkness = setting(new BoolSetting("Darkness", true, "Remove darkness effect"));
    private final BoolSetting nausea = setting(new BoolSetting("Nausea", false, "Remove nausea effect"));
    private final BoolSetting miningFatigue = setting(new BoolSetting("Mining Fatigue", false, "Remove mining fatigue effect"));
    private final BoolSetting slowness = setting(new BoolSetting("Slowness", false, "Remove slowness effect"));
    private final BoolSetting weakness = setting(new BoolSetting("Weakness", false, "Remove weakness effect"));

    private static AntiDebuffModule instance;

    public AntiDebuffModule() {
        super("AntiDebuff", "Removes negative status effects and overlays.", Category.VISUAL);
        instance = this;
    }

    public static AntiDebuffModule getInstance() { return instance; }

    public static boolean isEnabled() { return instance != null && instance.enabled(); }

    @Override
    public void onEnable(MinecraftClient client) {}

    @Override
    public void onDisable(MinecraftClient client) {}

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        if (blindness.get() && client.player.hasStatusEffect(StatusEffects.BLINDNESS)) {
            client.player.removeStatusEffect(StatusEffects.BLINDNESS);
        }
        if (darkness.get() && client.player.hasStatusEffect(StatusEffects.DARKNESS)) {
            client.player.removeStatusEffect(StatusEffects.DARKNESS);
        }
        if (nausea.get() && client.player.hasStatusEffect(StatusEffects.NAUSEA)) {
            client.player.removeStatusEffect(StatusEffects.NAUSEA);
        }
        if (miningFatigue.get() && client.player.hasStatusEffect(StatusEffects.MINING_FATIGUE)) {
            client.player.removeStatusEffect(StatusEffects.MINING_FATIGUE);
        }
        if (slowness.get() && client.player.hasStatusEffect(StatusEffects.SLOWNESS)) {
            client.player.removeStatusEffect(StatusEffects.SLOWNESS);
        }
        if (weakness.get() && client.player.hasStatusEffect(StatusEffects.WEAKNESS)) {
            client.player.removeStatusEffect(StatusEffects.WEAKNESS);
        }
    }
}
