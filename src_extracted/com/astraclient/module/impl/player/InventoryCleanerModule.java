package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;

public final class InventoryCleanerModule extends Module {
    private final BoolSetting autoSort = setting(new BoolSetting("Auto sort", true));
    private final BoolSetting throwJunk = setting(new BoolSetting("Throw junk", false));
    private final NumberSetting delay = setting(new NumberSetting("Delay ticks", 6.0, 0.0, 40.0, 1.0));
    private final TextSetting whitelist = setting(new TextSetting("Whitelist", "diamond_sword,bow,ender_pearl,golden_apple,totem_of_undying"));
    private final TextSetting blacklist = setting(new TextSetting("Blacklist", "rotten_flesh,poisonous_potato"));

    public InventoryCleanerModule() {
        super("InventoryCleaner", "Inventory sorting and junk-filter settings.", Category.PLAYER);
    }
}
