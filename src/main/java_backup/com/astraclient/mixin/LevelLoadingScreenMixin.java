package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.class_332;
import net.minecraft.class_3928;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_3928.class)
public abstract class LevelLoadingScreenMixin {
    @Shadow private float field_61632;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(class_332 context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingState.updateProgress(field_61632);
        LoadingState.setTaskText("Loading world...");
        LoadingState.render(context, mouseX, mouseY, delta, (class_3928)(Object)this);
        ci.cancel();
    }
}
