package dev.nebula.ui;

import dev.nebula.modules.Modules;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Ease;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Notifications {
    private Notifications() {}
    private static class Toast { String name; boolean on; float age; final Anim in = new Anim(0); }
    private static final List<Toast> TOASTS = new ArrayList<>();

    public static void push(String name, boolean on) {
        if (Modules.ui == null || !Modules.ui.notify.value) return;
        Toast t = new Toast(); t.name = name; t.on = on;
        TOASTS.add(t);
        if (TOASTS.size() > 5) TOASTS.remove(0);
    }

    public static void render(DrawContext c, int sw, int sh) {
        int i = 0;
        for (Iterator<Toast> it = TOASTS.iterator(); it.hasNext(); ) {
            Toast t = it.next();
            t.age += Anim.dt;
            boolean out = t.age > 2.2f;
            t.in.set(out ? 0 : 1).update(out ? 10 : 12);
            if (out && t.in.v <= 0.01f) { it.remove(); continue; }
            float a = Ease.clamp(t.in.v);
            String state = t.on ? "enabled" : "disabled";
            int w = Draw.width(t.name) + Draw.width(state) + 44, h = 22;
            int x = sw - 10 - w + Math.round((1 - Ease.outCubic(a)) * (w + 20));
            int y = sh - 52 - i * 28;
            Draw.panel(c, x, y, w, h, a);
            Draw.circle(c, x + 11, y + h / 2f, 3.5f, Draw.alpha(t.on ? 0xFF4ADE80 : 0xFFEF4444, a));
            Draw.text(c, t.name, x + 21, y + 7, Draw.alpha(Theme.TEXT, a));
            Draw.text(c, state, x + 27 + Draw.width(t.name), y + 7, Draw.alpha(Theme.MUTED, a));
            i++;
        }
    }
}
