package dev.nebula.ui;

import dev.nebula.util.Draw;
import dev.nebula.util.Ease;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Slide-in toasts shown when a module is toggled. */
public final class Notifications {
    private Notifications() {}

    private record Toast(String name, boolean on, long born) {}

    private static final long LIFE = 2300, IN = 400, OUT = 320;
    private static final List<Toast> LIST = new ArrayList<>();

    public static void push(String name, boolean on) {
        LIST.removeIf(t -> t.name.equals(name));
        LIST.add(new Toast(name, on, System.currentTimeMillis()));
        if (LIST.size() > 5) LIST.remove(0);
    }

    public static void render(DrawContext c, int sw, int sh) {
        long now = System.currentTimeMillis();
        LIST.removeIf(t -> now - t.born > LIFE);
        int i = 0;
        for (Toast t : LIST) {
            long age = now - t.born;
            float in = Ease.outBack(Math.min(1f, age / (float) IN));
            float out = age > LIFE - OUT ? Ease.inOutCubic((age - (LIFE - OUT)) / (float) OUT) : 0f;
            String msg = t.on ? "enabled" : "disabled";
            float w = 34 + Draw.widthF(t.name, 9f, true) + 8 + Draw.widthF(msg, 8.5f, false) + 6, h = 28;
            float a = 1f - out;
            float x = sw - 10 - w + ((1f - in) + out) * (w + 24);
            float y = sh / 2f + 26 + i * (h + 7);
            int col = t.on ? 0xFF34D399 : 0xFFF87171;
            Draw.panel(c, x, y, w, h, a);
            Draw.halo(c, x + 9, y + h / 2f - 5, 10, 10, 5, 5, col, 0.9f * a, 0);
            Draw.disc(c, x + 14, y + h / 2f, 5, Draw.alpha(col, a));
            Draw.textM(c, t.name, x + 27, y + h / 2f - 0.5f, Draw.alpha(Theme.TEXT, a), 9f, true);
            Draw.textM(c, msg, x + 27 + Draw.widthF(t.name, 9f, true) + 8, y + h / 2f - 0.5f, Draw.alpha(Theme.MUTED, a), 8.5f, false);
            float bw = (w - 16) * (1f - age / (float) LIFE);
            Draw.rrect(c, x + 8, y + h - 4.5f, Math.max(0.1f, bw), 1.6f, 0.8f, Draw.alpha(Theme.accent(), a * 0.85f));
            i++;
        }
    }
}
