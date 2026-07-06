package com.astraclient.mixin;

import com.astraclient.module.impl.misc.ClientSpooferModule;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.BrandCustomPayload;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CustomPayloadC2SPacket;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public abstract class ClientBrandSpooferMixin {
    @Unique
    private static final Identifier BRAND_ID = Identifier.of("minecraft", "brand");
    @Unique
    private boolean astraSpoofing;

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void onSend(Packet<?> packet, CallbackInfo ci) {
        if (astraSpoofing) return;
        if (packet instanceof CustomPayloadC2SPacket custom && custom.payload().getId().equals(BRAND_ID)) {
            ClientSpooferModule module = ClientSpooferModule.getInstance();
            if (module != null && module.shouldSpoof()) {
                ci.cancel();
                astraSpoofing = true;
                ((ClientConnection) (Object) this).send(new CustomPayloadC2SPacket(new BrandCustomPayload(module.getSpoofedBrand())));
                astraSpoofing = false;
            }
        }
    }
}
