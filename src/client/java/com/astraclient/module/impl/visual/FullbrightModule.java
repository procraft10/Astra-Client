package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

public final class FullbrightModule extends Module {
    public enum Mode { GAMMA, SOFT, MAX }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.GAMMA, Mode.class));
    private final NumberSetting intensity = setting(new NumberSetting("Intensity", 12.0, 1.0, 20.0, 1.0));
    private double previousGamma = 1.0;

    public FullbrightModule() {
        super("Fullbright", "Gamma override with multiple intensity modes.", Category.VISUAL);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.options != null) {
            previousGamma = client.options.getGamma().getValue();
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.options == null) return;

        switch (mode.get()) {
            case MAX -> {
                client.options.getGamma().setValue(16.0);
                if (client.player != null) {
                    StatusEffectInstance current = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
                    if (current == null || current.getDuration() < 420) {
                        client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
                    }
                }
            }
            case SOFT -> client.options.getGamma().setValue(Math.min(4.0, intensity.get()));
            case GAMMA -> client.options.getGamma().setValue(intensity.get());
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (client.options != null) {
            client.options.getGamma().setValue(previousGamma);
        }
        if (client.player != null) {
            client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }
}
