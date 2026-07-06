package com.astraclient.module.impl.combat;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import com.astraclient.module.setting.ModeSetting;
import javazoom.jl.decoder.*;
import net.minecraft.client.MinecraftClient;

import javax.sound.sampled.*;
import java.io.*;
import java.util.Random;
import java.util.regex.Pattern;

public final class KillSoundModule extends Module {
    private static KillSoundModule instance;
    private static final Random RNG = new Random();

    private final ModeSetting soundSelection = setting(new ModeSetting("Sound", "Random",
        new String[]{"Random", "Sound 1 (Mustard)", "Sound 2 (Fah)", "Sound 3 (Turned to Dust)", "Sound 4 (Crushed)", "TTS (Astra Better)"}));

    private long lastKillTime;
    private String localUsername;
    private Pattern killPattern;

    public KillSoundModule() {
        super("KillSound", "Plays a customizable audio clip upon securing a player kill.", Category.COMBAT);
        instance = this;
    }

    public static KillSoundModule getInstance() { return instance; }

    @Override
    public void onEnable(MinecraftClient client) {
        if (client.player != null) {
            localUsername = client.getSession().getUsername();
            updatePattern();
        }
    }

    private void updatePattern() {
        String[] verbs = {
            "killed", "slain", "slayed", "destroyed", "smashed", "murdered",
            "obliterated", "doomed", "vaporized", "clapped", "dropped",
            "annihilated", "executed", "eliminated", "erased", "shattered",
            "crushed", "battered", "pulverized", "ravaged", "decimated",
            "wrecked", "ruined", "demolished", "mauled", "thrashed",
            "trounced", "conquered", "vanquished", "defeated", "slaughtered",
            "butchered", "massacred", "exterminated", "neutralized",
            "terminated", "liquidated", "eradicated", "extinguished",
            "finished", "wasted", "owned", "rekt", "dumpstered",
            "bodied", "fried", "roasted", "toasted", "grilled",
            "burned", "burnt", "baked", "cooked", "popped",
            "smoked", "banged", "blasted", "bombed", "bricked",
            "choked", "cleaned", "clipped", "cracked", "capped",
            "shot", "sniped", "decked", "dusted", "floored",
            "folded", "fractured", "gutted", "hammered", "iced",
            "jammed", "jumped", "leveled", "locked", "melted",
            "nailed", "packed", "painted", "pasted", "pieced",
            "piped", "plowed", "pounded", "pummeled", "rocked",
            "rolled", "sacked", "scrambled", "shredded", "shut",
            "silenced", "skewered", "slammed", "sliced", "spiked",
            "splattered", "squashed", "stomped", "stuffed", "sunk",
            "swallowed", "tagged", "tapped", "washed", "whacked",
            "wiped", "dispatched", "neutered", "nullified", "disabled",
            "suppressed", "subdued", "quashed", "quelled", "squelched",
            "stifled", "snuffed", "ended", "purged", "cleansed",
            "banished", "exiled", "ousted", "beat", "bested",
            "overpowered", "overwhelmed", "dominated", "pwned", "dunked",
            "schooled", "initiated"
        };

        String[] phrases = {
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

        String verbsStr = String.join("|", verbs);
        String phrasesStr = String.join("|", phrases);
        killPattern = Pattern.compile(
            "(\\w+)\\s+(?:\\w+\\s+)?(?:" + verbsStr + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            Pattern.quote(localUsername) + "\\s+(?:" + verbsStr + ")\\s+(\\w+)" + "|" +
            "(\\w+)\\s+(?:was\\s+)?(?:" + phrasesStr + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            "(?:\\[.+?\\]\\s*)?(\\w+)\\s+(?:was\\s+)?(?:" + verbsStr + "|" + phrasesStr + ")\\s+by\\s+" + Pattern.quote(localUsername) + "|" +
            Pattern.quote(localUsername) + "\\s+(?:" + verbsStr + "|" + phrasesStr + ")\\s+(?:\\w+\\s+)?(?:using|with|by|via)\\s+\\w+",
            Pattern.CASE_INSENSITIVE
        );
    }

    public void onChatMessage(String message) {
        if (!enabled() || message == null || message.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        if (localUsername == null) {
            localUsername = client.getSession().getUsername();
            if (localUsername == null) return;
            updatePattern();
        }

        String clean = message.replaceAll("§.", "");
        var matcher = killPattern.matcher(clean);
        if (!matcher.find()) return;

        String victim = null;
        if (matcher.group(1) != null) victim = matcher.group(1);
        else if (matcher.group(2) != null) victim = matcher.group(2);
        else if (matcher.group(3) != null) victim = matcher.group(3);
        else if (matcher.group(4) != null) victim = matcher.group(4);

        if (victim == null || victim.equalsIgnoreCase(localUsername)) return;

        playKillSound();
    }

    private void playKillSound() {
        long now = System.currentTimeMillis();
        if (now - lastKillTime < 1000) return;
        lastKillTime = now;

        String selection = soundSelection.get();
        String[] paths = getFilePaths(selection);
        if (paths == null || paths.length == 0) return;

        Thread thread = new Thread(() -> {
            for (String filePath : paths) {
                if (playFile(filePath)) break;
            }
        }, "KillSound");
        thread.setDaemon(true);
        thread.start();
    }

    private boolean playFile(String filePath) {
        File file = new File(filePath);
        if (!file.exists()) return false;

        // Try javax.sound.sampled first (works for WAV and some JDKs with MP3 SPI)
        if (playViaSampled(file)) return true;

        // Fallback: decode MP3 with JLayer (pure Java, works everywhere)
        return playViaJLayer(file);
    }

    private boolean playViaSampled(File file) {
        try {
            AudioInputStream in = AudioSystem.getAudioInputStream(file);
            AudioFormat base = in.getFormat();

            AudioFormat pcm = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                base.getSampleRate(),
                16, base.getChannels(),
                base.getChannels() * 2,
                base.getSampleRate(), false
            );

            if (AudioSystem.isConversionSupported(pcm, base)) {
                in = AudioSystem.getAudioInputStream(pcm, in);
            }

            DataLine.Info info = new DataLine.Info(SourceDataLine.class, pcm);
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(pcm);
            line.start();

            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) {
                line.write(buffer, 0, n);
            }
            line.drain();
            line.close();
            in.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean playViaJLayer(File file) {
        try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
            Bitstream bitstream = new Bitstream(input);
            Decoder decoder = new Decoder();

            Header header = bitstream.readFrame();
            if (header == null) { bitstream.close(); return false; }

            SampleBuffer output = (SampleBuffer) decoder.decodeFrame(header, bitstream);
            int freq = output.getSampleFrequency();
            int ch = output.getChannelCount();

            AudioFormat pcm = new AudioFormat(freq, 16, ch, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, pcm);
            SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(pcm);
            line.start();

            writeSamples(line, output);
            bitstream.closeFrame();

            while ((header = bitstream.readFrame()) != null) {
                output = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                writeSamples(line, output);
                bitstream.closeFrame();
            }

            line.drain();
            line.close();
            bitstream.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void writeSamples(SourceDataLine line, SampleBuffer buffer) {
        short[] samples = buffer.getBuffer();
        int len = buffer.getBufferLength();
        byte[] bytes = new byte[len * 2];
        for (int i = 0; i < len; i++) {
            bytes[i * 2] = (byte) (samples[i] & 0xFF);
            bytes[i * 2 + 1] = (byte) ((samples[i] >> 8) & 0xFF);
        }
        line.write(bytes, 0, bytes.length);
    }

    private String[] getFilePaths(String selection) {
        String[] all = {
            "C:\\Users\\ethan\\Downloads\\astrakillsound1m.mp3",
            "C:\\Users\\ethan\\Downloads\\astrakill2f.mp3",
            "C:\\Users\\ethan\\Downloads\\astrakill3g.mp3",
            "C:\\Users\\ethan\\Downloads\\astra4a.mp3",
            "C:\\Users\\ethan\\Downloads\\astrakillttsnc.mp3"
        };

        if ("Random".equals(selection)) {
            String[] shuffled = all.clone();
            for (int i = shuffled.length - 1; i > 0; i--) {
                int j = RNG.nextInt(i + 1);
                String tmp = shuffled[i];
                shuffled[i] = shuffled[j];
                shuffled[j] = tmp;
            }
            return shuffled;
        }

        int idx = switch (selection) {
            case "Sound 1 (Mustard)" -> 0;
            case "Sound 2 (Fah)" -> 1;
            case "Sound 3 (Turned to Dust)" -> 2;
            case "Sound 4 (Crushed)" -> 3;
            case "TTS (Astra Better)" -> 4;
            default -> -1;
        };
        if (idx < 0) return null;
        return new String[]{all[idx]};
    }
}
