package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

public final class PacketMineModule extends Module {

    public enum Mode {
        Normal, Instant
    }

    private final EnumSetting<Mode> mode = setting(new EnumSetting<>("Mode", Mode.Normal, Mode.class, "Packet mining mode selection"));
    private final IntSetting delay = setting(new IntSetting("Delay", 1, 0, 20, "Tick delay before starting to mine"));
    private final BoolSetting rotate = setting(new BoolSetting("Rotate", false, "Rotates toward block when mining"));
    private final BoolSetting autoSwitch = setting(new BoolSetting("Auto switch", false, "Auto-switches to best tool"));
    private final BoolSetting notOnUse = setting(new BoolSetting("Not on use", true, "Skips auto-switch while using item"));
    private final BoolSetting obscure = setting(new BoolSetting("Obscure progress", false, "Hides mining progress from server"));

    private static PacketMineModule instance;

    public static PacketMineModule getInstance() { return instance; }

    private final List<MyBlock> blocks = new ArrayList<>();
    private boolean swapped;
    private boolean shouldUpdateSlot;

    public PacketMineModule() {
        super("PacketMine", "Sends packets to mine blocks instantly.", Category.MISC);
        instance = this;
    }

    @Override
    public void onEnable(MinecraftClient client) {
        swapped = false;
        shouldUpdateSlot = false;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || client.interactionManager == null) return;

        blocks.removeIf(b -> b.shouldRemove(client));

        if (shouldUpdateSlot) {
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(client.player.getInventory().getSelectedSlot()));
            shouldUpdateSlot = false;
            swapped = false;
        }

        if (!blocks.isEmpty()) {
            MyBlock block = blocks.getFirst();
            block.mine(client);

            if (block.mining && !swapped && autoSwitch.get() && (!client.player.isUsingItem() || !notOnUse.get())) {
                int bestSlot = findBestToolSlot(client, block.state);
                if (bestSlot != -1 && bestSlot != client.player.getInventory().getSelectedSlot()) {
                    client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(bestSlot));
                    swapped = true;
                    shouldUpdateSlot = true;
                }
            }
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        blocks.clear();
        swapped = false;
        if (shouldUpdateSlot && client.player != null && client.player.networkHandler != null) {
            client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(client.player.getInventory().getSelectedSlot()));
            shouldUpdateSlot = false;
        }
    }

    public boolean onStartDestroyBlock(BlockPos pos, Direction dir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || !enabled()) return false;
        BlockState state = client.world.getBlockState(pos);
        if (state.isAir() || state.getHardness(client.world, pos) < 0) return false;

        for (MyBlock b : blocks) {
            if (b.pos.equals(pos)) return true;
        }

        swapped = false;

        Mode currentMode = mode.get();
        if (currentMode == Mode.Instant) {
            MyBlock block = new MyBlock(pos, dir, state, 0, false, false, true);
            block.mining = true;
            block.sendBurst(client);
            blocks.add(block);
        } else {
            blocks.add(new MyBlock(pos, dir, state, delay.get(), rotate.get(), obscure.get(), false));
        }
        return true;
    }

    public boolean isMiningBlock(BlockPos pos) {
        for (MyBlock b : blocks) {
            if (b.pos.equals(pos)) return true;
        }
        return false;
    }

    private int findBestToolSlot(MinecraftClient client, BlockState state) {
        int best = -1;
        float bestSpeed = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        return best;
    }

    private static class MyBlock {
        final BlockPos pos;
        final Direction direction;
        final BlockState state;
        final Block block;
        final int delay;
        final boolean doRotate;
        final boolean doObscure;
        final boolean instant;
        int timer;
        boolean mining;
        int startTime;

        MyBlock(BlockPos pos, Direction dir, BlockState state, int delay, boolean doRotate, boolean doObscure, boolean instant) {
            this.pos = pos;
            this.direction = dir;
            this.state = state;
            this.block = state.getBlock();
            this.delay = delay;
            this.doRotate = doRotate;
            this.doObscure = doObscure;
            this.instant = instant;
            this.timer = delay;
        }

        void mine(MinecraftClient client) {
            if (client.player == null || client.interactionManager == null || client.world == null) return;

            if (instant) {
                sendBurst(client);
                return;
            }

            if (timer <= 0) {
                if (!mining) {
                    if (doRotate) {
                        double dx = pos.getX() + 0.5 - client.player.getX();
                        double dy = pos.getY() + 0.5 - client.player.getEyeY();
                        double dz = pos.getZ() + 0.5 - client.player.getZ();
                        double dist = Math.sqrt(dx * dx + dz * dz);
                        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
                        float pitch = (float) -Math.toDegrees(Math.atan2(dy, dist));
                        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, client.player.isOnGround(), client.player.horizontalCollision));
                    }

                    sendBurst(client);

                    mining = true;
                    startTime = client.player.age;
                }
            } else {
                timer--;
            }

            if (mining && doObscure && client.player.networkHandler != null) {
                client.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.ABORT_DESTROY_BLOCK, pos, direction));
            }
        }

        void sendBurst(MinecraftClient client) {
            if (client.player == null || client.interactionManager == null || client.world == null) return;
            client.interactionManager.sendSequencedPacket(client.world, seq -> new PlayerActionC2SPacket(Action.START_DESTROY_BLOCK, pos, direction, seq));
            client.interactionManager.sendSequencedPacket(client.world, seq -> new PlayerActionC2SPacket(Action.STOP_DESTROY_BLOCK, pos, direction, seq));
        }

        boolean shouldRemove(MinecraftClient client) {
            if (client.world == null || client.player == null) return true;
            BlockState current = client.world.getBlockState(pos);
            if (current.getBlock() != block) return true;
            double dist = client.player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (dist > MathHelper.square(client.player.getBlockInteractionRange())) return true;
            if (instant) return false;
            return mining && client.player.age - startTime > 100;
        }
    }
}
