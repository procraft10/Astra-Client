package com.astraclient.account;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class AccountManagerScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget labelBox;

    public AccountManagerScreen(Screen parent) {
        super(Text.literal("Astra Accounts"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        labelBox = new TextFieldWidget(textRenderer, width / 2 - 110, 58, 220, 20, Text.literal("Account label"));
        labelBox.setPlaceholder(Text.literal("Microsoft/Mojang label"));
        addDrawableChild(labelBox);
        addDrawableChild(ButtonWidget.builder(Text.literal("Add Local Profile"), button -> AccountStore.get().add(labelBox.getText()))
                .dimensions(width / 2 - 110, 84, 220, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> close())
                .dimensions(width / 2 - 110, height - 36, 220, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "Selected: " + AccountStore.get().selected().label(), width / 2, 40, 0xFFFFFFFF);
        int y = 122;
        for (AccountProfile profile : AccountStore.get().profiles()) {
            int color = profile.equals(AccountStore.get().selected()) ? 0xFF84C9EE : 0xFFFFFFFF;
            context.drawTextWithShadow(textRenderer, profile.label() + " (" + profile.provider() + ")", width / 2 - 110, y, color);
            y += 14;
        }
        context.drawCenteredTextWithShadow(textRenderer, "OAuth/device login integration belongs here; no passwords are stored by this scaffold.", width / 2, height - 54, 0xFF6F8098);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }
}
