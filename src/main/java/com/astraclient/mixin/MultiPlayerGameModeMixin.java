package com.astraclient.mixin;

import com.astraclient.AstraClient;
import com.astraclient.module.Module;
import com.astraclient.module.impl.combat.AttributeSwapModule;
import com.astraclient.module.impl.combat.MaceDamageModule;
import com.astraclient.module.impl.misc.PacketMineModule;
import com.astraclient.module.impl.player.AutoToolModule;
import com.astraclient.module.impl.world.BrushModule;
import com.astraclient.module.impl.world.FakeBlockManager;
import com.astraclient.module.impl.visual.TargetHUDModule;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "attackBlock", at = @At("HEAD"), cancellable = true)
    private void onAttackBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();

        AutoToolModule autoTool = AutoToolModule.getInstance();
        if (autoTool != null && client.world != null) {
            autoTool.onAttackBlock(pos, client.world.getBlockState(pos), client);
        }

        PacketMineModule packetMine = PacketMineModule.getInstance();
        if (packetMine != null && packetMine.enabled()) {
            if (packetMine.onStartDestroyBlock(pos, direction)) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }

        BrushModule brush = BrushModule.getInstance();
        if (brush != null && brush.enabled()) {
            FakeBlockManager fbm = FakeBlockManager.getInstance();
            if (!fbm.hasOverride(pos)) {
                fbm.setBlock(pos, Blocks.AIR.getDefaultState());
                client.interactionManager.breakBlock(pos);
                if (client.player != null) {
                    client.player.swingHand(Hand.MAIN_HAND);
                }
            }
            cir.setReturnValue(true);
            cir.cancel();
        }
    }

    @Inject(method = "updateBlockBreakingProgress", at = @At("HEAD"), cancellable = true)
    private void onUpdateBlockBreakingProgress(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        BrushModule brush = BrushModule.getInstance();
        if (brush != null && brush.enabled()) {
            FakeBlockManager fbm = FakeBlockManager.getInstance();
            if (!fbm.hasOverride(pos)) {
                fbm.setBlock(pos, Blocks.AIR.getDefaultState());
                MinecraftClient client = MinecraftClient.getInstance();
                client.interactionManager.breakBlock(pos);
                if (client.player != null) {
                    client.player.swingHand(Hand.MAIN_HAND);
                }
            }
            cir.setReturnValue(true);
            cir.cancel();
        }
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void onInteractBlock(ClientPlayerEntity player, Hand hand, BlockHitResult hitResult, CallbackInfoReturnable<ActionResult> cir) {
        BrushModule brush = BrushModule.getInstance();
        if (brush != null && brush.enabled()) {
            BlockPos placePos = hitResult.getBlockPos().offset(hitResult.getSide());
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.world != null) {
                Chunk chunk = client.world.getChunk(placePos);
                BlockState realState = chunk != null ? chunk.getBlockState(placePos) : Blocks.AIR.getDefaultState();
                if (realState.isReplaceable()) {
                    FakeBlockManager.getInstance().setBlock(placePos, brush.getSelectedBlock());
                    player.swingHand(hand);
                }
            }
            cir.setReturnValue(ActionResult.SUCCESS);
            cir.cancel();
        }
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void onAttackEntity(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (target instanceof LivingEntity le) {
            TargetHUDModule.setLastHit(le);
        }
        AttributeSwapModule attrSwap = AttributeSwapModule.getInstance();
        if (attrSwap != null && attrSwap.enabled()) {
            attrSwap.onAttack(target);
        }
        AutoToolModule autoTool = AutoToolModule.getInstance();
        if (autoTool != null && autoTool.enabled()) {
            autoTool.onAttackEntity(MinecraftClient.getInstance());
        }
        MaceDamageModule maceDamage = MaceDamageModule.getInstance();
        if (maceDamage != null && maceDamage.enabled()) {
            maceDamage.onPreAttack(MinecraftClient.getInstance());
        }
    }

}
