package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.MaceItem;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public final class MaceDamageModule extends Module {
    private final NumberSetting fallHeight = setting(new NumberSetting("Fall Height", 10.0, 0.0, 100.0, 0.5, "Fake fall distance to amplify mace damage"));
    private final IntSetting attackDelay = setting(new IntSetting("Attack delay", 0, 0, 20, "Delay before sending fall spoof packets"));

    private boolean spoofingFall;
    private int fallTicks;

    private static MaceDamageModule instance;

    public MaceDamageModule() {
        super("MaceDamage", "Spoofs fall distance to amplify mace smash damage.", Category.COMBAT);
        instance = this;
    }

    public static MaceDamageModule getInstance() {
        return instance;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (spoofingFall && fallTicks > 0) {
            fallTicks--;
            if (fallTicks == 0) {
                spoofingFall = false;
            }
        }
    }

    public void onPreAttack(MinecraftClient client) {
        if (client.player == null || !enabled()) return;
        if (!(client.player.getMainHandStack().getItem() instanceof MaceItem)) return;
        if (fallHeight.get() <= 0) return;

        if (attackDelay.get() > 0) {
            if (spoofingFall) return;
            spoofingFall = true;
            fallTicks = attackDelay.get();
            return;
        }

        sendFallPackets(client);
    }

    private void sendFallPackets(MinecraftClient client) {
        double height = fallHeight.get();
        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();

        client.player.networkHandler.sendPacket(
            new PlayerMoveC2SPacket.PositionAndOnGround(x, y + height, z, false, false)
        );
        client.player.networkHandler.sendPacket(
            new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, false, false)
        );
    }
}
