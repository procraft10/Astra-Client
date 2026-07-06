package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

public final class FullbrightModule extends Module {
    private double previousGamma = 1.0;

    public FullbrightModule() {
        super("Fullbright", "Brightens up the world.", Category.VISUAL);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (client.player == null) return;
        previousGamma = client.options.getGamma().getValue();
        client.options.getGamma().setValue(1.0);
        client.player.addStatusEffect(new StatusEffectInstance(
            StatusEffects.NIGHT_VISION, 999999, 0, false, false, false));
    }

    @Override
    public void onDisable(MinecraftClient client) {
        if (client.player == null) return;
        client.options.getGamma().setValue(previousGamma);
        client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
    }
}
