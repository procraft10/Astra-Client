package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.rotation.RotationMode;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2680;
import net.minecraft.class_310;

public final class NukerModule extends Module {
    private final NumberSetting radius = setting(new NumberSetting("Radius", 3.0, 1.0, 6.0, 1.0));
    private final NumberSetting speed = setting(new NumberSetting("Mining speed", 1.0, 0.1, 5.0, 0.1));
    private final EnumSetting<RotationMode> rotationMode = setting(new EnumSetting<>("Rotation mode", RotationMode.OFF, RotationMode.class));
    private final NumberSetting randomRotationSpeed = setting(new NumberSetting("Random rotation speed", 30.0, 1.0, 100.0, 1.0));
    private final TextSetting whitelist = setting(new TextSetting("Whitelist", "stone,dirt,gravel,netherrack"));
    private int tickGate;

    public NukerModule() {
        super("Nuker", "Mines whitelisted blocks around the player with radius and speed controls.", Category.WORLD);
    }

    @Override
    public void tick(class_310 client) {
        if (client.field_1724 == null || client.field_1687 == null || client.field_1761 == null) {
            return;
        }
        if (++tickGate < Math.max(1, (int) (6 / speed.get()))) {
            return;
        }
        tickGate = 0;
        int r = radius.get().intValue();
        class_2338 center = client.field_1724.method_24515();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    class_2338 pos = center.method_10069(x, y, z);
                    class_2680 state = client.field_1687.method_8320(pos);
                    String key = state.method_26204().toString().toLowerCase();
                    if (!state.method_26215() && whitelist.get().toLowerCase().contains(key.replace("block{minecraft:", "").replace("}", ""))) {
                        client.field_1761.method_2902(pos, class_2350.field_11036);
                        return;
                    }
                }
            }
        }
    }
}
