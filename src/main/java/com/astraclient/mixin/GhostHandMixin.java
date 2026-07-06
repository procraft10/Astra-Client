package com.astraclient.mixin;

import com.astraclient.module.impl.combat.ReachModule;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MinecraftClient.class)
public abstract class GhostHandMixin {
    @Redirect(method = "doItemUse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult redirectInteractBlock(ClientPlayerInteractionManager manager, ClientPlayerEntity player, Hand hand, BlockHitResult hitResult) {
        ReachModule reach = ReachModule.getInstance();
        if (reach != null && reach.canGhostHand()) {
            BlockPos pos = hitResult.getBlockPos();
            BlockState state = MinecraftClient.getInstance().world.getBlockState(pos);
            if (reach.isGhostTarget(state.getBlock())) {
                Vec3d eyes = player.getEyePos();
                Vec3d target = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                BlockHitResult wallHit = MinecraftClient.getInstance().world.raycast(new RaycastContext(eyes, target, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
                if (wallHit != null && wallHit.getType() == HitResult.Type.BLOCK && !wallHit.getBlockPos().equals(pos)) {
                    Vec3d center = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                    BlockHitResult ghostResult = new BlockHitResult(center, Direction.UP, pos, false);
                    return manager.interactBlock(player, hand, ghostResult);
                }
            }
        }
        return manager.interactBlock(player, hand, hitResult);
    }
}
