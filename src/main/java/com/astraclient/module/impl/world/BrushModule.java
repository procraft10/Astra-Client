package com.astraclient.module.impl.world;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class BrushModule extends Module {
    private BlockState selectedBlock = Blocks.STONE.getDefaultState();
    private static BrushModule instance;

    public BrushModule() {
        super("Brush", "Client-side block placement and breaking brush.", Category.WORLD);
        instance = this;
    }

    public static BrushModule getInstance() {
        return instance;
    }

    public BlockState getSelectedBlock() {
        return selectedBlock;
    }

    public boolean setSelectedBlock(String blockName) {
        String lookup = blockName;
        if (!lookup.contains(":")) lookup = "minecraft:" + lookup;
        Identifier id = Identifier.tryParse(lookup);
        if (id == null) return false;
        if (!Registries.BLOCK.containsId(id)) return false;
        selectedBlock = Registries.BLOCK.get(id).getDefaultState();
        return true;
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        FakeBlockManager.getInstance().clearAll();
    }
}
