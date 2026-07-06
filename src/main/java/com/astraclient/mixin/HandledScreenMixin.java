package com.astraclient.mixin;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class HandledScreenMixin {
    @Unique
    private static final Identifier ASTRA_LOGO = Identifier.of("astra-client", "textures/gui/logo.png");

    @Inject(method = "render", at = @At("TAIL"))
    private void onRenderTail(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        int logoSize = 48;
        int x = self.width - logoSize - 6;
        int y = self.height - logoSize - 6;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ASTRA_LOGO, x, y, logoSize, logoSize, 0, 0, logoSize, logoSize, logoSize, logoSize);
    }
}
