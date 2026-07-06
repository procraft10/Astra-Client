package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.ModeSetting;

public final class ClientSpooferModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Vanilla", new String[]{"Vanilla", "Fabric Vanilla"}, "Spoofed client brand identity"));

    private static ClientSpooferModule instance;

    public ClientSpooferModule() {
        super("ClientSpoofer", "Spoofs the client brand sent to servers — prevents servers from detecting modded environments.", Category.MISC);
        instance = this;
    }

    public static ClientSpooferModule getInstance() { return instance; }

    public String getSpoofedBrand() {
        return switch (mode.get()) {
            case "Fabric Vanilla" -> "fabric";
            default -> "vanilla";
        };
    }

    public boolean shouldSpoof() { return enabled(); }
}
