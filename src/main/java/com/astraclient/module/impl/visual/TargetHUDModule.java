package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.impl.combat.AutoClickerModule;
import com.astraclient.module.impl.combat.KillAuraModule;
import com.astraclient.theme.ThemeManager;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public final class TargetHUDModule extends Module {
    private static TargetHUDModule instance;
    private float displayedHealth = -1;
    private static LivingEntity lastHit;
    private static long lastHitTime;
    private static float animScale;
    private static boolean hadTarget;

    private final ModeSetting mode = setting(new ModeSetting("Mode", "KillAura", new String[]{"KillAura", "Triggerbot", "Hit"}, "Target selection source for HUD display"));
    private final NumberSetting hitTimeout = setting(new NumberSetting("Hit Timeout", 3.0, 1.0, 10.0, 1.0, "Seconds before Hit mode target expires"));
    private final NumberSetting smoothSpeed = setting(new NumberSetting("Smooth Speed", 0.15, 0.01, 1.0, 0.01, "Health bar smoothing factor (lower = smoother)"));
    private final ModeSetting faceDisplay = setting(new ModeSetting("Face Display", "All", new String[]{"All", "Player", "Hostile", "Passive"}, "Which entities show face/skin"));
    private final ModeSetting healthDisplay = setting(new ModeSetting("Health Display", "Bar", new String[]{"Bar", "Hearts"}, "Health indicator style"));

    public TargetHUDModule() {
        super("TargetHUD", "Displays target information on screen.", Category.VISUAL);
        instance = this;
        hudX(5);
        hudY(30);
    }

    public static void setLastHit(LivingEntity entity) {
        lastHit = entity;
        lastHitTime = System.currentTimeMillis();
    }

    private static float smoothStep(float t) {
        return t * t * (3 - 2 * t);
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.player == null) return;
        TargetHUDModule self = instance;
        if (self == null || !self.enabled()) return;

        LivingEntity target = null;
        String cmode = self.mode.get();
        if ("KillAura".equals(cmode) && KillAuraModule.getInstance() != null) {
            target = KillAuraModule.getInstance().getTarget();
        } else if ("Triggerbot".equals(cmode) && AutoClickerModule.getInstance() != null) {
            Entity e = AutoClickerModule.getInstance().getLastTarget();
            if (e instanceof LivingEntity le) target = le;
        } else if ("Hit".equals(cmode)) {
            target = lastHit;
            if (target != null && (target.isDead() || !target.isAlive())) {
                target = null;
            }
            if (System.currentTimeMillis() - lastHitTime > (long)(self.hitTimeout.get() * 1000)) {
                target = null;
                lastHit = null;
            }
        }

        boolean hasTarget = target != null;
        float targetAnim = hasTarget ? 1f : 0f;
        float animSpeed = 0.08f;
        animScale += (targetAnim - animScale) * animSpeed;
        if (animScale < 0.001f) { animScale = 0; return; }

        if (hasTarget) {
            float health = target.getHealth();
            if (self.displayedHealth < 0) self.displayedHealth = health;
            self.displayedHealth += (health - self.displayedHealth) * self.smoothSpeed.get().floatValue();
        }
        float displayHealth = hasTarget
            ? MathHelper.clamp(self.displayedHealth, 0, target.getMaxHealth())
            : MathHelper.clamp(self.displayedHealth, 0, 40);
        float maxHealth = hasTarget ? target.getMaxHealth() : 40;

        double scale = self.hudScale();
        float anim = smoothStep(animScale);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(self.hudX(), self.hudY());
        matrices.translate(100 * (1 - anim), 0);
        matrices.scale((float) scale * anim, (float) scale * anim);

        int cardWidth = 200;
        int pad = 4;
        int skinSize = 20;

        TextRenderer textRenderer = client.textRenderer;
        String name = hasTarget
            ? (target instanceof PlayerEntity
                ? target.getName().getString()
                : target.getType().getName().getString())
            : "---";
        String hpStr = String.format("%.0f", Math.max(0, displayHealth));

        int skinBarGap = 4;
        boolean barMode = "Bar".equals(self.healthDisplay.get());
        int barH = barMode ? 4 : HEART_SIZE;
        int contentHeight = pad + skinSize + pad + skinBarGap + barH + pad + HEART_SIZE + 16 + pad;
        drawRoundedRect(context, 0, 0, cardWidth, contentHeight, 3, (ThemeManager.accent() & 0x00FFFFFF) | 0x90000000);

        int textX = pad;
        if (hasTarget) {
            boolean showFace = shouldShowFace(target, self.faceDisplay.get());
            if (showFace) {
                if (target instanceof AbstractClientPlayerEntity player) {
                    PlayerSkinDrawer.draw(context, player.getSkin(), pad, pad, skinSize);
                } else {
                    drawMobFace(context, target, textRenderer, pad, pad, skinSize);
                }
            }
            textX = pad + (showFace ? skinSize + pad : 0);
        }

        context.drawTextWithShadow(textRenderer, name, textX, pad + 4, ThemeManager.accent());
        context.drawTextWithShadow(textRenderer, hpStr, cardWidth - pad - textRenderer.getWidth(hpStr), pad + 4,
            hasTarget ? healthColor(displayHealth / maxHealth) : 0xFF00FF00);

        int barY = pad + skinSize + pad + skinBarGap;

        if (barMode) {
            context.fill(pad, barY, cardWidth - pad, barY + barH, (ThemeManager.muted() & 0x00FFFFFF) | 0xFF000000);
            float ratio = hasTarget && maxHealth > 0 ? MathHelper.clamp(displayHealth / maxHealth, 0, 1) : 0;
            if (ratio > 0) {
                context.fill(pad, barY, pad + (int) ((cardWidth - pad * 2) * ratio), barY + barH,
                    hasTarget ? healthColor(ratio) : 0xFF00FF00);
            }
        } else if (hasTarget) {
            drawHearts(context, textRenderer, pad, barY, displayHealth, maxHealth);
        }

        if (hasTarget) {
            double dist = client.player.distanceTo(target);
            String distStr = String.format("%.1fm", dist);
            context.drawTextWithShadow(textRenderer, distStr, cardWidth - pad - textRenderer.getWidth(distStr), barY + barH + pad, ThemeManager.muted());

            int armorY = barY + barH + pad + 10;
            int armorX = pad;
            EquipmentSlot[] armorSlots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < armorSlots.length; i++) {
                ItemStack stack = target.getEquippedStack(armorSlots[i]);
                if (!stack.isEmpty()) {
                    context.drawItemWithoutEntity(stack, armorX + i * 18, armorY);
                }
            }
            ItemStack mainHand = target.getMainHandStack();
            if (!mainHand.isEmpty()) {
                context.drawItemWithoutEntity(mainHand, armorX + armorSlots.length * 18, armorY);
            }
            ItemStack offHand = target.getOffHandStack();
            if (!offHand.isEmpty()) {
                int offSlotX = armorX + armorSlots.length * 18 + 18;
                int offSlotY = armorY;
                float offScale = 0.8f;
                float cx = (16 - 16 * offScale) / 2f;
                var offMatrices = context.getMatrices();
                offMatrices.pushMatrix();
                offMatrices.translate(offSlotX + cx, offSlotY + cx);
                offMatrices.scale(offScale, offScale);
                context.drawItemWithoutEntity(offHand, 0, 0);
                offMatrices.popMatrix();
            }
        }
        matrices.popMatrix();
    }

    private static boolean shouldShowFace(LivingEntity entity, String faceMode) {
        if ("All".equals(faceMode)) return true;
        if ("Player".equals(faceMode)) return entity instanceof PlayerEntity;
        if ("Hostile".equals(faceMode)) return entity instanceof net.minecraft.entity.mob.Monster;
        if ("Passive".equals(faceMode)) return !(entity instanceof net.minecraft.entity.mob.Monster);
        return true;
    }

    private static void drawMobFace(DrawContext context, LivingEntity entity, TextRenderer textRenderer, int x, int y, int size) {
        InventoryScreen.drawEntity(context, x, y, x + size, y + size, size, 1.0f, 0f, 0f, entity);
    }

    private static final Identifier HEART_FULL = Identifier.ofVanilla("hud/heart/full");
    private static final Identifier HEART_HALF = Identifier.ofVanilla("hud/heart/half");
    private static final Identifier HEART_EMPTY = Identifier.ofVanilla("hud/heart/container");
    private static final int HEART_SIZE = 9;
    private static final int HEART_GAP = 1;

    private static void drawHearts(DrawContext context, TextRenderer textRenderer, int x, int y, float health, float maxHealth) {
        int maxHearts = Math.max(1, (int) (maxHealth / 2));
        float currentHearts = health / 2;
        int fullHearts = Math.min(maxHearts, (int) Math.floor(currentHearts));
        boolean halfHeart = (currentHearts - fullHearts) >= 0.45f;

        int availableWidth = 192;
        int neededWidth = maxHearts * (HEART_SIZE + HEART_GAP) - HEART_GAP;
        int heartSize = HEART_SIZE;
        int gap = HEART_GAP;

        if (neededWidth > availableWidth) {
            float scale = (float) availableWidth / neededWidth;
            heartSize = Math.max(4, (int) (HEART_SIZE * scale));
            gap = Math.max(0, (int) (HEART_GAP * scale));
        }

        int totalWidth = maxHearts * (heartSize + gap) - gap;
        int offsetX = x + (availableWidth - totalWidth) / 2;

        for (int i = 0; i < maxHearts; i++) {
            int hx = offsetX + i * (heartSize + gap);
            context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HEART_EMPTY, hx, y, heartSize, heartSize);
            if (i < fullHearts) {
                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HEART_FULL, hx, y, heartSize, heartSize);
            } else if (i == fullHearts && halfHeart) {
                context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HEART_HALF, hx, y, heartSize, heartSize);
            }
        }
    }

    private static void drawRoundedRect(DrawContext context, int x, int y, int w, int h, int cr, int color) {
        context.fill(x + cr, y, x + w - cr, y + h, color);
        context.fill(x, y + cr, x + cr, y + h - cr, color);
        context.fill(x + w - cr, y + cr, x + w, y + h - cr, color);
    }

    private static int healthColor(float ratio) {
        if (ratio > 0.6f) return 0xFF00FF00;
        if (ratio > 0.3f) return 0xFFFFFF00;
        return 0xFFFF0000;
    }
}
