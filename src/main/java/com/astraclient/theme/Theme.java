package com.astraclient.theme;

public record Theme(String name, int accent, int accent2, int bg, int panel, int muted, int scrollTrack, int scrollThumb) {
    public static final Theme ASTRA = new Theme(
        "Astra",
        0xFF84C9EE, 0xFF4A9FC7,
        0xEE08111E, 0xFF101B2B, 0xFF6F8098,
        0x20FFFFFF, 0xA084C9EE
    );

    public static final Theme BOOGER = new Theme(
        "Booger",
        0xFF55EE77,  // accent = vibrant lime green
        0xFF33CC55,  // accent2 = darker green for depth
        0xEE081E0A,  // bg = very dark forest
        0xFF0D2E0D,  // panel = rich dark green
        0xFF77AA88,  // muted = soft sage
        0x20FFFFFF,  // scrollTrack
        0xA055EE77   // scrollThumb = lime green
    );

    public static final Theme CRIMSON = new Theme(
        "Crimson",
        0xFFFF4433,  // accent = intense blood red
        0xFFCC2211,  // accent2 = deeper crimson
        0xEE1E0808,  // bg = very dark blood
        0xFF330A0A,  // panel = deep dark red
        0xFFAA7777,  // muted = dusty rose
        0x20FFFFFF,  // scrollTrack
        0xA0FF4433   // scrollThumb = blood red
    );

    public static final Theme COTTON_CANDY = new Theme(
        "Cotton Candy",
        0xFFDD88BB,  // accent = deeper rose pink
        0xFF55BBEE,  // accent2 = deeper sky blue
        0xEE14081C,  // bg = dark pink-purple
        0xFF1E0A24,  // panel = dark rose-purple
        0xFFBB99CC,  // muted = lavender pink
        0x20FFFFFF,  // scrollTrack
        0xA0DD88BB   // scrollThumb = rose pink
    );
    
    public static final Theme SLUG = new Theme(
        "Slug",
        0xFFAA8855,  // accent = warm golden brown
        0xFF886633,  // accent2 = darker earthy brown
        0xEE0E0A06,  // bg = near-black warm
        0xFF221A0D,  // panel = rich dark earth
        0xFF9A8B77,  // muted = warm tan-gray
        0x20FFFFFF,  // scrollTrack
        0xA0AA8855   // scrollThumb = golden brown
    );
    
    public static final Theme BOOGER_SLUG = new Theme(
        "Booger Slug",
        0xFF55EE77,  // accent = lime green (borders)
        0xFF33CC55,  // accent2 = darker green
        0xEE0A0E06,  // bg = warm near-black
        0xFF221A0D,  // panel = slug's rich dark earth (brown box)
        0xFF8A9A66,  // muted = warm sage
        0x20FFFFFF,  // scrollTrack
        0xA055EE77   // scrollThumb = lime green
    );

    public static final Theme COLA = new Theme(
        "Cola",
        0xFFDD8844,  // accent = warm caramel/amber
        0xFFCC5533,  // accent2 = burnt orange
        0xEE0E0804,  // bg = near-black warm
        0xFF1A1008,  // panel = dark caramel
        0xFF8A7A60,  // muted = warm tan-gray
        0x20FFFFFF,  // scrollTrack
        0xA0DD8844   // scrollThumb
    );

    public static final Theme MIDNIGHT = new Theme(
        "Midnight",
        0xFF6688CC,  // accent = muted starlight blue
        0xFF7755AA,  // accent2 = muted twilight purple
        0xEE04040E,  // bg = near-black with blue tint
        0xFF0A0818,  // panel = deep navy-purple
        0xFF6868A0,  // muted = periwinkle gray
        0x20FFFFFF,  // scrollTrack
        0xA06688CC   // scrollThumb
    );

    public static final Theme DARK = new Theme(
        "Dark",
        0xFFAAAAAA,  // accent = light gray
        0xFF777777,  // accent2 = mid gray
        0xEE0A0A0A,  // bg = near black
        0xFF151515,  // panel = very dark gray
        0xFF777777,  // muted = mid gray
        0x20FFFFFF,  // scrollTrack
        0xA0AAAAAA   // scrollThumb
    );

    public static final Theme LIGHT = new Theme(
        "Light",
        0xFF3366CC,  // accent = blue
        0xFF4488DD,  // accent2 = lighter blue
        0xEEF0ECE8,  // bg = warm off-white
        0xFFFFFFFA,  // panel = very light cream
        0xFF666666,  // muted = dark gray
        0x20000000,  // scrollTrack
        0xA03366CC   // scrollThumb
    );

    public static final Theme HACKER = new Theme(
        "Hacker",
        0xFF00FF41,  // accent = matrix green
        0xFF00CC33,  // accent2 = darker green
        0xEE000A00,  // bg = near black with green tint
        0xFF001100,  // panel = dark green
        0xFF007700,  // muted = medium green
        0x20FFFFFF,  // scrollTrack
        0xA000FF41   // scrollThumb
    );

    public static final Theme NEBULA = new Theme(
        "Nebula",
        0xFFBB7799,  // accent = muted cosmic pink
        0xFF7755AA,  // accent2 = deep purple
        0xEE060610,  // bg = darker purple-blue
        0xFF0E0A1E,  // panel = darker nebula purple
        0xFF7766AA,  // muted = darker lavender
        0x20FFFFFF,  // scrollTrack
        0xA0BB7799   // scrollThumb
    );

    public static final Theme ZEEKS = new Theme(
        "Zeeks",
        0xFF00E060,  // accent = bright money green
        0xFFFFCC00,  // accent2 = bright gold
        0xEE0A0A0A,  // bg = near black
        0xFF222222,  // panel = dark grey (contrasts with bg for visible rows)
        0xFF888888,  // muted = mid grey
        0x20FFFFFF,  // scrollTrack
        0xA000E060   // scrollThumb = money green
    );

    public static final Theme TOXIC = new Theme(
        "Toxic",
        0xFF33FF55,  // accent = bright toxic green
        0xFF22DD44,  // accent2 = slightly darker green
        0xEE000A00,  // bg = very dark green
        0xFF001A00,  // panel = dark green
        0xFF33AA44,  // muted = medium green
        0x20FFFFFF,  // scrollTrack
        0xA033FF55   // scrollThumb
    );

    public static final Theme[] ALL = {ASTRA, BOOGER, CRIMSON, COTTON_CANDY, SLUG, BOOGER_SLUG, COLA, MIDNIGHT, DARK, LIGHT, HACKER, NEBULA, ZEEKS, TOXIC};
}
