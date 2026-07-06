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
import net.minecraft.class_310;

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
            if (client.field_1724 == null) {
                return;
            }
            while (AstraKeys.CLICK_GUI.method_1436()) {
                client.method_1507(new AstraClickGui(client.field_1755));
            }
            MODULES.tick(client);
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> CONFIG.save(MODULES), "astra-config-save"));
    }

    public static boolean inWorld() {
        class_310 client = class_310.method_1551();
        return client.field_1724 != null && client.field_1687 != null;
    }
}
