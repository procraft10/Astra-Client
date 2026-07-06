package com.astraclient.mixin;

import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(net.minecraft.client.gui.hud.ChatHud.class)
public interface ChatHudAccessor {
    @Accessor("visibleMessages")
    List<ChatHudLine.Visible> getVisibleMessages();

    @Invoker("toChatLineX")
    double callToChatLineX(double x);

    @Invoker("toChatLineY")
    double callToChatLineY(double y);

    @Invoker("getMessageIndex")
    int callGetMessageIndex(double chatLineX, double chatLineY);
}
