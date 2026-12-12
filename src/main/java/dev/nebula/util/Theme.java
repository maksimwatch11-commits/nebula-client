package dev.nebula.util;

import dev.nebula.modules.Modules;

public final class Theme {
    private Theme() {}
    public static final String[] NAMES = {"Nebula", "Ocean", "Sunset", "Mint", "Rose", "Aurora",
        "Galaxy", "Cherry", "Gold", "Ice", "Rainbow", "Custom"};
    public static final String[] TINTS = {"Midnight", "Ocean", "Plum", "Graphite", "Black"};
    private static final int[][] TINT = {{11, 12, 22}, {8, 15, 26}, {20, 10, 26}, {20, 21, 24}, {5, 5, 8}};
    private static final int[][] P = {
        {0xFF8B5CF6, 0xFF38BDF8}, {0xFF06B6D4, 0xFF3B82F6}, {0xFFF97316, 0xFFEC4899},
        {0xFF34D399, 0xFF22D3EE}, {0xFFFB7185, 0xFFC084FC}, {0xFF22D3EE, 0xFFA3E635},
        {0xFF6366F1, 0xFFEC4899}, {0xFFF43F5E, 0xFFFDA4AF}, {0xFFFBBF24, 0xFFF97316},
        {0xFF93C5FD, 0xFFE0F2FE}, {0, 0}, {0, 0}
    };
    public static final int CARD = 0xFF151726, CARD_HOVER = 0xFF1D2033, TEXT = 0xFFF2F3FA,
        MUTED = 0xFF9096B0, DIM = 0xFF5F6480, TRACK = 0xFF2A2D42, WHITE = 0xFFFFFFFF;

    private static double time;
    private static int c1 = 0xFF8B5CF6, c2 = 0xFF38BDF8;

    /** Called once per frame from Anim.frame(). Caches time and accent colours. */
    public static void setTime(double t) {
        time = t;
        if (Modules.ui == null) return;
        int i = Math.min(Modules.ui.theme.index, P.length - 1);
        if (i == 10) {
            float h = (float) (time * 0.07);
            c1 = hsv(h, 0.62f, 1f); c2 = hsv(h + 0.22f, 0.62f, 1f);
        } else if (i == 11) {
            float h = (float) (Modules.ui.hue.value / 360.0), s = (float) (Modules.ui.hueShift.value / 360.0);
            c1 = hsv(h, 0.6f, 1f); c2 = hsv(h + s, 0.6f, 1f);
        } else { c1 = P[i][0]; c2 = P[i][1]; }
    }
    public static double t() { return time; }

    public static int[] tint() { return TINT[Math.min(Modules.ui.tint.index, TINT.length - 1)]; }

    public static int a1() { return c1; }
    public static int a2() { return c2; }
    public static int accent(float off) {
        if (!Modules.ui.animated.value) return c1;
        float t = 0.5f + 0.5f * (float) Math.sin(time * 1.4 + off);
        return Draw.mix(c1, c2, t);
    }
    public static int accent() { return accent(0f); }
    /** Gradient between accent colours with a slow moving wave (logos / text). */
    public static int animatedMix(float pos) {
        if (!Modules.ui.animated.value) return Draw.mix(c1, c2, pos);
        float t = 0.5f + 0.5f * (float) Math.sin(time * 1.6 - pos * 4.0);
        return Draw.mix(c1, c2, t);
    }

    public static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        int i = (int) (h * 6);
        float f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000 | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }
}
