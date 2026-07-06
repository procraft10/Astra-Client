package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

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
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        if (client.crosshairTarget instanceof BlockHitResult hit && mode.get() == Mode.INSTANT) {
            client.interactionManager.updateBlockBreakingProgress(hit.getBlockPos(), hit.getSide());
            client.player.swingHand(Hand.MAIN_HAND);
            client.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
        }
    }
}
