package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.class_2828;
import net.minecraft.class_310;

public final class VClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 3.0, -20.0, 20.0, 0.5));

    public VClipModule() {
        super("VClip", "Teleports you vertically with server sync.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(class_310 client) {
        if (client.field_1724 == null) return;

        double x = client.field_1724.method_23317();
        double y = client.field_1724.method_23318() + clipDistance.get();
        double z = client.field_1724.method_23321();

        client.field_1724.field_3944.method_52787(new class_2828.class_2829(x, y, z, true, true));
        client.field_1724.method_5814(x, y, z);

        client.field_1724.method_7353(
            net.minecraft.class_2561.method_43470("[Astra] VClipped " + String.format("%.1f", clipDistance.get()) + " blocks"),
            false
        );

        setEnabled(false);
    }
}
