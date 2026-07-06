package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;

public final class ReachModule extends Module {
    private final NumberSetting blockRangeIncrease = setting(new NumberSetting("Block range increase", 0.5, 0.0, 10.0, 0.1, "Extra reach distance for block interaction"));
    private final NumberSetting entityRangeIncrease = setting(new NumberSetting("Entity range increase", 1.0, 0.0, 10.0, 0.1, "Extra reach distance for entity interaction"));
    private final NumberSetting throughWallsRange = setting(new NumberSetting("Through walls range", 0.0, 0.0, 8.0, 0.1, "Reach distance when target is behind walls"));

    private final BoolSetting ghostHand = setting(new BoolSetting("Ghost hand", false, "Allows interacting with blocks through walls"));
    private final BoolSetting ghostChests = setting(new BoolSetting("Ghost: Chests", true, "Ghost hand targets chests"));
    private final BoolSetting ghostTrappedChests = setting(new BoolSetting("Ghost: Trapped chests", true, "Ghost hand targets trapped chests"));
    private final BoolSetting ghostEnderChests = setting(new BoolSetting("Ghost: Ender chests", true, "Ghost hand targets ender chests"));
    private final BoolSetting ghostShulkers = setting(new BoolSetting("Ghost: Shulkers", true, "Ghost hand targets shulker boxes"));
    private final BoolSetting ghostBarrels = setting(new BoolSetting("Ghost: Barrels", true, "Ghost hand targets barrels"));
    private final BoolSetting ghostFurnaces = setting(new BoolSetting("Ghost: Furnaces", true, "Ghost hand targets furnaces"));

    private static ReachModule instance;

    public ReachModule() {
        super("Reach", "Extends interaction range and allows interacting through walls.", Category.COMBAT);
        instance = this;
    }

    public static ReachModule getInstance() {
        return instance;
    }

    public double getBlockRangeIncrease() {
        return blockRangeIncrease.get();
    }

    public double getEntityRangeIncrease() {
        return entityRangeIncrease.get();
    }

    public double getThroughWallsRange() {
        return throughWallsRange.get();
    }

    public boolean canGhostHand() {
        return enabled() && ghostHand.get();
    }

    public boolean isGhostTarget(Block block) {
        if (!canGhostHand()) return false;
        if (block == Blocks.CHEST) return ghostChests.get();
        if (block == Blocks.TRAPPED_CHEST) return ghostTrappedChests.get();
        if (block == Blocks.ENDER_CHEST) return ghostEnderChests.get();
        if (block == Blocks.BARREL) return ghostBarrels.get();
        if (block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE || block == Blocks.SMOKER) return ghostFurnaces.get();
        return block.getDefaultState().isIn(BlockTags.SHULKER_BOXES) && ghostShulkers.get();
    }
}
