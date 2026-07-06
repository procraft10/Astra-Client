package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProgressScreen.class)
public class ProgressScreenMixin {
    @Shadow private Text title;
    @Shadow private Text task;
    @Shadow private int progress;

    @Unique
    private boolean activated;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        if (!activated) {
            LoadingState.activate();
            LoadingState.clearButton();
            activated = true;
        }
        LoadingState.setProgress(progress / 100f, title != null ? title.getString() : null, task != null ? task.getString() : null);
        Screen self = (Screen) (Object) this;
        LoadingState.render(ctx, self.width, self.height, delta, mx, my);
        ci.cancel();
    }
}