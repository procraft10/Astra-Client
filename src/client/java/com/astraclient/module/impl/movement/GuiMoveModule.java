package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class GuiMoveModule extends Module {
    private final BoolSetting jump = setting(new BoolSetting("Jump", true));
    private final BoolSetting sneak = setting(new BoolSetting("Sneak", true));
    private final BoolSetting sprint = setting(new BoolSetting("Sprint", true));
    private final BoolSetting arrowsRotate = setting(new BoolSetting("Arrows Rotate", true));
    private final NumberSetting rotateSpeed = setting(new NumberSetting("Rotate Speed", 4, 0, 20, 1));

    public GuiMoveModule() {
        super("GuiMove", "Allows player movement while a GUI screen is open.", Category.MOVEMENT);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.getWindow() == null) return;
        if (shouldSkip(client.currentScreen)) return;

        long handle = client.getWindow().getHandle();

        setPressed(client.options.forwardKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_W) == GLFW.GLFW_PRESS);
        setPressed(client.options.backKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_S) == GLFW.GLFW_PRESS);
        setPressed(client.options.leftKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_A) == GLFW.GLFW_PRESS);
        setPressed(client.options.rightKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_D) == GLFW.GLFW_PRESS);

        if (jump.get()) setPressed(client.options.jumpKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS);
        if (sneak.get()) setPressed(client.options.sneakKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS);
        if (sprint.get()) setPressed(client.options.sprintKey, GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS);

        if (arrowsRotate.get()) {
            float yaw = client.player.getYaw();
            float pitch = client.player.getPitch();
            float delta = (float) (rotateSpeed.get() * 20f);

            if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT) == GLFW.GLFW_PRESS) yaw -= delta;
            if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT) == GLFW.GLFW_PRESS) yaw += delta;
            if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_UP) == GLFW.GLFW_PRESS) pitch -= delta;
            if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_DOWN) == GLFW.GLFW_PRESS) pitch += delta;

            pitch = MathHelper.clamp(pitch, -90, 90);
            client.player.setYaw(yaw);
            client.player.setPitch(pitch);
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        client.options.forwardKey.setPressed(false);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.sneakKey.setPressed(false);
        client.options.sprintKey.setPressed(false);
    }

    private static void setPressed(KeyBinding binding, boolean pressed) {
        binding.setPressed(pressed);
    }

    private static boolean shouldSkip(Screen screen) {
        if (screen == null) return true;
        return screen instanceof ChatScreen
            || screen instanceof SignEditScreen
            || screen instanceof AnvilScreen
            || screen instanceof AbstractCommandBlockScreen
            || screen instanceof CommandBlockScreen
            || screen instanceof MinecartCommandBlockScreen
            || screen instanceof StructureBlockScreen;
    }
}
