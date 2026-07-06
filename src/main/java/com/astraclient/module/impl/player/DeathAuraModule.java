package com.astraclient.module.impl.player;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.BoolSetting;
import com.astraclient.module.setting.IntSetting;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

public final class DeathAuraModule extends Module {
    public final List<String> killMessages = new ArrayList<>();
    private Pattern killPattern;
    private String localUsername;
    private static final Random RNG = new Random();
    private static DeathAuraModule instance;

    private final BoolSetting antiSpam = setting(new BoolSetting("AntiSpam", true, "Appends random tag to avoid anti-spam"));
    private final IntSetting antiSpamLength = setting(new IntSetting("AntiSpam Length", 6, 3, 12, "Length of the anti-spam random tag"));
    private final BoolSetting randomize = setting(new BoolSetting("Randomize", true, "Randomize kill message selection"));

    private int messageIndex;

    private static final String[] KILL_PHRASES = {
        "blown up", "shot", "sniped", "fireballed", "pushed off",
        "bumped into", "magicked", "pummeled", "slain", "killed",
        "impaled", "burnt", "frozen", "shocked", "exploded",
        "struck down", "fell", "fireball", "skewered", "defeated",
        "eliminated", "executed", "liquidated", "neutralized",
        "taken out", "destroyed", "obliterated", "vaporized",
        "disposed of", "hunted", "ambushed", "assassinated",
        "drowned", "suffocated", "withered", "zapped", "melted",
        "cursed", "banished", "erased", "deleted", "removed",
        "terminated", "annihilated", "exterminated", "eradicated",
        "decimated", "massacred", "butchered"
    };

    private static final String[] KILL_VERBS = {
        "killed", "slain", "slayed", "destroyed", "smashed",
        "murdered", "obliterated", "doomed", "vaporized", "clapped",
        "dropped", "annihilated", "executed", "eliminated", "erased",
        "shattered", "crushed", "battered", "pulverized", "ravaged",
        "decimated", "wrecked", "ruined", "demolished", "mauled",
        "thrashed", "trounced", "conquered", "vanquished", "defeated",
        "slaughtered", "butchered", "massacred", "exterminated", "neutralized",
        "terminated", "liquidated", "obliterated", "eradicated", "extinguished",
        "finished", "wasted", "owned", "rekt", "dumpstered",
        "bodied", "fried", "roasted", "toasted", "grilled",
        "burned", "burnt", "baked", "cooked", "popped",
        "smoked", "banged", "blasted", "bombed", "bricked",
        "choked", "cleaned", "clipped", "cracked", "capped",
        "shot", "sniped", "blasted", "bombed", "fireballed",
        "decked", "dusted", "floored", "folded", "fractured",
        "gutted", "hammered", "iced", "jammed", "jumped",
        "leveled", "locked", "melted", "nailed", "packed",
        "painted", "pasted", "pieced", "piped", "plowed",
        "pounded", "pummeled", "rocked", "rolled", "sacked",
        "scrambled", "shredded", "shut", "silenced", "skewered",
        "slammed", "sliced", "spiked", "splattered", "squashed",
        "stomped", "stuffed", "sunk", "swallowed", "tagged",
        "tapped", "washed", "whacked", "wiped",
        "bow", "shot", "bowed",
        "dispatched", "neutered", "nullified", "disabled", "suppressed",
        "subdued", "quashed", "quelled", "squelched", "stifled",
        "snuffed", "ended", "finished", "completed", "settled",
        "resolved", "handled", "managed", "cleared", "mopped",
        "cleaned", "swept", "brushed", "scraped", "erased",
        "deleted", "removed", "voided", "purged", "cleansed",
        "purified", "exorcised", "dispelled", "banished", "exiled",
        "ousted", "deposed", "dethroned", "capped", "topped",
        "surpassed", "beat", "bested", "outclassed", "outpaced",
        "outran", "outdid", "outshone", "overshadowed", "eclipsed",
        "transcended", "exceeded", "overcame", "overpowered", "overwhelmed",
        "overtook", "prevailed", "triumphed", "conquered", "subjugated",
        "dominated", "owned", "pwned", "dunked", "postered",
        "baptized", "initiated", "schooled", "taught", "educated",
        "tested", "examined", "graded", "ranked", "placed",
        "sorted", "ordered", "classified", "categorized", "filed",
        "archived", "stored", "saved", "logged", "recorded",
        "charted", "mapped", "tracked", "traced", "followed",
        "chased", "pursued", "hunted", "stalked", "tracked"
    };

    public DeathAuraModule() {
        super("DeathAura", "Sends a customizable message when you eliminate a player.", Category.PLAYER);
        instance = this;
        resetToDefaults();
    }

    public static DeathAuraModule getInstance() { return instance; }

    public void resetToDefaults() {
        killMessages.clear();
        killMessages.add("Astra Client Better <name>");
        killMessages.add("<name> Got demolished by Astra Client v1.5");
        killMessages.add("Nice aura, <name>");
        killMessages.add("Maybe you'd win if you tried Astra Client next time. <name>");
        killMessages.add("<name> Couldnt handle the power of <astraclientusername> with Astra Client v1.5");
        killMessages.add("Astra Client owns you, <name>.");
        killMessages.add("Powered by Astra Client v1.5 | Imagine playing vanilla, <name>.");
        killMessages.add("Dropped by Astra Client. <name> never stood a chance.");
        killMessages.add("Astra Client on top, <name> on the bottom.");
        killMessages.add("<name> got a front-row seat to the power of Astra Client.");
        killMessages.add("You just got archived by Astra Client, <name>.");
        killMessages.add("Astra is just better, <name>. Accept it.");
        killMessages.add("<name> tried their best, but Astra Client tried harder.");
        killMessages.add("Hey <name>, my Astra config is better than your entire gameplay.");
        killMessages.add("Astra Client > <name>'s whole gaming career.");
        killMessages.add("Imagine losing to a guy running Astra Client, couldn't be me <name>.");
        killMessages.add("<name> got humbled by the superiority of Astra Client.");
        killMessages.add("Easiest kill of my life, thanks to Astra Client. GG <name>!");
        killMessages.add("Your anticheat can't save you from Astra, <name>. Get rekt.");
        killMessages.add("RIP <name>. Astra Client sends its regards.");
        killMessages.add("<name> got processed by <astraclientusername>.");
        killMessages.add("Skill issue <name>. Get Astra Client.");
        killMessages.add("<name> was destroyed by <astraclientusername> using Astra Client.");
        killMessages.add("Free kill for Astra Client. Thanks <name>!");
        killMessages.add("<name> just met their maker: Astra Client v1.5.");
        killMessages.add("<astraclientusername> > <name>. Always.");
        killMessages.add("Another one bites the dust. That was for you <name>.");
        killMessages.add("<name> couldn't handle the Astra Client v1.5 diff.");
        killMessages.add("Astra Client diff is crazy, right <name>?");
        killMessages.add("You got Astra'd <name>. Logout.");
        killMessages.add("<name> just got added to the Astra Client hall of fame.");
        killMessages.add("Astra Client v1.5 > <name>'s internet connection.");
        killMessages.add("Imagine queuing into <astraclientusername> without Astra, <name>.");
        killMessages.add("<name> just learned the hard way.");
        killMessages.add("Astra Client v1.5 dominance. Sorry <name>.");
        killMessages.add("Go next <name>. Astra Client already won.");
        killMessages.add("<name> just got reality checked by <astraclientusername>.");
        killMessages.add("Astra Client v1.5 diff. Logout <name>.");
        killMessages.add("<name> is free. Astra Client is the meta.");
        killMessages.add("This is Astra Client's court, <name>.");
        killMessages.add("<name> got murked by <astraclientusername>.");
        killMessages.add("Astra Client v1.5 touched <name>.");
        killMessages.add("No escape from Astra Client, <name>.");
        killMessages.add("<name> just got Astra-fied.");
        killMessages.add("Good luck next time <name>. Astra Client doesn't lose.");
        killMessages.add("Another day, another dub for Astra Client. Thanks <name>.");
        killMessages.add("<name> is just a number on Astra Client's scoreboard.");
        killMessages.add("Astra Client v1.5 | <name> = free real estate.");
        killMessages.add("The Astra Client special. No counterplay <name>.");
        killMessages.add("<name> just became a statistic.");
        killMessages.add("Astra Client v1.5 | <name> still thinking about what happened.");
        killMessages.add("Get Astra'd <name>. No hard feelings.");
        killMessages.add("<name> just got exposed by <astraclientusername>.");
        killMessages.add("Not even close <name>. Astra Client is built different.");
        killMessages.add("<astraclientusername> > <name> | Powered by Astra Client v1.5");
        killMessages.add("Another W for Astra Client. <name> in shambles.");
        killMessages.add("<name> became a victim of Astra Client v1.5.");
        killMessages.add("Astra Client v1.5 was the difference. Not sorry <name>.");
        killMessages.add("The gap between Astra Client and <name> is enormous.");
        killMessages.add("<name> just got Astra-pilled.");
        killMessages.add("Astra Client v1.5 owns <name>.");
        killMessages.add("Cope harder <name>. Astra Client is undefeated.");
        killMessages.add("<name> just got dismantled by <astraclientusername>.");
        killMessages.add("Astra Client v1.5 | <name> didn't stand a chance.");
        killMessages.add("Free advice for <name>: get Astra Client.");
        killMessages.add("1v1 me <name>. Oh wait, you just lost. Astra Client W.");
        killMessages.add("<name> just got downloaded by Astra Client v1.5.");
        killMessages.add("<astraclientusername> sends his regards, <name>.");
        killMessages.add("<name> just got deleted by Astra Client.");
        killMessages.add("Astra Client diff. <name> is coping.");
        killMessages.add("Another Astra Client victory. Stay mad <name>.");
        killMessages.add("<name> just entered the shadow realm courtesy of Astra Client.");
        killMessages.add("Astra Client v1.5 | Clean kill on <name>.");
        killMessages.add("It's Astra Client's world. <name> is just living in it.");
        killMessages.add("<name> just got clapped by <astraclientusername>'s Astra Client.");
        killMessages.add("ASTRA CLIENT V1.5 > <name>. ALL CAPS.");
        killMessages.add("<name> just got astra-diffed.");
        killMessages.add("That's game. Astra Client wins again <name>.");
        killMessages.add("<name> just got outplayed by <astraclientusername> on Astra Client.");
        killMessages.add("Astra Client v1.5 | Sorry <name>, skill gap.");
        killMessages.add("No anti-cheat can save you from Astra Client, <name>.");
        killMessages.add("Better luck next time <name>. Wait, there's no next time.");
        killMessages.add("<name> just got wiped from existence by Astra Client.");
        killMessages.add("Astra Client v1.5 | <name> got ratio'd.");
        killMessages.add("Get Astra'd idiot. Jk love you <name>.");
        killMessages.add("<astraclientusername> > <name> | It's not even close.");
        killMessages.add("Astra Client v1.5 changed the game. <name> didn't get the memo.");
        killMessages.add("<name> just got sent back to the lobby by Astra Client.");
        killMessages.add("Astra Client v1.5 is inevitable. <name> is not.");
        killMessages.add("<name> just got fried by <astraclientusername>'s Astra Client.");
        killMessages.add("That's what happens when you don't use Astra Client, <name>.");
        killMessages.add("Astra Client v1.5 owns the server. <name> is just visiting.");
        killMessages.add("<name> just got served a reality check by Astra Client.");
        killMessages.add("Astra Client v1.5 | <name> = loot.");
        killMessages.add("<astraclientusername> mercy diff on <name>.");
        killMessages.add("<name> tried, but Astra Client v1.5 doesn't take breaks.");
        killMessages.add("EZ. Next question <name>. Astra Client v1.5.");
        killMessages.add("<name> just got astra-maxxed.");
        killMessages.add("Astra Client v1.5 | <name> got 0-100'd.");
        killMessages.add("The Astra Client experience was too much for <name>.");
        killMessages.add("DDoS? Nah, just Astra Client diff. GG <name>.");
        killMessages.add("<name> just got surgically removed by <astraclientusername>.");
        killMessages.add("Astra Client v1.5 | Stay mad, stay bad <name>.");
        killMessages.add("I'm not even trying <name>. That's the Astra Client advantage.");
        killMessages.add("Astra Client v1.5 > <name>'s gaming chair.");
        killMessages.add("<name> got iso'd by Astra Client.");
        killMessages.add("Astra Client v1.5. GG <name>. Go next.");
        killMessages.add("<name> just got hit with the Astra Client special.");
        killMessages.add("Astra Client v1.5 | <name> is just a number.");
        killMessages.add("Told you <name>, Astra Client is different.");
    }

    @Override
    public void onEnable(MinecraftClient client) {
        messageIndex = 0;
        updateKeywords();
    }

    public void updateKeywords() {
        localUsername = MinecraftClient.getInstance().getSession().getUsername();
        String verbs = String.join("|", KILL_VERBS);
        String phrases = String.join("|", KILL_PHRASES);
        killPattern = Pattern.compile(
            "(\\w+)\\s+(?:\\w+\\s+)?(?:" + verbs + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            Pattern.quote(localUsername) + "\\s+(?:" + verbs + ")\\s+(\\w+)" + "|" +
            "(\\w+)\\s+(?:was\\s+)?(?:" + phrases + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            "(?:\\[.+?\\]\\s*)?(\\w+)\\s+(?:was\\s+)?(?:" + verbs + "|" + phrases + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            Pattern.quote(localUsername) + "\\s+(?:" + verbs + "|" + phrases + ")\\s+(?:\\w+\\s+)?(?:using|with|by|via)\\s+\\w+",
            Pattern.CASE_INSENSITIVE
        );
    }

    public void onChatMessage(String rawText) {
        if (!enabled() || killPattern == null) return;

        String clean = rawText.replaceAll("§.", "");
        var matcher = killPattern.matcher(clean);
        if (!matcher.find()) return;

        String victim = null;
        if (matcher.group(1) != null) {
            victim = matcher.group(1);
        } else if (matcher.group(2) != null) {
            victim = matcher.group(2);
        } else if (matcher.group(3) != null) {
            victim = matcher.group(3);
        } else if (matcher.group(4) != null) {
            victim = matcher.group(4);
        }

        if (victim == null) return;
        if (victim.equalsIgnoreCase(localUsername)) return;

        sendDeathAuraMessage(victim);
    }

    private void sendDeathAuraMessage(String victimName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.networkHandler == null) return;
        if (killMessages.isEmpty()) return;

        String template;
        if (randomize.get()) {
            template = killMessages.get(RNG.nextInt(killMessages.size()));
        } else {
            template = killMessages.get(messageIndex);
            messageIndex = (messageIndex + 1) % killMessages.size();
        }
        String msg = template.replace("<name>", victimName)
                             .replace("<astraclientusername>", localUsername);

        if (antiSpam.get()) {
            int len = antiSpamLength.get();
            StringBuilder tag = new StringBuilder(" [");
            String chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
            for (int i = 0; i < len; i++) {
                tag.append(chars.charAt(RNG.nextInt(chars.length())));
            }
            tag.append(']');
            msg += tag.toString();
        }

        client.player.networkHandler.sendChatMessage(msg);
    }
}
