package com.astraclient.mixin;

import com.astraclient.account.AccountManagerScreen;
import net.minecraft.class_10799;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_442;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_442.class)
public abstract class TitleScreenMixin extends net.minecraft.class_437 {
    private static final class_2960 ASTRA_LOGO = class_2960.method_60655("astra-client", "textures/gui/logo.png");

    protected TitleScreenMixin(class_2561 title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void astra$addAccountButton(CallbackInfo ci) {
        method_37063(class_4185.method_46430(class_2561.method_43470("Astra Accounts"), button -> {
            if (field_22787 != null) {
                field_22787.method_1507(new AccountManagerScreen(this));
            }
        }).method_46434(field_22789 / 2 - 100, field_22790 / 4 + 132, 200, 20).method_46431());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void astra$drawLogo(class_332 context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        int logoWidth = Math.min(320, field_22789 - 64);
        int logoHeight = Math.max(1, logoWidth * 936 / 1728);
        int logoX = (field_22789 - logoWidth) / 2;
        int logoY = 12;
        context.method_25294(logoX - 6, logoY - 6, logoX + logoWidth + 6, logoY + logoHeight + 6, 0xFF071221);
        context.method_25290(class_10799.field_56883, ASTRA_LOGO, logoX, logoY, 0.0f, 0.0f, logoWidth, logoHeight, logoWidth, logoHeight);
    }
}
