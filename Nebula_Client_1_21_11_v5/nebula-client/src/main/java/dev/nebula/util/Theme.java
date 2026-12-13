package dev.nebula.util;

import dev.nebula.modules.Interface;
import net.minecraft.util.math.MathHelper;

public final class Theme {
    private Theme() {}

    public static final int TEXT = 0xFFF4F4FC;
    public static final int MUTED = 0xFF9494AD;
    public static final int DIM = 0xFF5F5F78;
    public static final int TRACK = 0xFF2A2A3B;

    // Violet, Ocean, Rose, Emerald, Amber; index 5 = Rainbow
    private static final int[][] PALETTE = {
            {0xFF8B5CF6, 0xFFEC4899},
            {0xFF22D3EE, 0xFF3B82F6},
            {0xFFFB7185, 0xFFFB923C},
            {0xFF34D399, 0xFFA3E635},
            {0xFFFBBF24, 0xFFF97316},
            // extra palettes (menu index 6+; index 5 stays Rainbow)
            {0xFFFF6B6B, 0xFFFFB86B},
            {0xFF5EEAD4, 0xFF38BDF8},
            {0xFFA5F3FC, 0xFFC4B5FD},
            {0xFFE11D48, 0xFF7C3AED},
            {0xFFF9A8D4, 0xFFFDE68A},
            {0xFFFDE047, 0xFFFB923C},
    };
    private static final int RAINBOW = 5;

    public static int count() {
        return PALETTE.length + 1;
    }

    /** Color along the theme gradient, k in 0..1. */
    public static int mix(float k) {
        return Draw.lerp(accent(), accent2(), k);
    }

    private static int[] pal(int i) {
        return PALETTE[i < RAINBOW ? i : i - 1];
    }

    public static int color(int i) {
        return i == RAINBOW ? rainbow(0f) : pal(i)[0];
    }

    public static int accent() {
        return color(Interface.I.accent.index);
    }

    public static int accent2() {
        int i = Interface.I.accent.index;
        return i == RAINBOW ? rainbow(0.14f) : pal(i)[1];
    }

    private static int rainbow(float offset) {
        float h = (((System.currentTimeMillis() % 9000L) / 9000f) + offset) % 1f;
        return 0xFF000000 | (MathHelper.hsvToRgb(h, 0.55f, 1f) & 0xFFFFFF);
    }
}
