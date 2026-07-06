package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.Keybind;
import com.astraclient.gui.SilentInventoryScreen;
import com.astraclient.gui.SimulatedInventoryOverlay;
import com.astraclient.util.GhostSwap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public final class EasyUseModule extends Module {

    private static final class PendingSwap {
        final int sourceSlot;
        final int hotbarSlot;
        PendingSwap(int sourceSlot, int hotbarSlot) {
            this.sourceSlot = sourceSlot;
            this.hotbarSlot = hotbarSlot;
        }
    }

    private final BoolSetting simulateOpen = setting(new BoolSetting("Simulate Inventory Open", true, "Silently open inventory for quick-use operations"));
    private final BoolSetting ghostSwap = setting(new BoolSetting("Ghost Swap", true, "Server-side hotbar swap without changing selected slot clientside"));

    // Item toggles
    private final BoolSetting useSnowball = setting(new BoolSetting("Snowball", true, "Quick-use snowballs"));
    private final BoolSetting useEnderPearl = setting(new BoolSetting("Ender Pearl", true, "Quick-use ender pearls (Auto Pearl)"));
    private final BoolSetting useFishingRod = setting(new BoolSetting("Fishing Rod", true, "Quick-use fishing rods"));
    private final BoolSetting useLavaBucket = setting(new BoolSetting("Lava Bucket", true, "Quick-use lava buckets"));
    private final BoolSetting useWaterBucket = setting(new BoolSetting("Water Bucket", true, "Quick-use water buckets"));
    private final BoolSetting useGoldenApple = setting(new BoolSetting("Golden Apple", true, "Quick-use golden apples"));
    private final BoolSetting useEnchantedGoldenApple = setting(new BoolSetting("Enchanted Golden Apple", true, "Quick-use enchanted golden apples"));
    private final BoolSetting useCobweb = setting(new BoolSetting("Cobweb", true, "Quick-place cobwebs"));
    private final BoolSetting useWindCharge = setting(new BoolSetting("Wind Charge", true, "Quick-use wind charges"));

    // Delay settings
    private final IntSetting useDelay = setting(new IntSetting("Use Delay (ticks)", 0, 0, 30, 1, "Delay between uses in game ticks"));
    private final IntSetting swapBackDelayMin = setting(new IntSetting("Swap Back Delay Min (ticks)", 1, 0, 30, 1, "Minimum delay before swapping hotbar back after inventory use"));
    private final IntSetting swapBackDelayMax = setting(new IntSetting("Swap Back Delay Max (ticks)", 3, 0, 30, 1, "Maximum delay before swapping hotbar back after inventory use"));

    // Auto Pearl settings
    private final BoolSetting pearlRequireSpace = setting(new BoolSetting("Require Space Below", false, "Only throw pearl if there's space to land"));
    private final BoolSetting pearlAutoDisable = setting(new BoolSetting("Auto Disable After Use", false, "Disable module after throwing a pearl"));
    private final BoolSetting requireNoMovement = setting(new BoolSetting("Require No Movement", true, "Only use items when standing still"));
    private final BoolSetting cancelMovement = setting(new BoolSetting("Cancel Movement On Action", false, "Release WASD/jump/sneak while performing inventory actions"));
    private final BoolSetting autoBlink = setting(new BoolSetting("Auto-Blink", false, "Automatically enable Blink while using, then release packets on finish"));

    // State
    private boolean triggeredThisPress;
    private int useDelayTimer;
    private int swapBackDelayTimer;
    private int eatingTicks;
    private int hudVisibleTicks;
    private PendingSwap pendingSwap;
    private boolean fromInventory;
    private boolean movementCancelled;
    private int prevSelectedSlot = -1;
    private int pendingInvSlot = -1;
    private boolean autoBlinked;

    private static final Random RNG = new Random();
    private static EasyUseModule instance;
    private boolean registeredStartTick;

    public EasyUseModule() {
        super("EasyUse", "Quick-use utility items with a keybind.", Category.PLAYER);
        instance = this;
        setKeybind(Keybind.fromButton(GLFW.GLFW_MOUSE_BUTTON_MIDDLE));
    }

    public static EasyUseModule getInstance() { return instance; }

    public boolean isHudVisible() { return hudVisibleTicks > 0; }

    public static boolean isActiveWithSimulate() {
        EasyUseModule m = getInstance();
        return m != null && m.enabled() && m.simulateOpen.get() && m.isHudVisible();
    }

    @Override
    public void onEnable(MinecraftClient client) {
        SimulatedInventoryOverlay.register();
        useDelayTimer = 0;
        swapBackDelayTimer = 0;
        eatingTicks = 0;
        hudVisibleTicks = 0;
        triggeredThisPress = false;
        pendingSwap = null;
        fromInventory = false;
        movementCancelled = false;
        prevSelectedSlot = -1;
        pendingInvSlot = -1;
        autoBlinked = false;
        if (client.options != null) client.options.useKey.setPressed(false);
        if (autoBlink.get()) {
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null && !blink.enabled()) {
                blink.setEnabled(true);
                autoBlinked = true;
            }
        }
        if (!registeredStartTick) {
            ClientTickEvents.START_CLIENT_TICK.register(this::onStartTick);
            registeredStartTick = true;
        }
    }

    @Override
    public void onDisable(MinecraftClient client) {
        restoreMovement(client);
        restoreSwap(client);
        restoreSelectedSlot(client);
        useDelayTimer = 0;
        swapBackDelayTimer = 0;
        eatingTicks = 0;
        triggeredThisPress = false;
        if (autoBlinked) {
            autoBlinked = false;
            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null) blink.setEnabled(false);
        }
        if (client.options != null) client.options.useKey.setPressed(false);
    }

    private void onStartTick(MinecraftClient client) {
        if (!enabled() || client.player == null) return;
        // suppress movement BEFORE the game reads input each tick
        if (cancelMovement.get() && movementCancelled) {
            forceSuppressMovement(client);
        }
    }

    private void suppressMovement(MinecraftClient client) {
        if (!cancelMovement.get()) return;
        movementCancelled = true;
        forceSuppressMovement(client);
    }

    private void forceSuppressMovement(MinecraftClient client) {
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

    private void restoreSelectedSlot(MinecraftClient client) {
        if (prevSelectedSlot == -1) return;
        client.player.getInventory().setSelectedSlot(prevSelectedSlot);
        client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(prevSelectedSlot));
        prevSelectedSlot = -1;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        boolean keyPressed = keybind().isPressed();

        if (useDelayTimer > 0) useDelayTimer--;
        if (swapBackDelayTimer > 0) swapBackDelayTimer--;
        if (hudVisibleTicks > 0) hudVisibleTicks--;

        // Deferred action: movement was cancelled last tick, now execute
        if (pendingInvSlot != -1) {
            int slot = pendingInvSlot;
            pendingInvSlot = -1;
            quickUseFromInventory(client, slot);
            return;
        }

        if (eatingTicks > 0) {
            eatingTicks--;
            if (eatingTicks > 0) {
                client.options.useKey.setPressed(true);
            } else {
                client.options.useKey.setPressed(false);
            }
        }

        if (eatingTicks == 0) {
            restoreSelectedSlot(client);
            if (fromInventory && swapBackDelayTimer == 0 && pendingSwap != null) {
                restoreSwap(client);
                restoreMovement(client);
            }
        }

        if (!keyPressed) {
            triggeredThisPress = false;
            if (eatingTicks == 0 && swapBackDelayTimer == 0 && pendingSwap == null) {
                restoreMovement(client);
            }
            return;
        }
        if (triggeredThisPress) return;
        triggeredThisPress = true;

        if (eatingTicks > 0) return;
        if (useDelayTimer > 0) return;

        if (useHeldItem(client)) return;

        int invSlot = findInMainInventory(client);
        if (invSlot != -1) {
            if (invSlot >= 9 && cancelMovement.get()) {
                suppressMovement(client);
                pendingInvSlot = invSlot;
                return;
            }
            quickUseFromInventory(client, invSlot);
        }
    }

    private boolean useHeldItem(MinecraftClient client) {
        ItemStack held = client.player.getMainHandStack();
        Item heldItem = held.getItem();

        if (heldItem == Items.ENDER_PEARL && useEnderPearl.get()) {
            if (canThrowPearl(client)) {
                useItem(client, Hand.MAIN_HAND);
                useDelayTimer = useDelay.get();
                if (pearlAutoDisable.get()) setEnabled(false);
                return true;
            }
            // Can't throw pearl — fall through to search inventory
            return false;
        }

        if (heldItem == Items.LAVA_BUCKET && useLavaBucket.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }
        if (heldItem == Items.WATER_BUCKET && useWaterBucket.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }

        if (heldItem == Items.SNOWBALL && useSnowball.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }
        if (heldItem == Items.FISHING_ROD && useFishingRod.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }

        if ((heldItem == Items.GOLDEN_APPLE && useGoldenApple.get()) ||
            (heldItem == Items.ENCHANTED_GOLDEN_APPLE && useEnchantedGoldenApple.get())) {
            client.options.useKey.setPressed(true);
            eatingTicks = 32;
            useDelayTimer = useDelay.get();
            return true;
        }

        if (heldItem == Items.COBWEB && useCobweb.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }

        if (heldItem == Items.WIND_CHARGE && useWindCharge.get()) {
            useItem(client, Hand.MAIN_HAND);
            useDelayTimer = useDelay.get();
            return true;
        }

        return false;
    }

    private int findInMainInventory(MinecraftClient client) {
        int selected = client.player.getInventory().getSelectedSlot();
        // Search hotbar first (excluding the held slot)
        for (int i = 0; i < 9; i++) {
            if (i == selected) continue;
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (isUsableItem(stack.getItem())) return i;
        }
        // Then search main inventory
        for (int i = 9; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            if (isUsableItem(stack.getItem())) return i;
        }
        return -1;
    }

    private boolean isUsableItem(Item item) {
        if (item == Items.SNOWBALL && useSnowball.get()) return true;
        if (item == Items.ENDER_PEARL && useEnderPearl.get()) return true;
        if (item == Items.FISHING_ROD && useFishingRod.get()) return true;
        if (item == Items.LAVA_BUCKET && useLavaBucket.get()) return true;
        if (item == Items.WATER_BUCKET && useWaterBucket.get()) return true;
        if (item == Items.GOLDEN_APPLE && useGoldenApple.get()) return true;
        if (item == Items.ENCHANTED_GOLDEN_APPLE && useEnchantedGoldenApple.get()) return true;
        if (item == Items.COBWEB && useCobweb.get()) return true;
        if (item == Items.WIND_CHARGE && useWindCharge.get()) return true;
        return false;
    }

    private int findEmptyHotbarSlot(MinecraftClient client) {
        for (int i = 0; i < 9; i++) {
            if (client.player.getInventory().getStack(i).isEmpty()) return i;
        }
        return -1;
    }

    private int getSwapBackDelay() {
        int min = Math.min(swapBackDelayMin.get(), swapBackDelayMax.get());
        int max = Math.max(swapBackDelayMin.get(), swapBackDelayMax.get());
        if (min >= max) return min;
        return min + RNG.nextInt(max - min + 1);
    }

    private void quickUseFromInventory(MinecraftClient client, int invSlot) {
        if (!simulateOpen.get()) return;

        ItemStack stack = client.player.getInventory().getStack(invSlot);
        Item item = stack.getItem();
        boolean isGapple = item == Items.GOLDEN_APPLE || item == Items.ENCHANTED_GOLDEN_APPLE;

        // Item is already in the hotbar — just switch the selected slot (no item swap)
        // Hotbar items need no movement suppression and skip the require-no-movement check
        if (invSlot < 9) {

            if (prevSelectedSlot == -1) {
                prevSelectedSlot = client.player.getInventory().getSelectedSlot();
            }

            if (ghostSwap.get()) {
                // Ghost swap: only send server-side packet, don't change client visual slot
                client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(invSlot));
            } else {
                client.player.getInventory().setSelectedSlot(invSlot);
                client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(invSlot));
            }

            if (isGapple) {
                client.options.useKey.setPressed(true);
                eatingTicks = 32;
            } else {
                useItem(client, Hand.MAIN_HAND);
                if (ghostSwap.get()) restoreSelectedSlot(client);
            }
            useDelayTimer = useDelay.get();
            return;
        }

        // Item is in the main inventory — requires inventory interaction
        if (requireNoMovement.get() && GhostSwap.isMovementPressed()) return;
        if (cancelMovement.get()) suppressMovement(client);

        if (prevSelectedSlot == -1) {
            prevSelectedSlot = client.player.getInventory().getSelectedSlot();
        }

        // Prefer an empty hotbar slot so the held slot isn't disrupted
        int targetSlot = findEmptyHotbarSlot(client);
        if (targetSlot == -1) targetSlot = prevSelectedSlot;

        int syncId = client.player.playerScreenHandler.syncId;
        var screenHandler = client.player.currentScreenHandler;
        if (!screenHandler.getCursorStack().isEmpty()) {
            client.interactionManager.clickSlot(syncId, -999, 0, SlotActionType.PICKUP, client.player);
        }

        client.currentScreen = SilentInventoryScreen.getInstance();
        hudVisibleTicks = 4;

        // 3-click swap: inventory item → targetSlot
        int contSlot = containerSlot(invSlot);
        client.interactionManager.clickSlot(syncId, contSlot, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, 36 + targetSlot, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, contSlot, 0, SlotActionType.PICKUP, client.player);

        if (!screenHandler.getCursorStack().isEmpty()) {
            client.interactionManager.clickSlot(syncId, -999, 0, SlotActionType.PICKUP, client.player);
        }
        client.currentScreen = null;

        pendingSwap = new PendingSwap(invSlot, targetSlot);
        fromInventory = true;

        // Ghost-switch to the target slot (or set it visually)
        if (ghostSwap.get()) {
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(targetSlot));
        } else {
            client.player.getInventory().setSelectedSlot(targetSlot);
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(targetSlot));
        }

        if (isGapple) {
            client.options.useKey.setPressed(true);
            eatingTicks = 32;
        } else {
            useItem(client, Hand.MAIN_HAND);
        }

        swapBackDelayTimer = getSwapBackDelay();
    }

    private void restoreSwap(MinecraftClient client) {
        if (pendingSwap == null) return;

        int syncId = client.player.playerScreenHandler.syncId;
        int contHotbarSlot = 36 + pendingSwap.hotbarSlot;
        int sourceContainer = containerSlot(pendingSwap.sourceSlot);

        if (client.currentScreen == null) {
            client.currentScreen = SilentInventoryScreen.getInstance();
        }

        // Reverse the swap: pick up from hotbar, place back to source, place swapped item back
        client.interactionManager.clickSlot(syncId, contHotbarSlot, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, sourceContainer, 0, SlotActionType.PICKUP, client.player);
        client.interactionManager.clickSlot(syncId, contHotbarSlot, 0, SlotActionType.PICKUP, client.player);

        client.currentScreen = null;
        pendingSwap = null;
        fromInventory = false;
    }

    private int containerSlot(int slot) {
        if (slot < 9) return 36 + slot;
        return slot;
    }

    private boolean canThrowPearl(MinecraftClient client) {
        if (!pearlRequireSpace.get()) return true;
        // Check if there's space below to land
        return !client.world.getBlockState(client.player.getBlockPos().down()).isAir();
    }

    private void useItem(MinecraftClient client, Hand hand) {
        client.interactionManager.interactItem(client.player, hand);
        client.player.swingHand(hand);
    }
}