package com.astraclient.mixin;

import net.minecraft.client.util.Icons;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.InputStream;

@Mixin(Icons.class)
public class WindowIconMixin {
    @Redirect(method = "getIcons", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Icons;getIcon(Lnet/minecraft/resource/ResourcePack;Ljava/lang/String;)Lnet/minecraft/resource/InputSupplier;"))
    private InputSupplier<InputStream> redirectGetIcon(Icons instance, ResourcePack pack, String fileName) {
        return () -> WindowIconMixin.class.getResourceAsStream("/assets/astra-client/icons/" + fileName);
    }

    @Redirect(method = "getMacIcon", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Icons;getIcon(Lnet/minecraft/resource/ResourcePack;Ljava/lang/String;)Lnet/minecraft/resource/InputSupplier;"))
    private InputSupplier<InputStream> redirectMacIcon(Icons instance, ResourcePack pack, String fileName) {
        return () -> WindowIconMixin.class.getResourceAsStream("/assets/astra-client/icons/icon_256x256.png");
    }
}
