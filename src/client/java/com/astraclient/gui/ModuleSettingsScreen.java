package com.astraclient.gui;

import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.EnumSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.Setting;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.text.DecimalFormat;
import java.util.List;

public final class ModuleSettingsScreen extends Screen {
    private static final int BG = 0xCC0A0F1A;
    private static final int ACCENT = 0xFF84C9EE;
    private static final int TRACK = 0xFF1A2A40;
    private static final int PANEL = 0xCC111B2E;
    private static final int MUTED = 0xFF6F8098;
    private static final int BIND_ACTIVE = 0xFFFF6600;
    private static final DecimalFormat FMT = new DecimalFormat("#.##");
    private final Screen parent;
    private final Module module;
    private int scrollY;
    private NumberSetting dragging;
    private boolean listening;

    public ModuleSettingsScreen(Screen parent, Module module) {
        super(Text.literal(module.name()));
        this.parent = parent;
        this.module = module;
    }

    @Override
    protected void init() {
        scrollY = 50;
        List<Setting<?>> settings = module.settings();
        int center = width / 2;

        for (int i = 0; i < settings.size(); i++) {
            Setting<?> setting = settings.get(i);
            int y = scrollY + i * 40;

            if (setting instanceof BoolSetting bool) {
                String label = (bool.get() ? "[X]" : "[ ]") + " " + setting.name();
                addDrawableChild(ButtonWidget.builder(
                        Text.literal(label),
                        button -> {
                            bool.set(!bool.get());
                            client.setScreen(new ModuleSettingsScreen(parent, module));
                        }
                ).dimensions(center - 100, y, 200, 20).build());
            } else if (setting instanceof NumberSetting) {
                // rendered as slider in render()
            } else if (setting instanceof EnumSetting<?> enm) {
                String value = enm.get() != null ? enm.get().toString() : "?";
                addDrawableChild(ButtonWidget.builder(
                        Text.literal(setting.name() + ": " + value),
                        button -> {
                            cycleEnum(enm);
                        }
                ).dimensions(center - 100, y, 200, 20).build());
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, BG);
        context.fill(width / 2 - 120, 10, width / 2 + 120, 36, PANEL);
        context.drawTextWithShadow(textRenderer, module.name(), width / 2 - textRenderer.getWidth(module.name()) / 2, 18, ACCENT);

        int center = width / 2;
        List<Setting<?>> settings = module.settings();

        for (int i = 0; i < settings.size(); i++) {
            Setting<?> setting = settings.get(i);
            int y = scrollY + i * 40;

            if (setting instanceof NumberSetting number) {
                context.drawTextWithShadow(textRenderer, setting.name(), center - 100, y - 10, MUTED);

                int sliderLeft = center - 75;
                int sliderRight = center + 75;
                int sliderTop = y + 14;
                int sliderBottom = y + 24;

                double range = number.max() - number.min();
                double fraction = range > 0 ? (number.get() - number.min()) / range : 0;
                int fillEnd = sliderLeft + (int) ((sliderRight - sliderLeft) * fraction);

                context.fill(sliderLeft, sliderTop, sliderRight, sliderBottom, TRACK);
                context.fill(sliderLeft, sliderTop, fillEnd, sliderBottom, ACCENT);

                String display = FMT.format(number.get());
                context.drawTextWithShadow(textRenderer, display, sliderRight + 10, sliderTop, 0xFFFFFFFF);
            }
        }

        context.drawTextWithShadow(textRenderer, "Keybind: " + (listening ? "Press a key..." : keyName(module.keybind())),
                center - 50, scrollY + settings.size() * 40 + 40, listening ? BIND_ACTIVE : MUTED);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();

        if (listening) {
            module.setKeybind(buttonToGLFW(button));
            listening = false;
            client.setScreen(new ModuleSettingsScreen(parent, module));
            return true;
        }

        int center = width / 2;
        List<Setting<?>> settings = module.settings();

        for (int i = 0; i < settings.size(); i++) {
            Setting<?> setting = settings.get(i);
            int y = scrollY + i * 40;

            if (setting instanceof NumberSetting number && button == 0) {
                int sliderLeft = center - 75;
                int sliderRight = center + 75;
                int sliderTop = y + 14;
                int sliderBottom = y + 24;

                if (mouseX >= sliderLeft && mouseX <= sliderRight && mouseY >= sliderTop && mouseY <= sliderBottom) {
                    dragging = number;
                    updateSlider(number, mouseX, sliderLeft, sliderRight);
                    return true;
                }
            }
        }

        int bindY = scrollY + settings.size() * 40 + 40;
        int centerX = width / 2;
        if (mouseX >= centerX - 50 && mouseX <= centerX + 50 && mouseY >= bindY && mouseY <= bindY + 20) {
            listening = true;
            return true;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging != null && click.button() == 0) {
            int center = width / 2;
            int sliderLeft = center - 75;
            int sliderRight = center + 75;
            updateSlider(dragging, click.x(), sliderLeft, sliderRight);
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
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();

        if (listening) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listening = false;
                return true;
            }
            module.setKeybind(keyCode);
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
    public boolean shouldPause() {
        return false;
    }

    private void updateSlider(NumberSetting number, double mouseX, int sliderLeft, int sliderRight) {
        double fraction = Math.max(0, Math.min(1, (mouseX - sliderLeft) / (double) (sliderRight - sliderLeft)));
        double range = number.max() - number.min();
        double value = number.min() + fraction * range;
        value = Math.round(value / number.step()) * number.step();
        number.set(Math.max(number.min(), Math.min(number.max(), value)));
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    private static String keyName(int key) {
        if (key <= 0) return "None";
        if (key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_LAST) {
            String name = GLFW.glfwGetKeyName(key, 0);
            if (name != null) return name.toUpperCase();
            if (key == GLFW.GLFW_KEY_SPACE) return "SPACE";
            if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
            return "KEY_" + key;
        }
        if (key >= GLFW.GLFW_MOUSE_BUTTON_1 && key <= GLFW.GLFW_MOUSE_BUTTON_LAST) {
            int btn = key - GLFW.GLFW_MOUSE_BUTTON_1;
            if (btn == 0) return "LMB";
            if (btn == 1) return "RMB";
            if (btn == 2) return "M1";
            return "MB" + (btn + 1);
        }
        return "KEY_" + key;
    }

    private static int buttonToGLFW(int button) {
        return GLFW.GLFW_MOUSE_BUTTON_1 + button;
    }

    private static <E extends Enum<E>> void cycleEnum(EnumSetting<?> setting) {
        @SuppressWarnings("unchecked")
        EnumSetting<E> enumSetting = (EnumSetting<E>) setting;
        E[] constants = enumSetting.type().getEnumConstants();
        E current = enumSetting.get();
        int idx = 0;
        for (int i = 0; i < constants.length; i++) {
            if (constants[i] == current) {
                idx = i;
                break;
            }
        }
        idx = (idx + 1) % constants.length;
        enumSetting.set(constants[idx]);
    }
}
