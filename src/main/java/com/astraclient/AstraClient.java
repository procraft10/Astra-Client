package com.astraclient;

import com.astraclient.client.RadioService;
import com.astraclient.command.CommandManager;
import com.astraclient.config.ConfigManager;
import com.astraclient.gui.AstraClickGui;
import com.astraclient.gui.HudRenderer;
import com.astraclient.module.Module;
import com.astraclient.module.ModuleManager;
import com.astraclient.module.impl.misc.AntiSlangModule;
import com.astraclient.module.impl.misc.AutoCensorModule;
import com.astraclient.module.impl.misc.BetterChatModule;
import com.astraclient.module.setting.Keybind;
import com.astraclient.util.AstraKeys;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;

import java.util.HashMap;
import java.util.Map;

public final class AstraClient implements ClientModInitializer {
    public static final String NAME = "Astra Client";
    public static final String MOD_ID = "astra-client";
    public static final ModuleManager MODULES = new ModuleManager();
    public static final ConfigManager CONFIG = new ConfigManager(MOD_ID);
    public static final CommandManager COMMANDS = new CommandManager();

    private final Map<Module, Boolean> keybindPrevState = new HashMap<>();
    private boolean correcting = false;

    @Override
    public void onInitializeClient() {
        AstraKeys.register();
        MODULES.bootstrap();
        COMMANDS.bootstrap();
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> CONFIG.load(MODULES));
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (correcting) return true;
            if (COMMANDS.handle(message)) return false;
            BetterChatModule bcm = BetterChatModule.getInstance();
            if (bcm == null || !bcm.enabled()) return true;
            correcting = true;
            try {
                if (BetterChatModule.handleCommands(message)) return false;

                String corrected = BetterChatModule.correctSlang(message);
                String censored = BetterChatModule.censorMessage(corrected);
                String spamBypassed = BetterChatModule.applySpamBypass(censored);
                if (!spamBypassed.equals(message)) {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player != null && client.player.networkHandler != null) {
                        client.player.networkHandler.sendChatMessage(spamBypassed);
                    }
                    return false;
                }
                return true;
            } finally {
                correcting = false;
            }
        });
        HudRenderer.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            RadioService.getInstance().tick();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (CommandManager.screenToOpen != null && client.currentScreen == null) {
                client.setScreen(CommandManager.screenToOpen);
                CommandManager.screenToOpen = null;
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean inChat = client.currentScreen instanceof ChatScreen;
            if (!inChat) {
                while (AstraKeys.CLICK_GUI.wasPressed()) {
                    client.setScreen(new AstraClickGui(client.currentScreen));
                }
            }
            if (client.player == null) return;
            if (client.currentScreen != null) {
                keybindPrevState.clear();
            } else {
                for (Module module : MODULES.all()) {
                    Keybind keybind = module.keybind();
                    if (!keybind.isSet()) continue;
                    boolean pressed = keybind.isPressed();
                    if (module.keybindHold()) {
                        module.setEnabled(pressed);
                    } else {
                        Boolean prev = keybindPrevState.get(module);
                        if (prev != null && prev && !pressed) {
                            module.toggle();
                        }
                        keybindPrevState.put(module, pressed);
                    }
                }
            }
            MODULES.tick(client);
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> CONFIG.save(MODULES), "astra-config-save"));
    }

    public static boolean inWorld() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.world != null;
    }
}
