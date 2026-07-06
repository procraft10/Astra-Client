package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationMode;
import java.util.Comparator;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1308;
import net.minecraft.class_1309;
import net.minecraft.class_1429;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_2561;
import net.minecraft.class_310;

public final class KillAuraModule extends Module {
    private final NumberSetting range = setting(new NumberSetting("Range", 3.2, 1.0, 6.0, 0.1));
    private final NumberSetting aps = setting(new NumberSetting("Attacks per second", 8.0, 1.0, 20.0, 1.0));
    private final EnumSetting<RotationMode> rotationMode = setting(new EnumSetting<>("Rotation mode", RotationMode.OFF, RotationMode.class));
    private final NumberSetting smoothing = setting(new NumberSetting("Rotation smoothing", 65.0, 0.0, 100.0, 1.0));
    private final NumberSetting maxAngle = setting(new NumberSetting("Maximum angle", 90.0, 1.0, 180.0, 1.0));
    private final NumberSetting randomRotationSpeed = setting(new NumberSetting("Random rotation speed", 20.0, 1.0, 100.0, 1.0));
    private final BoolSetting targetPlayers = setting(new BoolSetting("Target players", true));
    private final BoolSetting targetMobs = setting(new BoolSetting("Target mobs", false));
    private final BoolSetting targetAnimals = setting(new BoolSetting("Target animals", false));
    private final BoolSetting pearlFollower = setting(new BoolSetting("Pearl follower", false));
    private long lastAttack;

    public KillAuraModule() {
        super("KillAura", "Targets nearby entities with configurable timing and rotation.", Category.COMBAT);
    }

    @Override
    public void tick(class_310 client) {
        if (client.field_1724 == null || client.field_1687 == null || client.field_1761 == null) return;

        double rangeVal = range.get();
        class_1309 target = client.field_1687.method_8390(
            class_1309.class,
            client.field_1724.method_5829().method_1014(rangeVal),
            this::valid
        ).stream().min(Comparator.comparingDouble(entity -> entity.method_5858(client.field_1724))).orElse(null);

        if (target == null) return;

        long delay = (long) (1000.0 / aps.get());
        long now = System.currentTimeMillis();
        if (now - lastAttack >= delay) {
            lastAttack = now;
            if (rotationMode.get() != RotationMode.OFF) {
                face(client, target);
            }
            client.field_1761.method_2918(client.field_1724, target);
            client.field_1724.method_6104(class_1268.field_5808);
        }

        if (pearlFollower.get()
            && client.field_1724.method_6047().method_31574(class_1802.field_8634)
            && target.method_5739(client.field_1724) > rangeVal) {
            client.field_1724.method_7353(class_2561.method_43470("[Astra] Pearl Follower: target out of range"), true);
        }
    }

    private boolean valid(class_1309 entity) {
        if (entity.method_31481() || entity == class_310.method_1551().field_1724) return false;
        if (entity instanceof class_1657) return targetPlayers.get();
        if (entity instanceof class_1308) return targetMobs.get();
        if (entity instanceof class_1429) return targetAnimals.get();
        return false;
    }

    private void face(class_310 client, class_1297 target) {
        double dx = target.method_23317() - client.field_1724.method_23317();
        double dz = target.method_23321() - client.field_1724.method_23321();
        double dy = target.method_23320() - client.field_1724.method_23320();
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, dist));

        if (rotationMode.get() == RotationMode.CLIENT_ONLY_VISUAL) {
            client.field_1724.method_36456(yaw);
            client.field_1724.method_36457(pitch);
        }
    }
}
