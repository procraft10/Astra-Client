package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;

public final class FastMineModule extends Module {
    private final NumberSetting multiplier = setting(new NumberSetting("Multiplier", 1.5, 1.0, 5.0, 0.1, "Multiplier for block breaking speed"));

    private static FastMineModule instance;

    public FastMineModule() {
        super("FastMine", "Multiplies your block breaking speed.", Category.PLAYER);
        instance = this;
    }

    public static FastMineModule getInstance() {
        return instance;
    }

    public double getMultiplier() {
        return multiplier.get();
    }
}
