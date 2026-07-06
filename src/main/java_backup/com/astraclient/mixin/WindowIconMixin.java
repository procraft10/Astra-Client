package com.astraclient.mixin;

import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_442;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.InputStream;

@Mixin(class_310.class)
public abstract class WindowIconMixin {
    @Redirect(method = "method_1574", at = @At(value = "INVOKE", target = "Ljava/lang/Class;getResourceAsStream(Ljava/lang/String;)Ljava/io/InputStream;"))
    private InputStream redirectMacIcon(Class<?> cls, String path) {
        InputStream custom = getClass().getResourceAsStream("/assets/astra-client/icon_256x256.png");
        if (custom != null) return custom;
        return cls.getResourceAsStream(path);
    }
}
