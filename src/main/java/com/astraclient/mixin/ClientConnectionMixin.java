package com.astraclient.mixin;

import com.astraclient.AstraClient;
import com.astraclient.client.ProtocolManager;
import com.astraclient.module.impl.combat.BacktrackHandler;
import com.astraclient.module.impl.combat.LagRangeHandler;
import com.astraclient.module.impl.movement.BlinkModule;
import com.astraclient.module.impl.movement.VClipModule;
import com.astraclient.module.impl.movement.HClipModule;
import com.astraclient.module.impl.player.AutoFishHandler;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.handshake.HandshakeC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {
    @Unique private static final ThreadLocal<Boolean> SENDING_SPOOFED = ThreadLocal.withInitial(() -> false);

    @Inject(method = "channelRead0", at = @At("HEAD"), cancellable = true)
    private void onChannelRead(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        ClientConnection self = (ClientConnection)(Object)this;
        BacktrackHandler btHandler = BacktrackHandler.getInstance();
        if (btHandler != null && btHandler.interceptInbound(packet, self.getPacketListener())) {
            ci.cancel();
        }
        AutoFishHandler afHandler = AutoFishHandler.getInstance();
        if (afHandler != null) {
            afHandler.interceptInbound(packet, self.getPacketListener());
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void onSend(Packet<?> packet, CallbackInfo ci) {
        if (SENDING_SPOOFED.get()) {
            SENDING_SPOOFED.set(false);
            return;
        }

        if (packet instanceof HandshakeC2SPacket handshake) {
            ProtocolManager pm = ProtocolManager.getInstance();
            if (pm.shouldSpoof()) {
                ci.cancel();
                SENDING_SPOOFED.set(true);
                ((ClientConnection)(Object)this).send(new HandshakeC2SPacket(
                    pm.getProtocol(),
                    handshake.address(),
                    handshake.port(),
                    handshake.intendedState()
                ));
                return;
            }
        }

        if (packet instanceof PlayerMoveC2SPacket movePacket) {
            LagRangeHandler lagRange = LagRangeHandler.getInstance();
            if (lagRange != null && lagRange.interceptOutbound(packet)) {
                ci.cancel();
                return;
            }

            BlinkModule blink = BlinkModule.getInstance();
            if (blink != null && blink.shouldCancel(movePacket)) {
                ci.cancel();
                return;
            }
            VClipModule vclip = VClipModule.getInstance();
            if (vclip != null && vclip.shouldCancel(movePacket)) {
                ci.cancel();
                return;
            }
            HClipModule hclip = HClipModule.getInstance();
            if (hclip != null && hclip.shouldCancel(movePacket)) {
                ci.cancel();
            }
        }

        if (packet instanceof KeepAliveC2SPacket || packet instanceof CommonPongC2SPacket) {
            LagRangeHandler lagRange = LagRangeHandler.getInstance();
            if (lagRange != null && lagRange.interceptOutbound(packet)) {
                ci.cancel();
                return;
            }
        }

    }
}
