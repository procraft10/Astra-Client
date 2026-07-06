package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class FreecamModule extends Module {
    private static FreecamModule instance;

    private final NumberSetting speed = setting(new NumberSetting("Speed", 1.0, 0.1, 5.0, 0.1, "Movement speed multiplier"));
    private final BoolSetting noClip = setting(new BoolSetting("NoClip", true, "Allow camera to pass through blocks"));
    private final BoolSetting noGravity = setting(new BoolSetting("No Gravity", true, "Disable gravity while in freecam"));
    private final BoolSetting ground = setting(new BoolSetting("Ground", true, "Snap player to ground on disable"));
    private final BoolSetting hands = setting(new BoolSetting("Hands", true, "Show your hands while in freecam"));
    private final BoolSetting players = setting(new BoolSetting("Players", true, "Show other players while in freecam"));
    private final BoolSetting entities = setting(new BoolSetting("Entities", true, "Show entities while in freecam"));

    private double x, y, z;
    private float yaw, pitch;
    private float setPlayerYaw;
    private float setPlayerPitch;
    private Vec3d originalPos;
    private boolean wasNoGravity;

    public FreecamModule() {
        super("Freecam", "Detaches camera from player.", Category.MOVEMENT);
        instance = this;
    }

    public static FreecamModule getInstance() { return instance; }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public boolean showHands() { return hands.get(); }
    public boolean showPlayers() { return players.get(); }
    public boolean showEntities() { return entities.get(); }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player != null) {
            originalPos = new Vec3d(client.player.getX(), client.player.getY(), client.player.getZ());
            setPlayerYaw = client.player.getYaw();
            setPlayerPitch = client.player.getPitch();
            x = originalPos.x;
            y = client.player.getEyeY();
            z = originalPos.z;
            yaw = setPlayerYaw;
            pitch = setPlayerPitch;
            wasNoGravity = client.player.hasNoGravity();
            if (noGravity.get()) {
                client.player.setNoGravity(true);
            }
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (client.player != null) {
            client.player.setNoGravity(wasNoGravity);
            if (ground.get()) {
                double gY = findGroundY(client);
                client.player.setPosition(x, gY, z);
            } else {
                client.player.setPosition(originalPos.x, originalPos.y, originalPos.z);
            }
            client.player.setVelocity(Vec3d.ZERO);
            client.player.fallDistance = 0;
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        client.player.setPosition(originalPos.x, originalPos.y, originalPos.z);

        float dyaw = MathHelper.wrapDegrees(client.player.getYaw() - setPlayerYaw);
        float dpitch = client.player.getPitch() - setPlayerPitch;

        yaw = MathHelper.wrapDegrees(yaw + dyaw);
        pitch = MathHelper.clamp(pitch + dpitch, -90f, 90f);

        setPlayerYaw += dyaw;
        setPlayerPitch += dpitch;
        client.player.setYaw(setPlayerYaw);
        client.player.setPitch(setPlayerPitch);

        double s = speed.get() * 0.5;
        Vec3d forward = Vec3d.fromPolar(0, yaw);
        Vec3d right = Vec3d.fromPolar(0, yaw + 90);

        double mx = 0, my = 0, mz = 0;

        if (client.options.forwardKey.isPressed()) { mx += forward.x; mz += forward.z; }
        if (client.options.backKey.isPressed()) { mx -= forward.x; mz -= forward.z; }
        if (client.options.leftKey.isPressed()) { mx -= right.x; mz -= right.z; }
        if (client.options.rightKey.isPressed()) { mx += right.x; mz += right.z; }
        if (client.options.jumpKey.isPressed()) { my += 1; }
        if (client.options.sneakKey.isPressed()) { my -= 1; }

        Vec3d movement = new Vec3d(mx, my, mz);
        if (movement.lengthSquared() > 0) {
            movement = movement.normalize().multiply(s);
        }
        x += movement.x;
        y += movement.y;
        z += movement.z;
    }

    private double findGroundY(MinecraftClient client) {
        if (client.world == null) return originalPos.y;
        int startY = MathHelper.floor(originalPos.y);
        for (int i = 0; i < 256; i++) {
            int checkY = startY - i;
            if (checkY < client.world.getBottomY()) break;
            if (!client.world.getBlockState(new BlockPos((int)Math.floor(x), checkY, (int)Math.floor(z))).isAir()) {
                return checkY + 1;
            }
        }
        return originalPos.y;
    }
}
