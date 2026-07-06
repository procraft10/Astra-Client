package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.class_243;
import net.minecraft.class_310;

public final class SpeedModule extends Module {
    public enum Mode { GROUND, AIR, BUNNYHOP }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.GROUND, Mode.class));
    private final NumberSetting multiplier = setting(new NumberSetting("Multiplier", 1.25, 1.0, 3.0, 0.05));

    public SpeedModule() {
        super("Speed", "Applies client-side movement speed modes.", Category.MOVEMENT);
    }

    @Override
    public void tick(class_310 client) {
        if (client.field_1724 == null || !client.field_1724.method_24828() && mode.get() == Mode.GROUND) {
            return;
        }
        class_243 v = client.field_1724.method_18798();
        double factor = multiplier.get();
        if (mode.get() == Mode.BUNNYHOP && client.field_1724.method_24828()) {
            client.field_1724.method_6043();
        }
        client.field_1724.method_18800(v.field_1352 * factor, v.field_1351, v.field_1350 * factor);
    }
}
