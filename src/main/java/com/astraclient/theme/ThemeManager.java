package com.astraclient.theme;

public final class ThemeManager {
    private static Theme currentTheme = Theme.ASTRA;

    public static Theme getTheme() { return currentTheme; }

    public static void setTheme(Theme theme) {
        if (theme != null) currentTheme = theme;
    }

    public static void setTheme(String name) {
        for (Theme t : Theme.ALL) {
            if (t.name().equals(name)) { currentTheme = t; return; }
        }
    }

    public static String getThemeName() { return currentTheme.name(); }

    public static int accent() { return currentTheme.accent(); }
    public static int accent2() { return currentTheme.accent2(); }
    public static int bg() { return currentTheme.bg(); }
    public static int panel() { return currentTheme.panel(); }
    public static int muted() { return currentTheme.muted(); }
    public static int scrollTrack() { return currentTheme.scrollTrack(); }
    public static int scrollThumb() { return currentTheme.scrollThumb(); }

    public static int accentWithAlpha(int alpha) {
        return (alpha << 24) | (currentTheme.accent() & 0x00FFFFFF);
    }

    public static int lerpColor(int colorA, int colorB, float t) {
        if (t <= 0f) return colorA;
        if (t >= 1f) return colorB;
        int a = (int)(((colorA >> 24) & 0xFF) + (((colorB >> 24) & 0xFF) - ((colorA >> 24) & 0xFF)) * t);
        int r = (int)(((colorA >> 16) & 0xFF) + (((colorB >> 16) & 0xFF) - ((colorA >> 16) & 0xFF)) * t);
        int g = (int)(((colorA >> 8) & 0xFF) + (((colorB >> 8) & 0xFF) - ((colorA >> 8) & 0xFF)) * t);
        int b = (int)((colorA & 0xFF) + ((colorB & 0xFF) - (colorA & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int lerpAccent(float t) {
        return lerpColor(currentTheme.accent(), currentTheme.accent2(), t);
    }

    public static int darkAccent() {
        int c = currentTheme.accent();
        int r = (int)(((c >> 16) & 0xFF) * 0.5);
        int g = (int)(((c >> 8) & 0xFF) * 0.5);
        int b = (int)((c & 0xFF) * 0.5);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int enabledTextColor() {
        return currentTheme.name().equals("Light") ? 0xFF222222 : 0xFFFFF8E7;
    }
}
