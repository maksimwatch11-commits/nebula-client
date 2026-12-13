package dev.nebula.ui;

import dev.nebula.modules.HudModule;
import dev.nebula.modules.Interface;
import org.joml.Matrix3x2fStack;
import dev.nebula.modules.Module;
import dev.nebula.modules.Modules;
import dev.nebula.util.ClickTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Two HUD layers: full-screen effects (under the hotbar) and widgets (on top). */
public final class Hud {
    private Hud() {}

    private static final int MARGIN = 6, GAP = 4;

    public static void effects(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        ClickTracker.update(mc);
        for (Module m : Modules.ALL) if (m.enabled) m.onFrame();
        if (mc.options.hudHidden) return;
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        for (Module m : Modules.ALL) {
            if (m.effect && m.toggle.get() > 0.01f) m.onOverlay(c, sw, sh);
        }
    }

    public static void widgets(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        for (Module m : Modules.ALL) {
            if (!m.effect && !(m instanceof HudModule) && m.toggle.get() > 0.01f) m.onOverlay(c, sw, sh);
        }
        float gs = (float) Math.max(1.0, mc.getWindow().getScaleFactor());
        float sc = Math.max(0.5f, Math.min(1.6f, (float) Interface.I.hudScale.value * Math.min(1f, 3f / gs)));
        int rw = sw, rh = sh;
        sw = Math.round(sw / sc);
        sh = Math.round(sh / sc);
        Matrix3x2fStack ms = c.getMatrices();
        ms.pushMatrix();
        ms.scale(sc, sc);
        for (int corner = 0; corner < 4; corner++) {
            boolean right = (corner & 1) == 1, bottom = corner >= 2;
            float used = 0;
            for (HudModule m : Modules.HUD) {
                if (m.corner.index != corner) continue;
                float a = m.toggle.get();
                if (a < 0.01f) continue;
                int w = m.w(), h = m.h();
                if (w <= 0 || h <= 0) continue;
                int slide = Math.round((1f - a) * 14f) * (right ? 1 : -1);
                int x = (right ? sw - MARGIN - w : MARGIN) + slide;
                int y = bottom ? sh - MARGIN - h - Math.round(used) : MARGIN + Math.round(used);
                m.draw(c, x, y, a);
                used += (h + GAP) * a;
            }
        }
        ms.popMatrix();
        Notifications.render(c, rw, rh);
    }
}
