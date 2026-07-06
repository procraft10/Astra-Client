package com.astraclient.mixin;

import com.astraclient.client.ProtocolManager;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class WindowTitleMixin {
    @Inject(method = "updateWindowTitle", at = @At("HEAD"), cancellable = true)
    private void onUpdateWindowTitle(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.class.cast(this);
        String base = "Astra Client V1.5";
        ProtocolManager pm = ProtocolManager.getInstance();
        if (pm.shouldSpoof()) {
            int proto = pm.getProtocol();
            String ver;
            if (proto >= 770) ver = "1.21.11";
            else if (proto >= 769) ver = "1.21.10";
            else if (proto >= 767) ver = "1.21.1";
            else if (proto >= 766) ver = "1.21";
            else if (proto >= 765) ver = "1.20.4";
            else if (proto >= 763) ver = "1.20.1";
            else if (proto >= 762) ver = "1.19.4";
            else if (proto >= 760) ver = "1.19.2";
            else if (proto >= 758) ver = "1.18.2";
            else if (proto >= 756) ver = "1.17.1";
            else if (proto >= 754) ver = "1.16.5";
            else if (proto >= 578) ver = "1.15.2";
            else if (proto >= 498) ver = "1.14.4";
            else if (proto >= 340) ver = "1.12.2";
            else if (proto >= 47) ver = "1.8.9";
            else ver = "?" + proto;
            client.getWindow().setTitle(base + " | " + ver);
        } else {
            client.getWindow().setTitle(base);
        }
        ci.cancel();
    }
}
