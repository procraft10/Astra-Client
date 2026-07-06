package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

public final class BetterChatModule extends Module {
    private static BetterChatModule instance;

    // ══════════════════════════════════════════════════════════════
    //  ANTI SLANG — internal fields (not shown in UI — use AntiSlangModule)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting antiSlangEnabled = new BoolSetting("Enabled", false, "Replace slang with proper English in outgoing chat");
    private final BoolSetting slangMode = new BoolSetting("Slang/Short Spelling", true, "Replace slang and abbreviations with proper English");
    private final BoolSetting typoFix = new BoolSetting("Typo Fix", true, "Fix common spelling mistakes (like Grammarly)");
    private final BoolSetting protectUsernames = new BoolSetting("Protect Usernames", true, "Don't replace text matching player names on the current server");
    private final BoolSetting grammar = new BoolSetting("Grammar", true, "Fix basic grammar (capitalization, punctuation, spelling)");
    private final BoolSetting properNames = new BoolSetting("Capitalize Real Names", true, "Capitalize proper names like God, Jesus, Allah");
    private final BoolSetting formatNumbers = new BoolSetting("Format Numbers", true, "Add commas to large numbers (e.g. 1000 to 1,000)");

    // ══════════════════════════════════════════════════════════════
    //  CENSOR — internal field (not shown in UI — use AutoCensorModule)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting censorEnabled = new BoolSetting("Enabled", true, "Censor curse words in outgoing chat");

    // ══════════════════════════════════════════════════════════════
    //  STACKING — settings (tab)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting stackingEnabled = setting("Stacking", new BoolSetting("Enabled", true, "Stack consecutive identical chat messages"));

    // ══════════════════════════════════════════════════════════════
    //  COMMANDS — settings (tab)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting commandsEnabled = setting("Commands", new BoolSetting("Enabled", true, "Enable chat commands (!tps, !ping, !8ball, !slug)"));

    // ══════════════════════════════════════════════════════════════
    //  COPY MESSAGES — settings (tab)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting copyMessages = setting("Copy Messages", new BoolSetting("Enabled", false, "Right-click chat messages to copy them to clipboard"));

    // ══════════════════════════════════════════════════════════════
    //  SPAM BYPASS — settings (tab)
    // ══════════════════════════════════════════════════════════════
    private final BoolSetting spamBypassEnabled = setting("Spam Bypass", new BoolSetting("Enabled", false, "Bypass spam filters by appending random chars to duplicate messages"));
    private final IntSetting spamTimeout = setting("Spam Bypass", new IntSetting("Timeout (s)", 30, 10, 120, 10, "Timeout in seconds for duplicate message detection"));
    private final IntSetting spamCharLength = setting("Spam Bypass", new IntSetting("Random Chars", 4, 3, 6, 1, "Number of random alphanumeric characters to append"));

    // ══════════════════════════════════════════════════════════════
    //  Stacking state
    // ══════════════════════════════════════════════════════════════
    private String lastStackedMessage;
    private int stackCount;
    private long lastStackTime;

    // ══════════════════════════════════════════════════════════════
    //  Spam Bypass state
    // ══════════════════════════════════════════════════════════════
    private String lastSentMessageContent;
    private long lastSentMessageTime;
    private static final String ALPHANUMERIC = "abcdefghijklmnopqrstuvwxyz0123456789";

    // ══════════════════════════════════════════════════════════════
    //  TPS tracking
    // ══════════════════════════════════════════════════════════════
    private static double currentServerTps = 20.0;

    // ══════════════════════════════════════════════════════════════
    //  EXTRACT PATTERNS (Chat Games)
    // ══════════════════════════════════════════════════════════════
    private static final Pattern[] EXTRACT_PATTERNS = {
        Pattern.compile("(?isu)(?:chat\\s+games|chatgames)[\\s\\S]{0,200}?(?:type|enter|say|write|repeat|copy)\\s+(?:the\\s+)?(?:phrase|word|following|below|this)[\\s:]*[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:\\s|[.,!?;:)]|$)"),
        Pattern.compile("(?iu)(?:quick!?\\s+)?(?:type|say|enter|write|repeat|copy)\\s+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?\\s+(?:to\\s+)?(?:get|receive|earn|win|within|in\\s+\\d)"),
        Pattern.compile("(?isu)(?:chat\\s+games|chatgames)?[\\s\\S]{0,200}?(?:unscramble|anagram|jumble|rearrange|reorder|scramble|mix\\s*up|shuffle)\\s+(?:the\\s+)?(?:word|phrase|letters?)[\\s:]*[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:\\s|[.,!?;:)]|$)"),
        Pattern.compile("(?iu)(?:solve|calculate|evaluate|compute|what\\s+is)\\s*[:\\s]+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(\\d+(?:\\.\\d+)?\\s*(?:[+\\-*/x^]|plus|minus|times|divided\\s+by|multiplied\\s+by|mod|exponent)\\s*\\d+(?:\\s*(?:[+\\-*/x^]|plus|minus|times|divided\\s+by|mod|exponent)\\s*\\d+)*)\\s*=\\s*\\?"),
        Pattern.compile("[\\u226B]\\s*(\\S+)"),
        Pattern.compile("(?isu)chat\\s*games[\\s\\S]*?[\\n\\r]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:[\\n\\r]|$)"),
        Pattern.compile("(?iu)(?:type|enter|say|write|repeat|copy)\\s+(?:the\\s+)?(?:word|phrase|following)[\\s:]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(?:please|must)\\s+type[\\s:]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(?:you\\s+have|time\\s+limit|seconds?\\s+to)\\s+(?:\\d+\\s+)?(?:seconds?|secs?)\\s+to\\s+(?:solve|answer|type|enter|complete)\\s*[:\\s]+[\"'`]?([^\"'`\\n]{1,100})"),
        Pattern.compile("(?iu)(?:the\\s+word\\s+is|answer\\s*[:=]|solution\\s*[:=]|type\\s+this)[\\s:]+[\"'`]?([^\"'`\\n]{1,50})"),
        Pattern.compile("(?iu)(?:complete|fill|enter)\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(\\S+?)\\s*={2,3}\\s*\\?"),
        Pattern.compile("(?iu)what\\s+is\\s+([^?]+)\\?"),
        Pattern.compile("[>]{2,3}\\s+(\\S+)"),
        Pattern.compile("(?iu)unscramble\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)rearrange\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)[A-D]\\)\\s*(\\S+?)(?:\\s+[B-D]\\)|$)"),
        Pattern.compile("(?iu)solve\\s+for\\s+\\w+\\s*[:\\s]+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)calculate\\s+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(\\d+\\s*[+\\-*/]\\s*\\d+(?:\\s*[+\\-*/]\\s*\\d+)*)\\s*=\\s*\\?"),
        Pattern.compile("(?iu)(?:your\\s+word|the\\s+phrase)\\s*[:=]\\s*[\"'`]?([^\"'`\\n]{1,50})"),
        Pattern.compile("(?iu)(?:rizzmines?|rizzminer?)[\\s\\S]*?[\"'`]?(\\S+?)[\"'`]?(?:\\s|$)"),
        Pattern.compile("(?iu)in\\s+\\d+\\s+seconds?\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)quick!?\\s+(?:type|enter|say)\\s+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)type\\s+the\\s+following\\s*[:\\s]+[\"'`]?([^\"'`\\n]{1,50})"),
        Pattern.compile("(?iu)(?:write|say)\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        Pattern.compile("(?iu)(?:(?:type|say|enter|write|repeat|copy|word|phrase|answer|solution)\\s*[:\\s])?[\"'`\\u201C\\u201D\\u201E\\u201F\\u00AB\\u00BB]\\s*(\\S+?)\\s*[\"'`\\u201C\\u201D\\u201E\\u201F\\u00AB\\u00BB]"),
        Pattern.compile("(?iu)unreverse\\s+(?:the\\s+)?(?:word|phrase|text|string|below|following)\\s*[:\\s]*[\"'`\\u201C\\u201D]*\\s*(\\S+?)\\s*[\"'`\\u201C\\u201D]*"),
    };

    // ══════════════════════════════════════════════════════════════
    //  ANAGRAM MAP
    // ══════════════════════════════════════════════════════════════
    private static final Map<String, String> ANAGRAM_MAP = buildAnagramMap();

    private static Map<String, String> buildAnagramMap() {
        Map<String, String> m = new HashMap<>();
        String[] words = {
            "stone", "dirt", "grass", "wood", "plank", "cobblestone",
            "sandstone", "brick", "glass", "wool", "concrete",
            "terracotta", "prismarine", "purpur", "endstone",
            "obsidian", "bedrock", "granite", "diorite", "andesite",
            "calcite", "tuff", "deepslate", "dripstone", "basalt",
            "blackstone", "netherrack", "soulsand", "soulsoil",
            "nylium", "endstone", "ochre", "chert", "flint",
            "coal", "iron", "gold", "copper", "emerald", "lapis",
            "diamond", "redstone", "quartz", "amethyst", "netherite",
            "ancient", "debris", "ingot", "nugget", "block",
            "ore", "raw", "smelt", "blast", "furnace", "kiln",
            "campfire", "torch", "lantern", "soulfire", "candle",
            "jackolantern", "melon", "pumpkin", "cactus", "sugarcane",
            "mushroom", "fungus", "wart", "vines", "lilypad",
            "coral", "kelp", "seagrass", "sponge", "wet",
            "sand", "gravel", "clay", "mud", "podzol", "mycelium",
            "snow", "ice", "frost", "packed", "blueice", "powder",
            "slime", "honey", "comb", "beehive", "nest",
            "bookshelf", "enchanting", "table", "anvil", "grindstone",
            "cartography", "smithing", "fletching", "crafting",
            "barrel", "chest", "trapped", "shulker", "box",
            "ender", "pearl", "eye", "dragon", "egg", "breath",
            "chorus", "flower", "fruit", "popped", "kelp",
            "dried", "lamp", "sea", "pickle",
            "sculk", "shrieker", "sensor", "catalyst", "vein",
            "exposed", "weathered", "oxidized", "waxed",
            "cut", "chiseled", "polished", "smooth", "mossy",
            "cracked", "infested", "petrified", "reinforced",
            "pane", "bars", "fence", "gate",
            "wall", "door", "trapdoor", "pressure", "plate",
            "button", "lever", "tripwire", "hook", "target",
            "observer", "piston", "sticky", "repeater", "comparator",
            "hopper", "dropper", "dispenser", "lectern", "composter",
            "cauldron", "brewing", "stand", "beacon", "conduit",
            "respawn", "lodestone", "scaffold", "ladder",
            "painting", "item", "frame", "glow", "armor", "stand",
            "flower", "pot", "skull", "head", "banner", "pattern",
            "sword", "pickaxe", "axe", "shovel", "hoe", "weapon",
            "helmet", "chestplate", "leggings", "boots", "armor",
            "shield", "bow", "crossbow", "arrow", "trident",
            "fishing", "rod", "carrot", "potato", "beetroot",
            "berries", "apple", "golden", "enchanted", "bread",
            "steak", "chicken", "pork", "mutton", "rabbit",
            "stew", "soup", "suspicious", "pie", "cake", "cookie",
            "potion", "lingering", "splash", "tipped",
            "bottle", "water", "lava", "bucket", "milk", "bowl",
            "stick", "string", "feather", "gunpowder", "leather",
            "paper", "book", "quill", "map", "compass", "clock",
            "shears", "flint", "steel", "brush", "spyglass",
            "totem", "undying", "elytra", "firework", "rocket",
            "saddle", "lead", "name", "tag", "dye", "ink",
            "glowstone", "dust", "blaze", "rod", "powder", "ghast",
            "tear", "magma", "cream", "slimeball",
            "shulker", "shell", "prismarine", "shard", "crystal",
            "nautilus", "heart", "scute", "armadillo",
            "bone", "meal", "spider", "eye", "fermented",
            "rabbit", "foot", "golden", "carrot", "speckled",
            "melon", "sugar", "glistering", "blaze", "nether",
            "wart", "phantom", "membrane", "honey",
            "fermented", "spider", "eye", "suspicious",
            "spider", "skeleton", "zombie", "creeper", "phantom",
            "enderman", "witch", "slime", "magma", "cube",
            "blaze", "ghast", "piglin", "zombified", "hoglins",
            "strider", "warden", "ravager", "vex", "pillager",
            "evoker", "vindicator", "illusioner", "drowned",
            "husk", "stray", "horse",
            "zombie", "villager", "iron", "golem", "snowman",
            "bat", "bee", "cat", "chicken", "cow", "donkey",
            "fox", "frog", "goat", "horse", "llama", "mule",
            "ocelot", "panda", "parrot", "pig", "rabbit", "sheep",
            "turtle", "wolf", "axolotl", "camel", "sniffer",
            "hello", "world", "minecraft", "server", "player",
            "admin", "moderator", "helper", "builder", "partner",
            "vip", "mvp", "rank", "level", "coins", "gems",
            "lobby", "minigame", "bedwars", "skywars", "skyblock",
            "survival", "creative", "adventure", "hardcore",
            "quest", "mission", "challenge", "reward", "achievement",
            "victory", "defeat", "win", "lose", "team", "party",
            "invite", "accept", "decline", "kick", "ban", "mute",
            "warning", "appeal", "report", "hacker", "cheater",
            "fair", "legit", "clean", "fun", "boring", "amazing",
            "building", "redstone", "enchantment", "alchemy",
            "farming", "mining", "fighting", "trading", "exploring",
            "food", "apple", "bread", "steak", "porkchop", "chicken",
            "fish", "salmon", "cod", "pufferfish", "tropical",
            "baked", "potato", "poisonous", "rotten", "flesh",
            "spider", "eye", "golden", "carrot", "enchanted",
            "sweet", "berries", "glow", "berries", "honey", "bottle",
            "cookie", "cake", "pumpkin", "pie", "mushroom", "stew",
            "beetroot", "soup", "rabbit", "stew", "suspicious",
            "water", "bottle", "potion", "splash", "lingering",
            "glass", "bottle",
        };
        for (String w : words) {
            m.put(sorted(w), w);
        }
        return m;
    }

    // ══════════════════════════════════════════════════════════════
    //  Anti Slang static data
    // ══════════════════════════════════════════════════════════════
    private static final Map<String, String> SLANG_REPLACEMENTS = new LinkedHashMap<>();
    private static final Map<String, String> TYPOS = new LinkedHashMap<>();
    private static Pattern SLANG_PATTERN;
    private static Pattern TYPO_PATTERN;
    private static Pattern PROPER_NAME_PATTERN;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(?:^|(?<=\\s|\\b))(?:(\\$|€|£|¥|₩|₹|₽|₪|₫|₱|₿))?(\\d{4,})(?:\\.(\\d+))?(?=(?:\\s|\\b|$|[.,!?;:]))");
    private static final Pattern QUESTION_PATTERN = Pattern.compile(
        "(?i)^\\s*(?:what|who|where|when|why|how|do(?:es)?|did|is|are|was|were|can|could|will|would|shall|should|has|have|had|may|might|am|doesn'?t|isn'?t|aren'?t|won'?t|wouldn'?t|couldn'?t|haven'?t|hasn'?t|hadn'?t|ain'?t)\\b"
    );
    private static final Pattern EXCLAMATION_PATTERN = Pattern.compile(
        "(?i)^\\s*(?:wow|yay|yikes|omg|oh|ooh|aah|ah|geez|dang|damn|shoot|crap|heck|awesome|great|amazing|incredible|no\\s+way|holy|woah|whoa|ouch|ow|eek|bravo|woohoo|rip|oof)\\b"
    );
    private static final Pattern INTRO_PATTERN = Pattern.compile(
        "(?i)^(\\s*)(however|therefore|meanwhile|unfortunately|actually|basically|frankly|honestly|well|so|first(?:ly)?|second(?:ly)?|finally|next|additionally|moreover|furthermore|nevertheless|nonetheless|instead|otherwise|consequently|thus|hence|indeed|certainly|surely|truly|of\\s+course|in\\s+fact|in\\s+general|in\\s+addition|in\\s+particular|after\\s+all|above\\s+all|as\\s+a\\s+result|for\\s+example|for\\s+instance|on\\s+the\\s+other\\s+hand|specifically|namely|importantly|notably|regardless|admittedly|granted|sure|okay|fine|alright|listen|look)\\b(.*)"
    );

    // ══════════════════════════════════════════════════════════════
    //  Censor static data
    // ══════════════════════════════════════════════════════════════
    private static final Map<String, String> CENSOR_REPLACEMENTS = new LinkedHashMap<>();
    private static Pattern CENSOR_PATTERN;

    static {
        // ── Slang replacements ──
        SLANG_REPLACEMENTS.put("no cap", "that is the truth");
        SLANG_REPLACEMENTS.put("wdym", "what do you mean");
        SLANG_REPLACEMENTS.put("wya", "where are you at");
        SLANG_REPLACEMENTS.put("wyd", "what are you doing");
        SLANG_REPLACEMENTS.put("wym", "what do you mean");
        SLANG_REPLACEMENTS.put("tyvm", "thank you very much");
        SLANG_REPLACEMENTS.put("g2g", "got to go");
        SLANG_REPLACEMENTS.put("gtg", "got to go");
        SLANG_REPLACEMENTS.put("ttyl", "talk to you later");
        SLANG_REPLACEMENTS.put("ikr", "I know, right");
        SLANG_REPLACEMENTS.put("idk", "I don't know");
        SLANG_REPLACEMENTS.put("idc", "I don't care");
        SLANG_REPLACEMENTS.put("idek", "I don't even know");
        SLANG_REPLACEMENTS.put("imho", "in my humble opinion");
        SLANG_REPLACEMENTS.put("asap", "as soon as possible");
        SLANG_REPLACEMENTS.put("afk", "away from keyboard");
        SLANG_REPLACEMENTS.put("brb", "be right back");
        SLANG_REPLACEMENTS.put("bbl", "be back later");
        SLANG_REPLACEMENTS.put("btw", "by the way");
        SLANG_REPLACEMENTS.put("omw", "on my way");
        SLANG_REPLACEMENTS.put("irl", "in real life");
        SLANG_REPLACEMENTS.put("fyi", "for your information");
        SLANG_REPLACEMENTS.put("ftw", "for the win");
        SLANG_REPLACEMENTS.put("fwiw", "for what it's worth");
        SLANG_REPLACEMENTS.put("afaik", "as far as I know");
        SLANG_REPLACEMENTS.put("afaict", "as far as I can tell");
        SLANG_REPLACEMENTS.put("ama", "ask me anything");
        SLANG_REPLACEMENTS.put("asl", "age, sex, location");
        SLANG_REPLACEMENTS.put("tbh", "to be honest");
        SLANG_REPLACEMENTS.put("ngl", "not gonna lie");
        SLANG_REPLACEMENTS.put("imo", "in my opinion");
        SLANG_REPLACEMENTS.put("tbf", "to be fair");
        SLANG_REPLACEMENTS.put("til", "today I learned");
        SLANG_REPLACEMENTS.put("tmi", "too much information");
        SLANG_REPLACEMENTS.put("tldr", "too long; didn't read");
        SLANG_REPLACEMENTS.put("icymi", "in case you missed it");
        SLANG_REPLACEMENTS.put("iykyk", "if you know, you know");
        SLANG_REPLACEMENTS.put("jsyk", "just so you know");
        SLANG_REPLACEMENTS.put("hbu", "how about you");
        SLANG_REPLACEMENTS.put("hmu", "hit me up");
        SLANG_REPLACEMENTS.put("lmk", "let me know");
        SLANG_REPLACEMENTS.put("lyk", "let you know");
        SLANG_REPLACEMENTS.put("nvm", "never mind");
        SLANG_REPLACEMENTS.put("np", "no problem");
        SLANG_REPLACEMENTS.put("nw", "no worries");
        SLANG_REPLACEMENTS.put("nty", "no thank you");
        SLANG_REPLACEMENTS.put("nsfw", "not safe for work");
        SLANG_REPLACEMENTS.put("ooc", "out of character");
        SLANG_REPLACEMENTS.put("otp", "one true pairing");
        SLANG_REPLACEMENTS.put("qotd", "question of the day");
        SLANG_REPLACEMENTS.put("tia", "thanks in advance");
        SLANG_REPLACEMENTS.put("tgif", "thank goodness it's Friday");
        SLANG_REPLACEMENTS.put("wth", "what the heck");
        SLANG_REPLACEMENTS.put("wtf", "what the heck");
        SLANG_REPLACEMENTS.put("stfu", "shut up");
        SLANG_REPLACEMENTS.put("gtfo", "get out");
        SLANG_REPLACEMENTS.put("w/e", "whatever");
        SLANG_REPLACEMENTS.put("w/o", "without");
        SLANG_REPLACEMENTS.put("dm", "direct message");
        SLANG_REPLACEMENTS.put("pm", "private message");
        SLANG_REPLACEMENTS.put("psa", "public service announcement");
        SLANG_REPLACEMENTS.put("bae", "loved one");
        SLANG_REPLACEMENTS.put("bf", "boyfriend");
        SLANG_REPLACEMENTS.put("gf", "girlfriend");
        SLANG_REPLACEMENTS.put("bff", "best friend");
        SLANG_REPLACEMENTS.put("ft", "face time");
        SLANG_REPLACEMENTS.put("vc", "voice chat");
        SLANG_REPLACEMENTS.put("dnd", "do not disturb");
        SLANG_REPLACEMENTS.put("cba", "can't be bothered");
        SLANG_REPLACEMENTS.put("hbd", "happy birthday");
        SLANG_REPLACEMENTS.put("fcfs", "first come, first served");
        SLANG_REPLACEMENTS.put("tba", "to be announced");
        SLANG_REPLACEMENTS.put("tbd", "to be determined");
        SLANG_REPLACEMENTS.put("eta", "estimated time of arrival");
        SLANG_REPLACEMENTS.put("eod", "end of day");
        SLANG_REPLACEMENTS.put("eom", "end of message");
        SLANG_REPLACEMENTS.put("fomo", "fear of missing out");
        SLANG_REPLACEMENTS.put("fwb", "friends with benefits");
        SLANG_REPLACEMENTS.put("nbd", "no big deal");
        SLANG_REPLACEMENTS.put("jk", "just kidding");
        SLANG_REPLACEMENTS.put("js", "just saying");
        SLANG_REPLACEMENTS.put("jic", "just in case");
        SLANG_REPLACEMENTS.put("iirc", "if I recall correctly");
        SLANG_REPLACEMENTS.put("ianal", "I am not a lawyer");
        SLANG_REPLACEMENTS.put("cmv", "change my view");
        SLANG_REPLACEMENTS.put("dw", "don't worry");
        SLANG_REPLACEMENTS.put("ik", "I know");
        SLANG_REPLACEMENTS.put("ilu", "I love you");
        SLANG_REPLACEMENTS.put("ily", "I love you");
        SLANG_REPLACEMENTS.put("ilysm", "I love you so much");
        SLANG_REPLACEMENTS.put("muah", "kiss");
        SLANG_REPLACEMENTS.put("xoxo", "hugs and kisses");
        SLANG_REPLACEMENTS.put("gg", "good game");
        SLANG_REPLACEMENTS.put("gl", "good luck");
        SLANG_REPLACEMENTS.put("gh", "good half");
        SLANG_REPLACEMENTS.put("hf", "have fun");
        SLANG_REPLACEMENTS.put("wp", "well played");
        SLANG_REPLACEMENTS.put("ez", "easy");
        SLANG_REPLACEMENTS.put("ggwp", "good game, well played");
        SLANG_REPLACEMENTS.put("glhf", "good luck, have fun");
        SLANG_REPLACEMENTS.put("mb", "my bad");
        SLANG_REPLACEMENTS.put("wb", "welcome back");
        SLANG_REPLACEMENTS.put("gj", "good job");
        SLANG_REPLACEMENTS.put("gm", "good morning");
        SLANG_REPLACEMENTS.put("gn", "good night");
        SLANG_REPLACEMENTS.put("ga", "good afternoon");
        SLANG_REPLACEMENTS.put("ge", "good evening");
        SLANG_REPLACEMENTS.put("gd", "good day");
        SLANG_REPLACEMENTS.put("ty", "thank you");
        SLANG_REPLACEMENTS.put("yw", "you're welcome");
        SLANG_REPLACEMENTS.put("thx", "thanks");
        SLANG_REPLACEMENTS.put("tysm", "thank you so much");
        SLANG_REPLACEMENTS.put("tyty", "thank you");
        SLANG_REPLACEMENTS.put("pls", "please");
        SLANG_REPLACEMENTS.put("plz", "please");
        SLANG_REPLACEMENTS.put("sry", "sorry");
        SLANG_REPLACEMENTS.put("srsly", "seriously");
        SLANG_REPLACEMENTS.put("srs", "serious");
        SLANG_REPLACEMENTS.put("obv", "obviously");
        SLANG_REPLACEMENTS.put("probs", "probably");
        SLANG_REPLACEMENTS.put("prob", "probably");
        SLANG_REPLACEMENTS.put("def", "definitely");
        SLANG_REPLACEMENTS.put("deff", "definitely");
        SLANG_REPLACEMENTS.put("deffo", "definitely");
        SLANG_REPLACEMENTS.put("tot", "totally");
        SLANG_REPLACEMENTS.put("abs", "absolutely");
        SLANG_REPLACEMENTS.put("ppl", "people");
        SLANG_REPLACEMENTS.put("bc", "because");
        SLANG_REPLACEMENTS.put("b/c", "because");
        SLANG_REPLACEMENTS.put("bcs", "because");
        SLANG_REPLACEMENTS.put("bcz", "because");
        SLANG_REPLACEMENTS.put("cos", "because");
        SLANG_REPLACEMENTS.put("cuz", "because");
        SLANG_REPLACEMENTS.put("rly", "really");
        SLANG_REPLACEMENTS.put("rlly", "really");
        SLANG_REPLACEMENTS.put("prolly", "probably");
        SLANG_REPLACEMENTS.put("sup", "what's up");
        SLANG_REPLACEMENTS.put("wassup", "what's up");
        SLANG_REPLACEMENTS.put("whaddup", "what's up");
        SLANG_REPLACEMENTS.put("cya", "see you");
        SLANG_REPLACEMENTS.put("seeya", "see you");
        SLANG_REPLACEMENTS.put("l8r", "later");
        SLANG_REPLACEMENTS.put("l8", "late");
        SLANG_REPLACEMENTS.put("gr8", "great");
        SLANG_REPLACEMENTS.put("str8", "straight");
        SLANG_REPLACEMENTS.put("m8", "mate");
        SLANG_REPLACEMENTS.put("b4", "before");
        SLANG_REPLACEMENTS.put("2day", "today");
        SLANG_REPLACEMENTS.put("2moro", "tomorrow");
        SLANG_REPLACEMENTS.put("2mrw", "tomorrow");
        SLANG_REPLACEMENTS.put("2nite", "tonight");
        SLANG_REPLACEMENTS.put("2night", "tonight");
        SLANG_REPLACEMENTS.put("tmr", "tomorrow");
        SLANG_REPLACEMENTS.put("tmrw", "tomorrow");
        SLANG_REPLACEMENTS.put("tomoz", "tomorrow");
        SLANG_REPLACEMENTS.put("w8", "wait");
        SLANG_REPLACEMENTS.put("d8", "date");
        SLANG_REPLACEMENTS.put("f8", "fate");
        SLANG_REPLACEMENTS.put("u2", "you too");
        SLANG_REPLACEMENTS.put("4u", "for you");
        SLANG_REPLACEMENTS.put("4ever", "forever");
        SLANG_REPLACEMENTS.put("4got", "forgot");
        SLANG_REPLACEMENTS.put("4real", "for real");
        SLANG_REPLACEMENTS.put("4sure", "for sure");
        SLANG_REPLACEMENTS.put("w/", "with");
        SLANG_REPLACEMENTS.put("hru", "how are you");
        SLANG_REPLACEMENTS.put("ru", "are you");
        SLANG_REPLACEMENTS.put("ron", "are you on");
        SLANG_REPLACEMENTS.put("wc", "welcome");
        SLANG_REPLACEMENTS.put("yolo", "you only live once");
        SLANG_REPLACEMENTS.put("smh", "shaking my head");
        SLANG_REPLACEMENTS.put("smdh", "shaking my damn head");
        SLANG_REPLACEMENTS.put("smfh", "shaking my head");
        SLANG_REPLACEMENTS.put("rip", "rest in peace");
        SLANG_REPLACEMENTS.put("rn", "right now");
        SLANG_REPLACEMENTS.put("rq", "real quick");
        SLANG_REPLACEMENTS.put("atm", "at the moment");
        SLANG_REPLACEMENTS.put("r8", "rate");
        SLANG_REPLACEMENTS.put("n1", "nice one");
        SLANG_REPLACEMENTS.put("nt", "nice try");
        SLANG_REPLACEMENTS.put("nm", "not much");
        SLANG_REPLACEMENTS.put("nmu", "not much, you");
        SLANG_REPLACEMENTS.put("mbn", "must be nice");
        SLANG_REPLACEMENTS.put("tc", "take care");
        SLANG_REPLACEMENTS.put("ly", "love you");
        SLANG_REPLACEMENTS.put("ly2", "love you too");
        SLANG_REPLACEMENTS.put("pvp", "player versus player");
        SLANG_REPLACEMENTS.put("pve", "player versus environment");
        SLANG_REPLACEMENTS.put("rpg", "role-playing game");
        SLANG_REPLACEMENTS.put("mmo", "massively multiplayer online");
        SLANG_REPLACEMENTS.put("mmorpg", "massively multiplayer online role-playing game");
        SLANG_REPLACEMENTS.put("fps", "frames per second");
        SLANG_REPLACEMENTS.put("aoe", "area of effect");
        SLANG_REPLACEMENTS.put("dot", "damage over time");
        SLANG_REPLACEMENTS.put("hot", "heal over time");
        SLANG_REPLACEMENTS.put("dps", "damage per second");
        SLANG_REPLACEMENTS.put("hp", "health points");
        SLANG_REPLACEMENTS.put("mp", "mana points");
        SLANG_REPLACEMENTS.put("xp", "experience points");
        SLANG_REPLACEMENTS.put("rng", "random number generator");
        SLANG_REPLACEMENTS.put("aggro", "aggression");
        SLANG_REPLACEMENTS.put("cc", "crowd control");
        SLANG_REPLACEMENTS.put("cd", "cooldown");
        SLANG_REPLACEMENTS.put("buff", "strengthen");
        SLANG_REPLACEMENTS.put("nerf", "weaken");
        SLANG_REPLACEMENTS.put("nerfed", "weakened");
        SLANG_REPLACEMENTS.put("buffed", "strengthened");
        SLANG_REPLACEMENTS.put("op", "overpowered");
        SLANG_REPLACEMENTS.put("noob", "novice");
        SLANG_REPLACEMENTS.put("nub", "novice");
        SLANG_REPLACEMENTS.put("newb", "newcomer");
        SLANG_REPLACEMENTS.put("nooby", "novice-like");
        SLANG_REPLACEMENTS.put("l2p", "learn to play");
        SLANG_REPLACEMENTS.put("p2w", "pay to win");
        SLANG_REPLACEMENTS.put("f2p", "free to play");
        SLANG_REPLACEMENTS.put("rekt", "destroyed");
        SLANG_REPLACEMENTS.put("clap", "well played");
        SLANG_REPLACEMENTS.put("grief", "troll");
        SLANG_REPLACEMENTS.put("ks", "kill steal");
        SLANG_REPLACEMENTS.put("bm", "bad manners");
        SLANG_REPLACEMENTS.put("ff", "forfeit");
        SLANG_REPLACEMENTS.put("dc", "disconnect");
        SLANG_REPLACEMENTS.put("dc'd", "disconnected");
        SLANG_REPLACEMENTS.put("lfg", "looking for group");
        SLANG_REPLACEMENTS.put("lfm", "looking for more");
        SLANG_REPLACEMENTS.put("lfp", "looking for party");
        SLANG_REPLACEMENTS.put("lft", "looking for team");
        SLANG_REPLACEMENTS.put("spec", "spectator");
        SLANG_REPLACEMENTS.put("rez", "resurrect");
        SLANG_REPLACEMENTS.put("res", "resurrect");
        SLANG_REPLACEMENTS.put("tp", "teleport");
        SLANG_REPLACEMENTS.put("sync", "synchronize");
        SLANG_REPLACEMENTS.put("lag", "latency");
        SLANG_REPLACEMENTS.put("ping", "latency");
        SLANG_REPLACEMENTS.put("kdr", "kill-death ratio");
        SLANG_REPLACEMENTS.put("kd", "kill-death ratio");
        SLANG_REPLACEMENTS.put("squad", "squad");
        SLANG_REPLACEMENTS.put("solo", "alone");
        SLANG_REPLACEMENTS.put("duo", "pair");
        SLANG_REPLACEMENTS.put("main", "primary");
        SLANG_REPLACEMENTS.put("alt", "alternate");
        SLANG_REPLACEMENTS.put("smurf", "alternate account");
        SLANG_REPLACEMENTS.put("boost", "enhance");
        SLANG_REPLACEMENTS.put("carry", "carry");
        SLANG_REPLACEMENTS.put("throw", "lose intentionally");
        SLANG_REPLACEMENTS.put("feed", "die repeatedly");
        SLANG_REPLACEMENTS.put("camping", "staying in one spot");
        SLANG_REPLACEMENTS.put("tryhard", "overly competitive");
        SLANG_REPLACEMENTS.put("sweat", "overly competitive player");
        SLANG_REPLACEMENTS.put("sweaty", "overly competitive");
        SLANG_REPLACEMENTS.put("clutch", "high-pressure play");
        SLANG_REPLACEMENTS.put("ace", "all kills");
        SLANG_REPLACEMENTS.put("wipe", "eliminate all");
        SLANG_REPLACEMENTS.put("stomping", "dominating");
        SLANG_REPLACEMENTS.put("overtime", "extra time");
        SLANG_REPLACEMENTS.put("spawn", "appear");
        SLANG_REPLACEMENTS.put("respawn", "reappear");
        SLANG_REPLACEMENTS.put("queue", "waiting line");
        SLANG_REPLACEMENTS.put("lobby", "waiting room");
        SLANG_REPLACEMENTS.put("raid", "raid");
        SLANG_REPLACEMENTS.put("boss", "boss");
        SLANG_REPLACEMENTS.put("mob", "monster");
        SLANG_REPLACEMENTS.put("npc", "non-player character");
        SLANG_REPLACEMENTS.put("tank", "damage absorber");
        SLANG_REPLACEMENTS.put("healer", "healer");
        SLANG_REPLACEMENTS.put("support", "support");
        SLANG_REPLACEMENTS.put("kite", "attack while retreating");
        SLANG_REPLACEMENTS.put("ong", "on God");
        SLANG_REPLACEMENTS.put("fr", "for real");
        SLANG_REPLACEMENTS.put("frfr", "for real, for real");
        SLANG_REPLACEMENTS.put("bet", "okay");
        SLANG_REPLACEMENTS.put("cap", "lie");
        SLANG_REPLACEMENTS.put("capping", "lying");
        SLANG_REPLACEMENTS.put("capper", "liar");
        SLANG_REPLACEMENTS.put("crine", "crying");
        SLANG_REPLACEMENTS.put("crimge", "cringing");
        SLANG_REPLACEMENTS.put("sus", "suspicious");
        SLANG_REPLACEMENTS.put("based", "agreeable");
        SLANG_REPLACEMENTS.put("cringe", "embarrassing");
        SLANG_REPLACEMENTS.put("cringy", "embarrassing");
        SLANG_REPLACEMENTS.put("ratio", "disagree");
        SLANG_REPLACEMENTS.put("ratioed", "disagreed with");
        SLANG_REPLACEMENTS.put("pog", "awesome");
        SLANG_REPLACEMENTS.put("poggers", "awesome");
        SLANG_REPLACEMENTS.put("pogchamp", "awesome");
        SLANG_REPLACEMENTS.put("fire", "excellent");
        SLANG_REPLACEMENTS.put("lit", "excellent");
        SLANG_REPLACEMENTS.put("gas", "excellent");
        SLANG_REPLACEMENTS.put("bussin", "delicious");
        SLANG_REPLACEMENTS.put("mid", "mediocre");
        SLANG_REPLACEMENTS.put("trash", "terrible");
        SLANG_REPLACEMENTS.put("garbage", "terrible");
        SLANG_REPLACEMENTS.put("dogwater", "terrible");
        SLANG_REPLACEMENTS.put("wack", "lame");
        SLANG_REPLACEMENTS.put("goated", "greatest of all time");
        SLANG_REPLACEMENTS.put("goat", "greatest of all time");
        SLANG_REPLACEMENTS.put("slay", "impress");
        SLANG_REPLACEMENTS.put("slayed", "impressed");
        SLANG_REPLACEMENTS.put("slaps", "is excellent");
        SLANG_REPLACEMENTS.put("snatched", "perfect");
        SLANG_REPLACEMENTS.put("fleek", "perfect");
        SLANG_REPLACEMENTS.put("lowkey", "subtly");
        SLANG_REPLACEMENTS.put("highkey", "openly");
        SLANG_REPLACEMENTS.put("deadass", "seriously");
        SLANG_REPLACEMENTS.put("finna", "going to");
        SLANG_REPLACEMENTS.put("tryna", "trying to");
        SLANG_REPLACEMENTS.put("boutta", "about to");
        SLANG_REPLACEMENTS.put("fixna", "about to");
        SLANG_REPLACEMENTS.put("kinda", "kind of");
        SLANG_REPLACEMENTS.put("sorta", "sort of");
        SLANG_REPLACEMENTS.put("outta", "out of");
        SLANG_REPLACEMENTS.put("coulda", "could have");
        SLANG_REPLACEMENTS.put("woulda", "would have");
        SLANG_REPLACEMENTS.put("shoulda", "should have");
        SLANG_REPLACEMENTS.put("mighta", "might have");
        SLANG_REPLACEMENTS.put("musta", "must have");
        SLANG_REPLACEMENTS.put("dunno", "I don't know");
        SLANG_REPLACEMENTS.put("lemme", "let me");
        SLANG_REPLACEMENTS.put("gimme", "give me");
        SLANG_REPLACEMENTS.put("dont", "don't");
        SLANG_REPLACEMENTS.put("cant", "can't");
        SLANG_REPLACEMENTS.put("wont", "won't");
        SLANG_REPLACEMENTS.put("simp", "attention seeker");
        SLANG_REPLACEMENTS.put("simping", "seeking attention");
        SLANG_REPLACEMENTS.put("rizz", "charisma");
        SLANG_REPLACEMENTS.put("rizzler", "charismatic person");
        SLANG_REPLACEMENTS.put("sigma", "independent leader");
        SLANG_REPLACEMENTS.put("alpha", "dominant leader");
        SLANG_REPLACEMENTS.put("beta", "submissive follower");
        SLANG_REPLACEMENTS.put("omega", "outsider");
        SLANG_REPLACEMENTS.put("gigachad", "ideal man");
        SLANG_REPLACEMENTS.put("chad", "confident person");
        SLANG_REPLACEMENTS.put("virgin", "inexperienced");
        SLANG_REPLACEMENTS.put("incel", "involuntary celibate");
        SLANG_REPLACEMENTS.put("normie", "average person");
        SLANG_REPLACEMENTS.put("boomer", "older person");
        SLANG_REPLACEMENTS.put("zoomer", "younger person");
        SLANG_REPLACEMENTS.put("ok boomer", "okay, older person");
        SLANG_REPLACEMENTS.put("hits different", "feels special");
        SLANG_REPLACEMENTS.put("banger", "excellent song");
        SLANG_REPLACEMENTS.put("drip", "style");
        SLANG_REPLACEMENTS.put("drippy", "stylish");
        SLANG_REPLACEMENTS.put("fit", "outfit");
        SLANG_REPLACEMENTS.put("aura", "presence");
        SLANG_REPLACEMENTS.put("valid", "acceptable");
        SLANG_REPLACEMENTS.put("facts", "truth");
        SLANG_REPLACEMENTS.put("fax", "facts");
        SLANG_REPLACEMENTS.put("faxx", "facts");
        SLANG_REPLACEMENTS.put("legit", "legitimate");
        SLANG_REPLACEMENTS.put("mood", "relatable");
        SLANG_REPLACEMENTS.put("same", "I agree");
        SLANG_REPLACEMENTS.put("real", "genuine");
        SLANG_REPLACEMENTS.put("preach", "speak the truth");
        SLANG_REPLACEMENTS.put("say less", "I understand");
        SLANG_REPLACEMENTS.put("word", "I agree");
        SLANG_REPLACEMENTS.put("fs", "for sure");
        SLANG_REPLACEMENTS.put("fasho", "for sure");
        SLANG_REPLACEMENTS.put("iono", "I don't know");
        SLANG_REPLACEMENTS.put("ion", "I don't");
        SLANG_REPLACEMENTS.put("tf", "the heck");
        SLANG_REPLACEMENTS.put("omg", "oh my goodness");
        SLANG_REPLACEMENTS.put("omfg", "oh my goodness");
        SLANG_REPLACEMENTS.put("oml", "oh my lord");
        SLANG_REPLACEMENTS.put("stg", "I swear");
        SLANG_REPLACEMENTS.put("istg", "I swear");
        SLANG_REPLACEMENTS.put("nbs", "no lie");
        SLANG_REPLACEMENTS.put("hella", "very");
        SLANG_REPLACEMENTS.put("mad", "very");
        SLANG_REPLACEMENTS.put("bare", "very");
        SLANG_REPLACEMENTS.put("proper", "very");
        SLANG_REPLACEMENTS.put("gyatt", "wow");
        SLANG_REPLACEMENTS.put("gyat", "wow");
        SLANG_REPLACEMENTS.put("skibidi", "nonsense");
        SLANG_REPLACEMENTS.put("ohio", "strange");
        SLANG_REPLACEMENTS.put("fanum tax", "stealing food");
        SLANG_REPLACEMENTS.put("tax", "steal");
        SLANG_REPLACEMENTS.put("mog", "outshine");
        SLANG_REPLACEMENTS.put("mogs", "outshines");
        SLANG_REPLACEMENTS.put("mogged", "outshone");
        SLANG_REPLACEMENTS.put("looksmax", "improve appearance");
        SLANG_REPLACEMENTS.put("looksmaxxing", "improving appearance");
        SLANG_REPLACEMENTS.put("mew", "jaw exercise");
        SLANG_REPLACEMENTS.put("mewing", "doing jaw exercise");
        SLANG_REPLACEMENTS.put("mewed", "did jaw exercise");
        SLANG_REPLACEMENTS.put("pmo", "it annoys me");
        SLANG_REPLACEMENTS.put("crash out", "lose control");
        SLANG_REPLACEMENTS.put("tweaking", "overreacting");
        SLANG_REPLACEMENTS.put("tweak", "overreact");
        SLANG_REPLACEMENTS.put("schizo", "paranoid");
        SLANG_REPLACEMENTS.put("stan", "obsessive fan");
        SLANG_REPLACEMENTS.put("glaze", "excessive praise");
        SLANG_REPLACEMENTS.put("glazing", "excessively praising");
        SLANG_REPLACEMENTS.put("glazer", "excessive praiser");
        SLANG_REPLACEMENTS.put("edating", "online dating");
        SLANG_REPLACEMENTS.put("clout", "attention");
        SLANG_REPLACEMENTS.put("clout chase", "attention seeking");
        SLANG_REPLACEMENTS.put("sellout", "compromised integrity");
        SLANG_REPLACEMENTS.put("copy", "buy");
        SLANG_REPLACEMENTS.put("copped", "bought");
        SLANG_REPLACEMENTS.put("yeet", "throw");
        SLANG_REPLACEMENTS.put("yote", "threw");
        SLANG_REPLACEMENTS.put("cuh", "brother");
        SLANG_REPLACEMENTS.put("blud", "brother");
        SLANG_REPLACEMENTS.put("wagwan", "what is going on");
        SLANG_REPLACEMENTS.put("salty", "bitter");
        SLANG_REPLACEMENTS.put("pressed", "upset");
        SLANG_REPLACEMENTS.put("tight", "upset");
        SLANG_REPLACEMENTS.put("shade", "subtle insult");
        SLANG_REPLACEMENTS.put("tea", "gossip");
        SLANG_REPLACEMENTS.put("touch grass", "go outside");
        SLANG_REPLACEMENTS.put("rent free", "cannot forget");
        SLANG_REPLACEMENTS.put("sleep on", "underestimate");
        SLANG_REPLACEMENTS.put("cop", "obtain");
        SLANG_REPLACEMENTS.put("tuff", "tough");
        SLANG_REPLACEMENTS.put("edgy", "dark or provocative");
        SLANG_REPLACEMENTS.put("extra", "excessive");
        SLANG_REPLACEMENTS.put("basic", "unoriginal");
        SLANG_REPLACEMENTS.put("wholesome", "heartwarming");
        SLANG_REPLACEMENTS.put("underrated", "overlooked");
        SLANG_REPLACEMENTS.put("overrated", "overvalued");
        SLANG_REPLACEMENTS.put("savage", "fierce");
        SLANG_REPLACEMENTS.put("ghost", "ignore");
        SLANG_REPLACEMENTS.put("ghosted", "ignored");
        SLANG_REPLACEMENTS.put("flex", "show off");
        SLANG_REPLACEMENTS.put("humblebrag", "false modesty");
        SLANG_REPLACEMENTS.put("hot take", "unpopular opinion");
        SLANG_REPLACEMENTS.put("take", "opinion");
        SLANG_REPLACEMENTS.put("side eye", "disapproval");
        SLANG_REPLACEMENTS.put("ick", "disgust");
        SLANG_REPLACEMENTS.put("the ick", "sudden disgust");
        SLANG_REPLACEMENTS.put("ick factor", "disgust factor");
        SLANG_REPLACEMENTS.put("bro", "brother");
        SLANG_REPLACEMENTS.put("bruh", "brother");
        SLANG_REPLACEMENTS.put("brah", "brother");
        SLANG_REPLACEMENTS.put("breh", "brother");
        SLANG_REPLACEMENTS.put("bruv", "brother");
        SLANG_REPLACEMENTS.put("broski", "brother");
        SLANG_REPLACEMENTS.put("brotha", "brother");
        SLANG_REPLACEMENTS.put("fam", "family");
        SLANG_REPLACEMENTS.put("cuz", "cousin");
        SLANG_REPLACEMENTS.put("cous", "cousin");
        SLANG_REPLACEMENTS.put("sis", "sister");
        SLANG_REPLACEMENTS.put("dawg", "friend");
        SLANG_REPLACEMENTS.put("homie", "friend");
        SLANG_REPLACEMENTS.put("pal", "friend");
        SLANG_REPLACEMENTS.put("dude", "friend");
        SLANG_REPLACEMENTS.put("mate", "friend");
        SLANG_REPLACEMENTS.put("lad", "young man");
        SLANG_REPLACEMENTS.put("lads", "young men");
        SLANG_REPLACEMENTS.put("fella", "fellow");
        SLANG_REPLACEMENTS.put("guys", "everyone");
        SLANG_REPLACEMENTS.put("folks", "everyone");
        SLANG_REPLACEMENTS.put("yall", "you all");
        SLANG_REPLACEMENTS.put("y'all", "you all");
        SLANG_REPLACEMENTS.put("youse", "you all");
        SLANG_REPLACEMENTS.put("innit", "isn't it");
        SLANG_REPLACEMENTS.put("lol", "haha");
        SLANG_REPLACEMENTS.put("lmao", "haha");
        SLANG_REPLACEMENTS.put("lmfao", "haha");
        SLANG_REPLACEMENTS.put("lmbo", "haha");
        SLANG_REPLACEMENTS.put("lul", "haha");
        SLANG_REPLACEMENTS.put("lulz", "haha");
        SLANG_REPLACEMENTS.put("rofl", "very funny");
        SLANG_REPLACEMENTS.put("roflmao", "very funny");
        SLANG_REPLACEMENTS.put("lqtm", "laughing quietly to myself");
        SLANG_REPLACEMENTS.put("hehe", "haha");
        SLANG_REPLACEMENTS.put("haha", "haha");
        SLANG_REPLACEMENTS.put("dead", "died laughing");
        SLANG_REPLACEMENTS.put("ima", "I'm going to");
        SLANG_REPLACEMENTS.put("imma", "I'm going to");
        SLANG_REPLACEMENTS.put("aight", "alright");
        SLANG_REPLACEMENTS.put("ight", "alright");
        SLANG_REPLACEMENTS.put("aiight", "alright");
        SLANG_REPLACEMENTS.put("ite", "alright");
        SLANG_REPLACEMENTS.put("k", "okay");
        SLANG_REPLACEMENTS.put("kk", "okay");
        SLANG_REPLACEMENTS.put("kay", "okay");
        SLANG_REPLACEMENTS.put("oke", "okay");
        SLANG_REPLACEMENTS.put("okie", "okay");
        SLANG_REPLACEMENTS.put("mkay", "okay");
        SLANG_REPLACEMENTS.put("mhm", "mm-hmm");
        SLANG_REPLACEMENTS.put("nah", "no");
        SLANG_REPLACEMENTS.put("naw", "no");
        SLANG_REPLACEMENTS.put("na", "no");
        SLANG_REPLACEMENTS.put("yea", "yes");
        SLANG_REPLACEMENTS.put("yeah", "yes");
        SLANG_REPLACEMENTS.put("ye", "yes");
        SLANG_REPLACEMENTS.put("yep", "yes");
        SLANG_REPLACEMENTS.put("yup", "yes");
        SLANG_REPLACEMENTS.put("yah", "yes");
        SLANG_REPLACEMENTS.put("yis", "yes");
        SLANG_REPLACEMENTS.put("yas", "yes");
        SLANG_REPLACEMENTS.put("yass", "yes");
        SLANG_REPLACEMENTS.put("yaaas", "yes");
        SLANG_REPLACEMENTS.put("yessir", "yes, sir");
        SLANG_REPLACEMENTS.put("nossir", "no, sir");
        SLANG_REPLACEMENTS.put("period", "that is final");
        SLANG_REPLACEMENTS.put("periodt", "that is final");
        SLANG_REPLACEMENTS.put("aye", "yes");

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : SLANG_REPLACEMENTS.entrySet()) {
            if (sb.length() > 0) sb.append("|");
            sb.append("(?i)").append(Pattern.quote(e.getKey()));
        }
        SLANG_PATTERN = Pattern.compile("\\b(" + sb + ")\\b");

        // ── Typos ──
        TYPOS.put("teh", "the");
        TYPOS.put("adn", "and");
        TYPOS.put("ahve", "have");
        TYPOS.put("ahev", "have");
        TYPOS.put("alot", "a lot");
        TYPOS.put("alrite", "alright");
        TYPOS.put("alwasy", "always");
        TYPOS.put("alwyas", "always");
        TYPOS.put("amke", "make");
        TYPOS.put("andd", "and");
        TYPOS.put("anothre", "another");
        TYPOS.put("anyhwere", "anywhere");
        TYPOS.put("anytiem", "anytime");
        TYPOS.put("aplogise", "apologize");
        TYPOS.put("apparant", "apparent");
        TYPOS.put("apparantly", "apparently");
        TYPOS.put("appropiate", "appropriate");
        TYPOS.put("aproved", "approved");
        TYPOS.put("aquire", "acquire");
        TYPOS.put("arguement", "argument");
        TYPOS.put("aroudn", "around");
        TYPOS.put("atention", "attention");
        TYPOS.put("atleast", "at least");
        TYPOS.put("awya", "away");
        TYPOS.put("bakc", "back");
        TYPOS.put("balence", "balance");
        TYPOS.put("ballance", "balance");
        TYPOS.put("banannas", "bananas");
        TYPOS.put("banna", "banana");
        TYPOS.put("bannana", "banana");
        TYPOS.put("basicaly", "basically");
        TYPOS.put("beggining", "beginning");
        TYPOS.put("begining", "beginning");
        TYPOS.put("beleive", "believe");
        TYPOS.put("beleived", "believed");
        TYPOS.put("beleives", "believes");
        TYPOS.put("belive", "believe");
        TYPOS.put("belived", "believed");
        TYPOS.put("benifit", "benefit");
        TYPOS.put("benifits", "benefits");
        TYPOS.put("bizzare", "bizarre");
        TYPOS.put("blatently", "blatantly");
        TYPOS.put("borther", "brother");
        TYPOS.put("briliant", "brilliant");
        TYPOS.put("brillant", "brilliant");
        TYPOS.put("buring", "burning");
        TYPOS.put("busines", "business");
        TYPOS.put("busness", "business");
        TYPOS.put("buisness", "business");
        TYPOS.put("cacrus", "cactus");
        TYPOS.put("calender", "calendar");
        TYPOS.put("camoflage", "camouflage");
        TYPOS.put("cancelled", "canceled");
        TYPOS.put("cannot", "cannot");
        TYPOS.put("capible", "capable");
        TYPOS.put("carrys", "carries");
        TYPOS.put("censur", "censor");
        TYPOS.put("centruy", "century");
        TYPOS.put("ceratin", "certain");
        TYPOS.put("certian", "certain");
        TYPOS.put("challange", "challenge");
        TYPOS.put("challanged", "challenged");
        TYPOS.put("challanges", "challenges");
        TYPOS.put("changable", "changeable");
        TYPOS.put("cheif", "chief");
        TYPOS.put("chioce", "choice");
        TYPOS.put("choosen", "chosen");
        TYPOS.put("chruch", "church");
        TYPOS.put("cieling", "ceiling");
        TYPOS.put("cirlce", "circle");
        TYPOS.put("cival", "civil");
        TYPOS.put("comand", "command");
        TYPOS.put("comision", "commission");
        TYPOS.put("comitment", "commitment");
        TYPOS.put("commited", "committed");
        TYPOS.put("comon", "common");
        TYPOS.put("conected", "connected");
        TYPOS.put("conection", "connection");
        TYPOS.put("concious", "conscious");
        TYPOS.put("consistant", "consistent");
        TYPOS.put("controvercy", "controversy");
        TYPOS.put("coudl", "could");
        TYPOS.put("counries", "countries");
        TYPOS.put("currupt", "corrupt");
        TYPOS.put("danceing", "dancing");
        TYPOS.put("dayly", "daily");
        TYPOS.put("decieve", "deceive");
        TYPOS.put("decison", "decision");
        TYPOS.put("definately", "definitely");
        TYPOS.put("definatly", "definitely");
        TYPOS.put("definitly", "definitely");
        TYPOS.put("definitley", "definitely");
        TYPOS.put("dependant", "dependent");
        TYPOS.put("deside", "decide");
        TYPOS.put("destory", "destroy");
        TYPOS.put("destoryed", "destroyed");
        TYPOS.put("develope", "develop");
        TYPOS.put("developement", "development");
        TYPOS.put("developped", "developed");
        TYPOS.put("didnt", "didn't");
        TYPOS.put("differance", "difference");
        TYPOS.put("diffrent", "different");
        TYPOS.put("directer", "director");
        TYPOS.put("disapear", "disappear");
        TYPOS.put("disapoint", "disappoint");
        TYPOS.put("disapointed", "disappointed");
        TYPOS.put("dosen't", "doesn't");
        TYPOS.put("doign", "doing");
        TYPOS.put("donig", "doing");
        TYPOS.put("driectly", "directly");
        TYPOS.put("dum", "dumb");
        TYPOS.put("embarass", "embarrass");
        TYPOS.put("embarassed", "embarrassed");
        TYPOS.put("embarassing", "embarrassing");
        TYPOS.put("enviroment", "environment");
        TYPOS.put("enviornment", "environment");
        TYPOS.put("especialy", "especially");
        TYPOS.put("espeically", "especially");
        TYPOS.put("exellent", "excellent");
        TYPOS.put("excercise", "exercise");
        TYPOS.put("exersize", "exercise");
        TYPOS.put("existince", "existence");
        TYPOS.put("experiance", "experience");
        TYPOS.put("experianced", "experienced");
        TYPOS.put("extreemly", "extremely");
        TYPOS.put("extremly", "extremely");
        TYPOS.put("eyball", "eyeball");
        TYPOS.put("fEB", "Feb");
        TYPOS.put("febuary", "February");
        TYPOS.put("februarry", "February");
        TYPOS.put("fianlly", "finally");
        TYPOS.put("finaly", "finally");
        TYPOS.put("finacial", "financial");
        TYPOS.put("flamable", "flammable");
        TYPOS.put("floresent", "fluorescent");
        TYPOS.put("forcast", "forecast");
        TYPOS.put("foriegn", "foreign");
        TYPOS.put("forwrd", "forward");
        TYPOS.put("forward", "forward");
        TYPOS.put("freind", "friend");
        TYPOS.put("frist", "first");
        TYPOS.put("frustrated", "frustrated");
        TYPOS.put("futher", "further");
        TYPOS.put("garantee", "guarantee");
        TYPOS.put("gloabl", "global");
        TYPOS.put("glutaen", "gluten");
        TYPOS.put("gratuation", "graduation");
        TYPOS.put("gurantee", "guarantee");
        TYPOS.put("guranteed", "guaranteed");
        TYPOS.put("haev", "have");
        TYPOS.put("halarious", "hilarious");
        TYPOS.put("hallowean", "Halloween");
        TYPOS.put("hankerchief", "handkerchief");
        TYPOS.put("happend", "happened");
        TYPOS.put("harrass", "harass");
        TYPOS.put("harrassed", "harassed");
        TYPOS.put("harrassment", "harassment");
        TYPOS.put("hassted", "haste");
        TYPOS.put("haviest", "heaviest");
        TYPOS.put("headphone", "headphones");
        TYPOS.put("healther", "healthier");
        TYPOS.put("heathy", "healthy");
        TYPOS.put("helpped", "helped");
        TYPOS.put("hemmorhage", "hemorrhage");
        TYPOS.put("herad", "heard");
        TYPOS.put("hge", "huge");
        TYPOS.put("hge", "huge");
        TYPOS.put("hier", "higher");
        TYPOS.put("hierachy", "hierarchy");
        TYPOS.put("hinderence", "hindrance");
        TYPOS.put("hipocrit", "hypocrite");
        TYPOS.put("hipocrite", "hypocrite");
        TYPOS.put("hiself", "himself");
        TYPOS.put("histerical", "hysterical");
        TYPOS.put("historum", "history");
        TYPOS.put("hits", "hits");
        TYPOS.put("hoby", "hobby");
        TYPOS.put("honsetly", "honestly");
        TYPOS.put("honour", "honor");
        TYPOS.put("honourary", "honorary");
        TYPOS.put("horrifing", "horrifying");
        TYPOS.put("housr", "hours");
        TYPOS.put("housrs", "hours");
        TYPOS.put("howver", "however");
        TYPOS.put("hte", "the");
        TYPOS.put("htere", "there");
        TYPOS.put("htey", "they");
        TYPOS.put("htis", "this");
        TYPOS.put("humour", "humor");
        TYPOS.put("hve", "have");
        TYPOS.put("hvae", "have");
        TYPOS.put("hygeine", "hygiene");
        TYPOS.put("hypocracy", "hypocrisy");
        TYPOS.put("hysterical", "hysterical");
        TYPOS.put("iconclastic", "iconoclastic");
        TYPOS.put("idae", "idea");
        TYPOS.put("idai", "idea");
        TYPOS.put("ide", "idea");
        TYPOS.put("idiosyncracy", "idiosyncrasy");
        TYPOS.put("illicit", "elicit");
        TYPOS.put("illnes", "illness");
        TYPOS.put("illogical", "illogical");
        TYPOS.put("imaginary", "imaginary");
        TYPOS.put("immitate", "imitate");
        TYPOS.put("immitation", "imitation");
        TYPOS.put("immediately", "immediately");
        TYPOS.put("immediatly", "immediately");
        TYPOS.put("imperical", "empirical");
        TYPOS.put("implemnt", "implement");
        TYPOS.put("imploy", "employ");
        TYPOS.put("imposible", "impossible");
        TYPOS.put("impressario", "impresario");
        TYPOS.put("improbible", "improbable");
        TYPOS.put("inadvertant", "inadvertent");
        TYPOS.put("inadvertantly", "inadvertently");
        TYPOS.put("inalienable", "inalienable");
        TYPOS.put("inbalanced", "imbalanced");
        TYPOS.put("indespensable", "indispensable");
        TYPOS.put("indespensible", "indispensable");
        TYPOS.put("indisputible", "indisputable");
        TYPOS.put("indisputibly", "indisputably");
        TYPOS.put("inefficent", "inefficient");
        TYPOS.put("inevitable", "inevitable");
        TYPOS.put("inevitible", "inevitable");
        TYPOS.put("inevitibly", "inevitably");
        TYPOS.put("infalibility", "infallibility");
        TYPOS.put("infalible", "infallible");
        TYPOS.put("infectuous", "infectious");
        TYPOS.put("infered", "inferred");
        TYPOS.put("infinate", "infinite");
        TYPOS.put("inflamation", "inflammation");
        TYPOS.put("influencial", "influential");
        TYPOS.put("infront", "in front");
        TYPOS.put("ingeneous", "ingenious");
        TYPOS.put("inocence", "innocence");
        TYPOS.put("inocent", "innocent");
        TYPOS.put("inoculate", "inoculate");
        TYPOS.put("inpenetrable", "impenetrable");
        TYPOS.put("inpolite", "impolite");
        TYPOS.put("inprisonment", "imprisonment");
        TYPOS.put("inprove", "improve");
        TYPOS.put("insistance", "insistence");
        TYPOS.put("insitution", "institution");
        TYPOS.put("insitutions", "institutions");
        TYPOS.put("inspite", "in spite");
        TYPOS.put("instade", "instead");
        TYPOS.put("instatute", "institute");
        TYPOS.put("insted", "instead");
        TYPOS.put("instinctual", "instinctive");
        TYPOS.put("insurence", "insurance");
        TYPOS.put("intelectual", "intellectual");
        TYPOS.put("inteligent", "intelligent");
        TYPOS.put("inteligence", "intelligence");
        TYPOS.put("intenational", "international");
        TYPOS.put("interbread", "interbreed");
        TYPOS.put("intered", "interred");
        TYPOS.put("intertaining", "entertaining");
        TYPOS.put("interupt", "interrupt");
        TYPOS.put("interupted", "interrupted");
        TYPOS.put("interuption", "interruption");
        TYPOS.put("intervene", "intervene");
        TYPOS.put("intially", "initially");
        TYPOS.put("intrest", "interest");
        TYPOS.put("intrested", "interested");
        TYPOS.put("introducion", "introduction");
        TYPOS.put("intutive", "intuitive");
        TYPOS.put("inumerable", "innumerable");
        TYPOS.put("inventer", "inventor");
        TYPOS.put("invertibrate", "invertebrate");
        TYPOS.put("invester", "investor");
        TYPOS.put("invincable", "invincible");
        TYPOS.put("irrelevent", "irrelevant");
        TYPOS.put("irreplacable", "irreplaceable");
        TYPOS.put("irresistable", "irresistible");
        TYPOS.put("iritable", "irritable");
        TYPOS.put("isnt", "isn't");
        TYPOS.put("israelies", "Israelis");
        TYPOS.put("jaleousy", "jealousy");
        TYPOS.put("jaques", "jaguar");
        TYPOS.put("jeapardy", "jeopardy");
        TYPOS.put("jeopordy", "jeopardy");
        TYPOS.put("jewllery", "jewelry");
        TYPOS.put("journy", "journey");
        TYPOS.put("judgment", "judgment");
        TYPOS.put("juice", "juice");
        TYPOS.put("jungle", "jungle");
        TYPOS.put("juristiction", "jurisdiction");
        TYPOS.put("kaleidescope", "kaleidoscope");
        TYPOS.put("kep", "keep");
        TYPOS.put("kichen", "kitchen");
        TYPOS.put("kindergarden", "kindergarten");
        TYPOS.put("klenex", "Kleenex");
        TYPOS.put("knifes", "knives");
        TYPOS.put("knive", "knife");
        TYPOS.put("knowlege", "knowledge");
        TYPOS.put("knowledge", "knowledge");
        TYPOS.put("knowlegeable", "knowledgeable");
        TYPOS.put("labled", "labeled");
        TYPOS.put("labour", "labor");
        TYPOS.put("labourer", "laborer");
        TYPOS.put("labyrinth", "labyrinth");
        TYPOS.put("lanscape", "landscape");
        TYPOS.put("latern", "lantern");
        TYPOS.put("launhed", "launched");
        TYPOS.put("lava", "lava");
        TYPOS.put("laying", "lying");
        TYPOS.put("lazyness", "laziness");
        TYPOS.put("leage", "league");
        TYPOS.put("leage", "league");
        TYPOS.put("legitamate", "legitimate");
        TYPOS.put("legitmate", "legitimate");
        TYPOS.put("legnth", "length");
        TYPOS.put("leibraey", "library");
        TYPOS.put("lengh", "length");
        TYPOS.put("lenght", "length");
        TYPOS.put("lenghten", "lengthen");
        TYPOS.put("lenin", "Lenin");
        TYPOS.put("lepper", "leper");
        TYPOS.put("lept", "leapt");
        TYPOS.put("lesiure", "leisure");
        TYPOS.put("levle", "level");
        TYPOS.put("liasion", "liaison");
        TYPOS.put("liason", "liaison");
        TYPOS.put("libary", "library");
        TYPOS.put("libary", "library");
        TYPOS.put("libguistic", "linguistic");
        TYPOS.put("libret", "libretto");
        TYPOS.put("licenced", "licensed");
        TYPOS.put("licencse", "license");
        TYPOS.put("lieing", "lying");
        TYPOS.put("liesure", "leisure");
        TYPOS.put("lighthing", "lightning");
        TYPOS.put("lightyear", "light year");
        TYPOS.put("lilies", "lilies");
        TYPOS.put("limit", "limit");
        TYPOS.put("liniage", "lineage");
        TYPOS.put("liscence", "license");
        TYPOS.put("lissen", "listen");
        TYPOS.put("litature", "literature");
        TYPOS.put("literture", "literature");
        TYPOS.put("littel", "little");
        TYPOS.put("litterally", "literally");
        TYPOS.put("liuke", "like");
        TYPOS.put("livley", "lively");
        TYPOS.put("loayl", "loyal");
        TYPOS.put("loaylty", "loyalty");
        TYPOS.put("lonley", "lonely");
        TYPOS.put("lonliness", "loneliness");
        TYPOS.put("loos", "lose");
        TYPOS.put("loosing", "losing");

        StringBuilder typoSb = new StringBuilder();
        for (String typo : TYPOS.keySet()) {
            if (typoSb.length() > 0) typoSb.append("|");
            typoSb.append("(?i)").append(Pattern.quote(typo));
        }
        TYPO_PATTERN = Pattern.compile("\\b(" + typoSb + ")\\b");

        String[] properNames = {
            "god", "jesus", "christ", "allah", "yahweh", "bible", "quran", "koran",
            "lord", "creator", "muhammad", "moses", "abraham", "buddha", "shiva",
            "vishnu", "krishna", "zeus", "thor", "odin", "hades",
            "poseidon", "athena", "apollo", "artemis", "hera", "demeter",
            "dionysus", "hermes", "ares", "aphrodite", "hestia", "gaia",
            "ouranos", "cronus", "rhea", "tartarus", "erebus", "nyx",
            "saturn", "jupiter", "mars", "venus", "mercury", "neptune",
            "pluto", "minerva", "diana", "ceres", "vulcan", "juno",
            "vesta", "apollo", "bacchus", "cupid", "janus", "quetzalcoatl",
            "anu", "enlil", "enki", "inanna", "gilgamesh", "marduk",
            "ra", "osiris", "isis", "set", "horus", "anubis",
            "thoth", "bastet", "sekhmnet", "ptah", "amun", "ahura mazda",
            "angra mainyu", "mazda", "zoroaster"
        };
        StringBuilder properSb = new StringBuilder();
        for (String name : properNames) {
            if (properSb.length() > 0) properSb.append("|");
            properSb.append(Pattern.quote(name));
        }
        PROPER_NAME_PATTERN = Pattern.compile("\\b(" + properSb + ")\\b", Pattern.CASE_INSENSITIVE);

        // ── Censor replacements ──
        CENSOR_REPLACEMENTS.put("nigger", "n word");
        CENSOR_REPLACEMENTS.put("nigga", "n word");
        CENSOR_REPLACEMENTS.put("fuck", "fuh");
        CENSOR_REPLACEMENTS.put("bitch", "bitc");
        CENSOR_REPLACEMENTS.put("bastard", "basturd");
        CENSOR_REPLACEMENTS.put("retarded", "restarted");
        CENSOR_REPLACEMENTS.put("retard", "restart");
        CENSOR_REPLACEMENTS.put("motherfucker", "motherfuher");
        CENSOR_REPLACEMENTS.put("porn", "corn");
        CENSOR_REPLACEMENTS.put("ass", "ash");
        CENSOR_REPLACEMENTS.put("cunt", "crunt");
        CENSOR_REPLACEMENTS.put("shit", "sh!");
        CENSOR_REPLACEMENTS.put("whore", "whoor");
        CENSOR_REPLACEMENTS.put("dick", "dihc");
        CENSOR_REPLACEMENTS.put("cum", "crum");
        CENSOR_REPLACEMENTS.put("faggot", "f slur");
        CENSOR_REPLACEMENTS.put("fag", "f slur");
        CENSOR_REPLACEMENTS.put("slut", "slvt");
        CENSOR_REPLACEMENTS.put("cock", "clock");
        CENSOR_REPLACEMENTS.put("kys", "keep yourself safe");
        CENSOR_REPLACEMENTS.put("kill yourself", "keep yourself safe");
        CENSOR_REPLACEMENTS.put("drugs", "dopes");
        CENSOR_REPLACEMENTS.put("drug", "dope");
        CENSOR_REPLACEMENTS.put("anal", "anul");
        CENSOR_REPLACEMENTS.put("sex", "sheks");
        CENSOR_REPLACEMENTS.put("pussy", "pushy");
        CENSOR_REPLACEMENTS.put("deadass", "deadahh");
        CENSOR_REPLACEMENTS.put("fucking", "fuhing");
        CENSOR_REPLACEMENTS.put("fuckin", "fuhin");
        CENSOR_REPLACEMENTS.put("fucked", "fuhhed");
        CENSOR_REPLACEMENTS.put("bitching", "bitcing");

        StringBuilder censorSb = new StringBuilder();
        for (String word : CENSOR_REPLACEMENTS.keySet()) {
            if (censorSb.length() > 0) censorSb.append("|");
            censorSb.append(Pattern.quote(word));
        }
        CENSOR_PATTERN = Pattern.compile("\\b(" + censorSb + ")\\b");
    }

    public BetterChatModule() {
        super("BetterChat", "Combined chat management: chat games, anti-slang, censor, stacking, commands, spam bypass.", Category.MISC);
        instance = this;
    }

    public static BetterChatModule getInstance() { return instance; }

    // ══════════════════════════════════════════════════════════════
    //  Static accessors for external callers (AstraClient, etc.)
    // ══════════════════════════════════════════════════════════════
    public static String correctSlang(String message) {
        if (instance == null) return message;
        if (!instance.antiSlangEnabled.get()) {
            AntiSlangModule asm = AntiSlangModule.getInstance();
            if (asm == null || !asm.enabled()) return message;
            return AntiSlangModule.correct(message);
        }
        String result = message;

        if (instance.slangMode.get()) {
            Set<String> playerNames = instance.protectUsernames.get() ? instance.getPlayerNames() : Collections.emptySet();
            result = SLANG_PATTERN.matcher(result).replaceAll(mr -> {
                String lower = mr.group().toLowerCase(Locale.ROOT);
                if (playerNames.contains(lower)) return mr.group();
                String replacement = SLANG_REPLACEMENTS.get(lower);
                if (replacement != null) {
                    // Preserve case of first letter if first letter was uppercase
                    if (Character.isUpperCase(mr.group().charAt(0))) {
                        return Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
                    }
                    return replacement;
                }
                return mr.group();
            });
        }

        if (instance.typoFix.get()) {
            String typoResult = TYPO_PATTERN.matcher(result).replaceAll(mr -> {
                String lower = mr.group().toLowerCase(Locale.ROOT);
                String replacement = TYPOS.get(lower);
                if (replacement != null) {
                    if (Character.isUpperCase(mr.group().charAt(0))) {
                        return Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
                    }
                    return replacement;
                }
                return mr.group();
            });
            result = typoResult;
        }

        if (instance.properNames.get()) {
            result = PROPER_NAME_PATTERN.matcher(result).replaceAll(mr ->
                Character.toUpperCase(mr.group().charAt(0)) + mr.group().substring(1).toLowerCase(Locale.ROOT)
            );
        }

        if (instance.grammar.get()) {
            result = applyGrammar(result);
        }

        if (instance.formatNumbers.get()) {
            result = NUMBER_PATTERN.matcher(result).replaceAll(mr -> {
                String currency = mr.group(1);
                String num = mr.group(2);
                String decimal = mr.group(3);
                String prefix = currency != null ? currency : "";
                String formatted = NumberFormat.getNumberInstance(Locale.US).format(Long.parseLong(num));
                return prefix + formatted + (decimal != null ? "." + decimal : "");
            });
        }

        return result;
    }

    public static String censorMessage(String message) {
        if (instance == null || !instance.censorEnabled.get()) return message;
        return CENSOR_PATTERN.matcher(message).replaceAll(mr -> {
            String lower = mr.group().toLowerCase(Locale.ROOT);
            String replacement = CENSOR_REPLACEMENTS.get(lower);
            return replacement != null ? replacement : mr.group();
        });
    }

    public static String applySpamBypass(String message) {
        if (instance == null || !instance.enabled() || !instance.spamBypassEnabled.get()) return message;
        long now = System.currentTimeMillis();
        if (message.equals(instance.lastSentMessageContent) && now - instance.lastSentMessageTime < instance.spamTimeout.get() * 1000L) {
            int len = instance.spamCharLength.get();
            StringBuilder suffix = new StringBuilder(" [");
            for (int i = 0; i < len; i++) {
                suffix.append(ALPHANUMERIC.charAt(ThreadLocalRandom.current().nextInt(ALPHANUMERIC.length())));
            }
            suffix.append("]");
            return message + suffix;
        }
        instance.lastSentMessageContent = message;
        instance.lastSentMessageTime = now;
        return message;
    }

    public static boolean handleCommands(String message) {
        if (instance == null || !instance.enabled() || !instance.commandsEnabled.get()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        String trimmed = message.trim();

        if (trimmed.equalsIgnoreCase("!tps")) {
            double tps = currentServerTps;
            client.player.networkHandler.sendChatMessage("Current TPS: " + String.format("%.1f", tps));
            return true;
        }

        if (trimmed.equalsIgnoreCase("!ping")) {
            int ping = -1;
            if (client.getNetworkHandler() != null) {
                var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (entry != null) ping = entry.getLatency();
            }
            client.player.networkHandler.sendChatMessage("My ping: " + ping + "ms");
            return true;
        }

        if (trimmed.toLowerCase(Locale.ROOT).startsWith("!8ball ")) {
            String[] answers = {
                "It is certain.", "It is decidedly so.", "Without a doubt.", "Yes definitely.",
                "You may rely on it.", "As I see it, yes.", "Most likely.", "Outlook good.",
                "Yes.", "Signs point to yes.", "Reply hazy, try again.", "Ask again later.",
                "Better not tell you now.", "Cannot predict now.", "Concentrate and ask again.",
                "Don't count on it.", "My reply is no.", "My sources say no.",
                "Outlook not so good.", "Very doubtful."
            };
            String answer = answers[ThreadLocalRandom.current().nextInt(answers.length)];
            client.player.networkHandler.sendChatMessage("8Ball: " + message.substring(6).trim() + " - " + answer);
            return true;
        }

        if (trimmed.equalsIgnoreCase("!slug")) {
            int percent = ThreadLocalRandom.current().nextInt(1, 101);
            String playerName = client.getSession().getUsername();
            String msg = playerName + " has " + percent + "% Slug Aura!";
            client.player.networkHandler.sendChatMessage(msg);
            return true;
        }

        return false;
    }

    // ══════════════════════════════════════════════════════════════
    //  onChatMessage — called from ChatHudMixin
    // ══════════════════════════════════════════════════════════════
    public void onChatMessage(String message) {
        if (!enabled()) return;
        if (stackingEnabled.get()) {
            handleStacking(message.replaceAll("§[0-9a-fk-or]", "").trim());
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  Stacking logic
    // ══════════════════════════════════════════════════════════════
    private void handleStacking(String message) {
        if (message.equals(lastStackedMessage)) {
            long now = System.currentTimeMillis();
            if (now - lastStackTime < 60000) {
                stackCount++;
            } else {
                stackCount = 1;
            }
        } else {
            stackCount = 1;
            lastStackedMessage = message;
        }
        lastStackTime = System.currentTimeMillis();
    }

    public boolean isCopyEnabled() {
        return enabled() && copyMessages.get();
    }

    public static Text getStackedText(Text original) {
        if (instance == null || !instance.enabled() || !instance.stackingEnabled.get()) return null;
        if (instance.stackCount < 2) return null;
        String raw = original.getString();
        String cleansed = raw.replaceAll("§.", "");
        if (cleansed.equals(instance.lastStackedMessage)) {
            String rawWithoutCount = raw.replaceAll("§7\\[\\d+\\]§7?$", "");
            return Text.literal(rawWithoutCount + " §7[" + instance.stackCount + "§7]");
        }
        return null;
    }

    // ══════════════════════════════════════════════════════════════
    //  Chat Games logic
    // ══════════════════════════════════════════════════════════════


    private boolean hasStrongGameIndicator(String cleanMessage, String lower) {
        if (lower.contains("chat games") || lower.contains("chatgames")) return true;
        if (lower.contains("\u226B")) return true;
        if (lower.contains("quick!") && (lower.contains("type") || lower.contains("say") || lower.contains("enter") || lower.contains("write"))) return true;
        if (lower.contains("unscramble") || lower.contains("anagram") || lower.contains("jumble")
            || lower.contains("rearrange") || lower.contains("reorder") || lower.contains("scramble")
            || lower.contains("shuffle") || lower.contains("unreverse")) return true;
        if (lower.contains("you have") && lower.contains("second")) return true;
        if (lower.contains("seconds") && (lower.contains("to type") || lower.contains("to say") || lower.contains("to enter") || lower.contains("to solve") || lower.contains("to answer") || lower.contains("to complete"))) return true;
        if (lower.contains("solve") && lower.contains("=") && lower.contains("?")) return true;
        if (lower.contains("rate limit") || lower.contains("too fast") || lower.contains("slow down")) return true;
        return false;
    }



    private boolean isValidChatGameAnswer(String word) {
        if (word.length() < 1 || word.length() > 50) return word.length() == 0 || word.length() > 50;
        if (word.contains("/") || word.contains("@") || word.contains(":")
            || word.contains("\\") || word.contains("|") || word.contains(">")
            || word.contains("<") || word.contains("=") || word.contains(".")
            || word.contains(",") || word.contains(";")) return false;
        if (word.matches("^[\\[\\](){}<>+*\\-=_|\\\\.,;:\\s]+$")) return false;
        if (word.matches("\\d+")) return true;
        if (!word.matches(".*[a-zA-Z].*")) return false;
        String lower = word.toLowerCase();
        if (lower.equals("start") || lower.equals("stop") || lower.equals("welcome")
            || lower.equals("task") || lower.equals("gens") || lower.equals("gen")
            || lower.equals("place") || lower.equals("given") || lower.equals("down")
            || lower.equals("earning") || lower.equals("wheat")
            || lower.equals("for") || lower.equals("the") || lower.equals("and")
            || lower.equals("you") || lower.equals("your") || lower.equals("its")
            || lower.equals("are") || lower.equals("not") || lower.equals("but")) return false;
        return true;
    }



    private static int commonCharCount(String a, String b) {
        int[] counts = new int[26];
        for (char c : a.toCharArray()) {
            if (c < 'a' || c > 'z') continue;
            counts[c - 'a']++;
        }
        int common = 0;
        for (char c : b.toCharArray()) {
            if (c < 'a' || c > 'z') continue;
            int idx = c - 'a';
            if (counts[idx] > 0) {
                common++;
                counts[idx]--;
            }
        }
        return common;
    }

    private static String applyCase(String scrambled, String answer) {
        StringBuilder result = new StringBuilder(answer.toLowerCase());
        Map<Character, Integer> seen = new HashMap<>();
        for (int i = 0; i < scrambled.length(); i++) {
            char sc = scrambled.charAt(i);
            if (Character.isUpperCase(sc)) {
                char lower = Character.toLowerCase(sc);
                int nth = seen.getOrDefault(lower, 0);
                seen.put(lower, nth + 1);
                int found = 0;
                for (int j = 0; j < result.length(); j++) {
                    if (result.charAt(j) == lower) {
                        if (found == nth) {
                            result.setCharAt(j, Character.toUpperCase(lower));
                            break;
                        }
                        found++;
                    }
                }
            }
        }
        return result.toString();
    }

    private static String sorted(String s) {
        char[] chars = s.toLowerCase().toCharArray();
        StringBuilder filtered = new StringBuilder();
        for (char c : chars) {
            if (c >= 'a' && c <= 'z') filtered.append(c);
        }
        char[] c = filtered.toString().toCharArray();
        java.util.Arrays.sort(c);
        return new String(c);
    }

    private String solveMath(String expression) {
        String expr = expression.toLowerCase()
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("divided by", "/")
            .replace("x", "*")
            .replace("mod", "%")
            .replace("modulo", "%")
            .replace("exponent", "^")
            .replace("^", "^")
            .replaceAll("[^\\d+\\-*/%.^()\\s]", "")
            .replaceAll("\\s+", "")
            .replaceAll("(?<=\\d)(?=\\()", "*")
            .replaceAll("(?<=\\))(?=\\d)", "*")
            .replaceAll("(?<=\\))(?=\\()", "*");

        if (expr.isEmpty()) return null;

        try {
            double result = evaluateExpression(expr);
            if (Double.isNaN(result) || Double.isInfinite(result)) return null;
            if (result == Math.floor(result) && !Double.isInfinite(result)) {
                return String.valueOf((long) result);
            }
            return String.format("%.2f", result);
        } catch (Exception e) {
            return null;
        }
    }

    private double evaluateExpression(String expr) throws Exception {
        expr = expr.trim();
        // Parentheses
        while (expr.contains("(")) {
            int open = expr.lastIndexOf('(');
            int close = expr.indexOf(')', open);
            if (close == -1) throw new Exception("Mismatched parentheses");
            String inner = expr.substring(open + 1, close);
            double val = evaluateSimple(inner);
            expr = expr.substring(0, open) + val + expr.substring(close + 1);
        }
        return evaluateSimple(expr);
    }

    private double evaluateSimple(String expr) throws Exception {
        // Handle exponentiation
        java.util.regex.Matcher expMatcher = java.util.regex.Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\^(-?\\d+(?:\\.\\d+)?)").matcher(expr);
        while (expMatcher.find()) {
            double base = Double.parseDouble(expMatcher.group(1));
            double exp = Double.parseDouble(expMatcher.group(2));
            double result = Math.pow(base, exp);
            expr = expr.substring(0, expMatcher.start()) + result + expr.substring(expMatcher.end());
            expMatcher = java.util.regex.Pattern.compile("(-?\\d+(?:\\.\\d+)?)\\^(-?\\d+(?:\\.\\d+)?)").matcher(expr);
        }
        // Handle modulo
        java.util.regex.Matcher modMatcher = java.util.regex.Pattern.compile("(-?\\d+(?:\\.\\d+)?)%(-?\\d+(?:\\.\\d+)?)").matcher(expr);
        while (modMatcher.find()) {
            double a = Double.parseDouble(modMatcher.group(1));
            double b = Double.parseDouble(modMatcher.group(2));
            double result = a % b;
            expr = expr.substring(0, modMatcher.start()) + result + expr.substring(modMatcher.end());
            modMatcher = java.util.regex.Pattern.compile("(-?\\d+(?:\\.\\d+)?)%(-?\\d+(?:\\.\\d+)?)").matcher(expr);
        }
        String[] addParts = expr.split("(?<=[\\d.])[+\\-](?=[\\d.])|(?<=[\\d])[+\\-](?=\\()", 2);
        // Use a simple approach: evaluate * and / first, then + and -
        List<Double> numbers = new ArrayList<>();
        List<Character> ops = new ArrayList<>();
        StringBuilder num = new StringBuilder();
        boolean negative = false;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '-' && (i == 0 || "+-*/".indexOf(expr.charAt(i - 1)) != -1)) {
                negative = true;
            } else if (Character.isDigit(c) || c == '.') {
                num.append(c);
            } else if ("+-*/".indexOf(c) != -1) {
                if (num.length() > 0) {
                    double val = Double.parseDouble(num.toString());
                    numbers.add(negative ? -val : val);
                    negative = false;
                    num.setLength(0);
                }
                ops.add(c);
            }
        }
        if (num.length() > 0) {
            double val = Double.parseDouble(num.toString());
            numbers.add(negative ? -val : val);
        }
        // Process * and / first
        for (int i = 0; i < ops.size(); i++) {
            if (ops.get(i) == '*' || ops.get(i) == '/') {
                double a = numbers.get(i);
                double b = numbers.get(i + 1);
                double result = ops.get(i) == '*' ? a * b : a / b;
                numbers.set(i, result);
                numbers.remove(i + 1);
                ops.remove(i);
                i--;
            }
        }
        // Process + and -
        double result = numbers.get(0);
        for (int i = 0; i < ops.size(); i++) {
            if (ops.get(i) == '+') result += numbers.get(i + 1);
            else if (ops.get(i) == '-') result -= numbers.get(i + 1);
        }
        return result;
    }

    private String solveIfMathPrompt(String message, String fallback) {
        String mathSolution = solveMath(message);
        if (mathSolution != null) return mathSolution;
        if (fallback != null) {
            mathSolution = solveMath(fallback);
            if (mathSolution != null) return mathSolution;
        }
        return null;
    }

    // ══════════════════════════════════════════════════════════════
    //  TPS tracking
    // ══════════════════════════════════════════════════════════════
    private long lastTickTime;

    // ══════════════════════════════════════════════════════════════
    //  Lifecycle
    // ══════════════════════════════════════════════════════════════
    @Override
    protected void onEnable(MinecraftClient client) {
        lastTickTime = System.currentTimeMillis();
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        lastTickTime = 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!enabled()) return;
        long now = System.currentTimeMillis();
        if (lastTickTime > 0) {
            long delta = now - lastTickTime;
            if (delta > 0 && delta < 500) {
                double instant = 1000.0 / delta;
                currentServerTps += (Math.min(20.0, instant) - currentServerTps) * 0.1;
            }
        }
        lastTickTime = now;
    }

    private Set<String> getPlayerNames() {
        Set<String> names = new HashSet<>();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null) {
            for (net.minecraft.entity.player.PlayerEntity p : client.world.getPlayers()) {
                names.add(p.getName().getString().toLowerCase(Locale.ROOT));
            }
        }
        return names;
    }

    private static String applyGrammar(String message) {
        String result = message;

        // Capitalize first letter
        if (result.length() > 1 && Character.isLetter(result.charAt(0)) && Character.isLowerCase(result.charAt(0))) {
            // Check if it starts with an intro word
            java.util.regex.Matcher introMatcher = INTRO_PATTERN.matcher(result);
            if (introMatcher.matches()) {
                String intro = introMatcher.group(1);
                result = intro + Character.toUpperCase(introMatcher.group(2).charAt(0)) + introMatcher.group(2).substring(1) + introMatcher.group(3);
            } else {
                result = Character.toUpperCase(result.charAt(0)) + result.substring(1);
            }
        }

        // Add period at end if missing and message is long enough
        if (result.length() > 3) {
            char last = result.charAt(result.length() - 1);
            if (Character.isLetterOrDigit(last) || last == '"' || last == '\'' || last == ')' || last == ']' || last == '}') {
                result += ".";
            }
        }

        // Ensure "i" is capitalized
        result = result.replaceAll("(?i)\\bi\\b(?!')", "I");

        return result;
    }
}
