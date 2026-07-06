package com.astraclient.module.impl.misc;

import com.astraclient.AstraClient;
import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import com.astraclient.module.setting.NumberSetting;
import com.astraclient.module.setting.TextSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

public final class AutoChatGamesModule extends Module {
    private static final Pattern[] EXTRACT_PATTERNS = {
        // 1. Chat Games header + "type the phrase/word: WORD"
        Pattern.compile("(?isu)(?:chat\\s+games|chatgames)[\\s\\S]{0,200}?(?:type|enter|say|write|repeat|copy)\\s+(?:the\\s+)?(?:phrase|word|following|below|this)[\\s:]*[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:\\s|[.,!?;:)]|$)"),
        // 2. Direct "type WORD" command (no chat games header needed)
        Pattern.compile("(?iu)(?:quick!?\\s+)?(?:type|say|enter|write|repeat|copy)\\s+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?\\s+(?:to\\s+)?(?:get|receive|earn|win|within|in\\s+\\d)"),
        // 3. Unscramble / anagram / jumble / rearrange prompts
        Pattern.compile("(?isu)(?:chat\\s+games|chatgames)?[\\s\\S]{0,200}?(?:unscramble|anagram|jumble|rearrange|reorder|scramble|mix\\s*up|shuffle)\\s+(?:the\\s+)?(?:word|phrase|letters?)[\\s:]*[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:\\s|[.,!?;:)]|$)"),
        // 4. Math: solve/calculate/evaluate/compute X
        Pattern.compile("(?iu)(?:solve|calculate|evaluate|compute|what\\s+is)\\s*[:\\s]+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 5. Math expression with "= ?" or "≫"
        Pattern.compile("(?iu)(\\d+(?:\\.\\d+)?\\s*(?:[+\\-*/x^]|plus|minus|times|divided\\s+by|multiplied\\s+by|mod|exponent)\\s*\\d+(?:\\s*(?:[+\\-*/x^]|plus|minus|times|divided\\s+by|mod|exponent)\\s*\\d+)*)\\s*=\\s*\\?"),
        // 6. "≫ WORD/EXPRESSION" format (U+226B)
        Pattern.compile("[\\u226B]\\s*(\\S+)"),
        // 7. Chat games with WORD on its own line (post-header), or "CHAT GAMES ─── WORD ───"
        Pattern.compile("(?isu)chat\\s*games[\\s\\S]*?[\\n\\r]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)[\"'\\u00BB\\u201C\\u201D]?(?:[\\n\\r]|$)"),
        // 8. Plain "type the word/phrase: WORD" (no chat games prefix)
        Pattern.compile("(?iu)(?:type|enter|say|write|repeat|copy)\\s+(?:the\\s+)?(?:word|phrase|following)[\\s:]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 9. "please type WORD" / "must type WORD" / "type WORD within"
        Pattern.compile("(?iu)(?:please|must)\\s+type[\\s:]+[\"'\\u00BB\\u201C\\u201D]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 10. "You have X seconds to solve: EXPRESSION" - common format
        Pattern.compile("(?iu)(?:you\\s+have|time\\s+limit|seconds?\\s+to)\\s+(?:\\d+\\s+)?(?:seconds?|secs?)\\s+to\\s+(?:solve|answer|type|enter|complete)\\s*[:\\s]+[\"'`]?([^\"'`\\n]{1,100})"),
        // 11. "The word is WORD" / "Answer: WORD" / "Solution: WORD"
        Pattern.compile("(?iu)(?:the\\s+word\\s+is|answer\\s*[:=]|solution\\s*[:=]|type\\s+this)[\\s:]+[\"'`]?([^\"'`\\n]{1,50})"),
        // 13. "Complete: WORD" / "Fill: WORD" / "Enter WORD"
        Pattern.compile("(?iu)(?:complete|fill|enter)\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 14. "WORD === ?" or "WORD = ?"
        Pattern.compile("(?iu)(\\S+?)\\s*={2,3}\\s*\\?"),
        // 15. "What is X?" math prompts
        Pattern.compile("(?iu)what\\s+is\\s+([^?]+)\\?"),
        // 16. Chat games with ">> WORD" or ">>> WORD"
        Pattern.compile("[>]{2,3}\\s+(\\S+)"),
        // 17. "Unscramble: WORD" format
        Pattern.compile("(?iu)unscramble\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 18. "Rearrange: WORD" format
        Pattern.compile("(?iu)rearrange\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 19. Multiple choice: "A) WORD B) WORD"
        Pattern.compile("(?iu)[A-D]\\)\\s*(\\S+?)(?:\\s+[B-D]\\)|$)"),
        // 20. "Solve for X: EXPRESSION"
        Pattern.compile("(?iu)solve\\s+for\\s+\\w+\\s*[:\\s]+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 21. "Calculate EXPRESSION"
        Pattern.compile("(?iu)calculate\\s+(.+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 22. "WORD = ?" simple math
        Pattern.compile("(?iu)(\\d+\\s*[+\\-*/]\\s*\\d+(?:\\s*[+\\-*/]\\s*\\d+)*)\\s*=\\s*\\?"),
        // 23. "Your word: WORD" / "The phrase: WORD"
        Pattern.compile("(?iu)(?:your\\s+word|the\\s+phrase)\\s*[:=]\\s*[\"'`]?([^\"'`\\n]{1,50})"),
        // 24. Server-specific: "RizzMines", "RizzMiner", etc. chat games
        Pattern.compile("(?iu)(?:rizzmines?|rizzminer?)[\\s\\S]*?[\"'`]?(\\S+?)[\"'`]?(?:\\s|$)"),
        // 25. "In X seconds: WORD"
        Pattern.compile("(?iu)in\\s+\\d+\\s+seconds?\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 26. "Quick! Type WORD"
        Pattern.compile("(?iu)quick!?\\s+(?:type|enter|say)\\s+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 27. "Type the following: WORD"
        Pattern.compile("(?iu)type\\s+the\\s+following\\s*[:\\s]+[\"'`]?([^\"'`\\n]{1,50})"),
        // 28. "Write: WORD" / "Say: WORD"
        Pattern.compile("(?iu)(?:write|say)\\s*[:\\s]+[\"'`]?(\\S+?)(?:[\"'.,!?;:)]|\\s|$)"),
        // 29. Quote marks with unicode + backtick
        Pattern.compile("(?iu)(?:(?:type|say|enter|write|repeat|copy|word|phrase|answer|solution)\\s*[:\\s])?[\"'`\\u201C\\u201D\\u201E\\u201F\\u00AB\\u00BB]\\s*(\\S+?)\\s*[\"'`\\u201C\\u201D\\u201E\\u201F\\u00AB\\u00BB]"),
        // 30. Unreverse the word: WORD (backtick or quote wrapped)
        Pattern.compile("(?iu)unreverse\\s+(?:the\\s+)?(?:word|phrase|text|string|below|following)\\s*[:\\s]*[\"'`\\u201C\\u201D]*\\s*(\\S+?)\\s*[\"'`\\u201C\\u201D]*"),
    };

    private static final Map<String, String> ANAGRAM_MAP = buildAnagramMap();
    private static final Set<String> FILLOUT_WORDS = buildFilloutWordSet();

    private static Set<String> buildFilloutWordSet() {
        Set<String> words = new HashSet<>();
        for (String word : ANAGRAM_MAP.values()) {
            words.add(word.toLowerCase());
        }
        return words;
    }

    private static Map<String, String> buildAnagramMap() {
        Map<String, String> m = new HashMap<>();
        String[] words = {
            // ── Minecraft blocks ──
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
            "dried", "block", "sponge", "lamp", "sea", "pickle",
            "sculk", "shrieker", "sensor", "catalyst", "vein",
            "copper", "exposed", "weathered", "oxidized", "waxed",
            "cut", "chiseled", "polished", "smooth", "mossy",
            "cracked", "infested", "petrified", "reinforced",
            "glass", "pane", "iron", "bars", "fence", "gate",
            "wall", "door", "trapdoor", "pressure", "plate",
            "button", "lever", "tripwire", "hook", "target",
            "observer", "piston", "sticky", "repeater", "comparator",
            "hopper", "dropper", "dispenser", "lectern", "composter",
            "cauldron", "brewing", "stand", "beacon", "conduit",
            "respawn", "lodestone", "scaffold", "ladder",
            "painting", "item", "frame", "glow", "armor", "stand",
            "flower", "pot", "skull", "head", "banner", "pattern",
            // ── Minecraft items ──
            "sword", "pickaxe", "axe", "shovel", "hoe", "weapon",
            "helmet", "chestplate", "leggings", "boots", "armor",
            "shield", "bow", "crossbow", "arrow", "trident",
            "fishing", "rod", "carrot", "potato", "beetroot",
            "berries", "apple", "golden", "enchanted", "bread",
            "steak", "chicken", "pork", "mutton", "rabbit",
            "stew", "soup", "suspicious", "pie", "cake", "cookie",
            "potion", "lingering", "splash", "tipped", "glass",
            "bottle", "water", "lava", "bucket", "milk", "bowl",
            "stick", "string", "feather", "gunpowder", "leather",
            "paper", "book", "quill", "map", "compass", "clock",
            "shears", "flint", "steel", "brush", "spyglass",
            "totem", "undying", "elytra", "firework", "rocket",
            "saddle", "lead", "name", "tag", "dye", "ink",
            "glowstone", "dust", "blaze", "rod", "powder", "ghast",
            "tear", "magma", "cream", "slimeball", "ender",
            "shulker", "shell", "prismarine", "shard", "crystal",
            "nautilus", "heart", "scute", "armadillo",
            "bone", "meal", "string", "spider", "eye", "fermented",
            "rabbit", "foot", "golden", "carrot", "speckled",
            "melon", "sugar", "glistering", "blaze", "nether",
            "wart", "phantom", "membrane", "honey", "bottle",
            "fermented", "spider", "eye", "suspicious",
            // ── Minecraft mobs ──
            "spider", "skeleton", "zombie", "creeper", "phantom",
            "enderman", "witch", "slime", "magma", "cube",
            "blaze", "ghast", "piglin", "zombified", "hoglins",
            "strider", "warden", "ravager", "vex", "pillager",
            "evoker", "vindicator", "illusioner", "drowned",
            "husk", "stray", "skeleton", "horse", "skeleton",
            "zombie", "villager", "iron", "golem", "snowman",
            "bat", "bee", "cat", "chicken", "cow", "donkey",
            "fox", "frog", "goat", "horse", "llama", "mule",
            "ocelot", "panda", "parrot", "pig", "rabbit", "sheep",
            "turtle", "wolf", "axolotl", "camel", "sniffer",
            "allay", "tadpole", "wandering", "trader",
            "cod", "salmon", "tropical", "pufferfish", "dolphin",
            "squid", "glow", "squid",
            // ── Minecraft biomes ──
            "plains", "desert", "forest", "taiga", "jungle",
            "swamp", "savanna", "badlands", "snowy", "tundra",
            "ice", "spikes", "ocean", "river", "lake", "beach",
            "mountain", "hills", "valley", "cave", "ravine",
            "grove", "meadow", "cherry", "mangrove", "bamboo",
            "dark", "oak", "birch", "spruce", "acacia", "jungle",
            "mushroom", "field", "nether", "wastes", "soulsand",
            "basalt", "deltas", "crimson", "warped", "end",
            "highlands", "midlands", "barrens", "small",
            "island", "deep", "lukewarm", "warm", "cold",
            "frozen", "stony", "windswept", "eroded",
            // ── Minecraft enchantments ──
            "sharpness", "smite", "bane", "arthropods",
            "efficiency", "haste", "fortune", "silk", "touch",
            "unbreaking", "protection", "fire", "projectile",
            "blast", "feather", "falling", "respiration",
            "aqua", "affinity", "thorns", "depth", "strider",
            "swift", "sneak", "looting", "sweeping", "edge",
            "knockback", "flame", "infinity", "power", "punch",
            "loyalty", "riptide", "channeling", "impaling",
            "multishot", "piercing", "quick", "charge",
            "mending", "curse", "vanishing", "binding",
            "soul", "speed", "soulspeed",
            // ── Minecraft structures ──
            "village", "pillager", "outpost", "temple", "jungle",
            "desert", "pyramid", "igloo", "swamp", "hut",
            "dungeon", "mineshaft", "stronghold", "fortress",
            "bastion", "ruins", "ocean", "monument", "shipwreck",
            "buried", "treasure", "ruined", "portal", "nether",
            "end", "city", "ancient", "city", "trail",
            "mansion", "woodland", "witch", "hut",
            // ── Colors ──
            "red", "blue", "green", "yellow", "orange", "purple",
            "pink", "brown", "black", "white", "gray", "grey",
            "cyan", "magenta", "lime", "olive", "navy", "teal",
            "aqua", "gold", "silver", "bronze", "copper", "brass",
            "scarlet", "crimson", "violet", "indigo", "turquoise",
            "maroon", "beige", "lavender", "coral", "rose",
            "ruby", "sapphire", "emerald", "amethyst", "topaz",
            "ivory", "ebony", "charcoal", "cobalt", "jade",
            "platinum", "rainbow",
            // ── Directions ──
            "north", "south", "east", "west", "left", "right",
            "up", "down", "above", "below", "front", "back",
            "center", "middle", "corner", "side", "across",
            "around", "through", "forward", "backward",
            "inside", "outside", "beneath", "beyond",
            "horizontal", "vertical", "diagonal", "straight",
            "northeast", "northwest", "southeast", "southwest",
            // ── Numbers, quantities ──
            "zero", "one", "two", "three", "four", "five", "six",
            "seven", "eight", "nine", "ten", "eleven", "twelve",
            "twenty", "thirty", "forty", "fifty", "sixty",
            "seventy", "eighty", "ninety", "hundred", "thousand",
            "million", "billion", "first", "second", "third",
            "single", "double", "triple", "quadruple",
            "half", "whole", "many", "few", "several", "couple",
            "dozen", "score", "none", "empty", "full",
            "minimum", "maximum", "average", "total", "count",
            // ── Food & drink ──
            "apple", "banana", "cherry", "orange", "lemon", "lime",
            "grape", "peach", "pear", "plum", "apricot", "mango",
            "melon", "berry", "kiwi", "papaya", "fig", "date",
            "coconut", "almond", "walnut", "peanut", "cashew",
            "bread", "butter", "cheese", "egg", "milk", "cream",
            "yogurt", "pizza", "pasta", "rice", "beans", "tofu",
            "salad", "soup", "stew", "curry", "sauce", "gravy",
            "potato", "tomato", "onion", "garlic", "ginger",
            "pepper", "salt", "sugar", "honey", "syrup", "jam",
            "meat", "beef", "chicken", "pork", "lamb", "fish",
            "shrimp", "crab", "lobster", "tuna", "cod", "bass",
            "cake", "cookie", "pie", "muffin", "donut", "bagel",
            "waffle", "pancake", "toast", "cereal", "oatmeal",
            "chocolate", "vanilla", "caramel", "toffee", "candy",
            "coffee", "tea", "juice", "water", "milk", "soda",
            "steak", "burger", "fries", "taco", "burrito",
            "sandwich", "wrap", "noodle", "dumpling", "sushi",
            "popcorn", "pretzel", "nachos", "salsa", "guacamole",
            // ── Animals ──
            "dog", "cat", "bird", "fish", "horse", "cow", "pig",
            "sheep", "goat", "duck", "chicken", "turkey", "hen",
            "rooster", "rabbit", "mouse", "rat", "hamster",
            "gerbil", "guinea", "pig", "ferret", "hedgehog",
            "turtle", "frog", "toad", "snake", "lizard", "gecko",
            "parrot", "canary", "finch", "sparrow", "eagle",
            "hawk", "falcon", "owl", "raven", "crow", "robin",
            "swan", "goose", "duck", "pigeon", "dove",
            "lion", "tiger", "bear", "wolf", "fox", "deer",
            "moose", "elk", "bison", "buffalo", "zebra",
            "giraffe", "elephant", "rhino", "hippo", "camel",
            "monkey", "ape", "gorilla", "chimp", "lemur",
            "kangaroo", "koala", "panda", "sloth", "otter",
            "beaver", "raccoon", "skunk", "squirrel", "chipmunk",
            "bat", "dolphin", "whale", "shark", "seal", "walrus",
            "octopus", "squid", "jellyfish", "seahorse", "starfish",
            "crab", "lobster", "shrimp", "snail", "slug", "worm",
            "ant", "bee", "wasp", "beetle", "butterfly", "moth",
            "dragonfly", "fly", "mosquito", "spider", "scorpion",
            "ladybug", "cricket", "grasshopper", "firefly",
            "penguin", "flamingo", "peacock", "ostrich", "emu",
            "parrot", "macaw", "toucan", "woodpecker", "hummingbird",
            "axolotl", "capybara", "meerkat", "platypus", "armadillo",
            // ── Nature, weather ──
            "sun", "moon", "star", "sky", "cloud", "rain", "snow",
            "wind", "storm", "thunder", "lightning", "fog", "mist",
            "rainbow", "sunrise", "sunset", "dawn", "dusk",
            "twilight", "midnight", "noon", "morning", "evening",
            "spring", "summer", "autumn", "winter", "season",
            "weather", "climate", "temperature", "humid", "dry",
            "hot", "cold", "warm", "cool", "frozen", "icy",
            "forest", "ocean", "river", "lake", "sea", "mountain",
            "hill", "valley", "cave", "desert", "island", "beach",
            "coast", "shore", "cliff", "rock", "stone", "pebble",
            "soil", "sand", "clay", "mud", "dust", "earth",
            "plant", "tree", "flower", "leaf", "root", "branch",
            "seed", "grass", "weed", "vine", "moss", "fern",
            "bush", "shrub", "log", "trunk", "bark", "thorn",
            "petal", "pollen", "bloom", "blossom", "petal",
            "garden", "field", "meadow", "jungle", "swamp",
            "pond", "spring", "waterfall", "creek", "stream",
            "wave", "tide", "current", "flood", "drought",
            "volcano", "earthquake", "avalanche", "landslide",
            "planet", "comet", "asteroid", "meteor", "eclipse",
            "constellation", "galaxy", "universe", "nebula",
            // ── Body parts ──
            "head", "face", "eye", "ear", "nose", "mouth", "lip",
            "tooth", "tongue", "chin", "cheek", "jaw", "neck",
            "shoulder", "arm", "elbow", "wrist", "hand", "finger",
            "thumb", "knuckle", "nail", "chest", "back", "spine",
            "waist", "hip", "leg", "knee", "ankle", "foot", "toe",
            "heel", "skin", "bone", "muscle", "heart", "brain",
            "blood", "vein", "nerve", "joint",
            // ── Clothing, accessories ──
            "shirt", "pants", "shorts", "dress", "skirt", "coat",
            "jacket", "sweater", "hoodie", "vest", "suit", "tie",
            "sock", "shoe", "boot", "sandal", "slipper", "heel",
            "hat", "cap", "hood", "mask", "belt", "glove", "ring",
            "necklace", "bracelet", "watch", "glasses", "goggles",
            "scarf", "shawl", "robe", "gown", "uniform", "armor",
            "pocket", "button", "zipper", "buckle", "lace",
            // ── Places, buildings ──
            "house", "home", "building", "apartment", "hotel",
            "school", "office", "hospital", "library", "museum",
            "church", "temple", "castle", "palace", "fortress",
            "tower", "bridge", "road", "street", "highway",
            "path", "trail", "alley", "square", "market",
            "store", "shop", "mall", "bank", "theater", "cinema",
            "stadium", "arena", "park", "garden", "farm", "barn",
            "factory", "warehouse", "station", "airport", "dock",
            "harbor", "bridge", "tunnel", "wall", "gate", "door",
            "window", "floor", "ceiling", "roof", "stairs",
            "basement", "attic", "balcony", "porch", "patio",
            "garage", "shed", "barn", "cabin", "cottage", "shack",
            "village", "town", "city", "capital", "kingdom",
            "country", "island", "peninsula", "continent",
            "province", "district", "neighborhood", "suburb",
            "square", "plaza", "fountain", "monument", "statue",
            // ── Sports, games, hobbies ──
            "soccer", "football", "baseball", "basketball", "tennis",
            "golf", "hockey", "volleyball", "rugby", "cricket",
            "badminton", "pingpong", "boxing", "wrestling", "fencing",
            "swimming", "running", "cycling", "skiing", "skating",
            "surfing", "diving", "climbing", "hiking", "jogging",
            "yoga", "dance", "gym", "fitness", "exercise",
            "chess", "checkers", "dominoes", "cards", "poker",
            "bingo", "lotto", "puzzle", "riddle", "trivia",
            "dice", "board", "game", "video", "arcade", "console",
            "paint", "draw", "sketch", "color", "craft", "knit",
            "sew", "quilt", "wood", "metal", "clay", "pottery",
            "cook", "bake", "grill", "garden", "plant", "photo",
            "camp", "fish", "hunt", "read", "write", "sing",
            // ── Technology, science ──
            "computer", "laptop", "tablet", "phone", "screen",
            "keyboard", "mouse", "printer", "speaker", "camera",
            "microphone", "headphone", "charger", "cable", "wire",
            "battery", "power", "energy", "electric", "solar",
            "robot", "drone", "rocket", "satellite", "laser",
            "magnet", "motor", "engine", "turbine", "generator",
            "circuit", "chip", "sensor", "transistor", "diode",
            "device", "gadget", "tool", "machine", "appliance",
            "network", "server", "router", "modem", "signal",
            "data", "code", "program", "software", "website",
            "email", "login", "password", "virus", "hacker",
            "cloud", "backup", "memory", "storage", "upload",
            "download", "stream", "buffer", "cache", "cookie",
            "science", "lab", "experiment", "chemical", "atom",
            "molecule", "element", "compound", "formula", "acid",
            "base", "metal", "gas", "liquid", "solid", "plasma",
            "telescope", "microscope", "scale", "beaker",
            "gravity", "force", "motion", "energy", "velocity",
            "physics", "biology", "chemistry", "geology",
            // ── Music, art, entertainment ──
            "music", "song", "melody", "rhythm", "beat", "note",
            "guitar", "piano", "drums", "violin", "flute", "harp",
            "trumpet", "saxophone", "clarinet", "banjo", "harp",
            "radio", "album", "concert", "orchestra", "band",
            "singer", "dancer", "artist", "actor", "movie",
            "film", "show", "stage", "theater", "screen",
            "comedy", "drama", "action", "horror", "romance",
            "cartoon", "animation", "drawing", "painting",
            "canvas", "brush", "palette", "easel", "frame",
            "sculpture", "statue", "clay", "stone", "bronze",
            "art", "gallery", "exhibit", "museum", "show",
            "book", "novel", "story", "poem", "poetry", "prose",
            "chapter", "page", "cover", "title", "author",
            "magic", "trick", "illusion", "spell", "wand",
            "circus", "clown", "juggler", "magician", "acrobat",
            // ── Emotions, traits ──
            "happy", "sad", "angry", "calm", "brave", "shy",
            "proud", "humble", "kind", "cruel", "loyal", "honest",
            "wise", "silly", "funny", "serious", "gentle", "rough",
            "wild", "tame", "smart", "dumb", "rich", "poor",
            "old", "young", "new", "fast", "slow", "big", "small",
            "hot", "cold", "warm", "cool", "soft", "hard",
            "light", "dark", "bright", "dim", "loud", "quiet",
            "sweet", "sour", "bitter", "salty", "spicy", "fresh",
            "clean", "dirty", "wet", "dry", "thick", "thin",
            "long", "short", "high", "low", "deep", "shallow",
            "wide", "narrow", "heavy", "light", "full", "empty",
            "open", "closed", "sharp", "dull", "smooth", "rough",
            "love", "hate", "fear", "hope", "joy", "pain",
            "peace", "war", "life", "death", "birth", "dream",
            // ── Abstract, concepts ──
            "time", "space", "world", "earth", "life", "death",
            "love", "hate", "peace", "war", "hope", "fear",
            "dream", "night", "day", "light", "dark", "good",
            "evil", "right", "wrong", "true", "false", "real",
            "fake", "pure", "free", "safe", "danger", "trust",
            "faith", "luck", "fate", "destiny", "miracle",
            "secret", "mystery", "wonder", "magic", "myth",
            "legend", "story", "history", "future", "past",
            "present", "moment", "memory", "thought", "idea",
            "plan", "goal", "task", "work", "play", "rest",
            "sleep", "wake", "move", "stop", "start", "end",
            "begin", "finish", "simple", "complex", "easy",
            "difficult", "possible", "impossible", "certain",
            "random", "order", "chaos", "silence", "sound",
            "question", "answer", "problem", "solution", "path",
            "choice", "chance", "risk", "reward", "price",
            "value", "worth", "cost", "gain", "loss", "profit",
            "lesson", "class", "school", "teacher", "student",
            "knowledge", "wisdom", "power", "strength", "skill",
            "talent", "gift", "curse", "blessing", "fortune",
            "freedom", "justice", "liberty", "equality",
            // ── Actions, verbs ──
            "run", "walk", "jump", "swim", "fly", "climb",
            "crawl", "slide", "dodge", "chase", "follow", "lead",
            "hide", "seek", "find", "lose", "win", "fight",
            "build", "break", "create", "destroy", "open", "close",
            "give", "take", "bring", "send", "make", "fix",
            "help", "save", "protect", "defend", "attack",
            "catch", "throw", "push", "pull", "lift", "drop",
            "hold", "carry", "move", "stop", "start", "finish",
            "speak", "talk", "tell", "ask", "answer", "call",
            "sing", "dance", "laugh", "smile", "cry", "yell",
            "whisper", "think", "know", "learn", "teach",
            "write", "read", "draw", "paint", "cut", "glue",
            "work", "play", "rest", "sleep", "eat", "drink",
            "cook", "bake", "wash", "clean", "tidy", "fold",
            "wear", "dress", "wash", "grow", "plant", "water",
            "feed", "pet", "train", "ride", "drive", "sail",
            "explore", "travel", "visit", "stay", "leave",
            "enter", "exit", "return", "arrive", "depart",
            "wait", "hurry", "rush", "slow", "speed", "race",
            "compete", "practice", "train", "improve", "master",
            // ── Time, calendar ──
            "year", "month", "week", "day", "hour", "minute",
            "second", "moment", "instant", "eternity", "forever",
            "never", "always", "often", "sometimes", "rarely",
            "early", "late", "soon", "later", "now", "then",
            "today", "yesterday", "tomorrow", "tonight",
            "morning", "afternoon", "evening", "midnight",
            "dawn", "dusk", "noon", "night", "daytime",
            "monday", "tuesday", "wednesday", "thursday",
            "friday", "saturday", "sunday", "weekend",
            "january", "february", "march", "april", "may",
            "june", "july", "august", "september", "october",
            "november", "december", "annual", "monthly",
            "weekly", "daily", "hourly", "seasonal",
            "past", "present", "future", "ancient", "modern",
            "new", "old", "young", "current", "previous",
            "next", "last", "first", "final", "initial",
            // ── Chat game specific ──
            "lootbox", "password", "welcome", "hacker", "killer",
            "winner", "player", "server", "guild", "party",
            "friend", "trade", "challenge", "complete", "reward",
            "victory", "defeat", "rainbow", "unicorn", "dragon",
            "phoenix", "tiger", "panda", "frozen", "blazing",
            "shadow", "hunter", "legend", "mythic", "rare",
            "epic", "common", "explosion", "lightning", "thunder",
            "frost", "flame", "building", "bridge", "castle",
            "fortress", "garden", "journey", "adventure", "quest",
            "mission", "battle", "villager", "trader", "butcher",
            "librarian", "harvest", "shelter", "weapon", "beacon",
            "carver", "banner", "pattern", "striker", "hollow",
            "pyramid", "monster", "fossil", "artefact",
            "treasure", "dungeon", "shrine", "armorer",
            "toolsmith", "weaponsmith", "cleric", "farmer",
            "fisherman", "fletcher", "leather", "mason",
            "shepherd", "cartographer", "nitwit", "hero",
            "champion", "warrior", "knight", "wizard", "mage",
            "rogue", "ranger", "paladin", "necromancer",
            "demon", "angel", "ghost", "spirit", "zombie",
            "skeleton", "phantom", "witch", "warlock", "shaman",
            "druid", "hunter", "assassin", "bandit", "thief",
            "pirate", "viking", "ninja", "samurai", "gladiator",
            "arena", "tournament", "duel", "champion", "trophy",
            "medal", "ribbon", "badge", "award", "honor",
            "glory", "fame", "reputation", "status", "rank",
            "level", "experience", "points", "score", "grade",
            "classic", "retro", "modern", "future", "ancient",
            "elder", "young", "golden", "silver", "bronze",
            "crystal", "shiny", "glowing", "radiant", "bright",
            "darkness", "twilight", "shadow", "light", "dawn",
            "winter", "spring", "summer", "autumn", "harvest",
            "festival", "carnival", "parade", "party", "dance",
            "music", "rhythm", "concert", "magic", "spell",
            "crystal", "element", "nature", "spirit",
            "phoenix", "griffin", "pegasus", "centaur", "mermaid",
            "dragon", "wyvern", "basilisk", "chimera", "golem",
            "titan", "giant", "dwarf", "elf", "fairy", "orc",
            "goblin", "troll", "ogre", "gnome", "imp",
            "angel", "demon", "devil", "seraph", "cherub",
            "valkyrie", "banshee", "harpy", "sphinx", "minotaur",
            "medusa", "kraken", "leviathan", "behemoth", "hydra",
            "slime", "blob", "ooze", "sludge", "mold",
            "cactus", "rose", "lily", "daisy", "tulip",
            "orchid", "lotus", "iris", "poppy", "violet",
            "asteroid", "comet", "meteor", "nebula", "galaxy",
            "cosmos", "orbit", "planet", "saturn", "mars",
            "venus", "jupiter", "mercury", "neptune", "pluto",
            "tropical", "exotic", "paradise", "utopia", "eden",
            "oasis", "lagoon", "atoll", "reef", "cove",
            "biscuit", "muffin", "scone", "brownie", "fudge",
            "caramel", "toffee", "licorice", "marshmallow",
            "pecan", "pistachio", "hazelnut", "macadamia",
            "apricot", "nectarine", "tangerine", "clementine",
            "avocado", "eggplant", "zucchini", "broccoli",
            "cauliflower", "cucumber", "radish", "turnip",
            "celery", "lettuce", "spinach", "kale", "chard",
            "parsley", "cilantro", "oregano", "rosemary", "thyme",
            "basil", "mint", "peppermint", "lavender", "sage",
            "cinnamon", "nutmeg", "clove", "vanilla", "anise",
            "bamboo", "willow", "cedar", "pine", "oak", "maple",
            "ebony", "teak", "mahogany", "walnut", "cherry",
            "carriage", "wagon", "chariot", "sleigh", "canoe",
            "kayak", "raft", "dinghy", "yacht", "cruise",
            "anchor", "rudder", "mast", "sail", "deck",
            "cabin", "galley", "bridge", "helm", "hull",
            "captain", "sailor", "pirate", "admiral", "crew",
            "compass", "sextant", "chart", "voyage", "voyager",
            "lantern", "candle", "torch", "lantern", "beacon",
            "signal", "flare", "rocket", "firework", "sparkle",
            "glitter", "shimmer", "twinkle", "gleam", "glow",
            "tunnel", "cavern", "grotto", "chasm", "abyss",
            "precipice", "summit", "peak", "crest", "ridge",
            "plateau", "canyon", "ravine", "gorge", "valley",
            "meadow", "prairie", "steppe", "tundra", "taiga",
            "savanna", "wetland", "estuary", "delta", "fjord",
            "glacier", "iceberg", "permafrost", "tropics",
            "equator", "hemisphere", "latitude", "longitude",
            "horizon", "zenith", "nadir", "apex", "base",
            "spiral", "helix", "vortex", "whirlpool", "cyclone",
            "hurricane", "typhoon", "blizzard", "squall", "gale",
            "breeze", "gust", "draft", "current", "drift",
            "harvest", "bounty", "plenty", "abundance", "feast",
            "famine", "poverty", "wealth", "fortune", "treasure",
            "crown", "scepter", "throne", "kingdom", "queendom",
            "prince", "princess", "duke", "duchess", "baron",
            "count", "earl", "lord", "lady", "sir", "dame",
            "noble", "royal", "imperial", "majesty", "highness",
            "peasant", "serf", "servant", "page", "squire",
            "jester", "fool", "minstrel", "bard", "poet",
            "mosaic", "fresco", "tapestry", "stained", "glass",
            "gargoyle", "spire", "dome", "arch", "column",
            "aisle", "nave", "altar", "pew", "choir",
            "monastery", "convent", "chapel", "cathedral",
            "oracle", "prophet", "sage", "seer", "mystic",
            "ritual", "ceremony", "offering", "sacrifice", "chant",
            "symbol", "emblem", "totem", "icon", "token",
            "amulet", "talisman", "relic", "artifact", "charm",
            "shield", "buckler", "aegis", "armor", "cuirass",
            "gauntlet", "greave", "vambrace", "pauldron", "helm",
            "visor", "plume", "crest", "insignia", "standard",
            "banner", "flag", "pennant", "ensign", "colors",
            "lantern", "candle", "brazier", "torch", "campfire",
            "forge", "anvil", "hammer", "tongs", "chisel",
            "plow", "scythe", "hoe", "shovel", "pickaxe",
            "ladder", "scaffold", "pulley", "winch", "crane",
            "saddle", "bridle", "reins", "stirrup", "harness",
            "caravan", "convoy", "procession", "parade", "march",
            "bivouac", "encampment", "barracks", "garrison", "fort",
            "citadel", "bastion", "rampart", "bulwark", "palisade",
            "moat", "drawbridge", "portcullis", "battlement",
            "turret", "lookout", "sentry", "guard", "watchtower",
            "dungeon", "dungeon", "oubliette", "cell", "prison",
            "shackle", "chain", "manacle", "fetter", "bond",
            "potion", "elixir", "tincture", "tonic", "serum",
            "herb", "root", "extract", "essence", "oil",
            "ointment", "salve", "balm", "poultice", "compress",
            "bandage", "splint", "sling", "crutch", "stretcher",
            "plague", "pestilence", "fever", "blight", "curse",
            "miracle", "cure", "remedy", "antidote", "vaccine",
            "medallion", "pendant", "locket", "brooch", "pin",
            "diadem", "tiara", "coronet", "circlet", "crown",
            "jewel", "gemstone", "diamond", "sapphire", "ruby",
            "chrysolite", "beryl", "jade", "onyx", "opal",
            "moonstone", "sunstone", "starstone", "bloodstone",
            "fibula", "brooch", "torc", "armlet", "anklet",
            "papyrus", "parchment", "vellum", "scroll", "tablet",
            "rune", "glyph", "hieroglyph", "cuneiform", "letter",
            // ── Common unscramble words ──
            "aboard", "above", "absent", "accept", "across", "admit",
            "adopt", "adult", "after", "again", "agent", "agree",
            "ahead", "alarm", "album", "alert", "alien", "align",
            "alive", "allow", "alone", "along", "alter", "among",
            "angel", "anger", "angle", "ankle", "apart", "apple",
            "apply", "arena", "argue", "arise", "armor", "army",
            "aroma", "array", "arrow", "aside", "asset", "avoid",
            "award", "aware", "awful", "bacon", "badge", "basic",
            "basin", "basis", "batch", "beach", "beard", "beast",
            "begin", "being", "below", "bench", "berry", "birth",
            "black", "blade", "blame", "blank", "blast", "blaze",
            "bleed", "blend", "bless", "blind", "block", "blood",
            "bloom", "board", "boast", "bomb", "bonus", "boost",
            "booth", "bound", "brain", "brand", "brave", "bread",
            "break", "breed", "brick", "bride", "brief", "bring",
            "broad", "brook", "brown", "brush", "buddy", "build",
            "bunch", "burst", "cabin", "cable", "camel", "candy",
            "cargo", "carry", "catch", "cause", "cave", "chain",
            "chair", "chalk", "charm", "chart", "chase", "cheap",
            "check", "cheek", "cheer", "chess", "chest", "chick",
            "chief", "child", "chill", "china", "choir", "chunk",
            "civic", "civil", "claim", "clash", "class", "clean",
            "clear", "clerk", "click", "climb", "cling", "clock",
            "close", "cloth", "cloud", "coach", "coast", "cocoa",
            "colon", "color", "comet", "comic", "corner", "cost",
            "couch", "could", "count", "court", "cover", "crack",
            "craft", "crane", "crash", "cream", "creek", "crime",
            "crisp", "cross", "crowd", "crown", "crush", "cubic",
            "curve", "cycle", "daily", "dairy", "dance", "debut",
            "decay", "delay", "delta", "dense", "depth", "derby",
            "desk", "devil", "diary", "dirty", "ditch", "dizzy",
            "donor", "doubt", "dough", "draft", "drain", "drama",
            "drank", "drape", "draw", "drawn", "dread", "dream",
            "dress", "dried", "drift", "drill", "drink", "drive",
            "drone", "drool", "drops", "drove", "drown", "drum",
            "drunk", "dying", "eager", "eagle", "early", "earth",
            "eight", "elder", "elect", "elite", "empty", "enemy",
            "enjoy", "enter", "entry", "equal", "equip", "error",
            "essay", "event", "every", "evict", "exact", "exile",
            "exist", "extra", "fable", "facet", "faith", "fancy",
            "fatal", "fault", "feast", "fence", "ferry", "fetch",
            "fever", "fiber", "field", "fiery", "fifth", "fifty",
            "fight", "final", "first", "fixed", "flame", "flash",
            "fleet", "flesh", "flick", "fling", "float", "flock",
            "flood", "floor", "flora", "flour", "fluid", "flush",
            "flute", "focal", "focus", "force", "forge", "fort",
            "forth", "forum", "fossil", "found", "frame", "frank",
            "fraud", "fresh", "front", "frost", "froze", "fruit",
            "fully", "funny", "ghost", "giant", "giddy", "gift",
            "given", "glad", "gland", "glare", "glass", "glide",
            "globe", "gloom", "glory", "gloss", "glove", "going",
            "goose", "grain", "grand", "grant", "grape", "graph",
            "grasp", "grass", "grave", "great", "green", "greet",
            "grill", "grind", "groom", "gross", "group", "grove",
            "grown", "guard", "guess", "guest", "guide", "guild",
            "guilt", "gully", "gum", "habit", "hands", "handy",
            "happy", "harsh", "haste", "haunt", "haven", "heart",
            "heavy", "hedge", "hello", "hence", "herbs", "hobby",
            "honor", "horse", "hotel", "house", "hover", "human",
            "humor", "hurry", "husky", "ideal", "image", "imply",
            "index", "indie", "infra", "ingot", "inner", "input",
            "irony", "ivory", "jewel", "joint", "jolly", "judge",
            "juice", "kebab", "knife", "knock", "known", "label",
            "labor", "large", "laser", "later", "laugh", "layer",
            "learn", "lease", "least", "leave", "legal", "lemon",
            "level", "lever", "light", "limit", "linen", "liver",
            "local", "logic", "loose", "lords", "lucky", "lunar",
            "lunch", "lying", "lyric", "magic", "major", "maker",
            "manor", "maple", "march", "mayor", "media", "mercy",
            "merge", "merit", "merry", "metal", "meter", "might",
            "minor", "minus", "mirth", "model", "money", "month",
            "moral", "motor", "mount", "mouse", "mouth", "movie",
            "music", "naive", "nasty", "naval", "nerve", "never",
            "night", "noble", "noise", "north", "noted", "novel",
            "nurse", "nylon", "occur", "ocean", "offer", "often",
            "olive", "onion", "onset", "opera", "orbit", "order",
            "organ", "other", "ought", "outer", "owner", "oxide",
            "ozone", "paint", "panel", "panic", "paper", "party",
            "pasta", "paste", "patch", "pause", "peace", "pearl",
            "penny", "perch", "peril", "perky", "permit", "phase",
            "phone", "photo", "piano", "piece", "pilot", "pinch",
            "pixel", "pizza", "place", "plain", "plane", "plant",
            "plate", "plaza", "plead", "pluck", "plumb", "plume",
            "plump", "plunge", "point", "polar", "pound", "power",
            "press", "pride", "prime", "prince", "print", "prior",
            "prism", "prize", "probe", "proof", "prose", "proud",
            "prove", "psalm", "pulse", "punch", "pupil", "purse",
            "queen", "query", "quest", "queue", "quick", "quiet",
            "quite", "quote", "radar", "radio", "raise", "rally",
            "ranch", "range", "rapid", "ratio", "reach", "react",
            "realm", "rebel", "reign", "relax", "reply", "rider",
            "ridge", "rifle", "right", "rigid", "rival", "river",
            "robin", "robot", "rocky", "roman", "roost", "rough",
            "round", "route", "royal", "rugby", "ruler", "rural",
            "sadly", "saint", "salad", "salon", "sandy", "sauce",
            "scale", "scalp", "scare", "scene", "scent", "scope",
            "score", "scout", "scrap", "sense", "serve", "setup",
            "seven", "shade", "shaft", "shake", "shall", "shame",
            "shape", "share", "shark", "sharp", "shave", "shawl",
            "sheep", "sheer", "sheet", "shelf", "shell", "shift",
            "shine", "shirt", "shock", "shore", "short", "shout",
            "shove", "shrub", "sight", "sigma", "silky", "since",
            "sixth", "sixty", "skate", "skill", "skull", "slash",
            "slate", "slave", "sleep", "slice", "slide", "slope",
            "small", "smart", "smell", "smile", "smith", "smoke",
            "snack", "snake", "solar", "solid", "solve", "sorry",
            "sound", "south", "space", "spare", "spark", "speak",
            "spear", "spend", "spent", "spice", "spill", "spine",
            "spite", "split", "spoke", "spoon", "sport", "spray",
            "squad", "stack", "staff", "stage", "stain", "stair",
            "stake", "stale", "stall", "stamp", "stand", "stark",
            "stare", "start", "state", "stays", "steal", "steam",
            "steel", "steep", "steer", "stern", "stick", "stiff",
            "still", "stock", "stole", "stone", "stood", "stool",
            "store", "storm", "story", "stove", "strap", "straw",
            "stray", "strip", "stuck", "study", "stuff", "style",
            "sugar", "suite", "sunny", "super", "surge", "swamp",
            "swan", "sweat", "sweep", "sweet", "swept", "swift",
            "swing", "sword", " swore", "sworn", "syrup", "table",
            "tackle", "taste", "taxi", "teach", "teeth", "tesla",
            "thank", "theft", "their", "theme", "there", "thick",
            "thief", "thing", "think", "third", "thorn", "those",
            "three", "threw", "throw", "thumb", "tiger", "tight",
            "timer", "tired", "title", "toast", "today", "token",
            "total", "touch", "tough", "towel", "tower", "toxic",
            "trace", "track", "trade", "trail", "train", "trait",
            "trash", "treat", "trend", "trial", "tribe", "trick",
            "troop", "truck", "truly", "trunk", "trust", "truth",
            "tumor", "twice", "twist", "ultra", "uncle", "under",
            "union", "unite", "unity", "until", "upper", "upset",
            "urban", "usage", "usual", "utter", "valid", "valor",
            "value", "valve", "vapor", "vault", "venue", "verse",
            "video", "vigor", "villa", "vinyl", "viral", "virus",
            "visit", "vista", "vital", "vivid", "vocal", "vodka",
            "voice", "voter", "wagon", "waist", "waste", "watch",
            "water", "weary", "weave", "wedge", "weird", "whale",
            "wheat", "wheel", "where", "which", "while", "white",
            "whole", "whose", "wider", "widow", "width", "witch",
            "woman", "world", "worry", "worse", "worst", "worth",
            "would", "wound", "wrath", "write", "wrong", "wrote",
            "yacht", "yield", "young", "youth", "zebra",
            // ── User-requested words ──
            "prestige", "prestigious", "prestiged", "scramble", "unscramble",
            "anagram", "jumble", "rearrange", "shuffle", "permute",
            "genuine", "authentic", "original", "legitimate", "bona", "fide",
            "economy", "finance", "currency", "treasury", "wealthy",
            "faction", "alliance", "kingdom", "empire", "colony",
            "village", "settlement", "metropolis", "district", "region",
            "captain", "general", "commander", "admiral", "colonel",
            "sergeant", "soldier", "warrior", "knight", "paladin",
            "archer", "mage", "wizard", "sorcerer", "necromancer",
            "assassin", "rogue", "hunter", "ranger", "druid",
            "monk", "bard", "shaman", "warlock", "titan",
            "dungeon", "temple", "shrine", "altar", "sanctuary",
            "artifact", "relic", "totem", "amulet", "crystal",
            "enchant", "augment", "empower", "fortify", "infuse",
            "harvest", "cultivate", "planting", "sow", "reap",
            "veteran", "expert", "master", "grandmaster", "legend",
            "victory", "triumph", "glory", "honor", "prestige",
            "champion", "hero", "elite", "prime", "apex",
            "cosmetic", "costume", "outfit", "apparel", "garment",
            "pet", "mount", "companion", "familiar", "steed",
            "auction", "bazaar", "market", "trade", "barter",
            "donation", "contribute", "sponsor", "patron", "supporter",
            "milestone", "achievement", "challenge", "quest", "mission",
            "objective", "task", "assignment", "contract", "bounty",
            "leaderboard", "ranking", "score", "rating", "standing",
            "season", "pass", "battle", "reward", "token",
            "buff", "nerf", "patch", "update", "hotfix",
            "ability", "passive", "active", "ultimate", "special",
            "cooldown", "duration", "potency", "radius", "range",
            "melee", "ranged", "magic", "elemental", "physical",
            "fire", "ice", "water", "earth", "wind",
            "lightning", "nature", "shadow", "holy", "arcane",
            "resist", "immune", "vulnerable", "weakness", "exposed",
            "critical", "chance", "damage", "defense", "armor",
            "health", "mana", "stamina", "energy", "power",
            "regen", "recovery", "restore", "healing", "shield",
            "absorb", "reflect", "parry", "dodge", "block",
            "stun", "freeze", "slow", "snare", "silence",
            "poison", "bleed", "burn", "frost", "curse",
            "haste", "swift", "quick", "rapid", "fast",
            "inventory", "backpack", "pouch", "satchel", "container",
            "furniture", "decoration", "furnishing", "ornament", "trophy",
            "gadget", "device", "mechanism", "contraption", "engine",
            "laboratory", "workshop", "studio", "forge", "kiln",
            "expedition", "voyage", "journey", "adventure", "exploration",
            "profession", "crafting", "gathering", "fishing", "mining",
            "alchemy", "cooking", "brewing", "enchanting", "runecrafting",
            "teleport", "recall", "waypoint", "checkpoint", "portal",
            "guild", "clan", "squad", "party", "group",
            "chat", "message", "whisper", "reply", "respond",
            "emote", "gesture", "dance", "wave", "greet",
            "friend", "foe", "rival", "enemy", "ally",
            "gems", "gems", "jewel", "pearl", "amber",
            "coral", "flame", "frost", "blaze", "shard",
            "crate", "trash", "junk", "scrap", "waste",
            "bloom", "thorn", "vine", "fern", "moss",
            "bark", "twig", "root", "leaf", "seed",
            "wick", "wax", "tallow", "soot", "ash",
            "soap", "soda", "salt", "sugar", "spice",
            "silk", "wool", "felt", "hide", "skin",
            "claw", "fang", "beak", "tail", "paw",
            "nest", "den", "lair", "cave", "hive",
            "weep", "wept", "shed", "sheds", "bleed",
            "ache", "sore", "pain", "hurt", "wound",
            "heal", "cure", "mend", "fix", "soothe",
            "grim", "dire", "dour", "glum", "bleak",
            "glee", "mirth", "joll", "jolly", "merry",
            "wary", "leer", "sly", "shy", "bold",
            "rash", "wild", "tame", "meek", "mild",
            "damp", "moist", "humid", "dry", "arid",
            "bald", "hairy", "shag", "bush", "trim",
            "slim", "thin", "thick", "plump", "lean",
            "bent", "curled", "kink", "wavy", "friz",
            "glow", "gleam", "glimmer", "shimmer", "shine",
            "glide", "slide", "slip", "skid", "slid",
            "hurl", "toss", "fling", "sling", "chuck",
            "poke", "prod", "jab", "nudge", "shove",
            "yank", "tug", "pull", "haul", "drag",
            "lift", "hoist", "raise", "elevate", "lower",
            "haste", "hurry", "rush", "dash", "zoom",
            "creep", "crawl", "inch", "edge", "sneak",
            "snap", "crack", "pop", "snap", "bang",
            "hum", "buzz", "whir", "hiss", "sizz",
            "clap", "slap", "smack", "whack", "thump",
            "knack", "knoll", "knelt", "kneel", "knit",
            "gnat", "gnaw", "gnash", "gnarl", "gong",
            "clog", "snag", "haggle", "wrangle", "tussle",
            "truce", "peace", "calm", "serene", "quiet",
            "mad", "fury", "rage", "wrath", "anger",
            "ague", "fever", "chill", "cold", "flu",
            "lint", "dust", "grime", "muck", "filth",
            "redo", "undo", "remake", "rework", "revamp",
            "alive", "dead", "dying", "fatal", "mortal",
            "birth", "infant", "child", "adult", "elder",
            "sweet", "sour", "bitter", "tangy", "mint",
            "dusk", "dawn", "noon", "eve", "night",
            "tide", "wave", "surf", "foam", "spray",
            "maze", "laby", "trap", "snare", "pit",
            "oath", "pledge", "vow", "swear", "avow",
            "loom", "knit", "spin", "weave", "stitch",
            "hire", "fire", "sack", "oust", "ousted",
            "plead", "beg", "implore", "beseech", "entreat",
            "cheat", "trick", "dupe", "con", "scam",
            "stale", "fresh", "new", "novel", "aged",
            "bleat", "bray", "mew", "purr", "growl",
            "howl", "bark", "yelp", "yap", "woof",
            "twice", "thrice", "double", "triple", "quad",
            "sheer", "steep", "deep", "shallow", "wide",
            "swell", "shrink", "grow", "wane", "dwindle",
            "teem", "swarm", "flock", "herd", "pack",
            "shear", "shorn", "shave", "trim", "clip",
            "smoak", "fume", "reek", "stench", "odor",
            "scent", "aroma", "perfume", "fragrant", "musty",
            "roast", "bake", "fry", "broil", "grill",
            "stew", "boil", "steam", "poach", "simmer",
            "slice", "dice", "chop", "mince", "grate",
            "gloss", "sheen", "lustre", "matte", "dull",
            "berry", "cherry", "grape", "melon", "peach",
            "plumb", "juice", "cider", "sauce", "syrup",
            "loaf", "dough", "bun", "roll", "crumb",
            "broth", "stock", "soup", "stew", "chow",
            "crisp", "crunch", "flaky", "fluffy", "moist",
            "seize", "grab", "grip", "clasp", "clench",
            "spark", "ember", "cinder", "coal", "tinder",
            "craze", "fad", "trend", "rage", "vogue",
            "sheep", "ram", "ewe", "lamb", "wool",
            "steed", "mare", "foal", "colt", "pony",
            "oxen", "bull", "cow", "calf", "steer",
            "swine", "pig", "hog", "sow", "piglet",
            "fowl", "hen", "roost", "chick", "duck",
            "goose", "gander", "gosling", "swan", "cygnet",
            "bream", "bass", "perch", "trout", "salmon",
            "whale", "shark", "seal", "otter", "beaver",
            "adder", "asp", "cobra", "viper", "python",
            "newt", "frog", "toad", "salamander", "eft",
            "snail", "slug", "worm", "leech", "grub",
            "ant", "bee", "wasp", "hornet", "fly",
            "gnat", "flea", "tick", "mite", "louse",
            "camel", "llama", "alpaca", "vicuna", "dromedary",
            "bison", "buffalo", "yak", "antelope", "gazelle",
            "beast", "brute", "fiend", "monster", "ogre",
            "dwarf", "elf", "gnome", "hobbit", "orc",
            "mage", "wizard", "witch", "warlock", "shaman",
            "knight", "paladin", "warrior", "squire", "page",
            "throne", "crown", "scepter", "orb", "gem",
            "quest", "trial", "feat", "deed", "task",
            "loot", "booty", "plunder", "swag", "haul",
            "coin", "gold", "silver", "bronze", "copper",
            "nest", "egg", "shell", "yolk", "white",
            "milk", "cream", "butter", "cheese", "yogurt",
            "spade", "hoe", "rake", "shovel", "axe",
            "saw", "file", "rasp", "plane", "chisel",
            "nail", "screw", "bolt", "nut", "washer",
            "rope", "cord", "string", "thread", "yarn",
            "belt", "strap", "leash", "chain", "cable",
            "staff", "rod", "pole", "stick", "wand",
            "clay", "mud", "silt", "loam", "soil",
            "brick", "tile", "slate", "shingle", "stone",
            "plank", "beam", "joist", "rafter", "stud",
            "shrub", "bush", "hedge", "thicket", "bramble",
            "pond", "pool", "lake", "mere", "tarn",
            "brook", "creek", "stream", "river", "canal",
            "hill", "knoll", "mound", "ridge", "peak",
            "dune", "sand", "gravel", "pebble", "rock",
            "swift", "quick", "fast", "rapid", "speedy",
            "slow", "sluggish", "lazy", "idle", "inert",
            "apt", "fit", "able", "skilled", "adept",
            "sane", "sound", "rational", "logical", "astute",
            "trite", "banal", "hackneyed", "stale", "tired",
            "petty", "minor", "trivial", "lesser", "small",
            "grand", "epic", "majestic", "noble", "regal",
            "dire", "grim", "grave", "severe", "acute",
            "sly", "cunning", "wily", "crafty", "shrewd",
            "blunt", "curve", "crook", "hook", "bend",
            "twist", "turn", "coil", "spiral", "loop",
            "flash", "glint", "sparkle", "twinkle", "glitter",
            "murky", "dim", "faint", "vague", "obscure",
            "acrid", "pungent", "sharp", "keen", "acute",
            "dense", "thick", "compact", "solid", "firm",
            "brink", "verge", "edge", "rim", "lip",
            "crag", "cliff", "bluff", "ledge", "precipice",
            "dank", "dark", "gloom", "shadow", "shade",
            "isle", "island", "atoll", "reef", "shoal",
            "gulf", "bay", "cove", "inlet", "fjord",
            "oasis", "well", "spring", "fount", "source",
            "cargo", "ship", "boat", "raft", "barge",
            "helm", "rudder", "oar", "paddle", "sail",
            "sword", "blade", "saber", "rapier", "cutlass",
            "shield", "buckler", "armor", "helmet", "visor",
            "arrow", "dart", "bolt", "shaft", "spear",
            "honor", "glory", "fame", "renown", "esteem",
            "shame", "disgrace", "ignominy", "stigma", "scorn",
            "mirth", "glee", "joy", "delight", "bliss",
            "sorrow", "grief", "woe", "misery", "anguish",
            "credits", "strider", "wander", "wonder", "sender",
            "tender", "mender", "render", "fender", "folder",
            "holder", "lander", "pander", "gender", "cinder",
            "kinder", "blinds", "blends", "blands", "cleans",
            "clears", "creams", "screams", "streams", "steams",
            "treats", "starts", "stares", "stakes", "stolen",
            "stoves", "strike", "struck", "string", "strong",
            "stroll", "stalls", "stills", "stalls", "stella",
            "puzzle", "dazzle", "fizzle", "sizzle", "guzzle",
            "muzzle", "nuzzle", "paddle", "saddle", "huddle",
            "cuddle", "puddle", "middle", "meddle", "muddle",
            "riddle", "bundle", "handle", "candle", "dandle",
            "fiddle", "giggle", "wiggle", "jiggle", "toggle",
            "boggle", "goggle", "smuggle", "snuggle", "struggle",
            "juggle", "tangle", "mangle", "dangle", "wrangle",
            "bungle", "haggle", "wagon", "widen", "woken",
        };
        // Add common longer words from the word list
        String[] extraWords = {
            "butterfly", "dragonfly", "grasshopper", "hummingbird", "woodpecker",
            "tangerine", "cantaloupe", "watermelon", "strawberry", "blueberry",
            "blackberry", "raspberry", "huckleberry", "cranberry", "boysenberry",
            "chocolate", "strawberry", "raspberry", "butterscotch", "caramel",
            "marshmallow", "licorice", "cinnamon", "gingerbread", "peppermint",
            "spaceship", "starship", "airplane", "helicopter", "motorcycle",
            "bicycle", "skateboard", "snowboard", "surfboard", "keyboard",
            "monitor", "projector", "scanner", "printer", "speaker",
            "headphone", "microphone", "television", "calculator", "computer",
            "president", "governor", "chancellor", "ambassador", "secretary",
            "treasurer", "librarian", "historian", "architect", "engineer",
            "scientist", "physicist", "chemist", "biologist", "geologist",
            "astronaut", "cosmonaut", "astronomy", "telescope", "microscope",
            "experiment", "laboratory", "hypothesis", "phenomenon", "radiation",
            "temperature", "atmosphere", "environment", "habitat", "ecosystem",
            "civilization", "generation", "population", "celebration", "dedication",
        };
        for (String w : words) {
            m.putIfAbsent(sorted(w), w);
        }
        for (String w : extraWords) {
            m.putIfAbsent(sorted(w), w);
        }
        return m;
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

    private final BoolSetting delayToggle = setting(new BoolSetting("Send Delay", true, "Enables delay between detection and reply"));
    private final IntSetting minDelay = setting(new IntSetting("Min Delay (ms)", 100, 0, 10000, "Minimum random delay before sending reply"));
    private final IntSetting maxDelay = setting(new IntSetting("Max Delay (ms)", 500, 0, 10000, "Maximum random delay before sending reply"));
    private final IntSetting retryDelay = setting(new IntSetting("Retry Delay (ms)", 2000, 100, 10000, "Delay before retrying a failed answer"));
    private final BoolSetting globalSetting = setting(new BoolSetting("Global", true, "Replies to chat games on any server"));
    private final TextSetting serverList = setting(new TextSetting("Servers", "", "Comma-separated server list for non-global mode"));
    private final BoolSetting gamePauseModules = setting(new BoolSetting("Pause Modules", false, "Pause combat/movement modules during chat games"));
    private final NumberSetting gamePauseDelay = setting(new NumberSetting("Pause Delay (ms)", 0.0, 0.0, 10000.0, 100.0, "Delay before pausing modules after detection"));
    private final BoolSetting rateLimitToggle = setting(new BoolSetting("Rate Limit Handling", true, "Detect and retry when 'Sending Messages too fast!' is received"));
    private final IntSetting maxRetries = setting(new IntSetting("Max Retries", 3, 0, 10, "Maximum retry attempts when rate-limited (0 = unlimited)"));

    private static final String[] GAME_PAUSE_MODULE_NAMES = {
        "KillAura", "Nuker", "AutoClicker", "AutoWalk", "Speed",
    };

    private String pendingMessage;
    private long sendAtTime;
    private long lastAnswerTime;
    private boolean gameModulesPaused;
    private long gamePauseScheduleTime;
    private final Set<String> gamePausedNames = new HashSet<>();
    private final StringBuilder messageBuffer = new StringBuilder();
    private long bufferEndTime;
    private boolean buffering;
    private String solveForSymbol;
    private boolean findingEquations;

    private static final Pattern RATE_LIMIT_PATTERN =
        Pattern.compile("(?iu)(?:sending\\s+messages?\\s+too\\s+fast|slow\\s+down|you\\s+are\\s+being\\s+rate\\s+limited|try\\s+again\\s+in|please\\s+wait|before\\s+teleporting|too\\s+many\\s+attempts|you\\s+are\\s+chatting\\s+too\\s+fast)[^\\d]*(\\d+)\\s*(?:second|sec|s)\\b");
    private static final Pattern RATE_LIMIT_FALLBACK_PATTERN =
        Pattern.compile("(?iu)(?:rate.limited|too\\s+fast|slow\\s+down|please\\s+wait|try\\s+again)");
    private long rateLimitUntil;
    private String rateLimitedMessage;
    private int rateLimitRetries;
    private String lastSentMessage;
    private boolean awaitingScrambleWord;
    private long scrambleWordTimeout;
    private boolean awaitingFilloutWord;
    private long filloutWordTimeout;
    private long gameActiveUntil;

    public AutoChatGamesModule() {
        super("AutoChatGames", "Automatically detects and responds to chat game prompts.", Category.MISC);
    }

    @Override
    protected void onDisable(MinecraftClient client) {
        pendingMessage = null;
        rateLimitedMessage = null;
        lastSentMessage = null;
        rateLimitUntil = 0;
        rateLimitRetries = 0;
        gamePauseScheduleTime = 0;
        buffering = false;
        messageBuffer.setLength(0);
        solveForSymbol = null;
        awaitingScrambleWord = false;
        awaitingFilloutWord = false;
        gameActiveUntil = 0;
        restoreGameModules();
    }

    @Override
    public void tick(MinecraftClient client) {
        if (!enabled()) return;

        if (pendingMessage == null && gameModulesPaused) {
            restoreGameModules();
            addChatMessage(client, "§8[§b✦§r §bASTRA §8§l]§r §aChat game finished. Modules resumed.");
        }

        if (client.player == null || client.player.networkHandler == null) return;

        // Handle rate-limited retry
        if (rateLimitedMessage != null && System.currentTimeMillis() >= rateLimitUntil) {
            pendingMessage = rateLimitedMessage;
            rateLimitedMessage = null;
            rateLimitUntil = 0;

            long delay = 0;
            if (delayToggle.get()) {
                int min = Math.min(minDelay.get(), maxDelay.get());
                int max = Math.max(minDelay.get(), maxDelay.get());
                delay = ThreadLocalRandom.current().nextInt(min, max + 1);
            }
            sendAtTime = System.currentTimeMillis() + delay;
            addChatMessage(client, "§8[§b✦§r §bASTRA §8§l]§r §eRate limit expired. Retrying...");
        }

        if (pendingMessage == null) return;

        if (gamePauseModules.get() && !gameModulesPaused && gamePauseScheduleTime > 0
                && System.currentTimeMillis() >= gamePauseScheduleTime) {
            pauseGameModules();
            addChatMessage(client, "§8[§b✦§r §bASTRA §8§l]§r §eChat game detected. Modules paused.");
        }

        if (System.currentTimeMillis() >= sendAtTime) {
            lastSentMessage = pendingMessage;
            String sanitized = pendingMessage.replaceAll("[^a-zA-Z0-9_ \\-'.!?]", "");
            if (!sanitized.isEmpty()) {
                client.player.networkHandler.sendChatMessage(sanitized);
            }
            pendingMessage = null;
            lastAnswerTime = System.currentTimeMillis();
            addChatMessage(client, "§8[§b✦§r §bASTRA §8§l]§r §aSuccessfully solved ChatGame!");
        }
    }

    public void onChatMessage(String message) {
        if (!enabled()) return;

        // Rate-limit detection: when server rejects our message, retry after cooldown
        if (rateLimitToggle.get()) {
            java.util.regex.Matcher rl = RATE_LIMIT_PATTERN.matcher(message);
            if (rl.find()) {
                int seconds = Integer.parseInt(rl.group(1));
                if (seconds < 1) seconds = 1;
                if (seconds > 60) seconds = 60;
                rateLimitRetries++;
                int max = maxRetries.get();
                if (max > 0 && rateLimitRetries > max) {
                    addChatMessage(MinecraftClient.getInstance(),
                        "§8[§b✦§r §bASTRA §8§l]§r §cRate-limited. Max retries (§e" + max + "§c) exceeded. Giving up.");
                    pendingMessage = null;
                    lastSentMessage = null;
                    rateLimitRetries = 0;
                    return;
                }
                pendingMessage = null;
                rateLimitedMessage = lastSentMessage != null ? lastSentMessage : pendingMessage;
                rateLimitUntil = System.currentTimeMillis() + seconds * 1000L;
                lastSentMessage = null;
                addChatMessage(MinecraftClient.getInstance(),
                    "§8[§b✦§r §bASTRA §8§l]§r §eRate-limited! Retrying in §f" + seconds + "§e second(s) (attempt §f" + rateLimitRetries + "§e).");
                return;
            }
            // Fallback: detect rate-limit keywords even without a duration, halt for 5 seconds
            if (lastSentMessage != null && RATE_LIMIT_FALLBACK_PATTERN.matcher(message).find()) {
                rateLimitRetries++;
                int max = maxRetries.get();
                if (max > 0 && rateLimitRetries > max) {
                    addChatMessage(MinecraftClient.getInstance(),
                        "§8[§b✦§r §bASTRA §8§l]§r §cRate-limited (fallback). Max retries exceeded. Giving up.");
                    pendingMessage = null;
                    lastSentMessage = null;
                    rateLimitRetries = 0;
                    return;
                }
                pendingMessage = null;
                rateLimitedMessage = lastSentMessage;
                rateLimitUntil = System.currentTimeMillis() + 5000L;
                lastSentMessage = null;
                addChatMessage(MinecraftClient.getInstance(),
                    "§8[§b✦§r §bASTRA §8§l]§r §eRate-limited! Retrying in 5 seconds (attempt §f" + rateLimitRetries + "§e).");
                return;
            }
        }

        if (System.currentTimeMillis() < lastAnswerTime + retryDelay.get()) return;

        // Handle multi-line buffering: if we're collecting equations, append and check
        if (buffering) {
            messageBuffer.append("\n").append(message);
            if (System.currentTimeMillis() > bufferEndTime) {
                String combined = messageBuffer.toString();
                buffering = false;
                processGameMessage(combined);
            } else {
                // Check if we have enough equations to solve
                String combined = messageBuffer.toString();
                String mathResult = trySolveEquations(combined, solveForSymbol);
                if (mathResult != null) {
                    buffering = false;
                    sendAnswer(mathResult);
                }
            }
            return;
        }

        if (!globalSetting.get()) {
            MinecraftClient client = MinecraftClient.getInstance();
            String currentServer = "N/A";
            if (client.getCurrentServerEntry() != null) {
                currentServer = client.getCurrentServerEntry().address;
            }
            String list = serverList.get().trim().toLowerCase();
            if (list.isEmpty() || !list.contains(currentServer.toLowerCase())) {
                return;
            }
        }

        // Strip color codes and normalize whitespace
        String cleanMessage = message.replaceAll("§[0-9a-fk-or]", "").trim();

        // Skip Astra system messages (e.g. .follow, .vclip responses)
        if (cleanMessage.contains("[✦ ASTRA ]") || cleanMessage.contains("✦ ASTRA")) return;

        String lower = cleanMessage.toLowerCase();

        // Detect multi-line math problems: "solve for: X" or "You have X seconds" patterns
        if (lower.contains("solve") && lower.contains("for") && !lower.contains("unscramble") && !lower.contains("anagram")) {
            java.util.regex.Matcher solveMatcher = java.util.regex.Pattern.compile("(?iu)solve\\s+for\\s*[:\\s]*[`'\"]?([^`'\":\\s]+)").matcher(cleanMessage);
            if (solveMatcher.find()) {
                solveForSymbol = solveMatcher.group(1).trim();
            } else {
                solveMatcher = java.util.regex.Pattern.compile("(?iu)(?:you\\s+have|seconds?\\s+to).{0,50}solve\\s+for\\s*[:\\s]*[`'\"]?([^`'\":\\s]+)").matcher(cleanMessage);
                if (solveMatcher.find()) {
                    solveForSymbol = solveMatcher.group(1).trim();
                }
            }
            if (solveForSymbol != null && !solveForSymbol.isEmpty()) {
                buffering = true;
                bufferEndTime = System.currentTimeMillis() + 1500;
                messageBuffer.setLength(0);
                messageBuffer.append(cleanMessage);
                addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                return;
            }
        }

        // Handle buffered unscramble word on a separate line (sender-less word after prompt)
        if (awaitingScrambleWord) {
            if (System.currentTimeMillis() < scrambleWordTimeout) {
                if (cleanMessage.length() >= 2 && cleanMessage.length() <= 20 && cleanMessage.matches("[a-zA-Z]+")) {
                    awaitingScrambleWord = false;
                    String solved = solveAnagram(cleanMessage);
                    if (solved != null) {
                        addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                        sendAnswer(solved);
                        return;
                    }
                }
                String extracted = extractWord(cleanMessage);
                if (extracted != null) {
                    awaitingScrambleWord = false;
                    String solved = solveAnagram(extracted);
                    if (solved != null) {
                        addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                        sendAnswer(solved);
                        return;
                    }
                }
            } else {
                awaitingScrambleWord = false;
            }
        }

        // Fillout game tracking
        if (lower.contains("fillout")) {
            awaitingFilloutWord = true;
            filloutWordTimeout = System.currentTimeMillis() + 4000;
        }

        if (awaitingFilloutWord) {
            if (System.currentTimeMillis() < filloutWordTimeout) {
                String solved = solveFillout(cleanMessage);
                if (solved != null) {
                    awaitingFilloutWord = false;
                    addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                    sendAnswer(solved);
                    return;
                }
            } else {
                awaitingFilloutWord = false;
            }
        }

        boolean isGameActive = System.currentTimeMillis() < gameActiveUntil;
        if (!hasStrongGameIndicator(cleanMessage, lower) && !isGameActive) return;

        // Extend gameActive timer when we see a new strong indicator
        if (hasStrongGameIndicator(cleanMessage, lower)) {
            gameActiveUntil = System.currentTimeMillis() + 5000;
        }

        processGameMessage(cleanMessage);
    }

    private void processGameMessage(String cleanMessage) {
        String word = extractWord(cleanMessage);
        String lower = cleanMessage.toLowerCase();

        boolean isScramble = lower.contains("unscramble")
            || lower.contains("anagram")
            || lower.contains("jumble")
            || lower.contains("rearrange")
            || lower.contains("reorder")
            || lower.contains("re-order")
            || lower.matches("(?s).*\\bscramble\\b.*")
            || lower.contains("mix up")
            || lower.contains("shuffle");
        boolean isReverse = lower.contains("unreverse");

        if (word != null) {
            addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
            if (isReverse) {
                word = new StringBuilder(word).reverse().toString();
            } else if (isScramble) {
                String solved = solveAnagram(word);
                if (solved != null) word = solved;
            } else {
                String mathSolution = solveIfMathPrompt(cleanMessage, word);
                if (mathSolution != null) {
                    word = mathSolution;
                } else if (lower.contains("\u226B")) {
                    String solved = solveAnagram(word);
                    if (solved != null) word = solved;
                }
            }
        } else {
            String mathSolution = solveIfMathPrompt(cleanMessage, null);
            if (mathSolution != null) {
                addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                word = mathSolution;
            } else if (isReverse) {
                // Try to extract and reverse from the raw message
                String revWord = extractWord(cleanMessage);
                if (revWord != null) {
                    addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                    word = new StringBuilder(revWord).reverse().toString();
                }
            } else if (lower.contains("\u226B")) {
                int idx = cleanMessage.indexOf('\u226B');
                if (idx >= 0) {
                    String rest = cleanMessage.substring(idx + 1).trim();
                    if (!rest.isEmpty()) {
                        addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §eFinding Solution...");
                        String solved = solveAnagram(rest);
                        if (solved != null) word = solved;
                    }
                }
            }
        }

        if (word == null || word.equalsIgnoreCase("for") || word.equalsIgnoreCase("the") || word.equalsIgnoreCase("and") || word.equalsIgnoreCase("you")) {
            // Scrambled word might be on the next line without a sender prefix
            if (word == null && isScramble) {
                awaitingScrambleWord = true;
                scrambleWordTimeout = System.currentTimeMillis() + 3000;
            }
            return;
        }

        sendAnswer(word);
    }

    private String trySolveEquations(String combinedMessage, String symbol) {
        // Extract equations in the format: a + b + c = X
        String[] lines = combinedMessage.split("\n");
        StringBuilder equationText = new StringBuilder();
        for (String line : lines) {
            line = line.trim();
            if (line.contains("=") && (line.contains("+") || line.contains("-") || line.contains("*"))) {
                equationText.append(" ").append(line);
            }
        }
        if (equationText.length() > 0) {
            return solveIfMathPrompt(equationText.toString(), null);
        }
        return null;
    }

    private void sendAnswer(String word) {
        if (word == null) return;
        addChatMessage(MinecraftClient.getInstance(), "§8[§b✦§r §bASTRA §8§l]§r §aSolution Found! §f" + word);

        if (gamePauseModules.get()) {
            gamePauseScheduleTime = System.currentTimeMillis() + gamePauseDelay.get().longValue();
        }

        long delay = 0;
        if (delayToggle.get()) {
            int min = Math.min(minDelay.get(), maxDelay.get());
            int max = Math.max(minDelay.get(), maxDelay.get());
            delay = ThreadLocalRandom.current().nextInt(min, max + 1);
        }
        pendingMessage = word;
        sendAtTime = System.currentTimeMillis() + delay;
    }

    private boolean hasStrongGameIndicator(String cleanMessage, String lower) {
        // Require strong signal that this is an actual chat game prompt
        if (lower.contains("chat games") || lower.contains("chatgames")) return true;
        if (lower.contains("\u226B")) return true; // ≫ (not »)
        if (lower.contains("quick!") && (lower.contains("type") || lower.contains("say") || lower.contains("enter") || lower.contains("write"))) return true;
        if (lower.contains("unscramble") || lower.contains("anagram") || lower.contains("jumble")
            || lower.contains("rearrange") || lower.contains("reorder") || lower.matches("(?s).*\\bscramble\\b.*")
            || lower.contains("shuffle") || lower.contains("unreverse")) return true;
        if (lower.contains("you have") && lower.matches("(?s).*\\d+\\s+seconds?\\b.*")) return true;
        if (lower.contains("seconds") && (lower.contains("to type") || lower.contains("to say") || lower.contains("to enter") || lower.contains("to solve") || lower.contains("to answer") || lower.contains("to complete"))) return true;
        if (lower.contains("solve") && lower.contains("=") && lower.contains("?")) return true;
        if (lower.contains("rate limit") || lower.contains("too fast") || lower.contains("slow down")) return true;
        return false;
    }

    private String solveAnagram(String scrambled) {
        String key = sorted(scrambled);

        // 1. Exact match in the map
        String answer = ANAGRAM_MAP.get(key);
        if (answer != null) return applyCase(scrambled, answer);

        // 2. Cross-compare all candidates with confidence scoring
        String bestWord = null;
        int bestScore = 0;
        int secondBestScore = 0;
        boolean bestIsTrueAnagram = false;

        for (java.util.Map.Entry<String, String> entry : ANAGRAM_MAP.entrySet()) {
            String entryKey = entry.getKey();
            int score = commonCharCount(key, entryKey);
            boolean trueAnagram = score == key.length() && score == entryKey.length();

            // True anagrams always outrank partial matches
            if (trueAnagram) {
                if (!bestIsTrueAnagram) {
                    secondBestScore = bestScore;
                    bestScore = score;
                    bestWord = entry.getValue();
                    bestIsTrueAnagram = true;
                } else {
                    secondBestScore = bestScore;
                    // Among true anagrams, prefer shorter words (more common)
                    if (entryKey.length() < sorted(bestWord).length()) {
                        bestScore = score;
                        bestWord = entry.getValue();
                    }
                }
            } else if (!bestIsTrueAnagram && score > bestScore) {
                secondBestScore = bestScore;
                bestScore = score;
                bestWord = entry.getValue();
            } else if (!bestIsTrueAnagram && score > secondBestScore) {
                secondBestScore = score;
            }
        }

        if (bestIsTrueAnagram) {
            return applyCase(scrambled, bestWord);
        }

        // 3. Fuzzy match: require strong confidence margin
        if (bestWord != null && bestScore >= key.length() - 1
                && bestScore - secondBestScore >= 2) {
            return applyCase(scrambled, bestWord);
        }

        return null;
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
        java.util.Map<Character, Integer> seen = new java.util.HashMap<>();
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

    private String solveFillout(String message) {
        if (message == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^.*[\\u2022\\u25CF\\*]\\s+([a-zA-Z_]+).*$").matcher(message);
        if (!m.find()) return null;
        String pattern = m.group(1).trim().toLowerCase();
        if (!pattern.contains("_") || pattern.length() < 2) return null;
        for (String word : FILLOUT_WORDS) {
            if (word.length() != pattern.length()) continue;
            boolean match = true;
            for (int i = 0; i < pattern.length(); i++) {
                char pc = pattern.charAt(i);
                if (pc != '_' && pc != word.charAt(i)) {
                    match = false;
                    break;
                }
            }
            if (match) return word;
        }
        return null;
    }

    private String extractWord(String message) {
        for (Pattern p : EXTRACT_PATTERNS) {
            java.util.regex.Matcher m = p.matcher(message);
            if (m.find()) {
                String word = m.group(1);
                if (word == null || word.isEmpty()) continue;
                word = word.trim();
                while (word.startsWith("\"") || word.startsWith("'") || word.startsWith("`")) word = word.substring(1);
                while (word.endsWith("\"") || word.endsWith("'") || word.endsWith("`")) word = word.substring(0, word.length() - 1);
                word = word.trim();
                if (!word.isEmpty() && isValidChatGameAnswer(word)) return word;
            }
        }
        return null;
    }

    private boolean isValidChatGameAnswer(String word) {
        if (word.length() < 1 || word.length() > 50) return word.length() == 0 || word.length() > 50;

        // Filter out item IDs, URLs, commands, etc.
        if (word.contains("/") || word.contains("@") || word.contains(":") 
            || word.contains("\\") || word.contains("|") || word.contains(">")
            || word.contains("<") || word.contains("=") || word.contains(".")
            || word.contains(",") || word.contains(";")) return false;

        // Filter out bracket-only or symbol-only content
        if (word.matches("^[\\[\\](){}<>+*\\-=_|\\\\.,;:\\s]+$")) return false;

        // Allow purely numeric answers (math solutions)
        if (word.matches("\\d+")) return true;

        // Must contain at least one letter
        if (!word.matches(".*[a-zA-Z].*")) return false;

        // Filter known false positives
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
            .replace("to the power of", "^")
            .replace("power", "^")
            .replace("\u00D7", "*")
            .replace("\u00F7", "/")
            .replace("?", "")
            .replaceAll("\\s+", "");

        if (expr.isEmpty()) return null;

        try {
            double result = evaluateExpression(expr);
            if (Double.isInfinite(result) || Double.isNaN(result)) return null;
            if (result == (long) result && Math.abs(result) < 1e12) {
                return String.valueOf((long) result);
            }
            String fmt = String.format("%.2f", result);
            if (fmt.endsWith(".00")) fmt = fmt.substring(0, fmt.length() - 3);
            return fmt;
        } catch (Exception e) {
            return null;
        }
    }

    private double evaluateExpression(String expr) throws Exception {
        // Tokenize: numbers (including decimals) and operators
        java.util.List<String> tokens = new java.util.ArrayList<>();
        StringBuilder num = new StringBuilder();
        boolean lastWasOp = true;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == 's' && expr.startsWith("sqrt", i)) {
                if (num.length() > 0) { tokens.add(num.toString()); num.setLength(0); }
                tokens.add("sqrt");
                i += 3;
                lastWasOp = false;
                continue;
            }
            if ((c >= '0' && c <= '9') || c == '.') {
                num.append(c);
                lastWasOp = false;
            } else if ("+-*/%^()".indexOf(c) >= 0) {
                if (num.length() > 0) { tokens.add(num.toString()); num.setLength(0); }
                // Handle unary minus
                if (c == '-' && lastWasOp) {
                    tokens.add("u-");
                } else {
                    tokens.add(String.valueOf(c));
                }
                lastWasOp = (c != ')');
            }
        }
        if (num.length() > 0) tokens.add(num.toString());

        // Shunting-yard to RPN
        java.util.Map<String, Integer> prec = new java.util.HashMap<>();
        prec.put("+", 1); prec.put("-", 1);
        prec.put("*", 2); prec.put("/", 2); prec.put("%", 2);
        prec.put("^", 3); prec.put("u-", 4); prec.put("sqrt", 4);
        java.util.Map<String, Boolean> rightAssoc = new java.util.HashMap<>();
        rightAssoc.put("^", true); rightAssoc.put("u-", true); rightAssoc.put("sqrt", true);

        java.util.List<String> output = new java.util.ArrayList<>();
        java.util.ArrayDeque<String> ops = new java.util.ArrayDeque<>();

        for (String tok : tokens) {
            if (tok.equals("(")) {
                ops.push(tok);
            } else if (tok.equals(")")) {
                while (!ops.isEmpty() && !ops.peek().equals("(")) output.add(ops.pop());
                if (ops.isEmpty()) throw new Exception("Mismatched parens");
                ops.pop();
                if (!ops.isEmpty() && (ops.peek().equals("sqrt"))) output.add(ops.pop());
            } else if (prec.containsKey(tok)) {
                int p = prec.get(tok);
                while (!ops.isEmpty() && prec.containsKey(ops.peek())) {
                    int topP = prec.get(ops.peek());
                    if ((p < topP) || (p == topP && !rightAssoc.getOrDefault(tok, false))) {
                        output.add(ops.pop());
                    } else break;
                }
                ops.push(tok);
            } else {
                output.add(tok);
            }
        }
        while (!ops.isEmpty()) {
            String op = ops.pop();
            if (op.equals("(")) throw new Exception("Mismatched parens");
            output.add(op);
        }

        // Evaluate RPN
        java.util.ArrayDeque<Double> stack = new java.util.ArrayDeque<>();
        for (String tok : output) {
            if (tok.equals("+")) {
                double b = stack.pop(), a = stack.pop();
                stack.push(a + b);
            } else if (tok.equals("-")) {
                double b = stack.pop(), a = stack.pop();
                stack.push(a - b);
            } else if (tok.equals("*")) {
                double b = stack.pop(), a = stack.pop();
                stack.push(a * b);
            } else if (tok.equals("/")) {
                double b = stack.pop(), a = stack.pop();
                if (b == 0) throw new Exception("Division by zero");
                stack.push(a / b);
            } else if (tok.equals("%")) {
                double b = stack.pop(), a = stack.pop();
                stack.push(a % b);
            } else if (tok.equals("^")) {
                double b = stack.pop(), a = stack.pop();
                stack.push(Math.pow(a, b));
            } else if (tok.equals("u-")) {
                stack.push(-stack.pop());
            } else if (tok.equals("sqrt")) {
                double a = stack.pop();
                if (a < 0) throw new Exception("Negative sqrt");
                stack.push(Math.sqrt(a));
            } else {
                stack.push(Double.parseDouble(tok));
            }
        }
        if (stack.size() != 1) throw new Exception("Invalid expression");
        return stack.pop();
    }

    private String solveIfMathPrompt(String message, String fallback) {
        String lower = message.toLowerCase();
        boolean strongMath = lower.contains("solve") || lower.contains("calculate")
            || lower.contains("compute") || lower.contains("evaluate")
            || lower.contains("equation") || lower.contains("what is")
            || lower.contains("\u226B")
            || lower.matches("(?is).*=\\s*\\?.*");
        boolean weakMath = lower.contains("plus") || lower.contains("minus")
            || lower.contains("times") || lower.contains("divided by")
            || lower.contains("multiplied by") || lower.contains("equal")
            || lower.contains("mod") || lower.contains("exponent")
            || lower.contains("power") || lower.contains("sqrt");

        if (!strongMath && !(weakMath && fallback != null)) return null;

        java.util.regex.Matcher m = java.util.regex.Pattern.compile(
            "[+-]?\\d+(?:\\.\\d+)?\\s*(?:[+\\-*/x^%]|plus|minus|times|divided\\s+by|multiplied\\s+by|mod|exponent|to\\s+the\\s+power\\s+of)\\s*[+-]?\\d+(?:\\.\\d+)?"
        ).matcher(lower);
        while (m.find()) {
            String result = solveMath(m.group());
            if (result != null) return result;
        }
        if (fallback != null) {
            String result = solveMath(fallback);
            if (result != null) return result;
        }
        return null;
    }

    private void pauseGameModules() {
        if (gameModulesPaused) return;
        gameModulesPaused = true;
        gamePausedNames.clear();
        for (String name : GAME_PAUSE_MODULE_NAMES) {
            AstraClient.MODULES.find(name).ifPresent(m -> {
                if (m.enabled() && m != this) {
                    gamePausedNames.add(name);
                    m.setEnabled(false);
                }
            });
        }
    }

    private void restoreGameModules() {
        if (!gameModulesPaused) return;
        gameModulesPaused = false;
        for (String name : gamePausedNames) {
            AstraClient.MODULES.find(name).ifPresent(m -> m.setEnabled(true));
        }
        gamePausedNames.clear();
    }

    private void addChatMessage(MinecraftClient client, String message) {
        if (client.inGameHud != null && client.inGameHud.getChatHud() != null) {
            client.inGameHud.getChatHud().addMessage(Text.literal(message));
        }
    }
}
