package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

public final class BoostModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("Mode", "Launch",
        new String[]{"Cancel", "Launch"}, "Cancel removes vertical knockback, Launch adds horizontal boost in look direction"));
    private final NumberSetting horizontalStrength = setting(new NumberSetting("Horizontal Strength", 2.0, 0.5, 5.0, 0.5, "Horizontal boost velocity multiplier"));
    private final IntSetting boostDelay = setting(new IntSetting("Boost Delay", 3, 0, 20, 1, "Delay in ticks before applying horizontal boost"));

    private static BoostModule instance;
    private int prevWindChargeCount;
    private long lastWindChargeTime;
    private Vec3d pendingHorizontalBoost;
    private int boostTimer;

    public static BoostModule getInstance() { return instance; }

    public BoostModule() {
        super("Boost", "Wind charge boost with Cancel/Launch modes.", Category.MOVEMENT);
        instance = this;
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        prevWindChargeCount = countWindCharges(client);
        lastWindChargeTime = 0;
        pendingHorizontalBoost = null;
        boostTimer = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        int currentCount = countWindCharges(client);
        if (currentCount < prevWindChargeCount) {
            lastWindChargeTime = System.currentTimeMillis();
        }
        prevWindChargeCount = currentCount;

        if (pendingHorizontalBoost != null) {
            boostTimer--;
            if (boostTimer <= 0) {
                client.player.setVelocity(client.player.getVelocity().add(pendingHorizontalBoost));
                pendingHorizontalBoost = null;
            }
        }
    }

    public boolean hasRecentWindCharge() {
        return System.currentTimeMillis() - lastWindChargeTime < 3000;
    }

    public boolean isCancelMode() {
        return mode.is("Cancel");
    }

    public void queueHorizontalBoost(MinecraftClient client) {
        if (client.player == null) return;
        double yawRad = Math.toRadians(client.player.getYaw());
        double s = horizontalStrength.get();
        double vx = -Math.sin(yawRad) * s;
        double vz = Math.cos(yawRad) * s;
        pendingHorizontalBoost = new Vec3d(vx, 0, vz);
        boostTimer = boostDelay.get();
    }

    public void clearState() {
        pendingHorizontalBoost = null;
        boostTimer = 0;
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        clearState();
    }

    private int countWindCharges(MinecraftClient client) {
        if (client.player == null) return 0;
        int count = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            var stack = client.player.getInventory().getStack(i);
            if (stack.isOf(Items.WIND_CHARGE)) count += stack.getCount();
        }
        return count;
    }
}
