package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;

public final class CancelInteractModule extends Module {
    private final BoolSetting pearl = setting(new BoolSetting("Pearl", true, "Cancels pearl throws when a target is nearby"));

    private static CancelInteractModule instance;

    public CancelInteractModule() {
        super("CancelInteract", "Blocks right-click interactions.", Category.COMBAT);
        instance = this;
    }

    public static CancelInteractModule getInstance() {
        return instance;
    }

    public boolean shouldCancel(boolean holdingPearl, boolean hasTarget) {
        if (!enabled()) return false;
        if (pearl.get()) return holdingPearl && hasTarget;
        return true;
    }
}
