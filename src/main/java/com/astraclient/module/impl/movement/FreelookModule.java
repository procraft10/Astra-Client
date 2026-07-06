package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public final class FreelookModule extends Module {
    public enum Mode {
        HOLD,
        TOGGLE
    }

    private static FreelookModule instance;

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.HOLD, Mode.class, "Freelook activation mode"));
    private final NumberSetting sensitivity = setting(new NumberSetting("Sensitivity", 1.0, 0.1, 2.0, 0.05, "Camera movement sensitivity while freelooking"));

    private float freelookYaw;
    private float freelookPitch;
    private float bodyYaw;
    private float bodyPitch;
    private boolean active;

    private boolean snapping;
    private float snapStartYaw;
    private float snapStartPitch;
    private long snapStartTime;
    private static final long SNAP_DURATION_MS = 200;

    public FreelookModule() {
        super("Freelook", "Look around freely while moving in a fixed direction.", Category.MOVEMENT);
        instance = this;
        setKeybindHold(true);
    }

    public static FreelookModule getInstance() { return instance; }

    public float getFreelookYaw() { return freelookYaw; }
    public float getFreelookPitch() { return freelookPitch; }
    public boolean isActive() { return active; }
    public boolean isSnapping() { return snapping; }
    public float getSnapStartYaw() { return snapStartYaw; }
    public float getSnapStartPitch() { return snapStartPitch; }
    public float getBodyYaw() { return bodyYaw; }
    public float getBodyPitch() { return bodyPitch; }

    @Override
    public void onEnable(MinecraftClient client) {
        setKeybindHold(mode.get() == Mode.HOLD);
        active = false;
        snapping = false;
        if (client.player != null) {
            bodyYaw = client.player.getYaw();
            bodyPitch = client.player.getPitch();
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        if (active) {
            snapStartYaw = freelookYaw;
            snapStartPitch = freelookPitch;
            snapStartTime = System.currentTimeMillis();
            snapping = true;
            active = false;
        } else {
            if (client.player != null) {
                client.player.setYaw(bodyYaw);
                client.player.setPitch(bodyPitch);
            }
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        if (!active) {
            bodyYaw = client.player.getYaw();
            bodyPitch = client.player.getPitch();
            freelookYaw = bodyYaw;
            freelookPitch = bodyPitch;
            active = true;
        }

        float dy = MathHelper.wrapDegrees(client.player.getYaw() - bodyYaw);
        float dp = client.player.getPitch() - bodyPitch;

        float sens = sensitivity.get().floatValue();
        freelookYaw = MathHelper.wrapDegrees(freelookYaw + dy * sens);
        freelookPitch = MathHelper.clamp(freelookPitch + dp * sens, -90f, 90f);

        client.player.setYaw(bodyYaw);
        client.player.setPitch(bodyPitch);
    }

    public float updateSnap() {
        if (!snapping) return -1f;
        long elapsed = System.currentTimeMillis() - snapStartTime;
        float t = Math.min(elapsed / (float) SNAP_DURATION_MS, 1f);
        if (t >= 1f) {
            snapping = false;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                client.player.setYaw(bodyYaw);
                client.player.setPitch(bodyPitch);
            }
            return -1f;
        }
        t = 1f - (1f - t) * (1f - t) * (1f - t);
        return t;
    }
}
