package com.astraclient.module.impl.misc;

import com.astraclient.module.Category;
import com.astraclient.module.Module;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class AutoCensorModule extends Module {
    private static final Map<String, String> REPLACEMENTS = new LinkedHashMap<>();
    private static Pattern CENSOR_PATTERN;
    private static AutoCensorModule instance;

    static {
        REPLACEMENTS.put("nigger", "n word");
        REPLACEMENTS.put("nigga", "n word");
        REPLACEMENTS.put("fuck", "fuh");
        REPLACEMENTS.put("bitch", "bitc");
        REPLACEMENTS.put("bastard", "basturd");
        REPLACEMENTS.put("retarded", "restarted");
        REPLACEMENTS.put("retard", "restart");
        REPLACEMENTS.put("motherfucker", "motherfuher");
        REPLACEMENTS.put("porn", "corn");
        REPLACEMENTS.put("ass", "ash");
        REPLACEMENTS.put("cunt", "crunt");
        REPLACEMENTS.put("shit", "sh!");
        REPLACEMENTS.put("whore", "whoor");
        REPLACEMENTS.put("dick", "dihc");
        REPLACEMENTS.put("cum", "crum");
        REPLACEMENTS.put("faggot", "f slur");
        REPLACEMENTS.put("fag", "f slur");
        REPLACEMENTS.put("slut", "slvt");
        REPLACEMENTS.put("cock", "clock");
        REPLACEMENTS.put("kys", "keep yourself safe");
        REPLACEMENTS.put("kill yourself", "keep yourself safe");
        REPLACEMENTS.put("drugs", "dopes");
        REPLACEMENTS.put("drug", "dope");
        REPLACEMENTS.put("anal", "anul");
        REPLACEMENTS.put("sex", "sheks");
        REPLACEMENTS.put("pussy", "pushy");
        REPLACEMENTS.put("deadass", "deadahh");
        REPLACEMENTS.put("fucking", "fuhing");
        REPLACEMENTS.put("fuckin", "fuhin");
        REPLACEMENTS.put("fucked", "fuhhed");
        REPLACEMENTS.put("bitching", "bitcing");

        StringBuilder sb = new StringBuilder();
        for (String word : REPLACEMENTS.keySet()) {
            if (sb.length() > 0) sb.append("|");
            sb.append(Pattern.quote(word));
        }
        CENSOR_PATTERN = Pattern.compile("\\b(" + sb + ")\\b");
    }

    public AutoCensorModule() {
        super("AutoCensor", "Censors curse words in outgoing chat messages.", Category.MISC);
        instance = this;
    }

    public static String censor(String message) {
        if (instance == null || !instance.enabled()) return message;
        return CENSOR_PATTERN.matcher(message).replaceAll(mr -> {
            String lower = mr.group().toLowerCase();
            String replacement = REPLACEMENTS.get(lower);
            return replacement != null ? replacement : mr.group();
        });
    }
}
