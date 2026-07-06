package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.ModeSetting;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;

public final class SlugvdModule extends Module {
    private static final Identifier SLUG_NORMAL = Identifier.of("astra", "textures/slug_normal.png");
    private static final Identifier SLUG_SKYBLOCK = Identifier.of("astra", "textures/slug_skyblock.png");

    private final ModeSetting imageMode = setting(new ModeSetting("Image Mode", "Normal",
        new String[]{"Normal", "Skyblock"}, "Selects the bouncing slug image variant"));

    private float posX = 100.0f;
    private float posY = 100.0f;
    private float velX = 2.0f;
    private float velY = 2.0f;

    private static final int IMG_WIDTH = 128;
    private static final int IMG_HEIGHT = 128;

    private boolean registered;

    private static SlugvdModule instance;

    public SlugvdModule() {
        super("Slugvd", "A bouncing slug logo on your screen.", Category.VISUAL);
        instance = this;
    }

    public static SlugvdModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        posX = 100.0f;
        posY = 100.0f;
        velX = 2.0f;
        velY = 2.0f;
        if (!registered) {
            HudRenderCallback.EVENT.register(this::onRender2D);
            registered = true;
        }
    }

    private void onRender2D(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || !enabled()) return;

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        posX += velX;
        posY += velY;

        if (posX <= 0 || posX + IMG_WIDTH >= screenWidth) {
            velX = -velX;
            posX = Math.max(0, Math.min(posX, screenWidth - IMG_WIDTH));
        }
        if (posY <= 0 || posY + IMG_HEIGHT >= screenHeight) {
            velY = -velY;
            posY = Math.max(0, Math.min(posY, screenHeight - IMG_HEIGHT));
        }

        Identifier tex = imageMode.is("Skyblock") ? SLUG_SKYBLOCK : SLUG_NORMAL;

        context.drawTexture(RenderPipelines.GUI_TEXTURED, tex,
            (int) posX, (int) posY,
            0.0f, 0.0f,
            IMG_WIDTH, IMG_HEIGHT,
            IMG_WIDTH, IMG_HEIGHT);
    }
}
