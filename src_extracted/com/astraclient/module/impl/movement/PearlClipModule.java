package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1684;
import net.minecraft.class_2561;
import net.minecraft.class_2828;
import net.minecraft.class_310;

public final class PearlClipModule extends Module {
    private final NumberSetting clipDistance = setting(new NumberSetting("Clip distance", 5.0, 1.0, 50.0, 1.0));
    private final NumberSetting landingTimeout = setting(new NumberSetting("Landing timeout", 6.0, 1.0, 20.0, 1.0));

    private boolean active;
    private boolean throwNextTick;
    private long activationTime;
    private double originX, originY, originZ;
    private class_1297 trackedPearl;

    public PearlClipModule() {
        super("PearlClip", "Teleports you to your pearl landing position.", Category.MOVEMENT);
    }

    @Override
    protected void onEnable(class_310 client) {
        if (client.field_1724 == null) return;

        this.originX = client.field_1724.method_23317();
        this.originY = client.field_1724.method_23318();
        this.originZ = client.field_1724.method_23321();

        client.field_1724.method_36457(90.0f);

        this.active = true;
        this.throwNextTick = true;
        this.activationTime = System.currentTimeMillis();
        this.trackedPearl = null;
    }

    @Override
    public void tick(class_310 client) {
        if (!active || client.field_1724 == null || client.field_1687 == null) return;

        if (throwNextTick) {
            client.field_1761.method_2919(client.field_1724, class_1268.field_5808);
            throwNextTick = false;
            return;
        }

        long elapsed = System.currentTimeMillis() - this.activationTime;
        if (elapsed > (long) (landingTimeout.get() * 1000)) {
            client.field_1724.method_7353(class_2561.method_43470("[Astra] \u00a7cPearlClip timed out."), false);
            this.active = false;
            setEnabled(false);
            return;
        }

        if (trackedPearl == null) {
            for (class_1297 entity : client.field_1687.method_18112()) {
                if (!entity.method_31481() && entity instanceof class_1684) {
                    trackedPearl = entity;
                    break;
                }
            }
        }

        if (trackedPearl != null && trackedPearl.method_31481()) {
            double teleX = this.originX;
            double teleY = this.originY + clipDistance.get();
            double teleZ = this.originZ;
            client.field_1724.field_3944.method_52787(new class_2828.class_2829(teleX, teleY, teleZ, true, true));
            client.field_1724.method_5814(teleX, teleY, teleZ);
            client.field_1724.method_7353(class_2561.method_43470("[Astra] PearlClip success: " + String.format("%.1f", clipDistance.get()) + " blocks"), false);
            this.active = false;
            trackedPearl = null;
            setEnabled(false);
        }
    }
}
