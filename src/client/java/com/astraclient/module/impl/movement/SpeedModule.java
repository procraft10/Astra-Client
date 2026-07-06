package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

public final class SpeedModule extends Module {
    public enum Mode { GROUND, AIR, BUNNYHOP }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.GROUND, Mode.class));
    private final NumberSetting multiplier = setting(new NumberSetting("Multiplier", 1.25, 1.0, 3.0, 0.05));

    public SpeedModule() {
        super("Speed", "Applies client-side movement speed modes.", Category.MOVEMENT);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || !client.player.isOnGround() && mode.get() == Mode.GROUND) {
            return;
        }
        Vec3d v = client.player.getVelocity();
        double factor = multiplier.get();
        if (mode.get() == Mode.BUNNYHOP && client.player.isOnGround()) {
            client.player.jump();
        }
        client.player.setVelocity(v.x * factor, v.y, v.z * factor);
    }
}
