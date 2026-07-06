package com.astraclient.mixin;

import com.astraclient.gui.AstraButtonStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClickableWidget.class)
public abstract class AstraButtonMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!((Object)this instanceof ButtonWidget)) return;
        Screen screen = MinecraftClient.getInstance().currentScreen;
        if (!(screen instanceof SelectWorldScreen || screen instanceof MultiplayerScreen)) return;

        ClickableWidget self = (ClickableWidget)(Object)this;
        int x = self.getX();
        int y = self.getY();
        int w = self.getWidth();
        int h = self.getHeight();
        // Compute hover from mouse position since we cancel render before hovered field is updated
        boolean hovered = self.isMouseOver(mouseX, mouseY);
        Text message = self.getMessage();

        AstraButtonStyle.drawButton(context, x, y, w, h, hovered);
        AstraButtonStyle.drawCenteredText(context, message, x, y, w, h, hovered);
        ci.cancel();
    }
}
