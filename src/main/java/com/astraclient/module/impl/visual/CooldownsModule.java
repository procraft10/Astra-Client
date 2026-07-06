package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.ModeSetting;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;

public final class CooldownsModule extends Module {

    private final BoolSetting showBackground = setting(new BoolSetting("Show Background", true, "Show dark circle background"));
    private final BoolSetting trackSwords = setting(new BoolSetting("Track Swords", true, "Track sword attack cooldown"));
    private final BoolSetting trackAxes = setting(new BoolSetting("Track Axes", true, "Track axe attack cooldown"));
    private final BoolSetting trackMace = setting(new BoolSetting("Track Mace", true, "Track mace attack cooldown"));
    private final BoolSetting trackTrident = setting(new BoolSetting("Track Trident", true, "Track trident attack cooldown"));
    private final BoolSetting trackFist = setting(new BoolSetting("Track Fist", false, "Track fist attack cooldown (empty hand)"));
    private final BoolSetting trackPearls = setting(new BoolSetting("Track Ender Pearls", true, "Track ender pearl cooldown"));
    private final BoolSetting trackChorus = setting(new BoolSetting("Track Chorus Fruit", true, "Track chorus fruit cooldown"));

    private ItemStack activeItem = ItemStack.EMPTY;
    private float cooldownProgress = 1f;
    private long cooldownEnd;
    private int activeColor = 0x00AAFF;

    private boolean registered;

    public CooldownsModule() {
        super("Cooldowns", "Single active cooldown indicator near crosshair.", Category.VISUAL);
        hudX(-999);
        hudY(-999);
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            HudRenderCallback.EVENT.register(this::onHudRender);
            registered = true;
        }
        activeItem = ItemStack.EMPTY;
        cooldownProgress = 1f;
        cooldownEnd = 0;
    }

    @Override
    public void onDisable(MinecraftClient client) {}

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null) return;
        long now = System.currentTimeMillis();

        float attackCd = client.player.getAttackCooldownProgress(0f);
        if (attackCd < 1f && attackCd > 0f) {
            ItemStack held = client.player.getMainHandStack();
            if (!held.isEmpty() && isWeaponTracked(held)) {
                activeItem = held.copy();
                cooldownEnd = now + (long)(attackCd * 1000);
                activeColor = getWeaponColor(held);
                cooldownProgress = attackCd;
                return;
            } else if (held.isEmpty() && trackFist.get()) {
                activeItem = new ItemStack(Items.STONE_SWORD);
                cooldownEnd = now + (long)(attackCd * 1000);
                activeColor = 0x888888;
                cooldownProgress = attackCd;
                return;
            }
        }
        if (trackPearls.get()) {
            float pearlCd = client.player.getItemCooldownManager().getCooldownProgress(new ItemStack(Items.ENDER_PEARL), 0f);
            if (pearlCd > 0f && pearlCd < 1f) {
                activeItem = new ItemStack(Items.ENDER_PEARL);
                cooldownEnd = now + (long)(pearlCd * 1000);
                activeColor = 0x00AAFF;
                cooldownProgress = pearlCd;
                return;
            }
        }
        if (trackChorus.get()) {
            float chorusCd = client.player.getItemCooldownManager().getCooldownProgress(new ItemStack(Items.CHORUS_FRUIT), 0f);
            if (chorusCd > 0f && chorusCd < 1f) {
                activeItem = new ItemStack(Items.CHORUS_FRUIT);
                cooldownEnd = now + (long)(chorusCd * 1000);
                activeColor = 0xAA88FF;
                cooldownProgress = chorusCd;
                return;
            }
        }
        activeItem = ItemStack.EMPTY;
        cooldownProgress = 1f;
        cooldownEnd = 0;
    }

    private boolean isWeaponTracked(ItemStack stack) {
        if (stack.isEmpty()) return false;
        net.minecraft.item.Item item = stack.getItem();
        if ((item == Items.DIAMOND_SWORD || item == Items.IRON_SWORD
            || item == Items.STONE_SWORD || item == Items.WOODEN_SWORD
            || item == Items.GOLDEN_SWORD || item == Items.NETHERITE_SWORD) && trackSwords.get()) return true;
        if ((item == Items.DIAMOND_AXE || item == Items.IRON_AXE
            || item == Items.STONE_AXE || item == Items.WOODEN_AXE
            || item == Items.GOLDEN_AXE || item == Items.NETHERITE_AXE) && trackAxes.get()) return true;
        if (item == Items.MACE && trackMace.get()) return true;
        if (item == Items.TRIDENT && trackTrident.get()) return true;
        return false;
    }

    private int getWeaponColor(ItemStack stack) {
        if (stack.isEmpty()) return 0x888888;
        net.minecraft.item.Item item = stack.getItem();
        if (item == Items.DIAMOND_SWORD || item == Items.IRON_SWORD
            || item == Items.STONE_SWORD || item == Items.WOODEN_SWORD
            || item == Items.GOLDEN_SWORD || item == Items.NETHERITE_SWORD) return 0x00FF88;
        if (item == Items.DIAMOND_AXE || item == Items.IRON_AXE
            || item == Items.STONE_AXE || item == Items.WOODEN_AXE
            || item == Items.GOLDEN_AXE || item == Items.NETHERITE_AXE) return 0x00CC66;
        if (item == Items.MACE) return 0xFF8800;
        if (item == Items.TRIDENT) return 0x0088FF;
        return 0x888888;
    }

    private void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        if (!enabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || activeItem.isEmpty() || cooldownProgress >= 1f) return;

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        double s = hudScale();
        int circleSize = (int) (32 * s);
        int cx = circleSize / 2;
        int cy = circleSize / 2;

        int x = hudX();
        int y = hudY();
        if (x <= -999 || y <= -999 || x > screenWidth + 500 || y > screenHeight + 500 || x < -500 || y < -500) {
            x = screenWidth / 2 - circleSize / 2;
            y = screenHeight / 2 - circleSize / 2 + (int) (20 * s);
        }

        var mats = context.getMatrices();
        mats.pushMatrix();
        mats.translate(x, y);
        mats.scale((float) s, (float) s);

        // Dark filled circle background
        if (showBackground.get()) {
            drawFilledCircle(context, cx, cy, circleSize / 2, (ThemeManager.bg() & 0x00FFFFFF) | 0x90000000);
        }

        // Progress bar at bottom of circle (blue bar from left to right)
        float progress = MathHelper.clamp(1f - cooldownProgress, 0f, 1f);
        if (progress > 0f) {
            int barH = 4;
            int barY = circleSize - barH - 2;
            int barW = circleSize - 8;
            int barX = 4;
            int fillW = Math.round(barW * progress);
            // Background of bar
            context.fill(barX, barY, barX + barW, barY + barH, (ThemeManager.muted() & 0x00FFFFFF) | 0x40000000);
            context.fill(barX, barY, barX + fillW, barY + barH, ThemeManager.accent());
            // Glow line above bar
            if (fillW > 0) {
                context.fill(barX, barY - 1, barX + fillW, barY, (ThemeManager.accent() & 0x00FFFFFF) | 0x80000000);
            }
        }

        // Item icon centered in circle
        int itemOff = (circleSize - 16) / 2;
        context.drawItem(activeItem, itemOff, itemOff);
        if (client.textRenderer != null) {
            context.drawStackOverlay(client.textRenderer, activeItem, itemOff, itemOff);
        }

        // Timer text below the circle
        if (client.textRenderer != null) {
            long now = System.currentTimeMillis();
            float remaining = Math.max(0, (cooldownEnd - now) / 1000f);
            if (remaining > 0.05f) {
                String timerText = String.format("%.1fs", remaining);
                int tw = client.textRenderer.getWidth(timerText);
                int textX = (circleSize - tw) / 2;
                int textY = circleSize + 2;
                int bgPad = 2;
                context.fill(textX - bgPad, textY - bgPad, textX + tw + bgPad,
                    textY + client.textRenderer.fontHeight + bgPad, (ThemeManager.bg() & 0x00FFFFFF) | 0x80000000);
                context.drawTextWithShadow(client.textRenderer, timerText, textX, textY, ThemeManager.muted());
            }
        }

        mats.popMatrix();
    }

    private void drawFilledCircle(DrawContext context, int cx, int cy, int radius, int color) {
        int rsq = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                if (dx * dx + dy * dy <= rsq) {
                    context.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
                }
            }
        }
    }
}
