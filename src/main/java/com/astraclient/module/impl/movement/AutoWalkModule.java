package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

import java.util.Random;

public final class AutoWalkModule extends Module {
    private final BoolSetting jump = setting(new BoolSetting("Jump", false, "Automatically jump while walking"));
    private final BoolSetting sneak = setting(new BoolSetting("Sneak", false, "Sneak while walking"));
    private final BoolSetting strafe = setting(new BoolSetting("Strafe", false, "Press A/D while walking"));
    private final BoolSetting leftStrafe = setting(new BoolSetting("Strafe Left", true, "Press A while strafing"));
    private final BoolSetting rightStrafe = setting(new BoolSetting("Strafe Right", true, "Press D while strafing"));
    private final NumberSetting leftMinDelay = setting(new NumberSetting("Left Min Delay (ms)", 200.0, 0.0, 10000.0, 50.0, "Minimum interval between left strafes"));
    private final NumberSetting leftMaxDelay = setting(new NumberSetting("Left Max Delay (ms)", 500.0, 0.0, 10000.0, 50.0, "Maximum interval between left strafes"));
    private final NumberSetting leftHold = setting(new NumberSetting("Left Hold (ms)", 200.0, 0.0, 10000.0, 50.0, "Time to hold left strafe key"));
    private final NumberSetting rightMinDelay = setting(new NumberSetting("Right Min Delay (ms)", 200.0, 0.0, 10000.0, 50.0, "Minimum interval between right strafes"));
    private final NumberSetting rightMaxDelay = setting(new NumberSetting("Right Max Delay (ms)", 500.0, 0.0, 10000.0, 50.0, "Maximum interval between right strafes"));
    private final NumberSetting rightHold = setting(new NumberSetting("Right Hold (ms)", 200.0, 0.0, 10000.0, 50.0, "Time to hold right strafe key"));

    private final Random rng = new Random();
    private long leftNextTime;
    private long leftEndTime;
    private boolean leftActive;
    private long rightNextTime;
    private long rightEndTime;
    private boolean rightActive;

    public AutoWalkModule() {
        super("AutoWalk", "Automatically walks forward with customizable movement options.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player != null) {
            client.options.forwardKey.setPressed(true);
        }
        leftNextTime = System.currentTimeMillis() + nextDelay(leftMinDelay, leftMaxDelay);
        rightNextTime = System.currentTimeMillis() + nextDelay(rightMinDelay, rightMaxDelay);
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        if (client.player != null) {
            client.options.forwardKey.setPressed(false);
            client.options.jumpKey.setPressed(false);
            client.options.sneakKey.setPressed(false);
            client.options.leftKey.setPressed(false);
            client.options.rightKey.setPressed(false);
        }
        leftEndTime = 0;
        leftNextTime = 0;
        leftActive = false;
        rightEndTime = 0;
        rightNextTime = 0;
        rightActive = false;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;
        client.options.forwardKey.setPressed(true);
        if (jump.get()) {
            client.options.jumpKey.setPressed(true);
        }
        if (sneak.get()) {
            client.options.sneakKey.setPressed(true);
        }
        if (strafe.get()) {
            long now = System.currentTimeMillis();
            tickKey(client, now, leftStrafe, true);
            tickKey(client, now, rightStrafe, false);
        }
    }

    private void tickKey(MinecraftClient client, long now, BoolSetting enabled, boolean isLeft) {
        if (!enabled.get()) return;
        if (isLeft) {
            if (leftActive) {
                if (now >= leftEndTime) {
                    client.options.leftKey.setPressed(false);
                    leftActive = false;
                    leftEndTime = 0;
                    leftNextTime = now + nextDelay(leftMinDelay, leftMaxDelay);
                }
            } else if (now >= leftNextTime) {
                leftActive = true;
                leftEndTime = now + (long) (double) leftHold.get();
                client.options.leftKey.setPressed(true);
            }
        } else {
            if (rightActive) {
                if (now >= rightEndTime) {
                    client.options.rightKey.setPressed(false);
                    rightActive = false;
                    rightEndTime = 0;
                    rightNextTime = now + nextDelay(rightMinDelay, rightMaxDelay);
                }
            } else if (now >= rightNextTime) {
                rightActive = true;
                rightEndTime = now + (long) (double) rightHold.get();
                client.options.rightKey.setPressed(true);
            }
        }
    }

    private long nextDelay(NumberSetting min, NumberSetting max) {
        double minVal = min.get();
        double maxVal = max.get();
        if (maxVal <= minVal) return (long) minVal;
        return (long) (minVal + rng.nextDouble() * (maxVal - minVal));
    }

}
