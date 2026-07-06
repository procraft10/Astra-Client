package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.class_310;

public final class FullbrightModule extends Module {
    public enum Mode { GAMMA, SOFT, MAX }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.GAMMA, Mode.class));
    private final NumberSetting intensity = setting(new NumberSetting("Intensity", 12.0, 1.0, 20.0, 1.0));
    private double previousGamma = 1.0;

    public FullbrightModule() {
        super("Fullbright", "Gamma override with multiple intensity modes.", Category.VISUAL);
    }

    @Override
    protected void onEnable(class_310 client) {
        previousGamma = client.field_1690.method_42473().method_41753();
    }

    @Override
    public void tick(class_310 client) {
        double value = switch (mode.get()) {
            case SOFT -> Math.min(4.0, intensity.get());
            case MAX -> 20.0;
            case GAMMA -> intensity.get();
        };
        client.field_1690.method_42473().method_41748(value);
    }

    @Override
    protected void onDisable(class_310 client) {
        client.field_1690.method_42473().method_41748(previousGamma);
    }
}
