package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.Keybind;
import com.astraclient.util.GhostSwap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

public final class AutoPearlModule extends Module {
    private final BoolSetting silentSwitch = setting(new BoolSetting("Silent Switch", true, "Ghost-swap to pearls without changing visual hotbar slot"));
    private final BoolSetting outOfRange = setting(new BoolSetting("Activate on Out of Range", true, "Only throw when target is outside melee range"));

    private boolean triggeredThisPress;
    private long lastThrowTime;
    private static AutoPearlModule instance;

    public AutoPearlModule() {
        super("AutoPearl", "Throws an ender pearl when you press the keybind.", Category.COMBAT);
        instance = this;
        setKeybind(Keybind.fromButton(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
    }

    public static AutoPearlModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        triggeredThisPress = false;
        lastThrowTime = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;
        if (client.player.isDead() || client.player.getHealth() <= 0) return;

        long now = System.currentTimeMillis();
        if (now - lastThrowTime < 100) return;
        if (!keybind().isPressed()) {
            triggeredThisPress = false;
            return;
        }
        if (triggeredThisPress) return;
        triggeredThisPress = true;

        // Out of range check: don't throw if a target is within 3 blocks
        if (outOfRange.get()) {
            for (PlayerEntity p : client.world.getPlayers()) {
                if (p == client.player || p.isDead() || p.getHealth() <= 0) continue;
                if (client.player.distanceTo(p) < 3.0) return;
            }
        }

        throwPearl(client);
    }

    private void throwPearl(MinecraftClient client) {
        ItemStack held = client.player.getMainHandStack();
        if (held.isOf(Items.ENDER_PEARL)) {
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            client.player.swingHand(Hand.MAIN_HAND);
        } else {
            int slot = findPearl(client);
            if (slot == -1) return;
            if (silentSwitch.get()) {
                Runnable restore = GhostSwap.silentSelect(slot);
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                client.player.swingHand(Hand.MAIN_HAND);
                if (restore != null) restore.run();
            } else {
                client.player.getInventory().setSelectedSlot(slot);
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                client.player.swingHand(Hand.MAIN_HAND);
            }
        }
        lastThrowTime = System.currentTimeMillis();
    }

    private int findPearl(MinecraftClient client) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isOf(Items.ENDER_PEARL)) return i;
        }
        return -1;
    }
}
