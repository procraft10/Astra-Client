package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Shadow private Text status;
    @Shadow private Screen parent;

    @Unique
    private boolean activated;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        if (!activated) {
            LoadingState.activate();
            LoadingState.setCancelButton("Cancel", () -> {
                MinecraftClient client = MinecraftClient.getInstance();
                client.setScreen(parent);
            });
            activated = true;
        }
        LoadingState.setProgress(0f, "Connecting...", status != null ? status.getString() : null);
        Screen self = (Screen) (Object) this;
        LoadingState.render(ctx, self.width, self.height, delta, mx, my);
        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(double mx, double my, int button, CallbackInfoReturnable<Boolean> ci) {
        if (LoadingState.handleClick(mx, my)) {
            ci.setReturnValue(true);
        }
    }
}