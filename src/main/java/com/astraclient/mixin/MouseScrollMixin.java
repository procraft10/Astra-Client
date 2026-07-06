package com.astraclient.mixin;

import com.astraclient.module.impl.misc.BetterChatModule;
import com.astraclient.module.impl.visual.ZoomModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseScrollMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void onScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        ZoomModule zoom = ZoomModule.getInstance();
        if (zoom != null && zoom.shouldHandleScroll() && vertical != 0) {
            zoom.onScroll(vertical);
            ci.cancel();
        }
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void onMouseButton(long window, MouseInput input, int action, CallbackInfo ci) {
        if (input.button() != 1 || action != 1) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud == null) return;
        if (client.currentScreen != null && !(client.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) return;

        BetterChatModule bcm = BetterChatModule.getInstance();
        if (bcm == null || !bcm.isCopyEnabled()) return;

        ChatHud chatHud = client.inGameHud.getChatHud();
        if (chatHud == null) return;

        double scaleFactor = client.getWindow().getScaleFactor();
        double mouseX = client.mouse.getX() / scaleFactor;
        double mouseY = client.mouse.getY() / scaleFactor;

        ChatHudAccessor accessor = (ChatHudAccessor) chatHud;
        double chatX = accessor.callToChatLineX(mouseX);
        double chatY = accessor.callToChatLineY(mouseY);
        int index = accessor.callGetMessageIndex(chatX, chatY);
        if (index < 0) return;

        java.util.List<ChatHudLine.Visible> lines = accessor.getVisibleMessages();
        if (index >= lines.size()) return;

        StringBuilder sb = new StringBuilder();
        lines.get(index).content().accept((i, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        String text = sb.toString();
        if (text.isEmpty()) return;
        client.keyboard.setClipboard(text);
        ci.cancel();
    }
}
