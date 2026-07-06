package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import net.minecraft.class_10799;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_2960;
import net.minecraft.class_332;
import net.minecraft.class_437;

public final class AstraClickGui extends class_437 {
    private static final int BG = 0xEE08111E;
    private static final int PANEL = 0xFF101B2B;
    private static final int ACCENT = 0xFF84C9EE;
    private static final int MUTED = 0xFF6F8098;
    private static final class_2960 ASTRA_LOGO = class_2960.method_60655("astra-client", "textures/gui/logo.png");
    private final class_437 parent;
    private Category active = Category.COMBAT;
    private String search = "";
    private int x = 34;
    private int y = 28;
    private boolean dragging;
    private int dragX;
    private int dragY;

    public AstraClickGui(class_437 parent) {
        super(class_2561.method_43470("Astra Client"));
        this.parent = parent;
    }

    @Override
    public boolean method_25421() {
        return false;
    }

    @Override
    public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
        super.method_25394(context, mouseX, mouseY, delta);
        int width = Math.min(620, this.field_22789 - 24);
        int height = Math.min(390, this.field_22790 - 24);
        context.method_25294(x, y, x + width, y + height, BG);
        context.method_25294(x, y, x + width, y + 36, 0xFF0B1726);
        context.method_25290(class_10799.field_56883, ASTRA_LOGO, x + 14, y + 5, 0.0f, 0.0f, 74, 40, 74, 40);
        context.method_25303(field_22793, "Search: " + (search.isBlank() ? "modules" : search), x + width - 190, y + 11, MUTED);

        int tabY = y + 52;
        for (Category category : Category.values()) {
            int color = category == active ? ACCENT : MUTED;
            context.method_25303(field_22793, category.title(), x + 18, tabY, color);
            tabY += 24;
        }

        int listX = x + 142;
        int listY = y + 54;
        int row = 0;
        for (Module module : AstraClient.MODULES.byCategory(active)) {
            if (!search.isBlank() && !module.name().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) {
                continue;
            }
            int top = listY + row * 34;
            context.method_25294(listX, top, x + width - 18, top + 27, PANEL);
            context.method_25303(field_22793, module.name(), listX + 10, top + 7, module.enabled() ? ACCENT : 0xFFFFFFFF);
            context.method_25303(field_22793, module.description(), listX + 130, top + 7, MUTED);
            row++;
        }
    }

    @Override
    public boolean method_25402(class_11909 click, boolean doubled) {
        double mouseX = click.comp_4798();
        double mouseY = click.comp_4799();
        int button = click.method_74245();
        int width = Math.min(620, this.field_22789 - 24);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inside(mouseX, mouseY, x, y, x + width, y + 36)) {
            dragging = true;
            dragX = (int) mouseX - x;
            dragY = (int) mouseY - y;
            return true;
        }
        int tabY = y + 52;
        for (Category category : Category.values()) {
            if (inside(mouseX, mouseY, x + 14, tabY - 5, x + 120, tabY + 16)) {
                active = category;
                return true;
            }
            tabY += 24;
        }
        int listX = x + 142;
        int listY = y + 54;
        int row = 0;
        for (Module module : AstraClient.MODULES.byCategory(active)) {
            if (!search.isBlank() && !module.name().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) {
                continue;
            }
            int top = listY + row * 34;
            if (inside(mouseX, mouseY, listX, top, x + width - 18, top + 27)) {
                module.toggle();
                return true;
            }
            row++;
        }
        return super.method_25402(click, doubled);
    }

    @Override
    public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
        double mouseX = click.comp_4798();
        double mouseY = click.comp_4799();
        if (dragging) {
            x = (int) mouseX - dragX;
            y = (int) mouseY - dragY;
            return true;
        }
        return super.method_25403(click, deltaX, deltaY);
    }

    @Override
    public boolean method_25406(class_11909 click) {
        dragging = false;
        return super.method_25406(click);
    }

    @Override
    public boolean method_25400(class_11905 input) {
        String typed = input.method_74226();
        if (typed.length() != 1) {
            return super.method_25400(input);
        }
        char chr = typed.charAt(0);
        if (Character.isLetterOrDigit(chr) || chr == ' ') {
            search += chr;
            return true;
        }
        return super.method_25400(input);
    }

    @Override
    public boolean method_25404(class_11908 input) {
        int keyCode = input.comp_4795();
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            method_25419();
            return true;
        }
        return super.method_25404(input);
    }

    @Override
    public void method_25419() {
        if (field_22787 != null) {
            field_22787.method_1507(parent);
        }
    }

    private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }
}
