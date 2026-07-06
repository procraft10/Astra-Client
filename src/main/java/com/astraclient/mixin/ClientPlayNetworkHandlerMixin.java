package com.astraclient.mixin;

import com.astraclient.module.impl.combat.VelocityModule;
import com.astraclient.module.impl.misc.AutoCensorModule;
import com.astraclient.module.impl.movement.BoostModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    private boolean astra_censoring;

    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
    private void onEntityVelocityUpdate(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        if (packet.getEntityId() != client.player.getId()) return;

        VelocityModule vmod = VelocityModule.getInstance();
        if (vmod != null && vmod.enabled()) {
            client.player.setVelocity(vmod.apply(packet.getVelocity()));
            ci.cancel();
            return;
        }

        BoostModule bmod = BoostModule.getInstance();
        if (bmod == null || !bmod.enabled() || !bmod.hasRecentWindCharge()) return;

        if (bmod.isCancelMode()) {
            client.player.setVelocity(new Vec3d(packet.getVelocity().x, 0, packet.getVelocity().z));
            ci.cancel();
        } else {
            bmod.queueHorizontalBoost(client);
        }
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void onExplosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        BoostModule bmod = BoostModule.getInstance();
        if (bmod == null || !bmod.enabled() || !bmod.hasRecentWindCharge()) return;

        if (bmod.isCancelMode()) {
            Vec3d vel = client.player.getVelocity();
            client.player.setVelocity(new Vec3d(vel.x, 0, vel.z));
        } else {
            bmod.queueHorizontalBoost(client);
        }
    }

    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void onSendChatMessage(String message, CallbackInfo ci) {
        if (astra_censoring) return;
        String censored = AutoCensorModule.censor(message);
        if (censored != message) {
            astra_censoring = true;
            ((ClientPlayNetworkHandler)(Object)this).sendChatMessage(censored);
            astra_censoring = false;
            ci.cancel();
        }
    }
}
