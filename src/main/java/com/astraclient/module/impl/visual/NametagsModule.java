package com.astraclient.module.impl.visual;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class NametagsModule extends Module {
    private final NumberSetting scale = setting(new NumberSetting("Scale", 1.0, 0.1, 5.0, 0.1, "Scale of the nametag display"));
    private final BoolSetting displayHealth = setting(new BoolSetting("Health", true, "Shows health value on nametag"));
    private final BoolSetting displayPing = setting(new BoolSetting("Ping", true, "Shows ping on nametag"));
    private final BoolSetting displayDistance = setting(new BoolSetting("Distance", false, "Shows distance on nametag"));
    private final BoolSetting displayGamemode = setting(new BoolSetting("Gamemode", false, "Shows gamemode on nametag"));
    private final BoolSetting displayItems = setting(new BoolSetting("Items", true, "Shows equipped items on nametag"));
    private final BoolSetting displayEnchants = setting(new BoolSetting("Enchants", false, "Shows enchantments on nametag items"));
    private final NumberSetting enchantTextScale = setting(new NumberSetting("Enchant text scale", 1.0, 0.1, 2.0, 0.1, "Scale of enchantment text"));
    private final IntSetting enchantNameLength = setting(new IntSetting("Enchant name length", 3, 1, 5, "Max characters for enchant abbreviation"));
    private final EnumSetting<DurabilityMode> durability = setting(new EnumSetting<>("Durability", DurabilityMode.None, DurabilityMode.class, "Durability display mode for items"));
    private final BoolSetting culling = setting(new BoolSetting("Culling", false, "Limits number of rendered nametags"));
    private final NumberSetting cullingRange = setting(new NumberSetting("Culling range", 20.0, 1.0, 200.0, 1.0, "Maximum range for culled nametags"));
    private final IntSetting cullingCount = setting(new IntSetting("Culling count", 50, 1, 100, "Maximum number of visible nametags"));
    private final BoolSetting ignoreSelf = setting(new BoolSetting("Ignore self", true, "Hides own nametag"));

    private boolean registered;
    private static NametagsModule instance;

    public NametagsModule() {
        super("Nametags", "Customizable nametags above players.", Category.VISUAL);
        instance = this;
    }

    public static NametagsModule getInstance() {
        return instance;
    }

    @Override
    public void onEnable(MinecraftClient client) {
        if (!registered) {
            HudRenderCallback.EVENT.register(this::onHudRender);
            registered = true;
        }
    }

    private void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || !enabled()) return;

        float tickDelta = tickCounter.getTickProgress(false);

        List<PlayerEntity> players = new ArrayList<>(client.world.getPlayers());
        players.removeIf(p -> p == client.player || !p.isAlive());
        players.sort(Comparator.comparingDouble(p -> p.squaredDistanceTo(client.player)));

        if (culling.get()) {
            double rangeSq = cullingRange.get() * cullingRange.get();
            players.removeIf(p -> p.squaredDistanceTo(client.player) > rangeSq);
            int max = Math.min(cullingCount.get(), players.size());
            if (players.size() > max) players = players.subList(0, max);
        }

        for (PlayerEntity target : players) {
            renderNametag(context, client, target, tickDelta);
        }
    }

    private void renderNametag(DrawContext context, MinecraftClient client, PlayerEntity target, float tickDelta) {
        TextRenderer text = client.textRenderer;
        Vec3d headPos = new Vec3d(target.getX(), target.getY() + target.getHeight() + 0.5, target.getZ());
        float[] projected = project(client, headPos, tickDelta);
        float sx = projected[0];
        float sy = projected[1];
        float s = projected[2] * scale.get().floatValue();

        if (s < 0.5f) s = 0.5f;
        if (sx < -5000 || sy < -5000) return;

        GameMode gm = getGamemode(client, target);
        String gmText = gm != null ? "[" + gmPrefix(gm) + "] " : "[BOT] ";
        String name = target.getName().getString();
        float hp = target.getHealth() + target.getAbsorptionAmount();
        int hpInt = Math.round(hp);
        double hpPct = hp / Math.max(1.0, target.getMaxHealth() + target.getAbsorptionAmount());
        String healthStr = " " + hpInt;
        int healthColor = hpPct <= 0.333 ? 0xFFFF1919 : hpPct <= 0.666 ? 0xFFFF6919 : 0xFF19FC19;
        int ping = getPing(client, target);
        String pingStr = " [" + ping + "ms]";
        double dist = Math.round(target.distanceTo(client.player) * 10.0) / 10.0;
        String distStr = " " + dist + "m";

        int gmW = displayGamemode.get() ? text.getWidth(gmText) : 0;
        int nameW = text.getWidth(name);
        int healthW = displayHealth.get() ? text.getWidth(healthStr) : 0;
        int pingW = displayPing.get() ? text.getWidth(pingStr) : 0;
        int distW = displayDistance.get() ? text.getWidth(distStr) : 0;

        int textW = gmW + nameW + healthW + pingW + distW;
        int padding = 4;
        int bgW = textW + padding * 2;
        int bgH = 10 + padding * 2;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(sx, sy);
        context.getMatrices().scale(s, s);

        fillBg(context, -bgW / 2, -bgH, bgW, bgH, (ThemeManager.bg() & 0x00FFFFFF) | 0x90000000);
        drawBorder(context, -bgW / 2, -bgH, bgW, bgH, (ThemeManager.accent() & 0x00FFFFFF) | 0x99000000);

        int textX = -textW / 2;
        int textY = -bgH + padding;

        int hx = textX;
        if (displayGamemode.get()) {
            context.drawText(text, gmText, hx, textY, 0xFFE8B923, true);
            hx += gmW;
        }
        context.drawText(text, name, hx, textY, 0xFFFFFFFF, true);
        hx += nameW;
        if (displayHealth.get()) {
            context.drawText(text, healthStr, hx, textY, healthColor, true);
            hx += healthW;
        }
        if (displayPing.get()) {
            context.drawText(text, pingStr, hx, textY, ThemeManager.accent(), true);
            hx += pingW;
        }
        if (displayDistance.get()) {
            context.drawText(text, distStr, hx, textY, ThemeManager.muted(), true);
        }

        if (displayItems.get()) {
            renderItems(context, client, target, 2);
        }

        context.getMatrices().popMatrix();
    }

    private void renderItems(DrawContext context, MinecraftClient client, PlayerEntity target, int y) {
        TextRenderer text = client.textRenderer;
        ItemStack mainHand = target.getMainHandStack();
        ItemStack offHand = target.getOffHandStack();

        List<ItemStack> items = new ArrayList<>();
        items.add(mainHand);
        items.add(target.getEquippedStack(EquipmentSlot.HEAD));
        items.add(target.getEquippedStack(EquipmentSlot.CHEST));
        items.add(target.getEquippedStack(EquipmentSlot.LEGS));
        items.add(target.getEquippedStack(EquipmentSlot.FEET));
        items.add(offHand);
        items.removeIf(ItemStack::isEmpty);
        if (items.isEmpty()) return;

        int slotSize = 18;
        int totalW = items.size() * (slotSize + 1) - 1;
        int startX = -totalW / 2;

        fillBg(context, startX - 2, y - 2, totalW + 4, slotSize + 4, (ThemeManager.bg() & 0x00FFFFFF) | 0x90000000);
        drawBorder(context, startX - 2, y - 2, totalW + 4, slotSize + 4, (ThemeManager.accent() & 0x00FFFFFF) | 0x99000000);

        for (int i = 0; i < items.size(); i++) {
            int ix = startX + i * (slotSize + 1);
            fillBg(context, ix, y, slotSize, slotSize, (ThemeManager.bg() & 0x00FFFFFF) | 0x4B000000);
            drawBorder(context, ix, y, slotSize, slotSize, (ThemeManager.accent() & 0x00FFFFFF) | 0x44000000);
        }

        for (int i = 0; i < items.size(); i++) {
            int ix = startX + i * (slotSize + 1);
            context.drawItem(items.get(i), ix + 1, y + 1);
            context.drawStackOverlay(text, items.get(i), ix + 1, y + 1);
        }

        if (durability.get() != DurabilityMode.None) {
            for (int i = 0; i < items.size(); i++) {
                ItemStack stack = items.get(i);
                if (!stack.isDamageable()) continue;
                int dmg = stack.getMaxDamage() - stack.getDamage();
                String dmgText = durability.get() == DurabilityMode.Percentage
                    ? String.format("%.0f%%", (dmg * 100f) / stack.getMaxDamage())
                    : String.valueOf(dmg);
                int ix = startX + i * (slotSize + 1) + 1;
                context.drawText(text, dmgText, ix, y + 1, 0xFFFFFFFF, true);
            }
        }

        if (displayEnchants.get()) {
            int maxEnchants = 2;
            for (int i = 0; i < items.size(); i++) {
                ItemStack stack = items.get(i);
                var enchants = EnchantmentHelper.getEnchantments(stack);
                if (enchants.getEnchantments().isEmpty()) continue;
                int ix = startX + i * (slotSize + 1);
                int eY = y + slotSize + 2;
                float eScale = 0.5f * enchantTextScale.get().floatValue();
                int eCount = 0;
                for (RegistryEntry<Enchantment> entry : enchants.getEnchantments()) {
                    if (eCount >= maxEnchants) break;
                    int level = enchants.getLevel(entry);
                    String eName = getEnchantShortName(entry, enchantNameLength.get()) + level;
                    boolean isCurse = entry.isIn(EnchantmentTags.CURSE);
                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate(ix, eY + eCount * 10 * eScale);
                    context.getMatrices().scale(eScale, eScale);
                    context.drawText(text, eName, 0, 0, isCurse ? 0xFFFF1919 : 0xFFFFFFFF, true);
                    context.getMatrices().popMatrix();
                    eCount++;
                }
            }
        }
    }

    private float[] project(MinecraftClient client, Vec3d worldPos, float tickDelta) {
        Vec3d cameraPos = client.gameRenderer.getCamera().getPos();
        Quaternionf camRot = client.gameRenderer.getCamera().getRotation();
        Matrix4f proj = client.gameRenderer.getBasicProjectionMatrix(tickDelta);

        double dx = worldPos.x - cameraPos.x;
        double dy = worldPos.y - cameraPos.y;
        double dz = worldPos.z - cameraPos.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        Matrix4f view = new Matrix4f().rotate(camRot);
        view = view.translate((float) -dx, (float) -dy, (float) -dz);

        Matrix4f mvp = new Matrix4f(proj).mul(view);

        Vector4f vec = new Vector4f(0.0f, 0.0f, 0.0f, 1.0f);
        mvp.transform(vec);
        if (vec.w == 0.0f) return new float[]{-9999, -9999, 0};

        float invW = 1.0f / vec.w;
        float ndcX = vec.x * invW;
        float ndcY = vec.y * invW;
        if (Math.abs(ndcX) > 1.0f || Math.abs(ndcY) > 1.0f) return new float[]{-9999, -9999, 0};

        float screenX = (ndcX + 1.0f) * 0.5f * client.getWindow().getFramebufferWidth() / client.getWindow().getScaleFactor();
        float screenY = (1.0f - ndcY) * 0.5f * client.getWindow().getFramebufferHeight() / client.getWindow().getScaleFactor();

        float s = 1.0f / (1.0f + (float) (dist * 0.02f));

        return new float[]{screenX, screenY, s};
    }

    private void fillBg(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + h, color);
    }

    private void drawBorder(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private String getEnchantShortName(RegistryEntry<Enchantment> entry, int maxLen) {
        String full = entry.getIdAsString();
        if (full.contains(":")) full = full.substring(full.indexOf(':') + 1);
        if (full.contains("_")) {
            String[] parts = full.split("_");
            StringBuilder sb = new StringBuilder();
            for (String p : parts) {
                if (sb.length() >= maxLen) break;
                sb.append(Character.toUpperCase(p.charAt(0)));
            }
            return sb.toString();
        }
        return full.substring(0, Math.min(maxLen, full.length())).toUpperCase();
    }

    private String gmPrefix(GameMode gm) {
        return switch (gm) {
            case SPECTATOR -> "Sp";
            case SURVIVAL -> "S";
            case CREATIVE -> "C";
            case ADVENTURE -> "A";
        };
    }

    private GameMode getGamemode(MinecraftClient client, PlayerEntity player) {
        if (client.getNetworkHandler() == null) return null;
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
        return entry != null ? entry.getGameMode() : null;
    }

    private int getPing(MinecraftClient client, PlayerEntity player) {
        if (client.getNetworkHandler() == null) return 0;
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
        return entry != null ? entry.getLatency() : 0;
    }

    public enum DurabilityMode {
        None("None"), Total("Total"), Percentage("Percentage");
        private final String label;
        DurabilityMode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
}
