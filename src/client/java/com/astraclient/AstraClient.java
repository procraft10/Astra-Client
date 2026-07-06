package com.astraclient;

import com.astraclient.command.CommandManager;
import com.astraclient.config.ConfigManager;
import com.astraclient.gui.AstraClickGui;
import com.astraclient.gui.HudRenderer;
import com.astraclient.module.ModuleManager;
import com.astraclient.util.AstraKeys;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;

public final class AstraClient implements ClientModInitializer {
    public static final String NAME = "Astra Client";
    public static final String MOD_ID = "astra-client";
    public static final ModuleManager MODULES = new ModuleManager();
    public static final ConfigManager CONFIG = new ConfigManager(MOD_ID);
    public static final CommandManager COMMANDS = new CommandManager();

    @Override
    public void onInitializeClient() {
        AstraKeys.register();
        MODULES.bootstrap();
        CONFIG.load(MODULES);
        COMMANDS.bootstrap();
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !COMMANDS.handle(message));
        HudRenderer.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                return;
            }
            while (AstraKeys.CLICK_GUI.wasPressed()) {
                client.setScreen(new AstraClickGui(client.currentScreen));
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
