package com.astraclient.module.impl.player;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.MathHelper;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AntiMacroCheckModule extends Module {
    private final NumberSetting delay = setting(new NumberSetting("Delay (ms)", 3000.0, 100.0, 10000.0, 100.0, "Delay before clicking the correct item"));
    private final NumberSetting retryDelay = setting(new NumberSetting("Retry Delay (ms)", 2000.0, 500.0, 10000.0, 100.0, "Delay before retrying after a failed check"));
    private final NumberSetting pauseDelay = setting(new NumberSetting("Pause Delay (ms)", 0.0, 0.0, 10000.0, 100.0, "Delay before pausing other modules"));
    private final BoolSetting playGhastSound = setting(new BoolSetting("Play Ghast Sound", true, "Play a sound when the check fails"));
    private final BoolSetting nameResponder = setting(new BoolSetting("Name Responder", true, "Auto-respond when someone mentions your name"));
    private final NumberSetting responderCooldown = setting(new NumberSetting("Respon Cooldown (ms)", 10000.0, 1000.0, 10000.0, 100.0, "Min time between auto-responses"));
    private final NumberSetting responderDelay = setting(new NumberSetting("Respon Delay (ms)", 1500.0, 0.0, 5000.0, 100.0, "Delay before sending the auto-response"));
    private final BoolSetting pauseOnRespond = setting(new BoolSetting("Pause On Respond", true, "Temporarily pause modules while responding"));
    private final BoolSetting rotationCheck = setting(new BoolSetting("Rotation Check", false, "Detect unnatural rotation changes (staff suspicion)"));
    private final NumberSetting suspicionDuration = setting(new NumberSetting("Suspicion Duration (ms)", 3000.0, 1000.0, 10000.0, 100.0, "How long the anti-suspicion routine lasts"));
    private final BoolSetting suspicionMessages = setting(new BoolSetting("Suspicion Messages", true, "Send random messages during the routine"));
    private final NumberSetting susMinDelay = setting(new NumberSetting("Sus Min Delay (ms)", 1500.0, 1000.0, 10000.0, 100.0, "Min delay between suspicion messages"));
    private final NumberSetting susMaxDelay = setting(new NumberSetting("Sus Max Delay (ms)", 3000.0, 1000.0, 10000.0, 100.0, "Max delay between suspicion messages"));
    private final NumberSetting susMinMessages = setting(new NumberSetting("Sus Min Messages", 1.0, 1.0, 10.0, 1.0, "Min messages to send per suspicion routine"));
    private final NumberSetting susMaxMessages = setting(new NumberSetting("Sus Max Messages", 3.0, 1.0, 10.0, 1.0, "Max messages to send per suspicion routine"));

    private static final String[] CLICK_ME_PATTERNS = {
        "click me", "click_me", "clickme", "click me uwu",
        "hehe its me", "hehe it's me", "hehe its me!", "hehe it's me!",
        "hehe its me :", "hehe it's me :", "hehe itsme", "hehe its_me",
        "heheitezme", "its me", "it's me", "it is me", "its_me", "itsme",
        "im the odd one out", "i'm the odd one out",
        "im the odd one", "i'm the odd one",
        "im odd one out", "i'm odd one out",
        "the odd one out", "the odd one", "odd one out", "odd one",
        "pick me", "pick_me", "pickme",
        "choose me", "choose_me", "chooseme",
        "im different", "i'm different",
        "i am different", "select me", "select_me", "selectme",
        "click here", "click_here", "clickhere", "not like the others",
        "im not like the others", "i'm not like the others",
        "im special", "i'm special",
        "i am special", "trust me", "trust_me", "trustme",
        "press me", "press_me", "pressme", "hit me", "hit_me", "hitme",
        "uwu", "owo", "rawr",
        "the chosen one", "i stand out", "this one", "this_one", "thisone",
        "the right one", "the_right_one", "therightone",
        "accept me", "accept_me", "acceptme",
        "select this", "select_this", "pick this", "pick_this",
        "choose this", "choose_this", "take me", "take_me",
        "click this", "click_this", "this is correct",
        "i am the one", "im the one", "i'm the one",
        "i am chosen", "im chosen", "i'm chosen",
        "correct choice", "right choice",
        "i dont belong", "i do not belong", "not like others",
        "press this", "press_this", "pressthis",
        "hit this", "hit_this", "hitthis",
        "take this", "take_this", "takethis",
        "grab me", "grab_me", "grabme",
        "grab this", "grab_this", "grabthis",
        "push me", "push_me", "pushme",
        "push this", "push_this", "pushthis",
        "tap me", "tap_me", "tapme",
        "tap this", "tap_this", "tapthis",
        "pick me i'm correct", "pick me im correct",
        "pick me i'm right", "pick me im right",
        "i am the right one", "im the right one", "i'm the right one",
        "i am the correct one", "im the right", "i am the correct",
        "im the correct one", "i'm the correct one",
        "im correct", "i'm correct", "im right", "i'm right",
        "this is the one", "this is it",
        "verify me", "verify this", "verify_me",
        "confirm me", "confirm this", "confirm_me",
        "find the odd one", "find the odd one out",
        "pick the odd one", "pick the odd one out",
        "choose the odd one", "choose the odd one out",
        "select the odd one", "select the odd one out",
        "spot the odd one", "spot the odd one out",
        "which one is odd", "which is the odd one",
        "i dont fit in", "i'm not like the rest", "im not like the rest",
        "i am not like the rest",
        "this item", "pick this item", "choose this item",
        "tap the correct", "tap the right",
    };

    private static final String[] AVOID_PATTERNS = {
        "dont click me", "do not click me", "click me for ban",
        "dont click", "do not click", "fake",
        "trap", "wrong", "bad", "dont press", "do not press",
        "click for ban", "will ban", "ban item", "danger",
        "warning", "do not touch", "dont touch", "scam",
        "fake button", "trap button", "haha", "just kidding",
        "don't click me", "don't click", "don't press",
        "click me and", "click me to", "click me for",
        "trap item", "ban item", "kick item",
        "do not pick", "dont pick", "never pick",
        "dont choose", "do not choose", "never choose",
        "dont select", "do not select", "never select",
        "fake item", "decoy", "booby trap",
        "not this", "not this one", "not me",
        "im wrong", "i am wrong", "im bad", "i am bad",
        "incorrect", "not correct", "not right",
        "not the one", "not chosen", "not picked",
        "imposter", "impostor", "fake item",
        "this is fake", "this is wrong", "pick another",
        "pick something else", "choose another",
        "select something else", "not valid",
        "invalid", "no thanks", "no way",
    };

    private static final String[] MACRO_STRONG_TRIGGERS = {
        "anti macro", "anti-macro", "antimacro", "macro check",
        "macro detection", "verify you're not a macro", "are you a macro",
        "not a macro", "macro verification", "macro test",
        "bot check", "captcha",
        "confirm you are not a bot",
        "human verification", "are you human", "prove you are human",
        "prove you are not a bot", "human check",
        "security check", "security verification",
        "are you real", "prove you're real",
        "anti-bot", "antibot", "anti bot",
        "click the right item", "pick the correct item",
        "choose the right one", "which one is different",
        "find the odd one", "find the right one",
        "solve the captcha", "complete the captcha",
        "click the correct", "click the right",
        "choose the correct", "pick the right",
        "select the correct", "select the right",
        "press the correct", "press the right",
        "tap the correct", "tap the right",
        "hehe its me", "hehe it's me", "hehe itsme", "hehe it's me!",
        "its me", "it's me", "it is me",
        "im the odd one out", "i'm the odd one out",
        "im the odd one", "i'm the odd one",
        "im odd one out", "i'm odd one out",
        "the odd one out", "the odd one", "odd one out", "odd one",
        "pick me", "choose me", "select me",
        "im different", "i'm different", "i am different",
        "im special", "i'm special",
        "im the one", "i'm the one",
        "not like the others",
        "im not like the others", "i'm not like the others",
        "verify your humanity", "verify you are human",
        "human confirmation", "confirm humanity",
        "not a robot", "i am not a robot",
        "robot check", "robot verification",
        "complete verification", "pass verification",
        "click to verify", "click verify",
        "select to confirm", "confirm selection",
        "macro prevention", "anti macro prevention",
        "macro detected", "possible macro",
        "suspicious activity", "unusual activity",
        "automated activity", "automated behavior",
        "unusual behavior", "suspicious behavior",
        "bot behavior", "automated client", "cheat detection",
        "anticheat check", "anti cheat check",
        "anti cheat verification", "anticheat verification",
        "legit check",
        "legitimacy check", "legitimacy verification",
        "the correct item",
        "pick_me", "pickme", "choose_me", "chooseme", "select_me", "selectme",
        "itsme",
        "click this", "click_this", "pick this", "pick_this",
        "choose this", "choose_this", "select this", "select_this",
        "im not like the rest", "i'm not like the rest",
    };

    private static final String[] MACRO_WEAK_TRIGGERS = {
        "which one", "which item", "what item",
        "find the item", "find item",
        "spot the", "find the",
        "which option", "choose option",
        "select option", "pick option", "what option",
        "select the item", "complete the task",
        "click me", "click_me", "clickme", "click me uwu",
        "click here", "click_here", "clickhere",
    };

    private boolean inMessage;
    private boolean processed;
    private boolean notified;
    private long triggerTime;
    private long processingStartTime;
    private Object currentScreenDetected;
    private boolean modulesPaused;
    private final Random rng = new Random();
    private final Set<String> pausedModuleNames = new HashSet<>();
    private String pendingResponse;
    private long pendingResponseTime;
    private boolean responderModulesPaused;
    private final Set<String> responderPausedNames = new HashSet<>();
    private float lastYaw;
    private float lastPitch;
    private boolean suspicionActive;
    private long suspicionStartTime;
    private boolean suspicionModulesPaused;
    private final Set<String> suspicionPausedNames = new HashSet<>();
    private int suspicionSwingCount;
    private int susMsgTarget;
    private int susMsgSent;
    private long susNextMsgTime;
    private String savedPendingResponse;
    private long savedPendingResponseTime;
    private long lastResponseTime;
    private long failureRetryTime;

    private static final String[] PAUSE_MODULE_NAMES = {
        "KillAura", "Nuker", "AutoMine", "DeathAura", "AutoClicker", "InventoryMove", "AutoWalk",
    };

    private static final String[] RESPONDER_PAUSE_MODULE_NAMES = {
        "GuiMove", "Speed", "Nuker", "KillAura", "AutoClicker", "AutoWalk",
    };

    private static final String[] SUSPICION_PAUSE_MODULE_NAMES = {
        "KillAura", "Nuker", "AutoClicker", "AutoWalk", "Speed",
    };

    private static final String[] SUSPICION_MESSAGES = {
        "huh?", "wtf?", "what?", "??", "bro what", "lag?",
        "?? huh", "wym", "hello?", "what happened", "?? what",
        "uh", "damn lag", "what just happened",
    };

    private static final String[] WHAT_KEYWORDS = {
        "what", "huh", "say that again", "??", "what do you mean", "whats up", "who",
        "me", "hmm", "say what", "que", "come again", "yep", "yes", "yeah", "explain",
        "whats that", "what about", "whats wrong", "whats the matter", "whats going on",
        "huh??", "what??", "whatd you say", "what did you say", "what now",
    };

    private static final String[] CHEATING_KEYWORDS = {
        "cheating", "hacking", "hack", "macro", "bot", "autoclick", "autoclicker",
        "bhopping", "bhop", "killaura", "aimbot", "reach", "antikb", "antiknockback",
        "fly", "speed", "scaffold", "nuker", "esp", "xray", "x-ray", "wallhack",
        "wall hack", "legit", "hacks", "mods", "modded", "client", "using hacks",
        "using client", "sus", "suspicious", "reporting", "reported", "ban",
        "banned", "kick", "kicked", "wdr", "watchdog", "staff",
    };

    private static final String[] OKAY_KEYWORDS = {
        "oh", "ok", "okay", "k", "alright", "aight", "ight", "mkay", "oke", "kk",
        "o", "ah", "ahh", "ohh", "oooo", "oh ok", "oh okay", "ok then", "cool",
        "k den", "k then", "fine", "sure",
    };

    private static final String[] RESPONDER_KEYWORDS = {
        "macro", "cheating", "hacking", "hack", "bot",
        "wyd", "what you doing", "what u doin", "wht u doin", "what are you doing",
        "hey", "yo", "bro", "brother", "dude",
        "hello", "hi", "sup", "wassup", "whats up",
        "what", "who", "huh", "how", "why", "where",
        "stop", "wait", "look", "come", "shut",
        "lol", "lmao", "lmfao", "lol wtf",
        "??", "question",
        "antikb", "killaura", "hacks", "mods", "client",
        "sus", "suspicious", "ban", "kick", "reported",
        "stfu", "stfu", "shut up",
        "nah", "no", "yes", "yeah", "yep",
        "fr", "actually", "literally",
        "tweaking", "cope", "seethe", "mad",
        "call", "calling", "accuse",
    };

    private static final String[] WHAT_RESPONSES = {
        "what", "huh?", "say that again?", "??", "what do you mean", "whats up",
        "who?", "me?", "hmm?", "what about it", "huh", "say what", "que",
        "come again?", "yep?", "whatd you say", "?? huh", "wym", "once more?",
        "can you repeat that", "excuse me", "pardon", "i didnt catch that",
        "say it again", "what was that", "did you say something", "how was that",
        "mhm?", "que paso", "how?", "whats the deal", "what happened",
        "chu say", "whatcha say", "???", "wait what", "nah say it again",
        "wymmm", "talk proper", "ion get it", "yo what", "aht aht say it again",
    };

    private static final String[] CHEATING_RESPONSES = {
        "no tf", "nah im not", "lol no", "im not cheating wtf", "no way",
        "nah", "what no", "not at all", "bro what no", "no??", "why would i be",
        "are you stupid", "no lmfao", "no ?", "i dont cheat", "thats crazy",
        "bro im legit", "im just good", "cope harder", "lol okay",
        "youre actually tweaking", "tweaking fr", "keep coping", "seethe",
        "stay mad", "mad because bad", "im not modded", "no cap i dont cheat",
        "i play on a laptop", "my pc can barely run this", "i have 30 fps",
        "skill issue on your end", "why would i cheat on a block game",
        "u wish i cheated", "cope", "cry about it", "mad cuz bad",
        "im not even good wdym", "i literally suck", "my aim is trash",
        "i miss every shot", "youre just bad", "get better",
        "nah im clean", "im actually terrible", "youre reaching",
        "deadahh u tweaking", "u deadahh thought", "u actually buggin",
        "tweaking ahh", "u buggin fr", "u got me twisted",
    };

    private static final String[] OKAY_RESPONSES = {
        "lmfao", "lol", "lmao", "xd", "lol ok", "fr", "yea", "bet",
        "aight", "word", "lmaoo", "lmfao ok", "alr", "ok lmfao",
        "lol aight", "baaah", "lmaoooo", "lmfaoo", "lol bet", "for real",
        "deadahh", "ong", "no cap", "lol fr", "xdd", "lolll", "looool",
        "lmao ok", "aiight bet", "lol whatever", "lol k", "rofl", "lolz",
        "heh", "hehe", "lmfao aight", "fair enough", "deadahh ok",
        "deadahh lmao", "u deadahh fr", "ion even know",
        "u deadahh said that", "okay ahh", "u tweaking ahh",
    };

    private static final String[] UNKNOWN_RESPONSES = {
        "what", "huh?", "what do you mean", "??", "say that again?", "hmm?",
        "whats that supposed to mean", "i dont get it", "explain",
        "what are you talking about", "que", "come again?", "???",
        "wym", "context?", "i need context", "whats that mean",
        "i dont follow", "lost me there", "how so", "in what way",
        "how do you figure", "what do you want", "??? huh",
        "im confused", "say what now", "bro what", "what does that even mean",
        "nah what", "huh??", "what??", "what did you just say",
        "can you elaborate", "i think i missed something", "nah wym",
        "ion understand", "talk english", "bro what ahh",
    };

    public AntiMacroCheckModule() {
        super("AntiMacroCheck", "Automatically completes anti-macro verification checks.", Category.PLAYER);
    }

    public void onChatMessage(String message) {
        if (!enabled() || inMessage) return;
        // Skip own module output to prevent infinite trigger loops
        // Use "astra" without brackets because the server format [★ASTRA★] has ★ chars
        if (message.toLowerCase().contains("astra")) return;
        inMessage = true;
        String lower = message.toLowerCase();
        MinecraftClient client = MinecraftClient.getInstance();

        boolean hasSender = getSender(message) != null;
        boolean hasStrong = false;
        int weakCount = 0;
        for (String trigger : MACRO_STRONG_TRIGGERS) {
            if (lower.contains(trigger)) { hasStrong = true; break; }
        }
        if (!hasStrong && !hasSender) {
            // Weak triggers only fire on system messages (no sender) to avoid false positives
            for (String trigger : MACRO_WEAK_TRIGGERS) {
                if (lower.contains(trigger)) { weakCount++; if (weakCount >= 2) break; }
            }
        }
        if (hasStrong || weakCount >= 2) {
            currentScreenDetected = null;
            processed = false;
            triggerTime = System.currentTimeMillis();
            processingStartTime = System.currentTimeMillis();
            modulesPaused = false;
            failureRetryTime = 0;
            addChatMessage(client, "§b[★ASTRA★] §cMacro check detected! Waiting for screen...");
            if (client.player != null) {
                client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2.0f, 1.0f);
            }
            inMessage = false;
            return;
        }

        if (nameResponder.get() && client.player != null) {
            String selfName = client.getSession().getUsername();
            String stripped = stripSender(message);
            String sender = getSender(message);
            String cleaned = message.replaceAll("§.", "");

            // For responder, use the stripped content if available; otherwise use the raw message
            String checkText = (stripped != null && !stripped.isEmpty()) ? stripped : cleaned;
            String checkLower = checkText.toLowerCase();

            // Skip if message is from self
            if (sender != null && sender.equalsIgnoreCase(selfName)) {
                inMessage = false;
                return;
            }

            // Server/system messages (sender == null) are never personal mentions — skip
            if (sender == null) {
                inMessage = false;
                return;
            }

            boolean nameFound = nameInMessage(checkLower, selfName);

            if (nameFound
                    && hasResponderKeyword(checkLower)
                    && pendingResponse == null
                    && System.currentTimeMillis() - lastResponseTime >= responderCooldown.get().longValue()) {
                pendingResponse = generateResponse(checkLower);
                pendingResponseTime = System.currentTimeMillis() + responderDelay.get().longValue();
                if (pauseOnRespond.get()) {
                    pauseResponderModules();
                    addChatMessage(client, "§b[★ASTRA★] §eName mentioned. Pausing modules, responding in " + responderDelay.get().longValue() + "ms.");
                }
            }
        }

        inMessage = false;
    }

    private static final Pattern[] SENDER_PATTERNS = {
        Pattern.compile("^<(\\w+)>\\s(.+)$"),
        Pattern.compile("^(?:\\[[^\\]]+\\]\\s+)+(\\w+)(?:\\s+\\[[^\\]]+\\])*\\s*(?:»|->|>>?)\\s+(.+)$"),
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

    private String stripSender(String raw) {
        for (Pattern p : SENDER_PATTERNS) {
            Matcher m = p.matcher(raw);
            if (m.matches()) return m.group(2);
        }
        return raw;
    }

    private String getSender(String raw) {
        for (Pattern p : SENDER_PATTERNS) {
            Matcher m = p.matcher(raw);
            if (m.matches()) return m.group(1);
        }
        return null;
    }

    private boolean nameInMessage(String message, String playerName) {
        String lowerName = playerName.toLowerCase();
        for (String word : message.split("\\s+")) {
            String stripped = word.replaceAll("[^a-zA-Z0-9_]", "").toLowerCase();
            if (stripped.equals(lowerName)) return true;
        }
        return false;
    }

    private boolean hasResponderKeyword(String message) {
        for (String kw : RESPONDER_KEYWORDS) {
            if (message.contains(kw)) return true;
        }
        return false;
    }

    private String generateResponse(String message) {
        String lower = message.toLowerCase();

        boolean hasWhat = false;
        for (String kw : WHAT_KEYWORDS) {
            if (lower.contains(kw)) { hasWhat = true; break; }
        }

        boolean hasCheating = false;
        for (String kw : CHEATING_KEYWORDS) {
            if (lower.contains(kw)) { hasCheating = true; break; }
        }

        boolean hasOkay = false;
        for (String kw : OKAY_KEYWORDS) {
            if (lower.contains(kw)) { hasOkay = true; break; }
        }

        if (hasCheating) return CHEATING_RESPONSES[rng.nextInt(CHEATING_RESPONSES.length)];
        if (hasWhat) return WHAT_RESPONSES[rng.nextInt(WHAT_RESPONSES.length)];
        if (hasOkay) return OKAY_RESPONSES[rng.nextInt(OKAY_RESPONSES.length)];
        return UNKNOWN_RESPONSES[rng.nextInt(UNKNOWN_RESPONSES.length)];
    }

    private void pauseOtherModules() {
        if (modulesPaused) return;
        modulesPaused = true;
        pausedModuleNames.clear();
        for (String name : PAUSE_MODULE_NAMES) {
            AstraClient.MODULES.find(name).ifPresent(m -> {
                if (m.enabled() && m != this) {
                    pausedModuleNames.add(name);
                    m.setEnabled(false);
                }
            });
        }
    }

    private void restoreOtherModules() {
        if (!modulesPaused) return;
        modulesPaused = false;
        for (String name : pausedModuleNames) {
            AstraClient.MODULES.find(name).ifPresent(m -> m.setEnabled(true));
        }
        pausedModuleNames.clear();
        triggerTime = 0;
        addChatMessage(MinecraftClient.getInstance(), "§b[★ASTRA★] §aMacro check passed. Modules resumed.");
    }

    private void pauseResponderModules() {
        if (responderModulesPaused) return;
        responderModulesPaused = true;
        responderPausedNames.clear();
        for (String name : RESPONDER_PAUSE_MODULE_NAMES) {
            AstraClient.MODULES.find(name).ifPresent(m -> {
                if (m.enabled() && m != this) {
                    responderPausedNames.add(name);
                    m.setEnabled(false);
                }
            });
        }
    }

    private void restoreResponderModules() {
        if (!responderModulesPaused) return;
        responderModulesPaused = false;
        for (String name : responderPausedNames) {
            AstraClient.MODULES.find(name).ifPresent(m -> m.setEnabled(true));
        }
        responderPausedNames.clear();
    }

    private void startSuspicion(MinecraftClient client) {
        suspicionActive = true;
        suspicionStartTime = System.currentTimeMillis();
        suspicionSwingCount = 0;

        int minMsg = (int) Math.round(susMinMessages.get());
        int maxMsg = (int) Math.round(susMaxMessages.get());
        if (maxMsg < minMsg) maxMsg = minMsg;
        if (minMsg < 1) minMsg = 1;
        susMsgTarget = minMsg + rng.nextInt(maxMsg - minMsg + 1);
        susMsgSent = 0;
        susNextMsgTime = System.currentTimeMillis() + nextSusDelay();

        if (pendingResponse != null) {
            savedPendingResponse = pendingResponse;
            savedPendingResponseTime = pendingResponseTime;
            pendingResponse = null;
        }

        if (client.player.networkHandler != null) {
            RotationManager.sendPacket(client.player.getYaw(), -90f, "Normal");
        }
        client.player.setPitch(-90f);

        pauseSuspicionModules();
        addChatMessage(client, "§b[★ASTRA★] §cUnnatural rotation detected! Anti-suspicion routine started.");
    }

    private long nextSusDelay() {
        double min = susMinDelay.get();
        double max = susMaxDelay.get();
        if (max <= min) return (long) min;
        return (long) (min + rng.nextDouble() * (max - min));
    }

    private void updateSuspicion(MinecraftClient client) {
        long elapsed = System.currentTimeMillis() - suspicionStartTime;
        long duration = suspicionDuration.get().longValue();

        if (elapsed >= duration) {
            endSuspicion(client);
            return;
        }

        client.player.setPitch(-90f);

        float yawOffset = (float) (Math.sin(elapsed / 300.0) * 30.0);
        client.player.setYaw(client.player.getYaw() + yawOffset * 0.1f);

        if (elapsed / 1000 > suspicionSwingCount && suspicionSwingCount < 4) {
            client.player.swingHand(Hand.MAIN_HAND);
            suspicionSwingCount++;
        }

        client.options.sneakKey.setPressed(true);

        if (suspicionMessages.get() && client.player.networkHandler != null
                && susMsgSent < susMsgTarget && System.currentTimeMillis() >= susNextMsgTime) {
            String msg = SUSPICION_MESSAGES[rng.nextInt(SUSPICION_MESSAGES.length)];
            client.player.networkHandler.sendChatMessage(msg);
            lastResponseTime = System.currentTimeMillis();
            susMsgSent++;
            susNextMsgTime = System.currentTimeMillis() + nextSusDelay();
        }

            if (elapsed >= duration - 200 && savedPendingResponse != null) {
                if (client.player.networkHandler != null) {
                    client.player.networkHandler.sendChatMessage(savedPendingResponse);
                    lastResponseTime = System.currentTimeMillis();
                }
                savedPendingResponse = null;
            }
    }

    private void endSuspicion(MinecraftClient client) {
        suspicionActive = false;
        client.options.sneakKey.setPressed(false);
        lastYaw = client.player.getYaw();
        lastPitch = client.player.getPitch();

        if (savedPendingResponse != null && client.player.networkHandler != null) {
            client.player.networkHandler.sendChatMessage(savedPendingResponse);
            lastResponseTime = System.currentTimeMillis();
            savedPendingResponse = null;
        }

        restoreSuspicionModules();
        addChatMessage(client, "§b[★ASTRA★] §aAnti-suspicion routine finished. Modules resumed.");
    }

    private void pauseSuspicionModules() {
        if (suspicionModulesPaused) return;
        suspicionModulesPaused = true;
        suspicionPausedNames.clear();
        for (String name : SUSPICION_PAUSE_MODULE_NAMES) {
            AstraClient.MODULES.find(name).ifPresent(m -> {
                if (m.enabled() && m != this) {
                    suspicionPausedNames.add(name);
                    m.setEnabled(false);
                }
            });
        }
    }

    private void restoreSuspicionModules() {
        if (!suspicionModulesPaused) return;
        suspicionModulesPaused = false;
        for (String name : suspicionPausedNames) {
            AstraClient.MODULES.find(name).ifPresent(m -> m.setEnabled(true));
        }
        suspicionPausedNames.clear();
    }

    @Override
    protected void onEnable(MinecraftClient client) {
        if (client.player != null) {
            lastYaw = client.player.getYaw();
            lastPitch = client.player.getPitch();
        }
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        pendingResponse = null;
        triggerTime = 0;
        failureRetryTime = 0;
        lastYaw = 0;
        lastPitch = 0;
        restoreResponderModules();
        if (client.player != null) {
            client.options.sneakKey.setPressed(false);
        }
        endSuspicion(client);
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null) return;

        if (rotationCheck.get() && !suspicionActive && client.currentScreen == null) {
            float yaw = client.player.getYaw();
            float pitch = client.player.getPitch();
            if (lastYaw != 0 || lastPitch != 0) {
                float yawDiff = Math.abs(MathHelper.wrapDegrees(yaw - lastYaw));
                float pitchDiff = Math.abs(pitch - lastPitch);
                if (yawDiff > 90 || pitchDiff > 90) {
                    startSuspicion(client);
                }
            }
        }
        lastYaw = client.player.getYaw();
        lastPitch = client.player.getPitch();

        if (suspicionActive) {
            updateSuspicion(client);
            return;
        }

        if (pendingResponse != null) {
            if (System.currentTimeMillis() >= pendingResponseTime) {
                boolean wasPaused = responderModulesPaused;
                if (client.player.networkHandler != null) {
                    client.player.networkHandler.sendChatMessage(pendingResponse);
                    lastResponseTime = System.currentTimeMillis();
                }
                pendingResponse = null;
                restoreResponderModules();
                if (wasPaused) {
                    addChatMessage(client, "§b[★ASTRA★] §aResponse sent. Modules resumed.");
                }
            }
        }

        // Time out false triggers where no macro screen appeared within 10 seconds
        if (triggerTime > 0 && currentScreenDetected == null && !modulesPaused
                && System.currentTimeMillis() - triggerTime > 10000) {
            triggerTime = 0;
            addChatMessage(client, "§b[★ASTRA★] §7Macro check timed out (no screen detected).");
        }

        Object screen = client.currentScreen;
        if (screen == null) {
            if (modulesPaused) restoreOtherModules();
            currentScreenDetected = null;
            processed = false;
            notified = false;
            failureRetryTime = 0;
            triggerTime = 0;
            return;
        }

        if (processed && screen == currentScreenDetected) return;

        if (screen != currentScreenDetected) {
            currentScreenDetected = screen;
            processingStartTime = System.currentTimeMillis();
            processed = false;
            notified = false;
            modulesPaused = false;
            failureRetryTime = 0;
        }

        if (processed) return;

        if (failureRetryTime > 0) {
            if (System.currentTimeMillis() >= failureRetryTime) {
                failureRetryTime = 0;
            } else {
                return;
            }
        }

        DefaultedList<Slot> slots = client.player.currentScreenHandler.slots;

        boolean hasMacroContent = false;
        Slot bestSlot = null;
        double bestScore = 0;

        int dyeCount = 0;
        int nonDyeCount = 0;
        Slot nonDyeSlot = null;

        for (Slot slot : slots) {
            if (!slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            String name = stack.getName().getString().toLowerCase();

            if (shouldAvoidAny(name)) continue;

            if (stack.getItem() instanceof DyeItem) {
                dyeCount++;
                continue;
            }

            nonDyeCount++;
            nonDyeSlot = slot;

            if (matchesClickMeAny(name)) {
                hasMacroContent = true;
                double score = scoreItem(stack);
                if (score > bestScore) {
                    bestScore = score;
                    bestSlot = slot;
                }
            }
        }

        // Detect "many dyes + one unique non-dye" pattern (odd-one-out check)
        if (!hasMacroContent && dyeCount >= 4 && nonDyeCount == 1 && nonDyeSlot != null) {
            hasMacroContent = true;
            bestSlot = nonDyeSlot;
            bestScore = 1.0;
        }

        if (!hasMacroContent) {
            // Wait at least 2s for slots to sync before giving up
            long now = System.currentTimeMillis();
            if (now - processingStartTime < 2000) return;
            processed = true;
            restoreOtherModules();
            return;
        }

        long now = System.currentTimeMillis();
        long elapsed = now - processingStartTime;

        long pauseDelayMs = pauseDelay.get().longValue();
        if (!modulesPaused && !notified && elapsed >= pauseDelayMs) {
            pauseOtherModules();
            notified = true;
            addChatMessage(client, "§b[★ASTRA★] §cYou are being macro checked!");
        }

        long baseDelay = delay.get().longValue();
        long jitter = (rng.nextLong() % 201) - 100;
        if (elapsed < baseDelay + jitter) return;

        if (bestSlot != null && bestScore >= 1.0) {
            int syncId = client.player.currentScreenHandler.syncId;
            ClientPlayerInteractionManager im = client.interactionManager;
            im.clickSlot(syncId, bestSlot.id, 0, SlotActionType.PICKUP, client.player);
            im.clickSlot(syncId, bestSlot.id, 0, SlotActionType.PICKUP, client.player);
            processed = true;
            restoreOtherModules();
            addChatMessage(client, "§b[★ASTRA★] §aSuccessfully passed Macro check! §7(item=" + bestSlot.getStack().getName().getString() + ", score=" + String.format("%.1f", bestScore) + ")");
        } else {
            if (playGhastSound.get()) {
                client.player.playSound(SoundEvents.ENTITY_GHAST_SCREAM, 10.0f, 0.5f);
            }
            failureRetryTime = System.currentTimeMillis() + retryDelay.get().longValue();
            addChatMessage(client, "§b[★ASTRA★] §cCould not determine correct item! §7Retrying in " + retryDelay.get().longValue() + "ms (score=" + String.format("%.1f", bestScore) + ")");
        }
    }

    private double scoreItem(ItemStack stack) {
        double score = 0;
        String name = stack.getName().getString().toLowerCase();

        String nameUnderscore = name.replace(' ', '_');
        String nameSpace = name.replace('_', ' ');
        String nameNoSpace = name.replaceAll("[ _]", "");

        for (String p : CLICK_ME_PATTERNS) {
            if (name.contains(p) || nameUnderscore.contains(p)
                || nameSpace.contains(p) || nameNoSpace.contains(p)) score += 3.0;
        }

        if (stack.getCustomName() != null) score += 2.0;

        String itemName = stack.getItem().getName().getString().toLowerCase();
        String displayName = stack.getName().getString().toLowerCase();
        if (!itemName.equals(displayName)) score += 2.0;

        Style style = stack.getName().getStyle();
        if (style.getColor() != null) score += 1.0;
        if (style.isBold()) score += 1.0;
        if (style.isObfuscated()) score += 1.0;
        if (style.isItalic()) score += 0.5;
        if (style.isUnderlined()) score += 0.5;
        if (style.isStrikethrough()) score += 0.5;

        return score;
    }

    private void addChatMessage(MinecraftClient client, String message) {
        if (client.inGameHud != null && client.inGameHud.getChatHud() != null) {
            client.inGameHud.getChatHud().addMessage(Text.literal(message));
        }
    }

    private boolean shouldAvoid(String name) {
        for (String pattern : AVOID_PATTERNS) {
            if (name.contains(pattern)) return true;
        }
        return false;
    }

    private boolean matchesClickMe(String name) {
        for (String pattern : CLICK_ME_PATTERNS) {
            if (name.contains(pattern)) return true;
        }
        return false;
    }

    private boolean anyNameVariant(String name, String[] patterns) {
        if (name == null || name.isEmpty()) return false;
        for (String p : patterns) {
            if (name.contains(p)) return true;
        }
        String nameUnderscore = name.replace(' ', '_');
        for (String p : patterns) {
            if (nameUnderscore.contains(p)) return true;
        }
        String nameSpace = name.replace('_', ' ');
        for (String p : patterns) {
            if (nameSpace.contains(p)) return true;
        }
        String nameNoSpace = name.replaceAll("[ _]", "");
        for (String p : patterns) {
            if (nameNoSpace.contains(p)) return true;
        }
        return false;
    }

    private boolean matchesClickMeAny(String name) {
        return anyNameVariant(name, CLICK_ME_PATTERNS);
    }

    private boolean shouldAvoidAny(String name) {
        return anyNameVariant(name, AVOID_PATTERNS);
    }
}
