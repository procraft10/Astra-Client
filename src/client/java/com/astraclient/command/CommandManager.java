package com.astraclient.command;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.text.Text;

public final class CommandManager {
    private final Map<String, BiConsumer<MinecraftClient, String[]>> commands = new HashMap<>();

    public void bootstrap() {
        commands.put("vclip", this::vclip);
        commands.put("hclip", this::hclip);
        commands.put("pearlclip", this::pearlclip);
    }

    public boolean handle(String message) {
        if (!message.startsWith(".")) return false;
        String[] parts = message.substring(1).trim().split("\\s+");
        if (parts.length == 0) return false;
        BiConsumer<MinecraftClient, String[]> command = commands.get(parts[0].toLowerCase(Locale.ROOT));
        if (command == null) return false;
        command.accept(MinecraftClient.getInstance(), parts);
        return true;
    }

    private void vclip(MinecraftClient client, String[] args) {
        double distance = parse(args, 1);
        if (client.player != null) {
            double x = client.player.getX();
            double y = client.player.getY() + distance;
            double z = client.player.getZ();
            client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, true, true));
            client.player.setPosition(x, y, z);
            String dir = distance >= 0 ? "up" : "down";
            feedback(client, "VClipped " + Math.abs(distance) + " blocks " + dir);
        }
    }

    private void hclip(MinecraftClient client, String[] args) {
        double distance = parse(args, 1);
        if (client.player != null) {
            double yaw = Math.toRadians(client.player.getYaw());
            double x = client.player.getX() - Math.sin(yaw) * distance;
            double z = client.player.getZ() + Math.cos(yaw) * distance;
            client.player.setPosition(x, client.player.getY(), z);
            feedback(client, "HClipped " + distance + " blocks");
        }
    }

    private void pearlclip(MinecraftClient client, String[] args) {
        double blocks = parse(args, 1);
        if (client.player != null) {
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

    private void feedback(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[Astra] " + message), false);
        }
    }
}
