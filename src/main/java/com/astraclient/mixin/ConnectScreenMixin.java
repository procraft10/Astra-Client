package com.astraclient.mixin;

import com.astraclient.gui.LoadingState;
import com.astraclient.theme.ThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    @Unique private boolean astra$cancelHovered;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingState.updateProgress(0.5f);
        LoadingState.setTaskText("Connecting...");
        LoadingState.render(context, mouseX, mouseY, delta, (ConnectScreen)(Object)this);

        int centerX = ((Screen)(Object)this).width / 2;
        int cancelY = (int)(((Screen)(Object)this).height * 0.82f);
        int btnW = 100;
        int btnH = 20;

        astra$cancelHovered = mouseX >= centerX - btnW / 2 && mouseX <= centerX + btnW / 2
                && mouseY >= cancelY && mouseY <= cancelY + btnH;

        int accent = ThemeManager.accent();
        int btnColor = astra$cancelHovered ? accent : ThemeManager.darkAccent();
        int panelBg = ThemeManager.panel();
        context.fill(centerX - btnW / 2 - 1, cancelY - 1, centerX + btnW / 2 + 1, cancelY + btnH + 1, 0xFF000000);
        context.fill(centerX - btnW / 2, cancelY, centerX + btnW / 2, cancelY + btnH, btnColor);

        String cancelText = "Cancel";
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, cancelText,
                centerX - MinecraftClient.getInstance().textRenderer.getWidth(cancelText) / 2,
                cancelY + (btnH - 8) / 2, 0xFFFFFFFF);

        ci.cancel();
    }
}
