package com.astraclient.mixin;

import com.astraclient.AstraClient;
import com.astraclient.client.ParrotTracker;
import com.astraclient.module.Module;
import com.astraclient.module.impl.misc.AutoBanLoggerModule;
import com.astraclient.module.impl.misc.AutoChatGamesModule;
import com.astraclient.module.impl.misc.BetterChatModule;
import com.astraclient.module.impl.combat.KillSoundModule;
import com.astraclient.module.impl.player.AntiMacroCheckModule;
import com.astraclient.module.impl.player.DeathAuraModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    private static final Logger LOG = LoggerFactory.getLogger("Astra Radio");
    private boolean stackingGuard;
    private static final Pattern[] CHAT_PATTERNS = {
        Pattern.compile("^<(\\w+)>\\s(.+)$"),
        Pattern.compile("^(?:\\[[^\\]]+\\]\\s+)+(\\w+)(?:\\s+\\[[^\\]]+\\])*\\s*(?:»|→|->|>>?)\\s+(.+)$"),
        Pattern.compile("^\\d+★\\s*([^\\[:]+?)\\s*(?:\\[[^\\]]+\\]\\s*)*:\\s(.+)$"),
        Pattern.compile("^(\\w+)\\s*»\\s+(.+)$"),
        Pattern.compile("^(\\w+):\\s+(.+)$"),
        Pattern.compile("^(\\w+)\\s*>>?\\s+(.+)$"),
        Pattern.compile("^<[^>]+>>\\s(\\S+)(?:\\s+\\[[^\\]]+\\])?\\s*>(?:\\s(.+))?$"),
        Pattern.compile("^<[^>]+>\\s(\\S+)(?:\\s+\\[[^\\]]+\\])?\\s*(?:»|->|>>?)\\s(.+)$"),
        Pattern.compile("^<[^>]+>\\s(\\S+)(?:\\s+\\[[^\\]]+\\])?\\s*:\\s(.+)$"),
        Pattern.compile("^(?:\\[[^\\]]+\\]\\s+)+(\\S+?)(?:\\s+\\[[^\\]]+\\])?\\s*:\\s(.+)$"),
        Pattern.compile("^.*?(\\w+):\\s+(.+)$", Pattern.UNICODE_CHARACTER_CLASS),
    };

    private static String extractMessageAfterSeparator(String text) {
        String[] seps = {"»", "→", "::", ":", "->", ">>", ">"};
        int bestIdx = -1;
        String bestSep = "";
        for (String sep : seps) {
            int idx = text.lastIndexOf(sep);
            if (idx > bestIdx) {
                bestIdx = idx;
                bestSep = sep;
            }
        }
        if (bestIdx >= 0) {
            String after = text.substring(bestIdx + bestSep.length()).trim();
            return after.isEmpty() ? null : after;
        }
        return null;
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("HEAD"), cancellable = true)
    private void onAddMessage(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        if (stackingGuard) {
            stackingGuard = false;
            return;
        }

        String raw = message.getString();
        LOG.info("[Astra] ChatHud raw: \"{}\"", raw);
        if (raw.isEmpty()) return;

        String cleansed = raw.replaceAll("§.", "");
        LOG.info("[Astra] ChatHud cleansed: \"{}\"", cleansed);

        String sender = null;
        String content = null;

        ParrotTracker tracker = ParrotTracker.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();

        // ── Parrot: direct target detection (bypasses pattern matching) ──
        if (tracker.isActive() && client.player != null && client.player.networkHandler != null) {
            String target = tracker.getTarget();
            if (target != null && !target.equalsIgnoreCase(client.getSession().getUsername())) {
                String targetLower = target.toLowerCase();
                String cleansedLower = cleansed.toLowerCase();
                // Check target followed by common separators
                String[] seps = {":", "»", "->", ">>"};
                for (String sep : seps) {
                    int idx = cleansedLower.indexOf(targetLower + sep);
                    if (idx >= 0 && (idx == 0 || !Character.isLetterOrDigit(cleansed.charAt(idx - 1)))) {
                        int contentStart = idx + target.length() + sep.length();
                        content = cleansed.substring(contentStart).trim();
                        sender = target;
                        break;
                    }
                }
                if (sender == null) {
                    // target + " " + content pattern (e.g. "Player msg")
                    int idx = cleansedLower.indexOf(targetLower + " ");
                    if (idx >= 0 && (idx == 0 || !Character.isLetterOrDigit(cleansed.charAt(idx - 1)))) {
                        String after = cleansed.substring(idx + target.length() + 1).trim();
                        // Only treat as match if content starts after separator
                        String extracted = extractMessageAfterSeparator(after);
                        if (extracted != null) {
                            content = extracted;
                            sender = target;
                        }
                    }
                }
            }
        }

        if (sender == null) {
            for (Pattern p : CHAT_PATTERNS) {
                Matcher m = p.matcher(raw);
                if (m.matches()) {
                    sender = m.group(1);
                    content = m.group(2);
                    break;
                }
            }
            if (sender == null) {
                for (Pattern p : CHAT_PATTERNS) {
                    Matcher m = p.matcher(cleansed);
                    if (m.matches()) {
                        sender = m.group(1);
                        content = m.group(2);
                        break;
                    }
                }
            }
        }

        LOG.info("[Astra] ChatHud match: {} sender=\"{}\" content=\"{}\"", sender != null, sender, content);

        // ── Parrot: fallback when target appears in item brackets ──
        if (sender == null && tracker.isActive() && client.player != null && client.player.networkHandler != null) {
            String target = tracker.getTarget();
            if (target != null && !target.equalsIgnoreCase(client.getSession().getUsername())) {
                String cleansedLower = cleansed.toLowerCase();
                if (cleansedLower.contains(target.toLowerCase())) {
                    String extracted = extractMessageAfterSeparator(cleansed);
                    if (extracted != null && !extracted.isEmpty()) {
                        content = extracted;
                        sender = target;
                        LOG.info("[Astra] Parrot fallback match: sender=\"{}\" content=\"{}\"", sender, content);
                    }
                }
            }
        }

        // ── Command auto-response for incoming player messages ──
        if (client.player != null && client.player.networkHandler != null) {
            String cmdText = content;
            if (cmdText == null) {
                cmdText = extractMessageAfterSeparator(cleansed);
            }
            if (cmdText == null) {
                String trimmed = cleansed.trim();
                if (trimmed.startsWith("!")) {
                    cmdText = trimmed;
                }
            }
            if (cmdText != null && BetterChatModule.handleCommands(cmdText)) {
                LOG.info("[Astra] Handled incoming command: \"{}\"", cmdText);
            }
        }

        if (sender != null && content != null) {
            if (tracker.isActive() && client.player != null && client.player.networkHandler != null) {
                String target = tracker.getTarget();
                if (target != null && sender.equalsIgnoreCase(target) && !target.equalsIgnoreCase(client.getSession().getUsername())) {
                    if (!tracker.isEcho(content)) {
                        tracker.markEcho(content);
                        client.player.networkHandler.sendChatMessage(content);
                        return;
                    }
                }
            }

            String selfName = client.getSession().getUsername();
            if (sender.equalsIgnoreCase(selfName) && tracker.isEcho(content)) {
                tracker.clearEcho(content);
            }
        }

        for (Module module : AstraClient.MODULES.all()) {
            if (module instanceof AutoBanLoggerModule ban && module.enabled()) {
                ban.onChatMessage(raw);
            }
            if (module instanceof AutoChatGamesModule chat && module.enabled()) {
                chat.onChatMessage(raw);
            }
            if (module instanceof BetterChatModule chat && module.enabled()) {
                chat.onChatMessage(raw);
            }
            if (module instanceof DeathAuraModule death && module.enabled()) {
                death.onChatMessage(raw);
            }
            if (module instanceof KillSoundModule ks && module.enabled()) {
                ks.onChatMessage(raw);
            }
            if (module instanceof AntiMacroCheckModule macro && module.enabled()) {
                macro.onChatMessage(raw);
            }
        }

        Text stacked = BetterChatModule.getStackedText(message);
        if (stacked != null) {
            ci.cancel();
            stackingGuard = true;
            ((ChatHud)(Object)this).addMessage(stacked, signature, indicator);
        }
    }
}
