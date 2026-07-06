package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

public final class FlightModule extends Module {
    public enum Mode { ABILITIES, VELOCITY }

    public enum AntiKickMode { NORMAL, NONE }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.ABILITIES, Mode.class, "Flight mode"));
    private final NumberSetting speed = setting(new NumberSetting("Speed", 0.1, 0.0, 5.0, 0.1, "Flight speed"));
    private final BoolSetting verticalSpeedMatch = setting(new BoolSetting("Vertical Speed Match", false, "Matches vertical speed to horizontal speed"));
    private final BoolSetting noSneak = setting(new BoolSetting("No Sneak", false, "Prevents sneaking while flying"));

    private final EnumSetting<AntiKickMode> antiKickMode = setting(new EnumSetting<>("Anti Kick Mode", AntiKickMode.NONE, AntiKickMode.class, "Anti kick mode"));
    private final IntSetting delay = setting(new IntSetting("Delay", 20, 1, 200, 1, "Ticks between anti-kick adjustments"));
    private final IntSetting offTime = setting(new IntSetting("Off Time", 1, 1, 20, 1, "Ticks to fly down for reset"));

    private int delayLeft;
    private int offLeft;
    private boolean flip;
    private float lastYaw;
    private double lastPacketY = Double.MAX_VALUE;

    public FlightModule() {
        super("Fly", "FLYYYY! No Fall is recommended with this module.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        delayLeft = delay.get();
        offLeft = offTime.get();
        flip = false;
        lastPacketY = Double.MAX_VALUE;

        if (mode.get() == Mode.ABILITIES && client.player != null && !client.player.isSpectator()) {
            client.player.getAbilities().flying = true;
            if (!client.player.getAbilities().creativeMode) {
                client.player.getAbilities().allowFlying = true;
            }
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (mode.get() == Mode.ABILITIES && client.player != null && !client.player.isSpectator()) {
            client.player.getAbilities().flying = false;
            client.player.getAbilities().setFlySpeed(0.05f);
            if (!client.player.getAbilities().creativeMode) {
                client.player.getAbilities().allowFlying = false;
            }
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;

        float currentYaw = client.player.getYaw();
        if (client.player.fallDistance >= 3f && currentYaw == lastYaw && client.player.getVelocity().length() < 0.003) {
            client.player.setYaw(currentYaw + (flip ? 1 : -1));
            flip = !flip;
        }
        lastYaw = currentYaw;

        if (delayLeft > 0) delayLeft--;

        if (offLeft <= 0 && delayLeft <= 0) {
            delayLeft = delay.get();
            offLeft = offTime.get();

            if (antiKickMode.get() == AntiKickMode.NORMAL) {
                if (mode.get() == Mode.ABILITIES) {
                    client.player.getAbilities().flying = false;
                    client.player.fallDistance = 0;
                }
            }
        } else if (delayLeft <= 0) {
            boolean shouldReturn = false;

            if (antiKickMode.get() == AntiKickMode.NORMAL) {
                if (mode.get() == Mode.ABILITIES) {
                    client.player.getAbilities().flying = false;
                    client.player.fallDistance = 0;
                    shouldReturn = true;
                }
            }

            offLeft--;

            if (shouldReturn) return;
        }

        if (client.player.getYaw() != lastYaw) client.player.setYaw(lastYaw);

        switch (mode.get()) {
            case VELOCITY -> tickVelocity(client);
            case ABILITIES -> tickAbilities(client);
        }
    }

    private void tickAbilities(MinecraftClient client) {
        if (client.player.isSpectator()) return;
        client.player.getAbilities().setFlySpeed(speed.get().floatValue());
        client.player.getAbilities().flying = true;
        client.player.fallDistance = 0;
        if (client.player.getAbilities().creativeMode) return;
        client.player.getAbilities().allowFlying = true;
    }

    private void tickVelocity(MinecraftClient client) {
        client.player.getAbilities().flying = false;
        client.player.setVelocity(Vec3d.ZERO);

        Vec3d v = client.player.getVelocity();
        double s = speed.get();
        double vs = verticalSpeedMatch.get() ? 10.0 : 5.0;

        if (client.options.jumpKey.isPressed()) {
            v = v.add(0, s * vs, 0);
        }
        if (client.options.sneakKey.isPressed()) {
            v = v.subtract(0, s * vs, 0);
        }
        client.player.setVelocity(v);

        if (noSneak.get()) {
            client.player.setOnGround(false);
        }
    }
}
