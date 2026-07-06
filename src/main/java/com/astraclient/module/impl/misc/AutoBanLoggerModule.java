package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.TextSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AutoBanLoggerModule extends Module {
    private final BoolSetting webhookEnabled = setting(new BoolSetting("Webhook", false, "Enables Discord webhook notifications"));
    private final TextSetting webhookUrl = setting(new TextSetting("Webhook URL", "", "Discord webhook URL for ban alerts"));

    private static final Pattern DISCORD_WEBHOOK_PATTERN = Pattern.compile(
        "https://discord\\.com/api/webhooks/\\d+/[A-Za-z0-9_-]+"
    );

    private static final Pattern DURATION_PATTERN = Pattern.compile(
        "\\d+\\s*(?:s|sec|seconds?|m|min|minutes?|h|hr|hours?|d|day|days?|w|week|weeks?|month|months?|year|years?)" +
        "|permanently?|temporarily|perm\\b",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BAN_KEYWORD_PATTERN = Pattern.compile(
        "intave|grim(?:ac)?|vulcan|watchdog|matrix|verus|" +
        "ncp|nocheatplus|aac|advancedanticheat|spartan|karhu|polar|godseye|eagleac|" +
        "anticheat|anticheat|acheat|" +
        "\\bbanned?\\b|\\bbans?\\b|\\bben\\b|\\bperm\\b|tempban|ipban|ip-ban|" +
        "blacklisted?|punish(?:ed|ment)?|suspend(?:ed)?|kicked?|muted?|" +
        "flagged?|detected?|caught|violat(?:ion|e|ed|ions)|infraction|offen[cs]e|" +
        "cheating|hacking|unfair(?: advantage)?|exploit(?:ing|er|s)?|abuse|" +
        "griefing|botting|macro(?:ing)?|autoclicker|killaura|reach|speedhack|" +
        "flyhack|nofall|antikb|antiknockback|" +
        "combat(?: detection)?|movement(?: check)?|motion|timer|invalid(?: movement)?|" +
        "nuke|scaffold|aim(?: assist|bot)?|triggerbot|fastplace|fastbreak|" +
        "velocity|critical(?:s| damage)?|" +
        "disablers?|antibot|antiafk|" +
        "sanction(?:ed)?|penalt(?:y|ies)|penalized|restrict(?:ed|ion)?|locked?|" +
        "terminated|blocked|removed|exiled|action.?taken|enforcement|" +
        "security.?team|staff|moderat(?:ion|or|ed)|console|appeal|" +
        "manual.?ban|evidence|logs? report(?:ed|s)?|offensiv(?:e|ely)|" +
        "third.?party(?: software)?|modified(?: client)?|unauthorized|" +
        "compromised|intercepted|flagged.?system|auto.?detect|breach(?:ing|ed)?",
        Pattern.CASE_INSENSITIVE
    );

    private boolean selfBanActive;
    private int selfBanTick;

    public AutoBanLoggerModule() {
        super("AutoBanLogger", "Detects bans and sends Discord webhook notifications.", Category.MISC);
    }

    public static boolean isValidWebhookUrl(String url) {
        if (url == null || url.isBlank()) return false;
        return DISCORD_WEBHOOK_PATTERN.matcher(url).matches();
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        selfBanActive = false;
        selfBanTick = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!selfBanActive || client.player == null || client.player.networkHandler == null) return;

        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();

        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y + 100, z, false, false));
        client.player.setPosition(x, y + 100, z);

        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(false, false));

        client.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x + 10, client.player.getY(), z + 10, false, false));
    }

    public void setSelfBanActive(boolean active) {
        this.selfBanActive = active;
        this.selfBanTick = 0;
    }

    public boolean isSelfBanActive() {
        return selfBanActive;
    }

    public void onChatMessage(String message) {
        if (!enabled()) return;

        boolean hasDuration = DURATION_PATTERN.matcher(message).find();
        boolean hasKeyword = BAN_KEYWORD_PATTERN.matcher(message).find();
        if (!hasDuration || !hasKeyword) return;

        if (selfBanActive) {
            selfBanActive = false;
            selfBanTick = 0;
        }

        if (!webhookEnabled.get()) return;

        String url = webhookUrl.get();
        if (!isValidWebhookUrl(url)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        String username = client.getSession().getUsername();
        String serverIp = "N/A";
        if (client.getCurrentServerEntry() != null) {
            serverIp = client.getCurrentServerEntry().address;
        }

        String duration = extractDuration(message);
        String reason = extractReason(message);

        sendWebhook(url, username, serverIp, duration, reason);
    }

    private static final Pattern DURATION_VALUE_PATTERN = Pattern.compile(
        "(\\d+\\s*(?:s|sec|seconds?|m|min|minutes?|h|hr|hours?|d|day|days?|w|week|weeks?|month|months?|year|years?))|" +
        "(permanently?|temporarily|perm\\b)",
        Pattern.CASE_INSENSITIVE
    );

    private String extractDuration(String message) {
        Matcher m = DURATION_VALUE_PATTERN.matcher(message);
        if (m.find()) {
            if (m.group(1) != null) return m.group(1).trim();
            if (m.group(2) != null) {
                String g = m.group(2).toLowerCase();
                if (g.startsWith("perm")) return "Permanent";
                if (g.equals("temporarily")) return "N/A";
            }
        }
        return "N/A";
    }

    private static final Pattern REASON_PATTERN = Pattern.compile(
        "(?:reason|Reason|Reason:|reason:)[:\\s]*([^\\n.]+)|" +
        "(?:for\\s*the\\sfollowing\\sreason\\s*:\\s*)([^\\n.]+)|" +
        "\"(.*?)\"",
        Pattern.CASE_INSENSITIVE
    );

    private String extractReason(String message) {
        Matcher m = REASON_PATTERN.matcher(message);
        if (m.find()) {
            for (int i = 1; i <= m.groupCount(); i++) {
                if (m.group(i) != null) {
                    String r = m.group(i).trim();
                    if (!r.isEmpty()) return r;
                }
            }
        }
        return "N/A";
    }

    private void sendWebhook(String url, String username, String serverIp, String duration, String reason) {
        String json = String.format(
            "{\"content\":\"[★ASTRA★] Ban Detected!\\n**Username:** %s\\n**Server:** %s\\n**Duration:** %s\\n**Reason:** %s\"}",
            escapeJson(username), escapeJson(serverIp), escapeJson(duration), escapeJson(reason)
        );

        try {
            URL parsed = URI.create(url).toURL();
            HttpURLConnection conn = (HttpURLConnection) parsed.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = json.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = conn.getResponseCode();
            conn.disconnect();
        } catch (Exception e) {
        }
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
