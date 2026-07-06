package com.astraclient.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
    @Unique private static final Identifier BG = Identifier.of("astra-client", "textures/gui/multiplayer_background.png");

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void onRenderBackground(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!((Object)this instanceof MultiplayerScreen)) return;
        Screen self = (Screen)(Object)this;
        context.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, BG, 0, 0, 0.0f, 0.0f, self.width, self.height, self.width, self.height);
        ci.cancel();
    }
}
