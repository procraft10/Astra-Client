package com.astraclient.module.impl.movement;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.ModeSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.*;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class GuiMoveModule extends Module {
    private final BoolSetting forward = setting("Standard GUIs", new BoolSetting("Forward", true, "Enables W key while in a GUI screen"));
    private final BoolSetting back = setting("Standard GUIs", new BoolSetting("Back", true, "Enables S key while in a GUI screen"));
    private final BoolSetting left = setting("Standard GUIs", new BoolSetting("Left", true, "Enables A key while in a GUI screen"));
    private final BoolSetting right = setting("Standard GUIs", new BoolSetting("Right", true, "Enables D key while in a GUI screen"));
    private final BoolSetting jump = setting("Standard GUIs", new BoolSetting("Jump", true, "Enables jumping while in a GUI screen"));
    private final BoolSetting sneak = setting("Standard GUIs", new BoolSetting("Sneak", true, "Enables sneaking while in a GUI screen"));
    private final BoolSetting sprint = setting("Standard GUIs", new BoolSetting("Sprint", true, "Enables sprinting while in a GUI screen"));
    private final BoolSetting stopOnClick = setting(new BoolSetting("Stop on Click", false, "Blocks movement keys for one tick after clicking in a GUI"));
    private final BoolSetting pauseOnPickup = setting(new BoolSetting("Pause on Pickup", false, "Pauses movement while holding an item on cursor (including keybind-driven moves)"));
    private final ModeSetting rotateMode = setting(new ModeSetting("Rotate Mode", "Arrows",
        new String[]{"Arrows", "Middle Click", "Both"}, "Method to rotate while in a GUI screen"));
    private final NumberSetting rotateSpeed = setting(new NumberSetting("Arrow Speed", 4, 0, 20, 1, "Rotation speed when using arrow keys"));
    private final NumberSetting mouseSensitivity = setting(new NumberSetting("Mouse Sensitivity", 3.0, 0.5, 10.0, 0.5, "Sensitivity for middle-click camera rotation"));
    private final NumberSetting smoothness = setting(new NumberSetting("Smoothness", 0.35, 0.05, 1.0, 0.05, "How smooth the middle-click rotation feels (lower = smoother but more delay)"));

    private final BoolSetting tradeForward = setting("Trade GUIs", new BoolSetting("Forward", true, "Enables W during trades"));
    private final BoolSetting tradeBack = setting("Trade GUIs", new BoolSetting("Back", true, "Enables S during trades"));
    private final BoolSetting tradeLeft = setting("Trade GUIs", new BoolSetting("Left", true, "Enables A during trades"));
    private final BoolSetting tradeRight = setting("Trade GUIs", new BoolSetting("Right", true, "Enables D during trades"));
    private final BoolSetting tradeJump = setting("Trade GUIs", new BoolSetting("Jump", true, "Enables jumping during trades"));
    private final BoolSetting tradeSneak = setting("Trade GUIs", new BoolSetting("Sneak", true, "Enables sneaking during trades"));
    private final BoolSetting tradeSprint = setting("Trade GUIs", new BoolSetting("Sprint", true, "Enables sprinting during trades"));

    private double smoothDx;
    private double smoothDy;
    private boolean prevLeft;
    private boolean prevRight;
    private int clickCooldown;

    public GuiMoveModule() {
        super("GuiMove", "Allows player movement while a GUI screen is open.", Category.MOVEMENT);
    }

    private boolean isTradeScreen(Screen screen) {
        return screen instanceof MerchantScreen;
    }

    private boolean useTradeSettings() {
        return isTradeScreen(MinecraftClient.getInstance().currentScreen);
    }

    private boolean keyEnabled(BoolSetting normal, BoolSetting trade) {
        return useTradeSettings() ? trade.get() : normal.get();
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.getWindow() == null) return;
        if (!canMoveIn(client.currentScreen)) return;

        long handle = client.getWindow().getHandle();

        if (stopOnClick.get()) {
            boolean leftDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            boolean rightDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
            if ((leftDown && !prevLeft) || (rightDown && !prevRight)) {
                clickCooldown = 1;
            }
            prevLeft = leftDown;
            prevRight = rightDown;
            if (clickCooldown > 0) {
                clickCooldown--;
                clearKeys(client);
                return;
            }
        }

        if (pauseOnPickup.get() && !client.player.currentScreenHandler.getCursorStack().isEmpty()) {
            clearKeys(client);
            return;
        }

        setPressed(client.options.forwardKey, keyEnabled(forward, tradeForward) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_W) == GLFW.GLFW_PRESS);
        setPressed(client.options.backKey, keyEnabled(back, tradeBack) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_S) == GLFW.GLFW_PRESS);
        setPressed(client.options.leftKey, keyEnabled(left, tradeLeft) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_A) == GLFW.GLFW_PRESS);
        setPressed(client.options.rightKey, keyEnabled(right, tradeRight) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_D) == GLFW.GLFW_PRESS);

        setPressed(client.options.jumpKey, keyEnabled(jump, tradeJump) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS);
        setPressed(client.options.sneakKey, keyEnabled(sneak, tradeSneak) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS);
        setPressed(client.options.sprintKey, keyEnabled(sprint, tradeSprint) && GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS);

        boolean arrows = "Arrows".equals(rotateMode.get()) || "Both".equals(rotateMode.get());
        boolean middle = "Middle Click".equals(rotateMode.get()) || "Both".equals(rotateMode.get());

        if (arrows) {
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

        if (middle) {
            boolean middleDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
            if (middleDown) {
                int w = client.getWindow().getWidth();
                int h = client.getWindow().getHeight();
                double cx = w / 2.0;
                double cy = h / 2.0;
                double curX = client.mouse.getX();
                double curY = client.mouse.getY();
                double dx = curX - cx;
                double dy = curY - cy;

                double deadzone = 2.0;
                if (Math.abs(dx) < deadzone) dx = 0;
                if (Math.abs(dy) < deadzone) dy = 0;

                float alpha = smoothness.get().floatValue();
                smoothDx = smoothDx * (1 - alpha) + dx * alpha;
                smoothDy = smoothDy * (1 - alpha) + dy * alpha;

                float sens = mouseSensitivity.get().floatValue() * 0.15f;
                float yaw = (float) (client.player.getYaw() + smoothDx * sens);
                float pitch = (float) (client.player.getPitch() + smoothDy * sens);
                pitch = MathHelper.clamp(pitch, -90, 90);
                client.player.setYaw(yaw);
                client.player.setPitch(pitch);
                GLFW.glfwSetCursorPos(handle, cx, cy);
                GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
            } else {
                smoothDx = 0;
                smoothDy = 0;
                GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            }
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        smoothDx = 0;
        smoothDy = 0;
        prevLeft = false;
        prevRight = false;
        clickCooldown = 0;
        clearKeys(client);
    }

    private void clearKeys(MinecraftClient client) {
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

    public static boolean canMoveIn(Screen screen) {
        if (screen == null) return false;
        return !(screen instanceof ChatScreen
            || screen instanceof SignEditScreen
            || screen instanceof AnvilScreen
            || screen instanceof AbstractCommandBlockScreen
            || screen instanceof CommandBlockScreen
            || screen instanceof MinecartCommandBlockScreen
            || screen instanceof StructureBlockScreen);
    }
}
