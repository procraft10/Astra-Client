package com.astraclient.gui;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.theme.ThemeManager;
import com.astraclient.theme.ZeeksBackground;

import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public final class AstraClickGui extends Screen {
    private static final int ROW_H = 34;
    private static final Identifier ASTRA_LOGO = Identifier.of("astra-client", "textures/gui/logo.png");
    private static final int[] STAR_X = new int[80];
    private static final int[] STAR_Y = new int[80];
    private static final float[] STAR_A = new float[80];
    private static boolean starsInitialized;

    private static final int BOOGER_COUNT = 30;
    private static final double[] BOOGER_X = new double[BOOGER_COUNT];
    private static final double[] BOOGER_Y = new double[BOOGER_COUNT];
    private static final double[] BOOGER_VX = new double[BOOGER_COUNT];
    private static final double[] BOOGER_VY = new double[BOOGER_COUNT];
    private static final double[] BOOGER_SIZE = new double[BOOGER_COUNT];
    private static final double[] BOOGER_PHASE = new double[BOOGER_COUNT];
    private static boolean boogersInitialized;

    private static final int RAIN_COLS = 60;
    private static final double[] RAIN_Y = new double[RAIN_COLS];
    private static final double[] RAIN_SPEED = new double[RAIN_COLS];
    private static final char[] RAIN_CHAR = new char[RAIN_COLS];
    private static final char[][] RAIN_TRAIL = new char[RAIN_COLS][8];
    private static boolean rainInitialized;
    private static final String RAIN_GLYPH_POOL = "0123456789ABCDEF!@#$%^&*()[]{}<>/\\|;:',.?";

    private static void initBoogers() {
        if (boogersInitialized) return;
        boogersInitialized = true;
        java.util.Random rng = new java.util.Random(77);
        for (int i = 0; i < BOOGER_COUNT; i++) {
            BOOGER_X[i] = rng.nextDouble() * 2000;
            BOOGER_Y[i] = rng.nextDouble() * 2000;
            BOOGER_VX[i] = (rng.nextDouble() - 0.5) * 2;
            BOOGER_VY[i] = (rng.nextDouble() - 0.5) * 2;
            BOOGER_SIZE[i] = 3 + rng.nextDouble() * 5;
            BOOGER_PHASE[i] = rng.nextDouble() * Math.PI * 2;
        }
    }

    private static void tickBoogers(int w, int h) {
        for (int i = 0; i < BOOGER_COUNT; i++) {
            BOOGER_X[i] += BOOGER_VX[i];
            BOOGER_Y[i] += BOOGER_VY[i];
            if (BOOGER_X[i] < 0 || BOOGER_X[i] > w) BOOGER_VX[i] *= -1;
            if (BOOGER_Y[i] < 0 || BOOGER_Y[i] > h) BOOGER_VY[i] *= -1;
        }
    }

    private static void initRain() {
        if (rainInitialized) return;
        rainInitialized = true;
        java.util.Random rng = new java.util.Random(99);
        for (int i = 0; i < RAIN_COLS; i++) {
            RAIN_Y[i] = -rng.nextInt(400);
            RAIN_SPEED[i] = 20 + rng.nextDouble() * 60;
            RAIN_CHAR[i] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
            for (int t = 0; t < 8; t++) {
                RAIN_TRAIL[i][t] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
            }
        }
    }

    private static void tickRain(int panelW, int panelH) {
        long now = System.currentTimeMillis();
        double dt = 0.05;
        for (int i = 0; i < RAIN_COLS; i++) {
            RAIN_Y[i] += RAIN_SPEED[i] * dt;
            if (RAIN_Y[i] > panelH + 20) {
                RAIN_Y[i] = -20 - Math.random() * 100;
                java.util.Random rng = new java.util.Random(i * 100 + (int)(now / 300));
                RAIN_CHAR[i] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
                for (int t = 0; t < 8; t++) {
                    RAIN_TRAIL[i][t] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
                }
            }
            long idx = now / 150;
            java.util.Random rng = new java.util.Random(i * 1337 + (int)(idx));
            RAIN_CHAR[i] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
            for (int t = 0; t < 8; t++) {
                if (rng.nextInt(3) == 0) {
                    RAIN_TRAIL[i][t] = RAIN_GLYPH_POOL.charAt(rng.nextInt(RAIN_GLYPH_POOL.length()));
                }
            }
        }
    }

    private static void initStars() {
        if (starsInitialized) return;
        starsInitialized = true;
        java.util.Random rng = new java.util.Random(42);
        for (int i = 0; i < 80; i++) {
            STAR_X[i] = rng.nextInt(2000);
            STAR_Y[i] = rng.nextInt(2000);
            STAR_A[i] = 0.1f + rng.nextFloat() * 0.5f;
        }
    }

    private final Screen parent;
    private Category active = Category.COMBAT;

    private String search = "";
    private int x = 34;
    private int y = 28;
    private boolean dragging;
    private int dragX;
    private int dragY;
    private int scrollY;
    private boolean scrollDragging;
    private int scrollDragStartMouseY;
    private int scrollDragStartScrollY;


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
        int width = Math.min(620, this.width - 24);
        int height = Math.min(390, this.height - 24);
        // Midnight: vertical gradient dark purple → dark blue + starfield
        if (ThemeManager.getThemeName().equals("Midnight")) {
            int topPurple = 0xFF060410;
            int bottomBlue = 0xFF0A1828;
            for (int py = 0; py < height; py++) {
                float t = (float) py / height;
                int col = ThemeManager.lerpColor(topPurple, bottomBlue, t);
                context.fill(x, y + py, x + width, y + py + 1, col);
            }
            initStars();
            long now = System.currentTimeMillis();
            for (int i = 0; i < 80; i++) {
                int sx = x + STAR_X[i] % width;
                int sy = y + STAR_Y[i] % height;
                float twinkle = 0.7f + 0.3f * (float)Math.sin(now / 2000.0 + i * 1.7);
                int alpha = (int)(STAR_A[i] * 255 * twinkle);
                if (alpha < 8) continue;
                int col = (alpha << 24) | 0xFFFFFF;
                int size = (i % 5 == 0) ? 2 : 1;
                context.fill(sx, sy, sx + size, sy + size, col);
            }
        } else if (ThemeManager.getThemeName().equals("Hacker")) {
            context.fill(x, y, x + width, y + height, ThemeManager.bg());
            initRain();
            tickRain(width, height);
            long now = System.currentTimeMillis();
            double scrollPhase = now / 4000.0;
            int cols = RAIN_COLS;
            int spacing = Math.max(10, width / cols);
            for (int i = 0; i < cols; i++) {
                int colX = x + 8 + i * spacing;
                if (colX > x + width - 6) continue;
                double cy = RAIN_Y[i] + (i % 3) * 10 * Math.sin(scrollPhase + i * 0.3);
                for (int t = 0; t < 8; t++) {
                    int ty = y + (int)cy - t * 12;
                    if (ty < y || ty > y + height) continue;
                    float bright = 1f - t * 0.12f;
                    int alpha = (int)(bright * 200);
                    int green = (int)(bright * 255);
                    int col = (alpha << 24) | (green << 8);
                    context.drawTextWithShadow(textRenderer, String.valueOf(t == 0 ? RAIN_CHAR[i] : RAIN_TRAIL[i][t]), colX, ty, col);
                }
            }
        } else if (ThemeManager.getThemeName().equals("Nebula")) {
            int pink = 0xFF885577;
            int purple = 0xFF663399;
            int blue = 0xFF335588;
            long now = System.currentTimeMillis();
            float tMid = 0.5f + 0.3f * (float)Math.sin(now / 5000.0);
            for (int py = 0; py < height; py++) {
                float t = (float) py / height;
                int col;
                if (t < tMid) {
                    col = ThemeManager.lerpColor(pink, purple, t / tMid);
                } else {
                    col = ThemeManager.lerpColor(purple, blue, (t - tMid) / (1f - tMid));
                }
                context.fill(x, y + py, x + width, y + py + 1, col);
            }
        } else if (ThemeManager.getThemeName().equals("Booger Slug") || ThemeManager.getThemeName().equals("Booger")) {
            context.fill(x, y, x + width, y + height, ThemeManager.bg());
            initBoogers();
            tickBoogers(width, height);
            long now = System.currentTimeMillis();
            for (int i = 0; i < BOOGER_COUNT; i++) {
                int bx = x + (int)BOOGER_X[i] % width;
                int by = y + (int)BOOGER_Y[i] % height;
                float wobble = 0.8f + 0.2f * (float)Math.sin(now / 3000.0 + BOOGER_PHASE[i]);
                int size = (int)(BOOGER_SIZE[i] * wobble);
                int alpha = 140 + (int)(80 * Math.sin(now / 2000.0 + BOOGER_PHASE[i] + 1.0));
                int col = (alpha << 24) | 0x66EE55;
                context.fill(bx, by, bx + size, by + size, col);
            }
        } else if (ThemeManager.getThemeName().equals("Zeeks")) {
            context.fill(x, y, x + width, y + height, ThemeManager.bg());
            ZeeksBackground.init();
            ZeeksBackground.tick(width, height);
            ZeeksBackground.render(context, x, y, width, height);
        } else {
            context.fill(x, y, x + width, y + height, ThemeManager.bg());
        }

        int accent = ThemeManager.accent();
        int accent2 = ThemeManager.accent2();

        context.drawTexture(RenderPipelines.GUI_TEXTURED, ASTRA_LOGO, x + 14, y + 3, 44, 44, 0, 0, 32, 32, 32, 32);
        context.drawTextWithShadow(textRenderer, "Search: " + (search.isBlank() ? "modules" : search), x + width - 190, y + 18, ThemeManager.muted());

        int tabY = y + 56;
        for (Category category : Category.values()) {
            int color = category == active ? ThemeManager.accent() : ThemeManager.muted();
            context.drawTextWithShadow(textRenderer, category.title(), x + 18, tabY, color);
            tabY += 24;
        }

        // HUD Layout Config button
        int cfgBtnY = y + 52 + Category.values().length * 24 + 8;
        int cfgBtnH = 16;
        boolean cfgHov = inside(mouseX, mouseY, x + 14, cfgBtnY, x + 120, cfgBtnY + cfgBtnH);
        context.fill(x + 14, cfgBtnY, x + 120, cfgBtnY + cfgBtnH, cfgHov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
        context.drawTextWithShadow(textRenderer, "HUD Layout Config", x + 18, cfgBtnY + 3, cfgHov ? ThemeManager.accent() : ThemeManager.muted());

        // Themes button (below HUD Layout Config)
        int themeBtnY = cfgBtnY + cfgBtnH + 4;
        boolean themeHov = inside(mouseX, mouseY, x + 14, themeBtnY, x + 120, themeBtnY + cfgBtnH);
        context.fill(x + 14, themeBtnY, x + 120, themeBtnY + cfgBtnH, themeHov ? (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000 : (ThemeManager.panel() & 0x00FFFFFF) | 0xCC000000);
        String themeLabel = "Theme: " + ThemeManager.getThemeName();
        context.drawTextWithShadow(textRenderer, themeLabel, x + 18, themeBtnY + 3, themeHov ? ThemeManager.accent() : ThemeManager.muted());

        // Scrollable module list
        int listX = x + 142;
        int listTop = y + 52;
        int listRight = x + width - 14;
        int listBottom = y + height - 12;
        int listVisibleH = listBottom - listTop;

        {
            List<Module> modules = getDisplayedModules();
            int contentH = modules.size() * ROW_H;

            int maxScroll = Math.max(0, contentH - listVisibleH);
            if (scrollY < -maxScroll) scrollY = -maxScroll;
            if (scrollY > 0) scrollY = 0;

            if (contentH <= listVisibleH) scrollY = 0;

            context.enableScissor(listX, listTop, listRight, listBottom);

            String themeName = ThemeManager.getThemeName();
            boolean midnight = themeName.equals("Midnight");
            boolean cottonCandy = themeName.equals("Cotton Candy");
            boolean hacker = themeName.equals("Hacker");
            boolean nebula = themeName.equals("Nebula");
            boolean boogerSlug = themeName.equals("Booger Slug");
            boolean slug = themeName.equals("Slug");
            boolean zeeks = themeName.equals("Zeeks");

            // Cotton Candy: pink→blue gradient behind the module list
            if (cottonCandy) {
                int listH = listBottom - listTop;
                for (int py = 0; py < listH; py++) {
                    float t = (float) py / listH;
                    int col = ThemeManager.lerpColor(ThemeManager.accent(), ThemeManager.accent2(), t);
                    context.fill(listX, listTop + py, listRight, listTop + py + 1, col);
                }
            }
            // Booger Slug: dark green→brown gradient behind the module list
            if (boogerSlug) {
                int listH = listBottom - listTop;
                int darkGreen = (ThemeManager.bg() & 0x00FFFFFF) | 0xFF000000;
                int darkBrown = (ThemeManager.panel() & 0x00FFFFFF) | 0xFF000000;
                for (int py = 0; py < listH; py++) {
                    float t = (float) py / listH;
                    int col = ThemeManager.lerpColor(darkGreen, darkBrown, t);
                    context.fill(listX, listTop + py, listRight, listTop + py + 1, col);
                }
            }

            int row = 0;
            for (Module module : modules) {
                int top = listTop + row * ROW_H + scrollY;
                if (top + 27 >= listTop && top <= listBottom) {
                    boolean hovered = mouseX >= listX && mouseX <= listRight && mouseY >= top && mouseY <= top + 27;
                    if (boogerSlug) {
                        context.fill(listX, top, listRight, top + 27, ThemeManager.panel());
                        int border = (ThemeManager.accent() & 0x00FFFFFF) | 0xFF000000;
                        context.fill(listX, top, listRight, top + 1, border);
                    } else if (slug) {
                        context.fill(listX, top, listRight, top + 27, ThemeManager.panel());
                        context.fill(listX, top, listRight, top + 1, ThemeManager.accent2());
                    } else if (zeeks) {
                        context.fill(listX, top, listRight, top + 27, ThemeManager.panel());
                        context.fill(listX, top, listRight, top + 1, ThemeManager.accent());
                    } else if (!midnight && !cottonCandy && !hacker && !nebula) {
                        context.fill(listX, top, listRight, top + 27, ThemeManager.panel());
                    } else {
                        // Semi-transparent row overlay so the gradient shows through
                        int rowBg = (ThemeManager.panel() & 0x00FFFFFF) | 0x66000000;
                        context.fill(listX, top, listRight, top + 27, rowBg);
                    }
                    if (hovered && !module.enabled()) {
                        int hoverBg = (accent2 & 0x00FFFFFF) | 0x22000000;
                        context.fill(listX, top, listRight, top + 27, hoverBg);
                    }
                    int nameColor;
                    if (module.enabled()) {
                        if (themeName.equals("Cotton Candy")) {
                            float nt = (float)(top - listTop) / listVisibleH;
                            nameColor = ThemeManager.lerpColor(0xFFFFAADD, 0xFF66DDFF, Math.max(0, Math.min(1, nt)));
                        } else if (themeName.equals("Midnight")) {
                            float nt = (float)(top - listTop) / listVisibleH;
                            nameColor = ThemeManager.lerpColor(0xFF7755AA, 0xFF6688CC, Math.max(0, Math.min(1, nt)));
                        } else if (themeName.equals("Hacker")) {
                            float nt = (float)(top - listTop) / listVisibleH;
                            nameColor = ThemeManager.lerpColor(0xFF00FF41, 0xFF00AA33, Math.max(0, Math.min(1, nt)));
                        } else if (themeName.equals("Nebula")) {
                            float nt = (float)(top - listTop) / listVisibleH;
                            nameColor = ThemeManager.lerpColor(0xFFDD77AA, 0xFF9966CC, Math.max(0, Math.min(1, nt)));
                        } else if (themeName.equals("Booger Slug")) {
                            nameColor = ThemeManager.accent();
                        } else if (themeName.equals("Zeeks")) {
                            nameColor = ThemeManager.accent();
                        } else {
                            nameColor = ThemeManager.enabledTextColor();
                        }
                    } else {
                        nameColor = ThemeManager.muted();
                    }
                    context.drawTextWithShadow(textRenderer, module.name(), listX + 10, top + 7, nameColor);
                    context.drawTextWithShadow(textRenderer, module.description(), listX + 130, top + 7, ThemeManager.muted());
                }
                row++;
            }

            context.disableScissor();

            // Scrollbar
            if (contentH > listVisibleH) {
                int sbX = listRight - 4;
                int sbTrackW = 3;
                int thumbH = Math.max(20, listVisibleH * listVisibleH / contentH);
                int scrollRange = contentH - listVisibleH;
                float ratio = scrollRange > 0 ? (float) -scrollY / scrollRange : 0;
                int thumbY = listTop + (int) (ratio * (listVisibleH - thumbH));
                context.fill(sbX, listTop, sbX + sbTrackW, listBottom, ThemeManager.scrollTrack());
                context.fill(sbX, thumbY, sbX + sbTrackW, thumbY + thumbH, ThemeManager.scrollThumb());
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        int width = Math.min(620, this.width - 24);
        int height = Math.min(390, this.height - 24);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inside(mouseX, mouseY, x, y, x + width, y + 36)) {
            dragging = true;
            dragX = (int) mouseX - x;
            dragY = (int) mouseY - y;
            return true;
        }
        int tabY = y + 52;
        for (Category category : Category.values()) {
            if (inside(mouseX, mouseY, x + 14, tabY - 5, x + 120, tabY + 16)) {
                scrollY = 0;
                active = category;
                return true;
            }
            tabY += 24;
        }
        // HUD Layout Config click
        int cfgBtnY = y + 52 + Category.values().length * 24 + 8;
        int cfgBtnH = 16;
        if (inside(mouseX, mouseY, x + 14, cfgBtnY, x + 120, cfgBtnY + cfgBtnH)) {
            if (client != null) {
                client.setScreen(new HudLayoutConfigScreen());
            }
            return true;
        }

        // Themes button click (open theme selection screen)
        int themeBtnY = cfgBtnY + cfgBtnH + 4;
        if (inside(mouseX, mouseY, x + 14, themeBtnY, x + 120, themeBtnY + cfgBtnH)) {
            if (client != null) {
                client.setScreen(new ThemeSelectScreen(this));
            }
            return true;
        }

        // Scrollbar drag
        int listTop = y + 52;
        int listRight = x + width - 14;
        int listBottom = y + height - 12;
        if (button == 0 && inside(mouseX, mouseY, listRight - 6, listTop, listRight + 2, listBottom)) {
            scrollDragging = true;
            scrollDragStartMouseY = (int) mouseY;
            scrollDragStartScrollY = scrollY;
            return true;
        }

        // Module clicks with scroll offset
        int listX = x + 142;
        int row = 0;
        for (Module module : getDisplayedModules()) {
            int top = listTop + row * ROW_H + scrollY;
            if (top + 27 >= listTop && top <= listBottom) {
                if (inside(mouseX, mouseY, listX, top, listRight, top + 27)) {
                    if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                        if (client != null) client.setScreen(new ModuleSettingsScreen(this, module));
                    } else {
                        module.toggle();
                    }
                    return true;
                }
            }
            row++;
        }
        return super.mouseClicked(click, doubled);
    }

    private int contentHeight() {
        return getDisplayedModules().size() * ROW_H;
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
        if (scrollDragging) {
            int height = Math.min(390, this.height - 24);
            int listTop = y + 52;
            int listBottom = y + height - 12;
            int listVisibleH = listBottom - listTop;

            int contentH = contentHeight();
            if (contentH <= listVisibleH) return true;

            int scrollRange = contentH - listVisibleH;
            int dragDelta = (int) mouseY - scrollDragStartMouseY;
            float ratio = (float) dragDelta / listVisibleH;
            scrollY = scrollDragStartScrollY - (int) (ratio * scrollRange);
            scrollY = Math.min(scrollY, 0);
            scrollY = Math.max(scrollY, -scrollRange);
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        scrollDragging = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int height = Math.min(390, this.height - 24);
        int listTop = y + 52;
        int listBottom = y + height - 12;
        int listVisibleH = listBottom - listTop;

        int contentH = contentHeight();
        if (contentH <= listVisibleH) return false;

        scrollY += (int) (vertical * 20);
        scrollY = Math.min(scrollY, 0);
        scrollY = Math.max(scrollY, -(contentH - listVisibleH));
        return true;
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
        // Consume letter/digit/symbol keys so they don't trigger game keybinds (e.g. 'T' for chat)
        // Character input is handled separately by charTyped.
        if ((keyCode >= GLFW.GLFW_KEY_SPACE && keyCode <= GLFW.GLFW_KEY_GRAVE_ACCENT)
            || (keyCode >= GLFW.GLFW_KEY_KP_0 && keyCode <= GLFW.GLFW_KEY_KP_EQUAL)) {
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

    private List<Module> getDisplayedModules() {
        if (active == null) return List.of();
        Stream<Module> all = AstraClient.MODULES.all().stream();
        if (search.isBlank()) {
            return all.filter(m -> m.category() == active).toList();
        }
        String q = search.toLowerCase(Locale.ROOT);
        return all.filter(m -> m.name().toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private static boolean inside(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }

}
