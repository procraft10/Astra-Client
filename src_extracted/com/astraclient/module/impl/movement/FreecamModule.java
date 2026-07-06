package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.class_310;

public final class FreecamModule extends Module {
    private final NumberSetting speed = setting(new NumberSetting("Speed", 1.0, 0.1, 5.0, 0.1));
    private double x, y, z;
    private float yaw, pitch;

    public FreecamModule() {
        super("Freecam", "Detaches camera from player.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(class_310 client) {
        if (client.field_1724 != null) {
            this.x = client.field_1724.method_23317();
            this.y = client.field_1724.method_23318();
            this.z = client.field_1724.method_23321();
            this.yaw = client.field_1724.method_36454();
            this.pitch = client.field_1724.method_36455();
        }
    }

    @Override
    protected void onDisable(class_310 client) {
        if (client.field_1724 != null) {
            client.field_1724.method_5814(this.x, this.y, this.z);
            client.field_1724.method_36456(this.yaw);
            client.field_1724.method_36457(this.pitch);
        }
    }
}
