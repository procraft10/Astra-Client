package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class HudLayoutConfigScreen extends Screen {
    private static final int BOX_H = 22;
    private static final int[] COLORS = {ThemeManager.accent(), 0xFF66DD88, 0xFFAADD66};

    private static final double[] PRESET_SCALES = {0.5, 0.75, 1.0, 1.25, 1.5, 2.0};

    private record HudElement(String label, Module module, int color, boolean isInventory, boolean isArmor, boolean isChest) {
        HudElement(String label, Module module, int color) {
            this(label, module, color, false, false, false);
        }
        HudElement(String label, Module module, int color, boolean isInventory) {
            this(label, module, color, isInventory, false, false);
        }
        HudElement(String label, Module module, int color, boolean isInventory, boolean isArmor) {
            this(label, module, color, isInventory, isArmor, false);
        }
    }

    private final List<HudElement> elements = new ArrayList<>();
    private HudElement dragging;
    private int dragOffX, dragOffY;
    private HudElement dropdownTarget;
    private int gridDragOffX, gridDragOffY;
    private boolean gridDragging;

    public HudLayoutConfigScreen() {
        super(Text.literal("HUD Layout Config"));
    }

    @Override
    public void init() {
        elements.clear();
        Optional.ofNullable(AstraClient.MODULES.find("TargetHUD").orElse(null))
            .ifPresent(m -> elements.add(new HudElement("TargetHUD", m, COLORS[0])));
        Optional.ofNullable(AstraClient.MODULES.find("ModuleList").orElse(null))
            .ifPresent(m -> elements.add(new HudElement("ModuleList", m, COLORS[1])));
        Optional.ofNullable(AstraClient.MODULES.find("Cooldowns").orElse(null))
            .ifPresent(m -> elements.add(new HudElement("Cooldowns", m, COLORS[0])));
        elements.add(new HudElement("Inventory", null, COLORS[2], true));
        elements.add(new HudElement("Armor", null, COLORS[0], false, true));
        elements.add(new HudElement("Chest", null, COLORS[2], false, false, true));
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, (ThemeManager.bg() & 0x00FFFFFF) | 0x88000000);

        renderGrid(context);

        for (HudElement el : elements) {
            if (el.isInventory || el.isArmor || el.isChest) continue;
            int x = el.module.hudX();
            int y = el.module.hudY();
            double s = el.module.hudScale();

            if ("TargetHUD".equals(el.label)) {
                int labelW = (int)((textRenderer.getWidth(el.label) + 16) * s);
                int labelH = (int)(BOX_H * s);
                int labelY = y - labelH;
                context.fill(x, labelY, x + labelW, labelY + labelH, (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
                context.fill(x, labelY, x + 3, labelY + labelH, el.color);
                var mats = context.getMatrices();
                mats.pushMatrix();
                float tx = x + (int)((labelW - textRenderer.getWidth(el.label) * (float)s) / 2);
                float ty = (float)(labelY + (labelH - (int)(9 * s)) / 2.0);
                mats.translate(tx, ty);
                mats.scale((float) s, (float) s);
                context.drawTextWithShadow(textRenderer, el.label, 0, 0, 0xFFFFFFFF);
                mats.popMatrix();
                renderTargetHudPreview(context, x, y, s);
            } else if ("ModuleList".equals(el.label)) {
                renderModuleListPreview(context, x, y, s);
            } else if ("Cooldowns".equals(el.label)) {
                renderCooldownsPreview(context, x, y, s);
            } else {
                int boxW = (int)((textRenderer.getWidth(el.label) + 16) * s);
                int boxH = (int)(BOX_H * s);
                boolean hovered = mouseX >= x && mouseX <= x + boxW && mouseY >= y && mouseY <= y + boxH;
                int bg = hovered ? (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000;
                context.fill(x, y, x + boxW, y + boxH, bg);
                context.fill(x, y, x + 3, y + boxH, el.color);
                var mats = context.getMatrices();
                mats.pushMatrix();
                int textW = textRenderer.getWidth(el.label);
                float tx = x + (boxW - textW * (float)s) / 2f;
                float ty = (float)(y + (boxH - (int)(9 * s)) / 2.0);
                mats.translate(tx, ty);
                mats.scale((float) s, (float) s);
                context.drawTextWithShadow(textRenderer, el.label, 0, 0, 0xFFFFFFFF);
        mats.popMatrix();
        }

        }

        for (HudElement el : elements) {
            if (!el.isArmor) continue;
            double s = SimulatedArmorOverlay.getHudScale();
            int x = SimulatedArmorOverlay.getHudX();
            int y = SimulatedArmorOverlay.getHudY();
            if (x <= -999) x = width - (int)(96 * s);
            if (y <= -999) y = height / 4;
            int ax = x + (int)(8 * s);
            int ay = y + (int)(8 * s);
            int labelH = (int)(BOX_H * s);
            int labelW = (int)((textRenderer.getWidth("Armor") + 16) * s);
            context.fill(ax, ay - labelH, ax + labelW, ay, (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
            context.fill(ax, ay - labelH, ax + 3, ay, el.color);
            var mats = context.getMatrices();
            mats.pushMatrix();
            float tx = ax + (labelW - textRenderer.getWidth("Armor") * (float)s) / 2f;
            float ty = (float)(ay - labelH + (labelH - (int)(9 * s)) / 2.0);
            mats.translate(tx, ty);
            mats.scale((float) s, (float) s);
            context.drawTextWithShadow(textRenderer, "Armor", 0, 0, 0xFFFFFFFF);
            mats.popMatrix();
            renderArmorPreview(context, x, y, s);
        }

        for (HudElement el : elements) {
            if (!el.isChest) continue;
            renderChestGrid(context, el);
        }

        if (dropdownTarget != null) {
            renderDropdown(context, mouseX, mouseY);
        }

    }

    private void renderCooldownsPreview(DrawContext context, int x, int y, double s) {
        if (client == null || client.player == null) return;
        if (x <= -999) x = width / 2 - (int)(16 * s);
        if (y <= -999) y = height / 2 + (int)(4 * s);

        var mats = context.getMatrices();
        mats.pushMatrix();
        mats.translate(x, y);
        mats.scale((float) s, (float) s);

        int iconSize = 24;
        int padding = 4;
        int totalSize = iconSize + padding * 2;
        int cx = padding + iconSize / 2;
        int cy = padding + iconSize / 2;

        context.drawItem(new ItemStack(net.minecraft.item.Items.DIAMOND_SWORD), padding, padding);

        int radius = iconSize / 2 - 2;
        int steps = 24;
        for (int i = 0; i < steps * 0.6f; i++) {
            float angle = (float) (-Math.PI / 2 + (float) i / steps * Math.PI * 2);
            int px = cx + (int) (Math.cos(angle) * radius);
            int py = cy + (int) (Math.sin(angle) * radius);
            context.fill(px - 1, py - 1, px + 2, py + 2, 0xFF4488FF);
        }

        if (client.textRenderer != null) {
            String text = "0.6s";
            int tw = client.textRenderer.getWidth(text);
            context.drawTextWithShadow(client.textRenderer, text, (totalSize - tw) / 2, -client.textRenderer.fontHeight - 1, ThemeManager.muted());
        }

        mats.popMatrix();
    }

    private void renderArmorPreview(DrawContext context, int x, int y, double s) {
        if (client == null || client.player == null) return;
        var mats = context.getMatrices();
        mats.pushMatrix();
        mats.translate(x, y);
        mats.scale((float) s, (float) s);

        boolean anyVisible = false;
        for (int i = 0; i < 4; i++) {
            int slotIdx = 5 + i;
            net.minecraft.screen.slot.Slot slot = client.player.playerScreenHandler.getSlot(slotIdx);
            ItemStack stack = slot.getStack();
            int sx = SimulatedArmorOverlay.slotX(i);
            int sy = SimulatedArmorOverlay.slotY(i);
            if (!stack.isEmpty()) {
                anyVisible = true;
                context.drawItem(stack, sx, sy);
                context.drawStackOverlay(client.textRenderer, stack, sx, sy);
            } else {
                context.fill(sx, sy, sx + 16, sy + 16, (ThemeManager.muted() & 0x00FFFFFF) | 0x44000000);
                context.fill(sx, sy, sx + 16, sy + 1, 0x33FFFFFF);
                context.fill(sx, sy, sx + 1, sy + 16, 0x33FFFFFF);
                context.fill(sx + 15, sy, sx + 16, sy + 16, 0x33FFFFFF);
                context.fill(sx, sy + 15, sx + 16, sy + 16, 0x33FFFFFF);
            }
        }

        mats.popMatrix();
    }

    private int[] elementBounds(HudElement el) {
        if (el.isArmor) return armorElementBounds(el, SimulatedArmorOverlay.getHudScale());
        if (el.isInventory) return invElementBounds(el, SimulatedInventoryOverlay.getHudScale());
        if (el.isChest) return chestElementBounds(el, SimulatedChestOverlay.getHudScale());
        int x = el.module.hudX();
        int y = el.module.hudY();
        double s = el.module.hudScale();
        if ("TargetHUD".equals(el.label)) {
            int labelH = (int)(BOX_H * s);
            int labelW = (int)((textRenderer.getWidth(el.label) + 16) * s);
            int contentW = (int)(200 * s);
            int totalW = Math.max(labelW, contentW);
            return new int[]{x, y - labelH, totalW, (int)(48 * s) + labelH};
        }
        if ("ModuleList".equals(el.label) && client != null && client.player != null) {
            int mw = AstraClient.MODULES.all().stream()
                .filter(Module::enabled).filter(m -> !m.isHiddenFromList())
                .mapToInt(m -> textRenderer.getWidth(m.name()))
                .max().orElse(80);
            int mh = (int)(AstraClient.MODULES.all().stream()
                .filter(Module::enabled).filter(m -> !m.isHiddenFromList())
                .count() * 11 * s);
            return new int[]{x, y, Math.max((int)(mw * s), 20), Math.max(mh, 20)};
        }
        if ("Cooldowns".equals(el.label)) {
            if (x <= -999) x = width / 2 - (int)(16 * s);
            if (y <= -999) y = height / 2 + (int)(4 * s);
            int iconSize = (int)(24 * s);
            int padding = (int)(4 * s);
            int totalSize = iconSize + padding * 2;
            return new int[]{x, y, totalSize, totalSize};
        }
        int bw = (int)((textRenderer.getWidth(el.label) + 16) * s);
        return new int[]{x, y, bw, (int)(BOX_H * s)};
    }

    private void renderTargetHudPreview(DrawContext context, int x, int y, double s) {
        if (client == null || client.player == null) return;
        var mats = context.getMatrices();
        mats.pushMatrix();
        mats.translate(x, y);
        mats.scale((float) s, (float) s);

        int cardWidth = 200;
        int pad = 4;
        int contentHeight = 10 + 4 + 4 + 10 + 20;
        context.fill(0, 0, cardWidth, contentHeight, (ThemeManager.accent() & 0x00FFFFFF) | 0x90000000);

        String name = client.player.getName().getString();
        int textX = pad + 22;
        context.fill(pad, pad, pad + 18, pad + 18, (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000);
        context.drawTextWithShadow(textRenderer, name.substring(0, Math.min(1, name.length())), pad + 6, pad + 4, 0xFF84C9EE);
        context.drawTextWithShadow(textRenderer, name, textX, pad, 0xFF84C9EE);

        float hp = client.player.getHealth();
        String hpStr = String.format("%.0f", hp);
        context.drawTextWithShadow(textRenderer, hpStr, cardWidth - pad - textRenderer.getWidth(hpStr), pad, 0xFF00FF00);

        int barY = pad + 10;
        int barH = 4;
        context.fill(pad, barY, cardWidth - pad, barY + barH, (ThemeManager.muted() & 0x00FFFFFF) | 0xFF000000);
        float maxHp = client.player.getMaxHealth();
        float ratio = maxHp > 0 ? Math.min(hp / maxHp, 1) : 0;
        if (ratio > 0) {
            context.fill(pad, barY, pad + (int) ((cardWidth - pad * 2) * ratio), barY + barH, 0xFF00FF00);
        }

        mats.popMatrix();
    }

    private void renderModuleListPreview(DrawContext context, int x, int y, double s) {
        if (client == null || client.player == null) return;
        var mats = context.getMatrices();
        mats.pushMatrix();
        mats.translate(x, y);
        mats.scale((float) s, (float) s);

        int yy = 0;
        for (Module module : AstraClient.MODULES.all().stream()
                 .filter(Module::enabled)
                 .filter(m -> !m.isHiddenFromList())
                 .sorted(Comparator.comparing(Module::name))
                 .toList()) {
            context.drawTextWithShadow(textRenderer, module.name(), 0, yy, 0xFFFFFFFF);
            yy += 11;
        }

        mats.popMatrix();
    }

    private void renderGrid(DrawContext context) {
        double s = SimulatedInventoryOverlay.getHudScale();
        int ox = invGridOx(s);
        int oy = invGridOy(s);

        int lh = (int)(BOX_H * s);
        int ly = oy - lh;

        // Draw label ABOVE the grid
        String label = "Inventory";
        int lw = (int)((textRenderer.getWidth(label) + 16) * s);
        context.fill(ox, ly, ox + lw, ly + lh, (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
        context.fill(ox, ly, ox + 3, ly + lh, COLORS[2]);
        var mats = context.getMatrices();
        mats.pushMatrix();
        int textW = textRenderer.getWidth(label);
        float tx = ox + (int)((lw - textW * s) / 2);
        float ty = (float)(ly + (lh - (int)(9 * s)) / 2.0);
        mats.translate(tx, ty);
        mats.scale((float) s, (float) s);
        context.drawTextWithShadow(textRenderer, label, 0, 0, 0xFFFFFFFF);
        mats.popMatrix();

        // Draw inventory grid below the label
        int gy = oy;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox, gy);
        context.getMatrices().scale((float) s, (float) s);
        if (client != null && client.player != null) {
            for (int i = 9; i < 45; i++) {
                net.minecraft.screen.slot.Slot slot = client.player.playerScreenHandler.getSlot(i);
                ItemStack stack = slot.getStack();
                if (!stack.isEmpty()) {
                    context.drawItem(stack, slot.x, slot.y);
                    context.drawStackOverlay(textRenderer, stack, slot.x, slot.y);
                }
            }
        }
        context.getMatrices().popMatrix();
    }

    private void renderChestGrid(DrawContext context, HudElement el) {
        double s = SimulatedChestOverlay.getHudScale();
        int containerRows = 3;
        int chestBgWidth = 176;
        int chestBgHeight = 114 + containerRows * 18;
        int ox = chestGridOx(s);
        int oy = chestGridOy(s);

        int lh = (int)(BOX_H * s);
        int ly = oy - lh;
        String label = "Chest";
        int lw = (int)((textRenderer.getWidth(label) + 16) * s);
        context.fill(ox, ly, ox + lw, ly + lh, (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
        context.fill(ox, ly, ox + 3, ly + lh, COLORS[2]);
        var mats = context.getMatrices();
        mats.pushMatrix();
        int textW = textRenderer.getWidth(label);
        float tx = ox + (int)((lw - textW * s) / 2);
        float ty = (float)(ly + (lh - (int)(9 * s)) / 2.0);
        mats.translate(tx, ty);
        mats.scale((float) s, (float) s);
        context.drawTextWithShadow(textRenderer, label, 0, 0, 0xFFFFFFFF);
        mats.popMatrix();

        int gy = oy;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ox, gy);
        context.getMatrices().scale((float) s, (float) s);
        if (client != null && client.player != null) {
            var handler = client.player.currentScreenHandler;
            if (handler != client.player.playerScreenHandler) {
                int containerSize = SimulatedChestOverlay.getContainerSize(handler, client);
                for (int i = 0; i < containerSize && i < handler.slots.size(); i++) {
                    var slot = handler.getSlot(i);
                    var stack = slot.getStack();
                    if (!stack.isEmpty()) {
                        context.drawItem(stack, slot.x, slot.y);
                        context.drawStackOverlay(textRenderer, stack, slot.x, slot.y);
                    }
                }
            }
        }
        context.getMatrices().popMatrix();
    }

    private int chestGridOx(double s) {
        return (int)(width / 2.0 - (176 * s / 2)) + SimulatedChestOverlay.getHudX();
    }

    private int chestGridOy(double s) {
        int rows = 3;
        int chestBgHeight = 114 + rows * 18;
        return (int)(height / 2.0 - (chestBgHeight * s / 2)) + SimulatedChestOverlay.getHudY();
    }

    private int invGridOx(double s) {
        return (int)(width / 2.0 - (176 * s / 2)) + SimulatedInventoryOverlay.getHudX();
    }

    private int invGridOy(double s) {
        return (int)(height / 2.0 - (166 * s / 2)) + SimulatedInventoryOverlay.getHudY();
    }

    private int[] invElementBounds(HudElement el, double s) {
        int ox = invGridOx(s);
        int oy = invGridOy(s);
        int lh = (int)(BOX_H * s);
        int lw = (int)((textRenderer.getWidth("Inventory") + 16) * s);
        int labelW = Math.max(lw, (int)(176 * s));
        int totalH = lh + (int)(166 * s);
        return new int[]{ox, oy - lh, labelW, totalH};
    }

    private int[] chestElementBounds(HudElement el, double s) {
        int ox = chestGridOx(s);
        int oy = chestGridOy(s);
        int rows = 3;
        int chestBgHeight = 114 + rows * 18;
        int lh = (int)(BOX_H * s);
        int lw = (int)((textRenderer.getWidth("Chest") + 16) * s);
        int labelW = Math.max(lw, (int)(176 * s));
        int totalH = lh + (int)(chestBgHeight * s);
        return new int[]{ox, oy - lh, labelW, totalH};
    }

    private int[] armorElementBounds(HudElement el, double s) {
        int x = SimulatedArmorOverlay.getHudX();
        int y = SimulatedArmorOverlay.getHudY();
        if (x <= -999) x = width - 96;
        if (y <= -999) y = height / 4;
        int ax = x + (int)(8 * s);
        int ay = y + (int)(8 * s);
        int labelH = (int)(BOX_H * s);
        int labelW = (int)((textRenderer.getWidth("Armor") + 16) * s);
        int contentW = (int)(80 * s);
        int totalW = Math.max(labelW, contentW);
        return new int[]{ax, ay - labelH, totalW, labelH + (int)(80 * s)};
    }

    private void renderDropdown(DrawContext context, int mouseX, int mouseY) {
        double scale;
        int dx, dy;
        if (dropdownTarget.isArmor) {
            scale = SimulatedArmorOverlay.getHudScale();
            int[] db = elementBounds(dropdownTarget);
            dx = db[0];
            dy = db[1] + db[3] + 2;
        } else if (dropdownTarget.isChest) {
            scale = SimulatedChestOverlay.getHudScale();
            int ox = (int)(width / 2.0 - (176 * scale / 2)) + SimulatedChestOverlay.getHudX();
            int rows = 3;
            int chestBgHeight = 114 + rows * 18;
            int oy = (int)(height / 2.0 - (chestBgHeight * scale / 2)) + SimulatedChestOverlay.getHudY();
            dx = ox;
            dy = oy + (int)(chestBgHeight * scale) + 2;
        } else if (dropdownTarget.isInventory) {
            scale = SimulatedInventoryOverlay.getHudScale();
            int ox = (int)(width / 2.0 - (176 * scale / 2)) + SimulatedInventoryOverlay.getHudX();
            int oy = (int)(height / 2.0 - (166 * scale / 2)) + SimulatedInventoryOverlay.getHudY();
            dx = ox;
            dy = oy + (int)(166 * scale) + 2;
        } else {
            scale = dropdownTarget.module.hudScale();
            int[] db = elementBounds(dropdownTarget);
            dx = db[0];
            dy = db[1] + db[3] + 2;
        }
        int dw = 100;
        boolean isArmor = dropdownTarget != null && dropdownTarget.isArmor;
        int dh = (PRESET_SCALES.length + (isArmor ? 1 : 0)) * 18 + 4;

        context.fill(dx, dy, dx + dw, dy + dh, (ThemeManager.panel() & 0x00FFFFFF) | 0xEE000000);
        context.drawTextWithShadow(textRenderer, "Scale", dx + 4, dy + 2, ThemeManager.muted());

        for (int i = 0; i < PRESET_SCALES.length; i++) {
            int iy = dy + 14 + i * 18;
            boolean hovered = mouseX >= dx && mouseX <= dx + dw && mouseY >= iy && mouseY <= iy + 18;
            if (hovered) context.fill(dx, iy, dx + dw, iy + 18, (ThemeManager.accent() & 0x00FFFFFF) | 0x44000000);
            String label = String.format("%.2fx", PRESET_SCALES[i]);
            double curScale = dropdownTarget.isArmor ? SimulatedArmorOverlay.getHudScale()
                : dropdownTarget.isChest ? SimulatedChestOverlay.getHudScale()
                : dropdownTarget.isInventory ? SimulatedInventoryOverlay.getHudScale()
                : dropdownTarget.module.hudScale();
            boolean sel = Math.abs(curScale - PRESET_SCALES[i]) < 0.01;
            context.drawTextWithShadow(textRenderer, label + (sel ? " \u2713" : ""), dx + 8, iy + 4, sel ? ThemeManager.accent() : 0xFFFFFFFF);
        }
        if (dropdownTarget.isArmor) {
            int iy = dy + 14 + PRESET_SCALES.length * 18;
            int sep = iy - 2;
            context.fill(dx + 4, sep, dx + dw - 4, sep + 1, 0x44FFFFFF);
            context.drawTextWithShadow(textRenderer, "Orientation", dx + 4, iy + 2, ThemeManager.muted());
            boolean isVert = SimulatedArmorOverlay.isVertical();
            String horizLabel = "[  ] Horizontal";
            String vertLabel = "[ ] Vertical";
            String hCheck = isVert ? " [ ]" : " [\u2713]";
            String vCheck = isVert ? " [\u2713]" : " [ ]";
            int hY = iy + 14;
            int vY = hY + 14;
            boolean hHov = mouseX >= dx && mouseX <= dx + dw && mouseY >= hY && mouseY <= hY + 14;
            boolean vHov = mouseX >= dx && mouseX <= dx + dw && mouseY >= vY && mouseY <= vY + 14;
            if (hHov) context.fill(dx, hY, dx + dw, hY + 14, (ThemeManager.accent() & 0x00FFFFFF) | 0x44000000);
            if (vHov) context.fill(dx, vY, dx + dw, vY + 14, (ThemeManager.accent() & 0x00FFFFFF) | 0x44000000);
            context.drawTextWithShadow(textRenderer, "Horizontal" + hCheck, dx + 8, hY + 2, isVert ? 0xFFFFFFFF : ThemeManager.accent());
            context.drawTextWithShadow(textRenderer, "Vertical" + vCheck, dx + 8, vY + 2, isVert ? ThemeManager.accent() : 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) return false;
        double step = verticalAmount > 0 ? 0.1 : -0.1;

        for (HudElement el : elements) {
            int[] b = elementBounds(el);
            if (mouseX >= b[0] && mouseX <= b[0] + b[2] && mouseY >= b[1] && mouseY <= b[1] + b[3]) {
                double ns;
                if (el.isArmor) {
                    double cur = SimulatedArmorOverlay.getHudScale();
                    ns = Math.round(Math.max(0.25, Math.min(3.0, cur + step)) * 100) / 100.0;
                    SimulatedArmorOverlay.setHudScale(ns);
                } else if (el.isChest) {
                    double cur = SimulatedChestOverlay.getHudScale();
                    ns = Math.round(Math.max(0.25, Math.min(3.0, cur + step)) * 100) / 100.0;
                    SimulatedChestOverlay.setHudScale(ns);
                } else if (el.isInventory) {
                    double cur = SimulatedInventoryOverlay.getHudScale();
                    ns = Math.round(Math.max(0.25, Math.min(3.0, cur + step)) * 100) / 100.0;
                    SimulatedInventoryOverlay.setHudScale(ns);
                } else {
                    double cur = el.module.hudScale();
                    ns = Math.round(Math.max(0.25, Math.min(3.0, cur + step)) * 100) / 100.0;
                    el.module.hudScale(ns);
                }
                return true;
            }
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int btn = click.button();

        // If dropdown open, check its items first
        if (dropdownTarget != null) {
            double dscale;
            int dx, dy;
            if (dropdownTarget.isArmor) {
                dscale = SimulatedArmorOverlay.getHudScale();
                int[] db = elementBounds(dropdownTarget);
                dx = db[0];
                dy = db[1] + db[3] + 2;
            } else if (dropdownTarget.isChest) {
                dscale = SimulatedChestOverlay.getHudScale();
                dx = (int)(width / 2.0 - (176 * dscale / 2)) + SimulatedChestOverlay.getHudX();
                int rows = 3;
                int chestBgHeight = 114 + rows * 18;
                dy = (int)(height / 2.0 - (chestBgHeight * dscale / 2)) + SimulatedChestOverlay.getHudY()
                    + (int)(chestBgHeight * dscale) + 2;
            } else if (dropdownTarget.isInventory) {
                dscale = SimulatedInventoryOverlay.getHudScale();
                dx = (int)(width / 2.0 - (176 * dscale / 2)) + SimulatedInventoryOverlay.getHudX();
                dy = (int)(height / 2.0 - (166 * dscale / 2)) + SimulatedInventoryOverlay.getHudY()
                    + (int)(166 * dscale) + 2;
            } else {
                dscale = dropdownTarget.module.hudScale();
                int[] db = elementBounds(dropdownTarget);
                dx = db[0];
                dy = db[1] + db[3] + 2;
            }
            int dw = 100;
            int dh = PRESET_SCALES.length * 18 + 4;

            if (mx >= dx && mx <= dx + dw && my >= dy && my <= dy + dh) {
                if (btn == 0) {
                    int idx = (int)((my - dy - 14) / 18);
                    if (idx >= 0 && idx < PRESET_SCALES.length) {
                        if (dropdownTarget.isArmor) {
                            SimulatedArmorOverlay.setHudScale(PRESET_SCALES[idx]);
                        } else if (dropdownTarget.isChest) {
                            SimulatedChestOverlay.setHudScale(PRESET_SCALES[idx]);
                        } else if (dropdownTarget.isInventory) {
                            SimulatedInventoryOverlay.setHudScale(PRESET_SCALES[idx]);
                        } else {
                            dropdownTarget.module.hudScale(PRESET_SCALES[idx]);
                        }
                    } else if (dropdownTarget.isArmor) {
                        int orientRow = PRESET_SCALES.length;
                        if (idx == orientRow) {
                            SimulatedArmorOverlay.setVertical(false);
                        } else if (idx == orientRow + 1) {
                            SimulatedArmorOverlay.setVertical(true);
                        }
                    }
                }
                dropdownTarget = null;
                return true;
            }
            dropdownTarget = null;
        }

        // Check HUD element hits (right-click for dropdown, left-click for drag)
        for (HudElement el : elements) {
            int[] b = elementBounds(el);
            if (mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3]) {
                if (btn == 1) {
                    dropdownTarget = el;
                    return true;
                }
                if (btn == 0) {
                    dragging = el;
                    if (el.isArmor) {
                        int ux = SimulatedArmorOverlay.getHudX();
                        int uy = SimulatedArmorOverlay.getHudY();
                        if (ux <= -999) ux = width - 96;
                        if (uy <= -999) uy = height / 4;
                        dragOffX = (int) mx - ux;
                        dragOffY = (int) my - uy;
                    } else if (el.isChest) {
                        int[] ib = chestElementBounds(el, SimulatedChestOverlay.getHudScale());
                        dragOffX = (int) mx - ib[0];
                        dragOffY = (int) my - ib[1];
                    } else if (el.isInventory) {
                        int[] ib = invElementBounds(el, SimulatedInventoryOverlay.getHudScale());
                        dragOffX = (int) mx - ib[0];
                        dragOffY = (int) my - ib[1];
                    } else {
                        int usedX = el.module.hudX();
                        int usedY = el.module.hudY();
                        if (usedX <= -999 || usedY <= -999) {
                            usedX = b[0];
                            usedY = b[1];
                        }
                        dragOffX = (int) mx - usedX;
                        dragOffY = (int) my - usedY;
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        double mx = click.x();
        double my = click.y();

        if (dragging != null) {
            if (dragging.isArmor) {
                int[] b = elementBounds(dragging);
                int nx = Math.min(width - b[2], (int) mx - dragOffX);
                int ny = Math.min(height - b[3], (int) my - dragOffY);
                SimulatedArmorOverlay.setHudX(nx);
                SimulatedArmorOverlay.setHudY(ny);
            } else if (dragging.isChest) {
                double s = SimulatedChestOverlay.getHudScale();
                int[] b = chestElementBounds(dragging, s);
                int nx = Math.min(width - b[2], (int) mx - dragOffX);
                int ny = Math.min(height - b[3], (int) my - dragOffY);
                int rows = 3;
                int chestBgHeight = 114 + rows * 18;
                int offX = nx - (int)(width / 2.0 - (176 * s / 2));
                int offY = ny + (int)(BOX_H * s) - (int)(height / 2.0 - (chestBgHeight * s / 2));
                SimulatedChestOverlay.setHudX(offX);
                SimulatedChestOverlay.setHudY(offY);
            } else if (dragging.isInventory) {
                double s = SimulatedInventoryOverlay.getHudScale();
                int[] b = invElementBounds(dragging, s);
                int nx = Math.min(width - b[2], (int) mx - dragOffX);
                int ny = Math.min(height - b[3], (int) my - dragOffY);
                int offX = nx - (int)(width / 2.0 - (176 * s / 2));
                int offY = ny + (int)(BOX_H * s) - (int)(height / 2.0 - (166 * s / 2));
                SimulatedInventoryOverlay.setHudX(offX);
                SimulatedInventoryOverlay.setHudY(offY);
            } else {
                int[] b = elementBounds(dragging);
                int nx = Math.min(width - b[2], (int) mx - dragOffX);
                int ny = Math.min(height - b[3], (int) my - dragOffY);
                dragging.module.hudX(nx);
                dragging.module.hudY(ny);
            }
            return true;
        }

        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        gridDragging = false;
        return super.mouseReleased(click);
    }
}
