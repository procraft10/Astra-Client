package com.astraclient.gui;

import com.astraclient.account.AccountManagerScreen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class AstraTitleScreen extends Screen {
    private static final Identifier BACKGROUND = Identifier.of("astra-client", "textures/gui/background.png");

    private final AstraButtonPanel buttonPanel = new AstraButtonPanel(
        new Text[]{
            Text.translatable("menu.singleplayer"),
            Text.translatable("menu.multiplayer"),
            Text.literal("Astra Accounts"),
            Text.translatable("menu.options")
        },
        i -> {
            switch (i) {
                case 0 -> client.setScreen(new SelectWorldScreen(this));
                case 1 -> client.setScreen(new MultiplayerScreen(this));
                case 2 -> client.setScreen(new AccountManagerScreen(this));
                case 3 -> client.setScreen(new OptionsScreen(this, client.options));
            }
        }
    );

    public AstraTitleScreen() {
        super(Text.literal("Astra Client"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, 0.0f, 0.0f, width, height, width, height);
        buttonPanel.render(ctx, mx, my, width, height);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        return buttonPanel.mouseClicked(click.x(), click.y(), width, height);
    }
}
