package com.astraclient.command;

import com.astraclient.AstraClient;
import com.astraclient.client.ParrotTracker;
import com.astraclient.module.impl.misc.AutoBanLoggerModule;
import com.astraclient.module.impl.misc.AutoCountModule;
import com.astraclient.module.impl.misc.ConversationModule;
import com.astraclient.module.impl.movement.FollowModule;
import com.astraclient.module.impl.movement.HClipModule;
import com.astraclient.module.impl.movement.PearlClipModule;
import com.astraclient.module.impl.movement.PearlHClipModule;
import com.astraclient.module.impl.movement.VClipModule;
import com.astraclient.module.impl.visual.TracersModule;
import com.astraclient.module.impl.world.BrushModule;
import com.astraclient.module.impl.world.FakeBlockManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.text.Text;
import net.minecraft.text.Style;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CommandManager {
    private static final Logger LOG = LoggerFactory.getLogger("Astra Radio");
    private static final int TEAL = 0xFF55FFFF;
    final Map<String, BiConsumer<MinecraftClient, String[]>> commands = new HashMap<>();

    public static Screen screenToOpen;

    public void bootstrap() {
        commands.put("help", this::help);
        commands.put("vclip", this::vclip);
        commands.put("hclip", this::hclip);
        commands.put("pearlclip", this::pearlclip);
        commands.put("pearlhclip", this::pearlhclip);
        commands.put("parrot", this::parrot);
        commands.put("selfban", this::selfban);
        commands.put("conversation", this::conversation);
        commands.put("invsee", this::invsee);
        commands.put("tracerlock", this::tracerlock);
        commands.put("tracerunlock", this::tracerunlock);
        commands.put("follow", this::follow);
        commands.put("brush", this::brush);
        commands.put("count", this::count);
        commands.put("countdown", this::countdown);
    }

    public boolean handle(String message) {
        if (!message.startsWith(".")) return false;
        String trimmed = message.substring(1).trim();
        if (trimmed.isEmpty()) return false;
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return false;
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        LOG.info("[Astra] handle called: cmd=\"{}\", message=\"{}\"", cmd, message);
        BiConsumer<MinecraftClient, String[]> command = commands.get(cmd);
        if (command == null) {
            LOG.info("[Astra] unknown command: {}", cmd);
            unknownCommand(MinecraftClient.getInstance(), cmd);
            return true;
        }
        LOG.info("[Astra] executing command: {}", cmd);
        command.accept(MinecraftClient.getInstance(), parts);
        return true;
    }

    private void help(MinecraftClient client, String[] args) {
        feedback(client, "--- Astra Commands ---");
        commands.keySet().stream().sorted(Comparator.naturalOrder()).forEach(name ->
            feedback(client, "." + name)
        );
    }

    private void unknownCommand(MinecraftClient client, String cmd) {
        error(client, "Unknown command \"§f" + cmd + "§c\". Try §f.help §cfor options.");
    }

    private void vclip(MinecraftClient client, String[] args) {
        VClipModule mod = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof VClipModule).map(m -> (VClipModule) m)
            .findFirst().orElse(null);
        if (mod == null) { error(client, "VClip module not found"); return; }

        if (args.length >= 2) {
            String sub = args[1].toLowerCase(Locale.ROOT);

            if (sub.equals("highest")) {
                mod.setEnabled(false);
                mod.setClipMode("Highest");
                mod.setEnabled(true);
                return;
            }
            if (sub.equals("lowest")) {
                mod.setEnabled(false);
                mod.setClipMode("Lowest");
                mod.setEnabled(true);
                return;
            }

            boolean isCancel = sub.equals("cancel");
            if (isCancel) {
                if (mod.blinkEnabled()) {
                    mod.cancelBlink();
                    success(client, "VClip blink cancelled");
                } else {
                    error(client, "No active VClip blink to cancel");
                }
                return;
            }

            boolean blinkMode = args.length >= 3 && sub.equals("blink");
            int idx = blinkMode ? 2 : 1;
            double distance = parse(args, idx);
            if (client.player == null) return;
            if (blinkMode) {
                mod.setDistance(distance);
                mod.setBlink(true);
                if (mod.enabled()) mod.setEnabled(false);
                mod.setEnabled(true);
                String dir = distance >= 0 ? "up" : "down";
                success(client, "VClip blink queued " + Math.abs(distance) + " blocks " + dir + " (§e.vclip blink cancel§a to cancel)");
            } else {
                double x = client.player.getX();
                double y = client.player.getY() + distance;
                double z = client.player.getZ();
                client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, true, true));
                client.player.setPosition(x, y, z);
                String dir = distance >= 0 ? "up" : "down";
                success(client, "VClipped " + Math.abs(distance) + " blocks " + dir);
            }
        } else {
            error(client, "Usage: .vclip <distance> | .vclip blink <distance> | .vclip blink cancel | .vclip highest | .vclip lowest");
        }
    }

    private void hclip(MinecraftClient client, String[] args) {
        HClipModule mod = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof HClipModule).map(m -> (HClipModule) m)
            .findFirst().orElse(null);
        if (mod == null) { error(client, "HClip module not found"); return; }

        boolean isCancel = args.length >= 2 && args[1].equalsIgnoreCase("cancel");
        if (isCancel) {
            if (mod.blinkEnabled()) {
                mod.cancelBlink();
                success(client, "HClip blink cancelled");
            } else {
                error(client, "No active HClip blink to cancel");
            }
            return;
        }

        boolean blinkMode = args.length >= 3 && args[1].equalsIgnoreCase("blink");
        int idx = blinkMode ? 2 : 1;
        double distance = parse(args, idx);
        if (client.player == null) return;
        if (blinkMode) {
            mod.setDistance(distance);
            mod.setBlink(true);
            if (mod.enabled()) mod.setEnabled(false);
            mod.setEnabled(true);
            success(client, "HClip blink queued " + distance + " blocks (§e.hclip blink cancel§a to cancel)");
        } else {
            double yaw = Math.toRadians(client.player.getYaw());
            double x = client.player.getX() - Math.sin(yaw) * distance;
            double z = client.player.getZ() + Math.cos(yaw) * distance;
            client.player.setPosition(x, client.player.getY(), z);
            success(client, "HClipped " + distance + " blocks");
        }
    }

    private void pearlclip(MinecraftClient client, String[] args) {
        double blocks = parse(args, 1);
        if (client.player != null) {
            PearlClipModule mod = AstraClient.MODULES.all().stream()
                .filter(m -> m instanceof PearlClipModule).map(m -> (PearlClipModule) m)
                .findFirst().orElse(null);
            if (mod != null) {
                mod.setDistance(blocks);
                if (mod.enabled()) mod.setEnabled(false);
                mod.setEnabled(true);
                success(client, "PearlClip vertical: " + blocks + " blocks up");
            } else {
                error(client, "PearlClip module not found");
            }
        }
    }

    private void pearlhclip(MinecraftClient client, String[] args) {
        double blocks = parse(args, 1);
        if (client.player != null) {
            PearlHClipModule mod = AstraClient.MODULES.all().stream()
                .filter(m -> m instanceof PearlHClipModule).map(m -> (PearlHClipModule) m)
                .findFirst().orElse(null);
            if (mod != null) {
                mod.setDistance(blocks);
                if (mod.enabled()) mod.setEnabled(false);
                mod.setEnabled(true);
                success(client, "PearlHClip horizontal: " + blocks + " blocks");
            } else {
                error(client, "PearlHClip module not found");
            }
        }
    }

    private void parrot(MinecraftClient client, String[] args) {
        if (args.length < 2) {
            error(client, "Usage: .parrot <username> | .parrot off");
            return;
        }
        String name = args[1];
        if (name.equalsIgnoreCase("off")) {
            ParrotTracker.getInstance().disable();
            success(client, "Parrot disabled");
        } else {
            ParrotTracker.getInstance().setTarget(name);
            success(client, "Now repeating messages from " + name);
        }
    }

    private void invsee(MinecraftClient client, String[] args) {
        if (args.length < 2) {
            error(client, "Usage: .invsee <player>");
            return;
        }
        if (client.world == null) {
            error(client, "Not in a world");
            return;
        }
        String name = args[1];
        PlayerEntity target = client.world.getPlayers().stream()
            .filter(p -> p.getName().getString().equalsIgnoreCase(name))
            .findFirst().orElse(null);
        if (target == null) {
            error(client, "Player \"§f" + name + "§c\" not found");
            return;
        }
        screenToOpen = new InventoryScreen(target);
        success(client, "Opening inventory of " + target.getName().getString());
    }

    private void selfban(MinecraftClient client, String[] args) {
        AutoBanLoggerModule module = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof AutoBanLoggerModule)
            .map(m -> (AutoBanLoggerModule) m)
            .findFirst().orElse(null);
        if (module == null) {
            error(client, "AutoBanLogger module not found");
            return;
        }
        if (!module.enabled()) {
            error(client, "Enable AutoBanLogger before using .selfban");
            return;
        }
        boolean currentlyActive = module.isSelfBanActive();
        if (args.length >= 2 && args[1].equalsIgnoreCase("off")) {
            if (currentlyActive) {
                module.setSelfBanActive(false);
                success(client, "SelfBan stopped");
            } else {
                error(client, "SelfBan not active");
            }
        } else if (currentlyActive) {
            module.setSelfBanActive(false);
            success(client, "SelfBan stopped");
        } else {
            module.setSelfBanActive(true);
            success(client, "SelfBan activated - Spamming VClip packets...");
        }
    }

    private void conversation(MinecraftClient client, String[] args) {
        ConversationModule module = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof ConversationModule)
            .map(m -> (ConversationModule) m)
            .findFirst().orElse(null);
        if (module == null) {
            error(client, "Conversation module not found");
            return;
        }
        if (args.length >= 2) {
            double rawDelay = parseDelay(args[1]);
            if (rawDelay > 0) {
                double clamped = Math.min(rawDelay, 30.0);
                module.setDelay(clamped);
                if (!module.enabled()) module.setEnabled(true);
                success(client, "Conversation started (" + (int)clamped + "s delay)");
                return;
            }
        }
        if (module.enabled()) {
            module.setEnabled(false);
            success(client, "Conversation stopped");
        } else {
            module.setEnabled(true);
            success(client, "Conversation started (" + (int)module.getDelay() + "s delay)");
        }
    }

    private double parseDelay(String arg) {
        String clean = arg.toLowerCase(Locale.ROOT)
            .replace("seconds", "")
            .replace("second", "")
            .replace("s", "")
            .trim();
        try {
            return Double.parseDouble(clean);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void tracerlock(MinecraftClient client, String[] args) {
        if (args.length < 2) {
            error(client, "Usage: .tracerlock <player>");
            return;
        }
        TracersModule tracers = TracersModule.getInstance();
        if (tracers == null) {
            error(client, "Tracers module not found");
            return;
        }
        String name = args[1];
        tracers.setLocked(name);
        if (!tracers.enabled()) {
            tracers.setEnabled(true);
        }
        success(client, "Tracer locked on \"§f" + name + "§a\"");
    }

    private void tracerunlock(MinecraftClient client, String[] args) {
        TracersModule tracers = TracersModule.getInstance();
        if (tracers == null) {
            error(client, "Tracers module not found");
            return;
        }
        tracers.clearLock();
        success(client, "Tracer lock cleared");
    }

    private void brush(MinecraftClient client, String[] args) {
        BrushModule mod = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof BrushModule).map(m -> (BrushModule) m)
            .findFirst().orElse(null);
        if (mod == null) { error(client, "Brush module not found"); return; }

        if (args.length < 2) {
            error(client, "Usage: .brush <set|toggle|clear> [block]");
            return;
        }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "toggle" -> {
                mod.setEnabled(!mod.enabled());
                success(client, "Brush " + (mod.enabled() ? "enabled" : "disabled"));
            }
            case "set" -> {
                if (args.length < 3) {
                    error(client, "Usage: .brush set <block_id>");
                    return;
                }
                if (mod.setSelectedBlock(args[2])) {
                    success(client, "Brush block set to " + args[2]);
                } else {
                    error(client, "Unknown block: " + args[2]);
                }
            }
            case "clear" -> {
                FakeBlockManager.getInstance().clearAll();
                success(client, "All brush changes cleared");
            }
            default -> {
                error(client, "Usage: .brush <set|toggle|clear> [block]");
            }
        }
    }

    private void count(MinecraftClient client, String[] args) {
        AutoCountModule module = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof AutoCountModule)
            .map(m -> (AutoCountModule) m)
            .findFirst().orElse(null);
        if (module == null) {
            error(client, "AutoCount module not found");
            return;
        }
        if (module.isRunning()) {
            module.stop();
            success(client, "Counting stopped");
            return;
        }
        int startValue = 1;
        int rawDelay = module.getDelay();
        if (args.length >= 2) {
            int maybeDelay = (int) parseDelay(args[1]);
            if (maybeDelay >= 1 && maybeDelay <= 100) {
                rawDelay = maybeDelay;
            } else if (maybeDelay >= 0) {
                startValue = maybeDelay;
            }
        }
        if (args.length >= 3) {
            int maybeStart = (int) parse(args, 2);
            if (maybeStart >= 0) startValue = maybeStart;
        }
        if (!module.enabled()) module.setEnabled(true);
        module.setDelay(rawDelay);
        module.start(startValue, false);
        success(client, "Counting started from " + startValue + " (" + rawDelay + "s delay)");
    }

    private void countdown(MinecraftClient client, String[] args) {
        AutoCountModule module = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof AutoCountModule)
            .map(m -> (AutoCountModule) m)
            .findFirst().orElse(null);
        if (module == null) {
            error(client, "AutoCount module not found");
            return;
        }
        if (module.isRunning()) {
            module.stop();
            success(client, "Countdown stopped");
            return;
        }
        int startValue = 10;
        int rawDelay = module.getDelay();
        if (args.length >= 2) {
            int maybeDelay = (int) parseDelay(args[1]);
            if (maybeDelay >= 1 && maybeDelay <= 100) {
                rawDelay = maybeDelay;
            } else if (maybeDelay >= 0) {
                startValue = maybeDelay;
            }
        }
        if (args.length >= 3) {
            int maybeStart = (int) parse(args, 2);
            if (maybeStart >= 0) startValue = maybeStart;
        }
        if (!module.enabled()) module.setEnabled(true);
        module.setDelay(rawDelay);
        module.start(startValue, true);
        success(client, "Countdown started from " + startValue + " (" + rawDelay + "s delay)");
    }

    private void follow(MinecraftClient client, String[] args) {
        FollowModule module = AstraClient.MODULES.all().stream()
            .filter(m -> m instanceof FollowModule)
            .map(m -> (FollowModule) m)
            .findFirst().orElse(null);
        if (module == null) {
            error(client, "Follow module not found");
            return;
        }
        if (args.length < 2 || args[1].equalsIgnoreCase("off") || args[1].equalsIgnoreCase("stop")) {
            if (module.enabled()) {
                module.setEnabled(false);
            }
            module.clearTarget();
            success(client, "Follow stopped");
            return;
        }
        if (args[1].equalsIgnoreCase(client.getSession().getUsername())) {
            error(client, "You cannot follow yourself silly!");
            return;
        }
        module.setTarget(args[1]);
        if (!module.enabled()) {
            module.setEnabled(true);
        }
        success(client, "Now following \"§f" + args[1] + "§a\" (" + module.getTargetName() + ")");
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
            client.player.sendMessage(Text.literal(message).setStyle(Style.EMPTY.withColor(TEAL)), false);
        }
    }

    private void success(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("§8[§b✦§r §bASTRA §8§l]§r §a" + message), false);
        }
    }

    private void error(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("§8[§b✦§r §bASTRA §8§l]§r §c" + message), false);
        }
    }
}
