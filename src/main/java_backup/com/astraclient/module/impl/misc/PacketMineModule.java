package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationMode;
import net.minecraft.class_1268;
import net.minecraft.class_2879;
import net.minecraft.class_310;
import net.minecraft.class_3965;

public final class PacketMineModule extends Module {
    public enum Mode { NORMAL, INSTANT, QUEUED }

    private final NumberSetting breakDelay = setting(new NumberSetting("Break delay", 4.0, 0.0, 20.0, 1.0));
    private final BoolSetting multiBreak = setting(new BoolSetting("Multi break", false));
    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.NORMAL, Mode.class));
    private final EnumSetting<RotationMode> rotationMode = setting(new EnumSetting<>("Rotation mode", RotationMode.OFF, RotationMode.class));

    public PacketMineModule() {
        super("PacketMine", "Packet mining settings and queue foundation.", Category.MISC);
    }

    @Override
    public void tick(class_310 client) {
        if (client.field_1724 == null || client.field_1761 == null) return;

        if (client.field_1765 instanceof class_3965 hit && mode.get() == Mode.INSTANT) {
            client.field_1761.method_2902(hit.method_17777(), hit.method_17780());
            client.field_1724.method_6104(class_1268.field_5808);
            client.field_1724.field_3944.method_52787(new class_2879(class_1268.field_5808));
        }
    }
}
