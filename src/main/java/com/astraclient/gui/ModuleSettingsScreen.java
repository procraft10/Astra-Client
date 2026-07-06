package com.astraclient.gui;

import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.Keybind;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.Setting;
import com.astraclient.module.setting.SettingGroup;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.text.DecimalFormat;
import java.util.List;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import com.astraclient.module.setting.TextSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.ListSetting;
import com.astraclient.module.impl.misc.AutoBanLoggerModule;
import com.astraclient.module.impl.player.DeathAuraModule;

public final class ModuleSettingsScreen extends Screen {
    private static final int BIND_ACTIVE = 0xFFFF6600;
    private static final int ROW_H = 30;
    private static final DecimalFormat FMT = new DecimalFormat("#.##");
    private final Screen parent;
    private final Module module;
    private int scrollY;
    private Object dragging;
    private boolean listening;
    private int contentHeight;
    private EnumSetting<?> openEnumDropdown;
    private ModeSetting openModeDropdown;
    private int dropdownY;
    private ListSetting openListDropdown;
    private int listDropdownY;
    private TextSetting editingText;
    private StringBuilder textBuffer;
    private int textCursor;
    private int textSelStart;
    private int textScrollOff;
    private String testWebhookResult;
    private int testWebhookTimer;
    private int deathAuraScroll;
    private int editingDeathAuraIndex = -1;
    private int activeGroup;
    private List<SettingGroup> cachedGroups;

    public ModuleSettingsScreen(Screen parent, Module module) {
        super(Text.literal(module.name()));
        this.parent = parent;
        this.module = module;
    }

    @Override
    protected void init() {
        scrollY = 0;
        cachedGroups = module.hasGroups() ? module.groups() : List.of();
        activeGroup = 0;
        updateContentHeight();
        editingText = null;
        openEnumDropdown = null;
        openModeDropdown = null;
        openListDropdown = null;
        textCursor = 0;
        textSelStart = -1;
        textScrollOff = 0;
        testWebhookResult = null;
        testWebhookTimer = 0;
        deathAuraScroll = 0;
        editingDeathAuraIndex = -1;
    }

    private void updateContentHeight() {
        List<Setting<?>> active = activeSettings();
        contentHeight = active.size() * ROW_H + 40;
    }

    private List<Setting<?>> activeSettings() {
        List<Setting<?>> raw;
        if (cachedGroups.isEmpty()) {
            raw = module.settings();
        } else {
            if (activeGroup < 0 || activeGroup >= cachedGroups.size()) return List.of();
            raw = cachedGroups.get(activeGroup).settings();
        }
        List<Setting<?>> visible = new java.util.ArrayList<>();
        for (Setting<?> s : raw) {
            if (s.isVisible()) visible.add(s);
        }
        return visible;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, ThemeManager.bg());
        context.fill(width / 2 - 120, 10, width / 2 + 120, 36, ThemeManager.panel());
        context.drawTextWithShadow(textRenderer, module.name(), width / 2 - textRenderer.getWidth(module.name()) / 2, 18, ThemeManager.accent());

        int center = width / 2;
        int panelTop = 46;
        int panelBottom = height - 10;
        int panelWidth = 220;
        int panelLeft = center - panelWidth / 2;
        int panelRight = center + panelWidth / 2;

        int deathAuraPanelHeight = 0;
        if (module instanceof DeathAuraModule death) {
            int DA_MAX_H = 170;
            java.util.List<String> msgs = death.killMessages;
            int contentH = 14 + msgs.size() * 20 + 20;
            if (contentH > DA_MAX_H) {
                deathAuraScroll = Math.min(deathAuraScroll, contentH - DA_MAX_H);
            } else {
                deathAuraScroll = 0;
            }
            int visibleH = Math.min(contentH, DA_MAX_H);
            deathAuraPanelHeight = visibleH + 4;

            int boxLeft = center - 100;
            int boxRight = center + 100;

            context.enableScissor(panelLeft, panelTop, panelRight, panelTop + visibleH);

            int curY = panelTop - deathAuraScroll;
            context.drawTextWithShadow(textRenderer, "Kill Messages", boxLeft, curY, ThemeManager.accent());
            curY += 14;

            for (int i = 0; i < msgs.size(); i++) {
                String msg = msgs.get(i);
                if (curY + 18 > panelTop && curY < panelTop + visibleH) {
                    if (i == editingDeathAuraIndex) {
                        String editText = textBuffer.toString();
                        context.fill(boxLeft, curY, boxRight, curY + 18, (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000);
                        context.enableScissor(boxLeft + 2, curY, boxRight - 16, curY + 18);
                        int txtX = boxLeft + 2 - textScrollOff;
                        int txtY = curY + 3;
                        context.drawTextWithShadow(textRenderer, editText, txtX, txtY, ThemeManager.accent());
                        String beforeCursor = editText.substring(0, Math.min(textCursor, editText.length()));
                        int cursorX = txtX + textRenderer.getWidth(beforeCursor);
                        if ((System.currentTimeMillis() / 500) % 2 == 0) {
                            context.fill(cursorX, txtY - 1, cursorX + 1, txtY + 9, 0xFFFFFFFF);
                        }
        context.disableScissor();
                    } else {
                        context.fill(boxLeft, curY, boxRight, curY + 18, (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
                        String display = msg;
                        if (textRenderer.getWidth(msg) > 190) {
                            while (textRenderer.getWidth(display + "...") > 190 && display.length() > 1) {
                                display = display.substring(0, display.length() - 1);
                            }
                            display += "...";
                        }
                        context.drawTextWithShadow(textRenderer, display, boxLeft + 2, curY + 3, ThemeManager.accent());
                    }
                    int delX = boxRight - 14;
                    boolean delHov = inside(mouseX, mouseY, delX, curY, delX + 12, curY + 18);
                    int delColor = delHov ? 0xFFFF4444 : ThemeManager.muted();
                    context.drawTextWithShadow(textRenderer, "X", delX + 2, curY + 3, delColor);
                }
                curY += 20;
            }

            if (curY + 14 > panelTop && curY < panelTop + visibleH) {
                boolean addHov = inside(mouseX, mouseY, boxLeft, curY, boxLeft + 80, curY + 14);
                context.fill(boxLeft, curY, boxLeft + 80, curY + 14, addHov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
                context.drawTextWithShadow(textRenderer, "Add New", boxLeft + 4, curY + 2, addHov ? ThemeManager.accent() : ThemeManager.muted());

                boolean resetHov = inside(mouseX, mouseY, boxLeft + 90, curY, boxLeft + 170, curY + 14);
                context.fill(boxLeft + 90, curY, boxLeft + 170, curY + 14, resetHov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
                context.drawTextWithShadow(textRenderer, "Reset Defaults", boxLeft + 94, curY + 2, resetHov ? ThemeManager.accent() : ThemeManager.muted());
            }

            context.disableScissor();

            if (contentH > DA_MAX_H) {
                int trackH = DA_MAX_H;
                int thumbH = Math.max(16, trackH * trackH / contentH);
                int maxScroll = contentH - DA_MAX_H;
                int thumbY = panelTop + (int) ((float) deathAuraScroll / maxScroll * (trackH - thumbH));
                context.fill(panelRight - 4, thumbY, panelRight - 1, thumbY + thumbH, ThemeManager.accentWithAlpha(0x40));
            }
        }

        int groupTabsHeight = 0;
        if (!cachedGroups.isEmpty() && cachedGroups.size() > 1) {
            groupTabsHeight = 16;
            int tabTop = panelTop + deathAuraPanelHeight;
            context.fill(panelLeft, tabTop, panelRight, tabTop + groupTabsHeight, ThemeManager.bg());
            int tabX = panelLeft + 4;
            for (int gi = 0; gi < cachedGroups.size(); gi++) {
                String gn = cachedGroups.get(gi).name();
                int tw = textRenderer.getWidth(gn) + 12;
                boolean hover = inside(mouseX, mouseY, tabX, tabTop, tabX + tw, tabTop + groupTabsHeight);
                boolean selected = gi == activeGroup;
                int bg = selected ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (hover ? (ThemeManager.panel() & 0x00FFFFFF) | 0x40000000 : 0x00000000);
                if (bg != 0) context.fill(tabX, tabTop, tabX + tw, tabTop + groupTabsHeight, bg);
                context.drawTextWithShadow(textRenderer, gn, tabX + 6, tabTop + 4, selected ? ThemeManager.accent() : ThemeManager.muted());
                tabX += tw + 2;
            }
            context.fill(panelLeft, tabTop + groupTabsHeight - 1, panelRight, tabTop + groupTabsHeight, (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000);
        }

        int settingsTop = panelTop + deathAuraPanelHeight + groupTabsHeight;

        context.enableScissor(panelLeft, settingsTop, panelRight, panelBottom);

        List<Setting<?>> settings = activeSettings();

        for (int i = 0; i < settings.size(); i++) {
            Setting<?> setting = settings.get(i);
            int y = settingsTop + i * ROW_H + scrollY;

            if (y + ROW_H < settingsTop || y > panelBottom) continue;

            if (setting instanceof BoolSetting bool) {
                String label = (bool.get() ? "[X]" : "[ ]") + " " + setting.name();
                context.drawTextWithShadow(textRenderer, label, center - 100, y + 2, bool.get() ? ThemeManager.accent() : ThemeManager.muted());
            } else if (setting instanceof NumberSetting number) {
                context.drawTextWithShadow(textRenderer, setting.name(), center - 100, y + 1, ThemeManager.muted());
                drawSlider(context, center, y + 10, number.min(), number.max(), number.get(), FMT.format(number.get()));
            } else if (setting instanceof IntSetting intSetting) {
                context.drawTextWithShadow(textRenderer, setting.name(), center - 100, y + 1, ThemeManager.muted());
                intSlider(context, center, y + 10, intSetting.min(), intSetting.max(), intSetting.get(), String.valueOf(intSetting.get()));
            } else if (setting instanceof TextSetting text) {
                boolean isEditing = editingText == text;
                String fullText = isEditing ? textBuffer.toString() : text.get();
                boolean isWebhook = setting.name().contains("Webhook");
                int boxLeft = center - 100;
                int boxRight = center + 100;
                int boxTop = y;
                int boxBottom = y + ROW_H;
                context.fill(boxLeft, boxTop, boxRight, boxBottom, isEditing ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
                context.drawTextWithShadow(textRenderer, setting.name(), boxLeft + 2, boxTop + 1, ThemeManager.muted());
                if (isWebhook && !fullText.isEmpty()) {
                    boolean valid = AutoBanLoggerModule.isValidWebhookUrl(fullText);
                    int labelW = textRenderer.getWidth(setting.name());
                    context.drawTextWithShadow(textRenderer, valid ? "\u2713" : "\u2717", boxLeft + 6 + labelW, boxTop + 1, valid ? 0xFF00FF00 : 0xFFFF4444);
                }
                if (!isEditing && fullText.isEmpty()) {
                    String hint = isWebhook ? "No webhook configured" : "click to type...";
                    context.drawTextWithShadow(textRenderer, hint, boxLeft + 2, boxTop + 12, ThemeManager.muted());
                } else if (isEditing) {
                    int boxInnerW = boxRight - boxLeft - 6;
                    int textFullW = textRenderer.getWidth(fullText);
                    int maxScroll = Math.max(0, textFullW - boxInnerW);
                    if (textScrollOff < 0) textScrollOff = 0;
                    if (textScrollOff > maxScroll) textScrollOff = maxScroll;
                    context.enableScissor(boxLeft + 2, boxTop + 10, boxRight - 2, boxBottom - 2);
                    int txtX = boxLeft + 2 - textScrollOff;
                    int txtY = boxTop + 12;

                    int selStart = textSelStart;
                    int selEnd = textCursor;
                    if (selStart > selEnd) { int tmp = selStart; selStart = selEnd; selEnd = tmp; }

                    if (selStart >= 0 && selStart < selEnd) {
                        String beforeSel = fullText.substring(0, selStart);
                        String sel = fullText.substring(selStart, selEnd);
                        String afterSel = fullText.substring(selEnd);
                        int beforeW = textRenderer.getWidth(beforeSel);
                        int selW = textRenderer.getWidth(sel);
                        context.fill(txtX + beforeW, txtY - 1, txtX + beforeW + selW, txtY + 9, (ThemeManager.accent() & 0x00FFFFFF) | 0x40000000);
                        context.drawTextWithShadow(textRenderer, beforeSel, txtX, txtY, ThemeManager.accent());
                        context.drawTextWithShadow(textRenderer, sel, txtX + beforeW, txtY, 0xFFFFFFFF);
                        context.drawTextWithShadow(textRenderer, afterSel, txtX + beforeW + selW, txtY, ThemeManager.accent());
                    } else {
                        context.drawTextWithShadow(textRenderer, fullText, txtX, txtY, ThemeManager.accent());
                    }

                    String beforeCursor = fullText.substring(0, textCursor);
                    int cursorX = txtX + textRenderer.getWidth(beforeCursor);
                    if ((System.currentTimeMillis() / 500) % 2 == 0) {
                        context.fill(cursorX, txtY - 1, cursorX + 1, txtY + 9, 0xFFFFFFFF);
                    }

                    context.disableScissor();
                } else {
                    context.enableScissor(boxLeft + 2, boxTop + 10, boxRight - 2, boxBottom - 2);
                    context.drawTextWithShadow(textRenderer, fullText, boxLeft + 2, boxTop + 12, ThemeManager.accent());
                    context.disableScissor();
                }
                if (isWebhook) {
                    // shown next to label above
                }
            } else if (setting instanceof EnumSetting<?> enm) {
                String value = enm.get() != null ? enm.get().toString() : "?";
                context.drawTextWithShadow(textRenderer, setting.name() + ": " + value, center - 100, y + 2, ThemeManager.accent());
            } else if (setting instanceof ModeSetting mode) {
                String display = setting.name() + ": " + mode.get();
                boolean danger = "OFF (DANGEROUS)".equals(mode.get());
                int color = danger ? 0xFFFF4444 : ThemeManager.accent();
                context.drawTextWithShadow(textRenderer, display, center - 100, y + 2, color);
            } else if (setting instanceof ListSetting list) {
                String display = setting.name() + ": " + String.join(", ", list.get());
                if (display.length() > 30) display = display.substring(0, 27) + "...";
                context.drawTextWithShadow(textRenderer, display, center - 100, y + 2, ThemeManager.accent());
            }
        }

        context.disableScissor();

        // ─── Tooltip ─────────────────────────────────────────────────────
        String tooltip = null;
        for (int ti = 0; ti < settings.size(); ti++) {
            Setting<?> s = settings.get(ti);
            int y = settingsTop + ti * ROW_H + scrollY;
            if (inside(mouseX, mouseY, panelLeft, y, panelRight, y + ROW_H)) {
                String desc = s.description();
                if (desc != null && !desc.isEmpty()) tooltip = desc;
                break;
            }
        }
        if (tooltip != null) {
            int tw = textRenderer.getWidth(tooltip);
            int ttX = Math.min(mouseX + 8, width - tw - 6);
            int ttY = mouseY - 16;
            int pad = 4;
            context.fill(ttX - pad, ttY - pad, ttX + tw + pad, ttY + 10 + pad, ThemeManager.bg());
            context.drawTextWithShadow(textRenderer, tooltip, ttX, ttY, ThemeManager.accent());
        }

        int dropX = center - 100;
        int dropW = 200;
        int dropItemH = 12;

        if (openEnumDropdown != null) {
            Object[] constants = openEnumDropdown.type().getEnumConstants();
            int dropTop = dropdownY + 14;
            int dropBottom = dropTop + constants.length * dropItemH;
            context.fill(dropX - 2, dropTop - 2, dropX + dropW + 2, dropBottom + 2, ThemeManager.bg());
            context.fill(dropX, dropTop, dropX + dropW, dropBottom, (ThemeManager.panel() & 0x00FFFFFF) | 0xE0000000);
            for (int ei = 0; ei < constants.length; ei++) {
                int ey = dropTop + ei * dropItemH;
                boolean hovered = inside(mouseX, mouseY, dropX, ey, dropX + dropW, ey + dropItemH);
                if (hovered) context.fill(dropX, ey, dropX + dropW, ey + dropItemH, (ThemeManager.accent() & 0x00FFFFFF) | 0x40000000);
                int c = hovered ? 0xFFFFFFFF : ThemeManager.accent();
                context.drawTextWithShadow(textRenderer, constants[ei].toString(), dropX + 4, ey, c);
            }
        } else if (openModeDropdown != null) {
            String[] opts = openModeDropdown.options();
            int dropTop = dropdownY + 14;
            int dropBottom = dropTop + opts.length * dropItemH;
            context.fill(dropX - 2, dropTop - 2, dropX + dropW + 2, dropBottom + 2, ThemeManager.bg());
            context.fill(dropX, dropTop, dropX + dropW, dropBottom, (ThemeManager.panel() & 0x00FFFFFF) | 0xE0000000);
            for (int ei = 0; ei < opts.length; ei++) {
                int ey = dropTop + ei * dropItemH;
                boolean hovered = inside(mouseX, mouseY, dropX, ey, dropX + dropW, ey + dropItemH);
                if (hovered) context.fill(dropX, ey, dropX + dropW, ey + dropItemH, (ThemeManager.accent() & 0x00FFFFFF) | 0x40000000);
                int c = hovered ? 0xFFFFFFFF : ThemeManager.accent();
                context.drawTextWithShadow(textRenderer, opts[ei], dropX + 4, ey, c);
            }
        } else if (openListDropdown != null) {
            java.util.List<String> opts = openListDropdown.allOptions();
            int dropTop = listDropdownY + 14;
            int dropBottom = dropTop + opts.size() * dropItemH;
            context.fill(dropX - 2, dropTop - 2, dropX + dropW + 2, dropBottom + 2, ThemeManager.bg());
            context.fill(dropX, dropTop, dropX + dropW, dropBottom, (ThemeManager.panel() & 0x00FFFFFF) | 0xE0000000);
            for (int ei = 0; ei < opts.size(); ei++) {
                int ey = dropTop + ei * dropItemH;
                boolean hovered = inside(mouseX, mouseY, dropX, ey, dropX + dropW, ey + dropItemH);
                if (hovered) context.fill(dropX, ey, dropX + dropW, ey + dropItemH, (ThemeManager.accent() & 0x00FFFFFF) | 0x40000000);
                String label = (openListDropdown.isSelected(opts.get(ei)) ? "[X] " : "[ ] ") + opts.get(ei);
                int c = hovered ? 0xFFFFFFFF : ThemeManager.accent();
                context.drawTextWithShadow(textRenderer, label, dropX + 4, ey, c);
            }
        }

        int bindY = panelBottom - 16;
        if (bindY > panelTop) {
            String bindText = listening ? "..." : "Keybind: " + module.keybind().toString();
            context.drawTextWithShadow(textRenderer, bindText,
                    center - 50, bindY, listening ? BIND_ACTIVE : ThemeManager.muted());

            String modeText = module.keybindHold() ? "[Hold]" : "[Toggle]";
            int modeX = center + 52;
            boolean modeHov = inside(mouseX, mouseY, modeX - 2, bindY - 1, modeX + textRenderer.getWidth(modeText) + 2, bindY + 9);
            context.fill(modeX - 2, bindY - 1, modeX + textRenderer.getWidth(modeText) + 2, bindY + 9, modeHov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
            context.drawTextWithShadow(textRenderer, modeText, modeX, bindY, modeHov ? ThemeManager.accent() : ThemeManager.muted());
        }

        if (module instanceof AutoBanLoggerModule) {
            int btnY = bindY - 16;
            int btnX = center - 40;
            int btnW = 80;
            boolean hov = inside(mouseX, mouseY, btnX, btnY, btnX + btnW, btnY + 12);
            context.fill(btnX, btnY, btnX + btnW, btnY + 12, hov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
            context.drawTextWithShadow(textRenderer, "Test Webhook", btnX + 4, btnY + 2, hov ? ThemeManager.accent() : ThemeManager.muted());

            if (testWebhookTimer > 0) {
                testWebhookTimer--;
                if (testWebhookResult != null) {
                    context.drawTextWithShadow(textRenderer, testWebhookResult, btnX + btnW + 6, btnY + 2,
                        testWebhookResult.contains("sent") ? 0xFF00FF00 : 0xFFFF4444);
                }
            }
        }


        int totalContent = settings.size() * ROW_H + 40;
        int visibleH = panelBottom - settingsTop;
        if (totalContent > visibleH) {
            int scrollbarH = Math.max(20, visibleH * visibleH / totalContent);
            int scrollbarY = settingsTop + (int) ((float) -scrollY / (totalContent - visibleH) * (visibleH - scrollbarH));
            int sbLeft = panelRight - 4;
            context.fill(sbLeft, scrollbarY, sbLeft + 3, scrollbarY + scrollbarH, ThemeManager.accentWithAlpha(0x40));
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        int center = width / 2;
        int panelTop = 46;
        int panelBottom = height - 10;

        if (listening) {
            int glfwButton = GLFW.GLFW_MOUSE_BUTTON_1 + button;
            if (module.keybind().canBindTo(false, glfwButton, 0)) {
                module.setKeybind(Keybind.fromButton(glfwButton));
            }
            listening = false;
            return true;
        }

        if (editingText != null) {
            editingText.set(textBuffer.toString());
            editingText = null;
        }
        if (editingDeathAuraIndex >= 0 && module instanceof DeathAuraModule death) {
            death.killMessages.set(editingDeathAuraIndex, textBuffer.toString());
            editingDeathAuraIndex = -1;
        }

        if (openEnumDropdown != null) {
            int dropX = center - 100;
            int dropW = 200;
            int dropItemH = 12;
            Object[] constants = openEnumDropdown.type().getEnumConstants();
            int dropTop = dropdownY + 14;
            if (inside(mouseX, mouseY, dropX, dropTop, dropX + dropW, dropTop + constants.length * dropItemH)) {
                int idx = (int) ((mouseY - dropTop) / dropItemH);
                if (idx >= 0 && idx < constants.length) {
                    @SuppressWarnings({"unchecked", "rawtypes"})
                    EnumSetting s = openEnumDropdown;
                    s.set((Enum) constants[idx]);
                }
                openEnumDropdown = null;
                return true;
            }
            openEnumDropdown = null;
        } else if (openModeDropdown != null) {
            String[] opts = openModeDropdown.options();
            int dropX = center - 100;
            int dropW = 200;
            int dropItemH = 12;
            int dropTop = dropdownY + 14;
            if (inside(mouseX, mouseY, dropX, dropTop, dropX + dropW, dropTop + opts.length * dropItemH)) {
                int idx = (int) ((mouseY - dropTop) / dropItemH);
                if (idx >= 0 && idx < opts.length) {
                    openModeDropdown.select(idx);
                }
                openModeDropdown = null;
                return true;
            }
            openModeDropdown = null;
        } else if (openListDropdown != null) {
            java.util.List<String> opts = openListDropdown.allOptions();
            int dropX = center - 100;
            int dropW = 200;
            int dropItemH = 12;
            int dropTop = listDropdownY + 14;
            if (inside(mouseX, mouseY, dropX, dropTop, dropX + dropW, dropTop + opts.size() * dropItemH)) {
                int idx = (int) ((mouseY - dropTop) / dropItemH);
                if (idx >= 0 && idx < opts.size()) {
                    openListDropdown.toggle(opts.get(idx));
                }
                return true;
            }
            openListDropdown = null;
        }

        int deathAPanel = module instanceof DeathAuraModule d
            ? Math.min(14 + d.killMessages.size() * 20 + 20, 170) + 4 : 0;

        if (cachedGroups.size() > 1) {
            int tabTop = panelTop + deathAPanel;
            int tabX = center - 106;
            for (int gi = 0; gi < cachedGroups.size(); gi++) {
                String gn = cachedGroups.get(gi).name();
                int tw = textRenderer.getWidth(gn) + 12;
                if (button == 0 && inside(mouseX, mouseY, tabX, tabTop, tabX + tw, tabTop + 16)) {
                    if (gi != activeGroup) {
                        activeGroup = gi;
                        scrollY = 0;
                        updateContentHeight();
                    }
                    return true;
                }
                tabX += tw + 2;
            }
        }

        List<Setting<?>> settings = activeSettings();

        int groupTabsH = cachedGroups.size() > 1 ? 16 : 0;
        int setTop = panelTop + deathAPanel + groupTabsH;

        for (int i = 0; i < settings.size(); i++) {
            Setting<?> setting = settings.get(i);
            int y = setTop + i * ROW_H + scrollY;

            if (y < setTop - ROW_H || y > panelBottom) continue;

            if (setting instanceof BoolSetting bool) {
                if (button == 0 && inside(mouseX, mouseY, center - 100, y, center + 100, y + ROW_H)) {
                    bool.set(!bool.get());
                    return true;
                }
            } else if (setting instanceof TextSetting text) {
                if (button == 0 && inside(mouseX, mouseY, center - 100, y, center + 100, y + ROW_H)) {
                    if (editingText != text) {
                        editingText = text;
                        textBuffer = new StringBuilder(text.get());
                        textCursor = textBuffer.length();
                        textSelStart = -1;
                        String content = text.get();
                        if (textRenderer != null && !content.isEmpty()) {
                            int fullW = textRenderer.getWidth(content);
                            int maxScroll = Math.max(0, fullW - 194);
                            textScrollOff = maxScroll;
                        } else {
                            textScrollOff = 0;
                        }
                    }
                    return true;
                }
            } else if (setting instanceof EnumSetting<?> enm) {
                if (button == 0 && inside(mouseX, mouseY, center - 100, y, center + 100, y + ROW_H)) {
                    if (openEnumDropdown == enm) {
                        openEnumDropdown = null;
                    } else {
                        openEnumDropdown = enm;
                        openModeDropdown = null;
                        openListDropdown = null;
                        dropdownY = y;
                    }
                    return true;
                }
            } else if (setting instanceof ModeSetting mode) {
                if (button == 0 && inside(mouseX, mouseY, center - 100, y, center + 100, y + ROW_H)) {
                    if (openModeDropdown == mode) {
                        openModeDropdown = null;
                    } else {
                        openModeDropdown = mode;
                        openEnumDropdown = null;
                        openListDropdown = null;
                        dropdownY = y;
                    }
                    return true;
                }
            } else if (setting instanceof ListSetting list) {
                if (button == 0 && inside(mouseX, mouseY, center - 100, y, center + 100, y + ROW_H)) {
                    if (openListDropdown == list) {
                        openListDropdown = null;
                    } else {
                        openListDropdown = list;
                        openEnumDropdown = null;
                        openModeDropdown = null;
                        listDropdownY = y;
                    }
                    return true;
                }
            } else if (button == 0 && (setting instanceof NumberSetting || setting instanceof IntSetting)) {
                int sliderLeft = center - 75;
                int sliderRight = center + 75;
                int sliderTop = y + 10;
                int sliderBottom = y + 20;

                if (mouseX >= sliderLeft && mouseX <= sliderRight && mouseY >= sliderTop && mouseY <= sliderBottom) {
                    if (setting instanceof NumberSetting number) {
                        dragging = number;
                        updateSlider(number, mouseX, sliderLeft, sliderRight);
                    } else if (setting instanceof IntSetting intSetting) {
                        dragging = intSetting;
                        updateIntSlider(intSetting, mouseX, sliderLeft, sliderRight);
                    }
                    return true;
                }
            }
        }

        int bindY = panelBottom - 16;
        if (inside(mouseX, mouseY, center - 50, bindY, center + 50, bindY + 12)) {
            listening = true;
            return true;
        }

        int modeX = center + 52;
        if (textRenderer != null && inside(mouseX, mouseY, modeX - 2, bindY - 1, modeX + textRenderer.getWidth(module.keybindHold() ? "[Hold]" : "[Toggle]") + 2, bindY + 9)) {
            module.setKeybindHold(!module.keybindHold());
            if (module.keybindHold()) {
                module.setEnabled(false);
            }
            return true;
        }

        if (module instanceof AutoBanLoggerModule) {
            int btnY = bindY - 16;
            int btnX = center - 40;
            int btnW = 80;
            if (button == 0 && inside(mouseX, mouseY, btnX, btnY, btnX + btnW, btnY + 12)) {
                testWebhook();
                return true;
            }
        }

        if (module instanceof DeathAuraModule death) {
            int DA_MAX_H = 170;
            java.util.List<String> msgs = death.killMessages;
            int contentH = 14 + msgs.size() * 20 + 20;
            int visibleH = Math.min(contentH, DA_MAX_H);
            int boxLeft = center - 100;
            int boxRight = center + 100;
            int baseY = panelTop - deathAuraScroll + 14;

            for (int i = 0; i < msgs.size(); i++) {
                int msgY = baseY + i * 20;
                int delX = boxRight - 14;
                if (button == 0 && inside(mouseX, mouseY, delX, msgY, delX + 12, msgY + 18)) {
                    death.killMessages.remove(i);
                    editingDeathAuraIndex = -1;
                    return true;
                }
                if (button == 0 && inside(mouseX, mouseY, boxLeft, msgY, boxRight - 16, msgY + 18)) {
                    editingDeathAuraIndex = i;
                    textBuffer = new StringBuilder(death.killMessages.get(i));
                    textCursor = textBuffer.length();
                    textSelStart = -1;
                    String content = death.killMessages.get(i);
                    if (textRenderer != null && !content.isEmpty()) {
                        int fullW = textRenderer.getWidth(content);
                        int maxScroll = Math.max(0, fullW - 192);
                        textScrollOff = maxScroll;
                    } else {
                        textScrollOff = 0;
                    }
                    return true;
                }
            }

            int btnY = baseY + msgs.size() * 20;
            if (button == 0 && inside(mouseX, mouseY, boxLeft, btnY, boxLeft + 80, btnY + 14)) {
                death.killMessages.add("Astra Client Better <name>");
                return true;
            }

            if (button == 0 && inside(mouseX, mouseY, boxLeft + 90, btnY, boxLeft + 170, btnY + 14)) {
                death.resetToDefaults();
                return true;
            }
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging != null && click.button() == 0) {
            int center = width / 2;
            int sliderLeft = center - 75;
            int sliderRight = center + 75;
            if (dragging instanceof NumberSetting number) {
                updateSlider(number, click.x(), sliderLeft, sliderRight);
            } else if (dragging instanceof IntSetting intSetting) {
                updateIntSlider(intSetting, click.x(), sliderLeft, sliderRight);
            }
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        openEnumDropdown = null;
        openModeDropdown = null;
        openListDropdown = null;

        int center = width / 2;
        int panelTop = 46;
        int panelLeft = center - 110;
        int panelRight = center + 110;

        if (module instanceof DeathAuraModule death && mouseX >= panelLeft && mouseX <= panelRight) {
            int DA_MAX_H = 170;
            int contentH = 14 + death.killMessages.size() * 20 + 20;
            int areaBottom = panelTop + Math.min(contentH, DA_MAX_H);
            if (mouseY >= panelTop && mouseY <= areaBottom && contentH > DA_MAX_H) {
                int maxScroll = contentH - DA_MAX_H;
                int ny = deathAuraScroll - (int) (vertical * 20);
                deathAuraScroll = Math.max(0, Math.min(ny, maxScroll));
                return true;
            }
        }

        List<Setting<?>> settings = activeSettings();
        int deathAPanel = module instanceof DeathAuraModule d
            ? Math.min(14 + d.killMessages.size() * 20 + 20, 170) + 4 : 0;
        int groupTabsH = cachedGroups.size() > 1 ? 16 : 0;
        int settingsTop = panelTop + deathAPanel + groupTabsH;
        int totalContent = settings.size() * ROW_H + 40;
        int visibleH = height - 10 - settingsTop;
        if (totalContent <= visibleH) return false;

        scrollY += (int) (vertical * 15);
        scrollY = Math.min(scrollY, 0);
        scrollY = Math.max(scrollY, -(totalContent - visibleH));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();

        boolean editing = editingText != null || editingDeathAuraIndex >= 0;
        if (editing) {
            boolean ctrl = (input.modifiers() & 2) != 0;
            boolean shift = (input.modifiers() & 1) != 0;

            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                editingText = null;
                editingDeathAuraIndex = -1;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (editingText != null) editingText.set(textBuffer.toString());
                if (editingDeathAuraIndex >= 0 && module instanceof DeathAuraModule death) {
                    death.killMessages.set(editingDeathAuraIndex, textBuffer.toString());
                }
                editingText = null;
                editingDeathAuraIndex = -1;
                return true;
            }

            if (ctrl && keyCode == GLFW.GLFW_KEY_V) {
                String clip = getClipboard();
                if (clip != null) {
                    if (textSelStart >= 0) deleteSelection();
                    textBuffer.insert(textCursor, clip);
                    textCursor += clip.length();
                    textSelStart = -1;
                    ensureCursorVisible();
                }
                return true;
            }
            if (ctrl && keyCode == GLFW.GLFW_KEY_C) {
                if (textSelStart >= 0) {
                    int s = Math.min(textSelStart, textCursor);
                    int e = Math.max(textSelStart, textCursor);
                    setClipboard(textBuffer.substring(s, e));
                }
                return true;
            }
            if (ctrl && keyCode == GLFW.GLFW_KEY_X) {
                if (textSelStart >= 0) {
                    int s = Math.min(textSelStart, textCursor);
                    int e = Math.max(textSelStart, textCursor);
                    setClipboard(textBuffer.substring(s, e));
                    textBuffer.delete(s, e);
                    textCursor = s;
                    textSelStart = -1;
                    ensureCursorVisible();
                }
                return true;
            }
            if (ctrl && keyCode == GLFW.GLFW_KEY_A) {
                textSelStart = 0;
                textCursor = textBuffer.length();
                ensureCursorVisible();
                return true;
            }

            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (textSelStart >= 0) {
                    deleteSelection();
                } else if (textCursor > 0) {
                    textBuffer.deleteCharAt(textCursor - 1);
                    textCursor--;
                }
                ensureCursorVisible();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DELETE) {
                if (textSelStart >= 0) {
                    deleteSelection();
                } else if (textCursor < textBuffer.length()) {
                    textBuffer.deleteCharAt(textCursor);
                }
                ensureCursorVisible();
                return true;
            }

            if (keyCode == GLFW.GLFW_KEY_LEFT) {
                if (shift) {
                    if (textSelStart < 0) textSelStart = textCursor;
                    if (textCursor > 0) textCursor--;
                } else {
                    if (textSelStart >= 0) {
                        textCursor = Math.min(textSelStart, textCursor);
                        textSelStart = -1;
                    } else if (textCursor > 0) {
                        textCursor--;
                    }
                }
                ensureCursorVisible();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT) {
                if (shift) {
                    if (textSelStart < 0) textSelStart = textCursor;
                    if (textCursor < textBuffer.length()) textCursor++;
                } else {
                    if (textSelStart >= 0) {
                        textCursor = Math.max(textSelStart, textCursor);
                        textSelStart = -1;
                    } else if (textCursor < textBuffer.length()) {
                        textCursor++;
                    }
                }
                ensureCursorVisible();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_HOME) {
                if (shift) {
                    if (textSelStart < 0) textSelStart = textCursor;
                    textCursor = 0;
                } else {
                    textCursor = 0;
                    textSelStart = -1;
                }
                ensureCursorVisible();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_END) {
                if (shift) {
                    if (textSelStart < 0) textSelStart = textCursor;
                    textCursor = textBuffer.length();
                } else {
                    textCursor = textBuffer.length();
                    textSelStart = -1;
                }
                ensureCursorVisible();
                return true;
            }

            return false;
        }

        if (listening) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                module.keybind().reset();
                listening = false;
                return true;
            }
            if (module.keybind().canBindTo(true, keyCode, 0)) {
                module.setKeybind(Keybind.fromKey(keyCode));
            }
            listening = false;
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (editingText != null || editingDeathAuraIndex >= 0) {
            String typed = input.asString();
            if (typed.length() == 1) {
                if (textSelStart >= 0) deleteSelection();
                textBuffer.insert(textCursor, typed.charAt(0));
                textCursor++;
                textSelStart = -1;
                ensureCursorVisible();
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() {
        if (editingText != null) {
            editingText.set(textBuffer.toString());
            editingText = null;
        }
        if (editingDeathAuraIndex >= 0 && module instanceof DeathAuraModule death) {
            death.killMessages.set(editingDeathAuraIndex, textBuffer.toString());
            editingDeathAuraIndex = -1;
        }
        if (client != null) client.setScreen(parent);
    }

    private void drawSlider(DrawContext context, int center, int y, double min, double max, double value, String display) {
        int sliderLeft = center - 75;
        int sliderRight = center + 75;
        int sliderH = 8;

        double range = max - min;
        double fraction = range > 0 ? (value - min) / range : 0;
        int fillEnd = sliderLeft + (int) ((sliderRight - sliderLeft) * fraction);

        context.fill(sliderLeft, y, sliderRight, y + sliderH, (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000);
        context.fill(sliderLeft, y, fillEnd, y + sliderH, ThemeManager.accent());
        context.drawTextWithShadow(textRenderer, display, sliderRight + 8, y - 1, 0xFFFFFFFF);
    }

    private void intSlider(DrawContext context, int center, int y, int min, int max, int value, String display) {
        int sliderLeft = center - 75;
        int sliderRight = center + 75;
        int sliderH = 8;

        double range = max - min;
        double fraction = range > 0 ? (value - min) / range : 0;
        int fillEnd = sliderLeft + (int) ((sliderRight - sliderLeft) * fraction);

        context.fill(sliderLeft, y, sliderRight, y + sliderH, (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000);
        context.fill(sliderLeft, y, fillEnd, y + sliderH, ThemeManager.accent());
        context.drawTextWithShadow(textRenderer, display, sliderRight + 8, y - 1, 0xFFFFFFFF);
    }

    private void updateIntSlider(IntSetting setting, double mouseX, int sliderLeft, int sliderRight) {
        double fraction = Math.max(0, Math.min(1, (mouseX - sliderLeft) / (double) (sliderRight - sliderLeft)));
        double range = setting.max() - setting.min();
        int value = (int) Math.round(setting.min() + fraction * range);
        value = Math.max(setting.min(), Math.min(setting.max(), value));
        if (setting.step() > 1) {
            value = Math.round((float) value / setting.step()) * setting.step();
        }
        setting.set(value);
    }

    private void updateSlider(NumberSetting number, double mouseX, int sliderLeft, int sliderRight) {
        double fraction = Math.max(0, Math.min(1, (mouseX - sliderLeft) / (double) (sliderRight - sliderLeft)));
        double range = number.max() - number.min();
        double value = number.min() + fraction * range;
        value = Math.round(value / number.step()) * number.step();
        number.set(Math.max(number.min(), Math.min(number.max(), value)));
    }

    private void testWebhook() {
        String url = findWebhookUrl();
        if (url == null || url.isBlank() || !AutoBanLoggerModule.isValidWebhookUrl(url)) {
            testWebhookResult = "invalid url";
            testWebhookTimer = 100;
            return;
        }
        testWebhookResult = "sending...";
        testWebhookTimer = 200;
        new Thread(() -> {
            try {
                String json = "{\"content\":\"[★ASTRA★] Webhook test from AutoBanLogger\"}";
                URL parsed = URI.create(url).toURL();
                HttpURLConnection conn = (HttpURLConnection) parsed.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = json.getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }
                int code = conn.getResponseCode();
                conn.disconnect();
                testWebhookResult = code == 204 ? "sent!" : "HTTP " + code;
            } catch (Exception e) {
                testWebhookResult = "error: " + e.getMessage();
            }
            testWebhookTimer = 120;
        }).start();
    }

    private String findWebhookUrl() {
        for (Setting<?> s : module.settings()) {
            if (s instanceof TextSetting t && s.name().contains("Webhook")) {
                return t.get();
            }
        }
        return null;
    }

    private void ensureCursorVisible() {
        if ((editingText == null && editingDeathAuraIndex < 0) || textRenderer == null) return;
        String text = textBuffer.toString();
        int textWidth = textRenderer.getWidth(text);
        int boxInnerW = 194;
        int maxScroll = Math.max(0, textWidth - boxInnerW);
        int margin = 30;
        int cursorPixel = textCursor < text.length()
            ? textRenderer.getWidth(text.substring(0, textCursor))
            : textWidth;
        int target = textScrollOff;
        if (cursorPixel < target + margin) {
            target = Math.max(0, cursorPixel - margin);
        }
        if (cursorPixel > target + boxInnerW - margin) {
            target = Math.min(maxScroll, cursorPixel - boxInnerW + margin);
        }
        textScrollOff = Math.max(0, Math.min(target, maxScroll));
    }

    private void deleteSelection() {
        if (textSelStart < 0) return;
        int s = Math.min(textSelStart, textCursor);
        int e = Math.max(textSelStart, textCursor);
        textBuffer.delete(s, e);
        textCursor = s;
        textSelStart = -1;
        ensureCursorVisible();
    }

    private static String getClipboard() {
        long window = MinecraftClient.getInstance().getWindow().getHandle();
        String text = GLFW.glfwGetClipboardString(window);
        return text != null ? text : "";
    }

    private static void setClipboard(String text) {
        long window = MinecraftClient.getInstance().getWindow().getHandle();
        GLFW.glfwSetClipboardString(window, text);
    }

    private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }
}
