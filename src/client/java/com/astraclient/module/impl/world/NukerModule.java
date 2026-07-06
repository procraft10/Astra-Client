package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.rotation.RotationMode;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class NukerModule extends Module {
    private final NumberSetting radius = setting(new NumberSetting("Radius", 3.0, 1.0, 6.0, 1.0));
    private final NumberSetting speed = setting(new NumberSetting("Mining speed", 1.0, 0.1, 5.0, 0.1));
    private final EnumSetting<RotationMode> rotationMode = setting(new EnumSetting<>("Rotation mode", RotationMode.OFF, RotationMode.class));
    private final NumberSetting randomRotationSpeed = setting(new NumberSetting("Random rotation speed", 30.0, 1.0, 100.0, 1.0));
    private final TextSetting whitelist = setting(new TextSetting("Whitelist", "stone,dirt,gravel,netherrack"));
    private int tickGate;

    public NukerModule() {
        super("Nuker", "Mines whitelisted blocks around the player with radius and speed controls.", Category.WORLD);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) {
            return;
        }
        if (++tickGate < Math.max(1, (int) (6 / speed.get()))) {
            return;
        }
        tickGate = 0;
        int r = radius.get().intValue();
        BlockPos center = client.player.getBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos pos = center.add(x, y, z);
                    BlockState state = client.world.getBlockState(pos);
                    String key = state.getBlock().toString().toLowerCase();
                    if (!state.isAir() && whitelist.get().toLowerCase().contains(key.replace("block{minecraft:", "").replace("}", ""))) {
                        client.interactionManager.updateBlockBreakingProgress(pos, Direction.UP);
                        return;
                    }
                }
            }
        }
    }
}
