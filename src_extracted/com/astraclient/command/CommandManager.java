package com.astraclient.command;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.class_2561;
import net.minecraft.class_2828;
import net.minecraft.class_310;

public final class CommandManager {
    private final Map<String, BiConsumer<class_310, String[]>> commands = new HashMap<>();

    public void bootstrap() {
        commands.put("vclip", this::vclip);
        commands.put("hclip", this::hclip);
        commands.put("pearlclip", this::pearlclip);
    }

    public boolean handle(String message) {
        if (!message.startsWith(".")) return false;
        String[] parts = message.substring(1).trim().split("\\s+");
        if (parts.length == 0) return false;
        BiConsumer<class_310, String[]> command = commands.get(parts[0].toLowerCase(Locale.ROOT));
        if (command == null) return false;
        command.accept(class_310.method_1551(), parts);
        return true;
    }

    private void vclip(class_310 client, String[] args) {
        double distance = parse(args, 1);
        if (client.field_1724 != null) {
            double x = client.field_1724.method_23317();
            double y = client.field_1724.method_23318() + distance;
            double z = client.field_1724.method_23321();
            client.field_1724.field_3944.method_52787(new class_2828.class_2829(x, y, z, true, true));
            client.field_1724.method_5814(x, y, z);
            String dir = distance >= 0 ? "up" : "down";
            feedback(client, "VClipped " + Math.abs(distance) + " blocks " + dir);
        }
    }

    private void hclip(class_310 client, String[] args) {
        double distance = parse(args, 1);
        if (client.field_1724 != null) {
            double yaw = Math.toRadians(client.field_1724.method_36454());
            double x = client.field_1724.method_23317() - Math.sin(yaw) * distance;
            double z = client.field_1724.method_23321() + Math.cos(yaw) * distance;
            client.field_1724.method_5814(x, client.field_1724.method_23318(), z);
            feedback(client, "HClipped " + distance + " blocks");
        }
    }

    private void pearlclip(class_310 client, String[] args) {
        double blocks = parse(args, 1);
        if (client.field_1724 != null) {
            feedback(client, "PearlClip queued for " + blocks + " blocks. Enable PearlClip module for auto-throw.");
        }
    }

    private double parse(String[] args, int index) {
        if (args.length <= index) return 0.0;
        try {
            return Double.parseDouble(args[index]);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private void feedback(class_310 client, String message) {
        if (client.field_1724 != null) {
            client.field_1724.method_7353(class_2561.method_43470("[Astra] " + message), false);
        }
    }
}
