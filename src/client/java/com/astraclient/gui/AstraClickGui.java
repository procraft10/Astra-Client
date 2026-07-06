package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class AstraClickGui extends Screen {
    private static final int BG = 0xCC0A0F1A;
    private static final int PANEL = 0xCC111B2E;
    private static final int ACCENT = 0xFF84C9EE;
    private static final int ACCENT2 = 0xFF4A9FC7;
    private static final int MUTED = 0xFF6F8098;
    private static final int HEADER = 0xCC0D1524;
    private static final Identifier ASTRA_LOGO = Identifier.of("astra-client", "textures/gui/logo.png");
    private final Screen parent;
    private Category active = Category.COMBAT;
    private String search = "";
    private int x = 34;
    private int y = 28;
    private int panelWidth;
    private int panelHeight;
    private boolean dragging;
    private int dragX;
    private int dragY;

    public AstraClickGui(Screen parent) {
        super(Text.literal("Astra Client"));
        this.parent = parent;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        panelWidth = Math.min(620, this.width - 24);
        panelHeight = Math.min(390, this.height - 24);

        context.fill(x, y, x + panelWidth, y + panelHeight, BG);
        context.fill(x, y, x + panelWidth, y + 48, HEADER);

        int logoSize = 40;
        int logoX = x + panelWidth / 2 - logoSize / 2;
        int logoY = y + 4;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, ASTRA_LOGO, logoX, logoY, 0.0f, 0.0f, logoSize, logoSize, logoSize, logoSize);

        int searchX = x + panelWidth - 170;
        context.fill(searchX, y + 14, searchX + 155, y + 34, 0xCC1A2A40);
        context.drawTextWithShadow(textRenderer, (search.isBlank() ? "Search modules..." : search), searchX + 8, y + 19, search.isBlank() ? 0xFF4A5A70 : 0xFFFFFFFF);

        int tabStartY = y + 62;
        int tabX = x + 12;
        for (Category category : Category.values()) {
            int tabHeight = 22;
            int tabY = tabStartY + category.ordinal() * tabHeight + category.ordinal() * 2;
            boolean hovered = mouseX >= tabX && mouseX <= tabX + 115 && mouseY >= tabY && mouseY <= tabY + tabHeight;
            boolean isActive = category == active;
            int bg = isActive ? ACCENT2 : (hovered ? 0xCC1A2A40 : 0x00000000);
            if (isActive || hovered) {
                context.fill(tabX, tabY, tabX + 115, tabY + tabHeight, bg);
            }
            int color = isActive ? 0xFFFFFFFF : MUTED;
            context.drawTextWithShadow(textRenderer, category.title(), tabX + 10, tabY + 4, color);
        }

        int listX = x + 140;
        int listY = y + 62;
        int row = 0;
        for (Module module : AstraClient.MODULES.byCategory(active)) {
            if (!search.isBlank() && !module.name().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) {
                continue;
            }
            int top = listY + row * 32;
            int moduleW = panelWidth - 158;
            boolean hovered = mouseX >= listX && mouseX <= listX + moduleW && mouseY >= top && mouseY <= top + 25;
            context.fill(listX, top, listX + moduleW, top + 25, hovered ? 0xCC1A2A40 : PANEL);
            if (module.enabled()) {
                context.fill(listX, top, listX + 2, top + 25, ACCENT);
            }
            context.drawTextWithShadow(textRenderer, module.name(), listX + 12, top + 5, module.enabled() ? ACCENT : 0xFFFFFFFF);
            context.drawTextWithShadow(textRenderer, module.description(), listX + moduleW - 130, top + 5, MUTED);
            row++;
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inside(mouseX, mouseY, x, y, x + panelWidth, y + 48)) {
            dragging = true;
            dragX = (int) mouseX - x;
            dragY = (int) mouseY - y;
            return true;
        }

        int tabStartY = y + 62;
        int tabX = x + 12;
        for (Category category : Category.values()) {
            int tabHeight = 22;
            int tabY = tabStartY + category.ordinal() * tabHeight + category.ordinal() * 2;
            if (inside(mouseX, mouseY, tabX, tabY, tabX + 115, tabY + tabHeight)) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    active = category;
                }
                return true;
            }
        }

        int listX = x + 140;
        int listY = y + 62;
        int row = 0;
        for (Module module : AstraClient.MODULES.byCategory(active)) {
            if (!search.isBlank() && !module.name().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) {
                continue;
            }
            int top = listY + row * 32;
            int moduleW = panelWidth - 158;
            if (inside(mouseX, mouseY, listX, top, listX + moduleW, top + 25)) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    client.setScreen(new ModuleSettingsScreen(this, module));
                } else {
                    module.toggle();
                }
                return true;
            }
            row++;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        double mouseX = click.x();
        double mouseY = click.y();
        if (dragging) {
            x = (int) mouseX - dragX;
            y = (int) mouseY - dragY;
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean charTyped(CharInput input) {
        String typed = input.asString();
        if (typed.length() != 1) {
            return super.charTyped(input);
        }
        char chr = typed.charAt(0);
        if (Character.isLetterOrDigit(chr) || chr == ' ') {
            search += chr;
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }
}
