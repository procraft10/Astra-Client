package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

public final class VelocityModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Cancel",
        new String[]{"Cancel", "Modify", "Jump", "Hover"}, "How knockback velocity is modified"));
    private final IntSetting horizontal = setting(new IntSetting("Horizontal", 100, 0, 100, "Horizontal knockback percentage to retain"));
    private final IntSetting vertical = setting(new IntSetting("Vertical", 100, 0, 100, "Vertical knockback percentage to retain"));

    private static VelocityModule instance;

    public VelocityModule() {
        super("Velocity", "Modifies knockback velocity.", Category.COMBAT);
        instance = this;
    }

    public static VelocityModule getInstance() { return instance; }

    public Vec3d apply(Vec3d velocity) {
        String m = mode.get();
        switch (m) {
            case "Cancel":
                return Vec3d.ZERO;
            case "Modify": {
                double h = horizontal.get() / 100.0;
                double v = vertical.get() / 100.0;
                return new Vec3d(velocity.x * h, velocity.y * v, velocity.z * h);
            }
            case "Jump": {
                double h = horizontal.get() / 100.0;
                double v = vertical.get() / 100.0;
                double vertFromHoriz = Math.abs(velocity.horizontalLength()) * h;
                return new Vec3d(0, Math.abs(velocity.y) * v + vertFromHoriz, 0);
            }
            case "Hover":
                return new Vec3d(velocity.x, 0, velocity.z);
            default:
                return velocity;
        }
    }
}
