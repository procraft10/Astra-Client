package com.astraclient.module.impl.player;

import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.util.GhostSwap;
import com.astraclient.util.SlotHighlightUtil;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.ModeSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

import java.util.Random;

public final class OffhandModule extends Module {
    private final ModeSetting autoEquip = setting(new ModeSetting("Auto Equip", "Totem",
        new String[]{"Totem", "Shield"}, "Item to automatically equip in offhand"));
    private final BoolSetting equipShieldFallback = setting(new BoolSetting("Equip Shield if no Totem found", true, "Fall back to shield when no totem is found"));
    private final BoolSetting requireNoMovement = setting(new BoolSetting("Require: NoMovement", true, "Only equip offhand when standing still"));
    private final BoolSetting requireInventoryOpen = setting(new BoolSetting("Require Inventory Open", false, "Only equip offhand when inventory is open"));
    private final BoolSetting simulateOpen = setting(new BoolSetting("Simulate Inventory Opening", true, "Simulate inventory open for silent equip"));
    private final IntSetting delayMin = setting(new IntSetting("Delay Min", 2, 1, 20, "Minimum random delay between offhand swaps"));
    private final IntSetting delayMax = setting(new IntSetting("Delay Max", 4, 1, 20, "Maximum random delay between offhand swaps"));
    private final BoolSetting cancelMovementOnEquip = setting(new BoolSetting("Cancel Movement On Equip", false, "Suppress movement packets while equipping offhand"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while equipping offhand, then release packets on finish"));
    private final BoolSetting highlightSlots = setting(new BoolSetting("Highlight Slots", true, "Highlight offhand swap slot green then red"));

    private int timer;
    private int hudVisibleTicks;
    private boolean autoBlinked;
    private boolean movementCancelled;
    private final Random rng = new Random();

    private static OffhandModule instance;

    public OffhandModule() {
        super("Offhand", "Automatically manages your offhand slot.", Category.PLAYER);
        instance = this;
    }

    public static OffhandModule getInstance() { return instance; }
    public boolean isSimulateOpen() { return simulateOpen.get(); }
    public boolean isHudVisible() { return hudVisibleTicks > 0; }

    @Override
    public void onEnable(MinecraftClient client) {
        timer = 0;
        hudVisibleTicks = 0;
        SimulatedInventoryOverlay.register();
        SlotHighlightUtil.ensureRegistered();
        autoBlinked = false;
        if (autoBlink.get()) {
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null && !blink.enabled()) {
                blink.setEnabled(true);
                autoBlinked = true;
            }
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        timer = 0;
        movementCancelled = false;
        if (client.player != null) SlotHighlightUtil.clear(client.player.playerScreenHandler);
        if (autoBlinked) {
            autoBlinked = false;
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null) blink.setEnabled(false);
        }
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        if (hudVisibleTicks > 0) hudVisibleTicks--;
        if (GhostSwap.isMovementPressed()) return;

        if (requireNoMovement.get() && isMoving(client)) return;
        if (requireInventoryOpen.get() && !simulateOpen.get() && client.currentScreen == null) return;

        Item target = resolveTarget(client);
        if (target == null) return;
        if (client.player.getOffHandStack().isOf(target)) return;

        int slot = findItem(client, target);
        if (slot == -1) return;

        if (timer > 0) {
            timer--;
            return;
        }

        if (cancelMovementOnEquip.get()) suppressMovement(client);

        boolean openedSilent = false;
        if (simulateOpen.get() && client.currentScreen == null) {
            client.currentScreen = SilentInventoryScreen.getInstance();
            openedSilent = true;
        }

        try {
            doSwap(client, slot);
        } finally {
            if (openedSilent) {
                client.currentScreen = null;
            }
        }

        restoreMovement(client);
    }

    private boolean isMoving(MinecraftClient client) {
        return client.options.forwardKey.isPressed() || client.options.backKey.isPressed()
            || client.options.leftKey.isPressed() || client.options.rightKey.isPressed()
            || client.options.sneakKey.isPressed() || client.options.jumpKey.isPressed();
    }

    private Item resolveTarget(MinecraftClient client) {
        boolean hasTotem = hasItem(client, Items.TOTEM_OF_UNDYING);
        boolean hasShield = hasItem(client, Items.SHIELD);

        if ("Totem".equals(autoEquip.get())) {
            if (hasTotem) return Items.TOTEM_OF_UNDYING;
            if (equipShieldFallback.get() && hasShield) return Items.SHIELD;
            return null;
        }
        return hasShield ? Items.SHIELD : null;
    }

    private void suppressMovement(MinecraftClient client) {
        if (!cancelMovementOnEquip.get()) return;
        movementCancelled = true;
        var o = client.options;
        o.forwardKey.setPressed(false);
        o.backKey.setPressed(false);
        o.leftKey.setPressed(false);
        o.rightKey.setPressed(false);
        o.jumpKey.setPressed(false);
        o.sneakKey.setPressed(false);
    }

    private void restoreMovement(MinecraftClient client) {
        if (!movementCancelled) return;
        movementCancelled = false;
    }

    private void doSwap(MinecraftClient client, int invSlot) {
        int syncId = client.player.playerScreenHandler.syncId;
        int containerSlot = invToContainer(invSlot);

        SlotHighlightUtil.markNext(client.player.playerScreenHandler, containerSlot, () -> highlightSlots.get());
        client.interactionManager.clickSlot(syncId, containerSlot, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, 45, 0, SlotActionType.PICKUP, client.player);

        if (!client.player.currentScreenHandler.getCursorStack().isEmpty()) {
            client.interactionManager.clickSlot(syncId, containerSlot, 0, SlotActionType.PICKUP, client.player);
        }

        hudVisibleTicks = 10;

        int min = delayMin.get();
        int max = delayMax.get();
        timer = min < max ? min + rng.nextInt(max - min + 1) : min;
    }

    private boolean hasItem(MinecraftClient client, Item item) {
        if (client.player.getOffHandStack().isOf(item)) return true;
        for (int i = 0; i < 36; i++) {
            if (client.player.getInventory().getStack(i).isOf(item)) return true;
        }
        return false;
    }

    private int findItem(MinecraftClient client, Item item) {
        for (int i = 0; i < 36; i++) {
            if (client.player.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    private int invToContainer(int invSlot) {
        if (invSlot < 9) return 36 + invSlot;
        return invSlot;
    }
}
