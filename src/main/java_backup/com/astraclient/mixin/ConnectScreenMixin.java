package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_412;
import net.minecraft.class_437;
import net.minecraft.class_2535;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(class_412.class)
public abstract class ConnectScreenMixin {
    @Shadow volatile boolean field_2409;
    @Shadow volatile class_2535 field_2411;
    private boolean astra$cancelHovered;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(class_332 context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingState.updateProgress(0.5f);
        LoadingState.setTaskText("Connecting...");
        LoadingState.render(context, mouseX, mouseY, delta, (class_412)(Object)this);

        int centerX = ((class_437)(Object)this).field_22789 / 2;
        int cancelY = (int)(((class_437)(Object)this).field_22790 * 0.82f);
        int btnW = 100;
        int btnH = 20;

        astra$cancelHovered = mouseX >= centerX - btnW / 2 && mouseX <= centerX + btnW / 2
                && mouseY >= cancelY && mouseY <= cancelY + btnH;

        int btnColor = astra$cancelHovered ? 0xFFCC4444 : 0xFF881111;
        context.method_25294(centerX - btnW / 2 - 1, cancelY - 1, centerX + btnW / 2 + 1, cancelY + btnH + 1, 0xFF000000);
        context.method_25294(centerX - btnW / 2, cancelY, centerX + btnW / 2, cancelY + btnH, btnColor);

        String cancelText = "Cancel";
        context.method_25303(((class_437)(Object)this).field_22787.field_1772, cancelText,
                centerX - ((class_437)(Object)this).field_22787.field_1772.method_1727(cancelText) / 2,
                cancelY + (btnH - 8) / 2, 0xFFFFFFFF);

        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(class_11909 click, boolean doubled, CallbackInfoReturnable<Boolean> ci) {
        int centerX = ((class_437)(Object)this).field_22789 / 2;
        int cancelY = (int)(((class_437)(Object)this).field_22790 * 0.82f);
        int btnW = 100;
        int btnH = 20;

        double mx = click.comp_4798();
        double my = click.comp_4799();

        if (mx >= centerX - btnW / 2 && mx <= centerX + btnW / 2
                && my >= cancelY && my <= cancelY + btnH) {
            if (field_2411 != null) {
                field_2411.method_10747(class_2561.method_43470("Cancelled"));
            }
            field_2409 = true;
            ci.setReturnValue(true);
            ci.cancel();
        }
    }
}
