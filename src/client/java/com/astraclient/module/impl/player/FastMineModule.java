package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;

public final class FastMineModule extends Module {
    private final NumberSetting multiplier = setting(new NumberSetting("Multiplier", 1.5, 1.0, 5.0, 0.1));
    private final NumberSetting delay = setting(new NumberSetting("Delay ticks", 2.0, 0.0, 20.0, 1.0));

    public FastMineModule() {
        super("FastMine", "Mining speed multiplier and delay settings.", Category.PLAYER);
    }
}
