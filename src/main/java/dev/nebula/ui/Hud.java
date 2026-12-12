package dev.nebula.ui;

import dev.nebula.modules.HudModule;
import dev.nebula.modules.Module;
import dev.nebula.modules.Modules;
import dev.nebula.util.Anim;
import dev.nebula.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Hud {
    private Hud() {}

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Anim.frame(); // always tick the frame clock (entity budgets depend on it)
        if (mc.player == null || mc.options.hudHidden) return;
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();

        Modules.cinematic.render(c, w, h);
        if (Modules.overlay.enabled) Modules.overlay.render(c, w, h, 1f);
        if (Modules.vignette.enabled) Modules.vignette.render(c, w, h);
        if (Modules.dmgFlash.enabled) Modules.dmgFlash.render(c, w, h);
        if (Modules.edge.enabled) Modules.edge.render(c, w, h, 1f);
        if (Modules.health.enabled) Modules.health.render(c, w, h);
        if (Modules.hitMarker.enabled) Modules.hitMarker.render(c, w, h);
        Modules.compass.anim.set(Modules.compass.enabled ? 1 : 0).update(12);
        if (Modules.compass.anim.v > 0.01f) Modules.compass.render(c, w, Modules.compass.anim.v);

        int pos = Modules.ui.hudPos.index;
        boolean right = pos == 1 || pos == 3, bottom = pos >= 2;
        int y = bottom ? h - 8 : 8;
        for (Module m : Modules.ALL) {
            if (!(m instanceof HudModule hm)) continue;
            hm.anim.set(hm.enabled ? 1 : 0).update(12);
            float a = Ease.clamp(hm.anim.v);
            if (a < 0.01f) continue;
            hm.refresh();
            if (hm.standalone()) {
                int[] p = hm.place(w, h);
                int slide = Math.round((1 - Ease.outCubic(a)) * 14) * (p[0] > w / 2 ? 1 : -1);
                hm.draw(c, p[0] + slide, p[1], a);
                continue;
            }
            int ph = hm.height(), pw = hm.width();
            int slide = Math.round((1 - Ease.outCubic(a)) * 18) * (right ? 1 : -1);
            int x = right ? w - 8 - pw : 8;
            int yy = bottom ? y - ph : y;
            hm.draw(c, x + slide, yy, a);
            int step = Math.round((ph + 4) * a);
            y += bottom ? -step : step;
        }
        Notifications.render(c, w, h);
    }
}
