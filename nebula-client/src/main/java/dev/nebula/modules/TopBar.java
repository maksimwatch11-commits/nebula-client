package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;

/** Slim pill at the top center: client name, FPS and the track that is playing. */
public final class TopBar extends Module {
    private final Setting.Bool fps = add(new Setting.Bool("Show FPS", true));
    private final Setting.Bool music = add(new Setting.Bool("Show Music", true));
    private final Setting.Bool glow = add(new Setting.Bool("Glow", true));

    public TopBar() {
        super("Top Bar", "NEBULA VISUAL plate with FPS and the current track", Category.HUD);
        defaultOn();
    }

    @Override
    public void onOverlay(DrawContext c, int sw, int sh) {
        float a = toggle.get();
        String f = fps.value ? mc.getCurrentFps() + " FPS" : null;
        String m = music.value ? Music.nowPlaying() : null;
        if (m != null && m.length() > 28) m = m.substring(0, 27) + "...";
        float nameW = Draw.widthF("NEBULA VISUAL", 8f, true);
        float w = 16 + 10 + nameW + 12;
        if (f != null) w += 7 + Draw.widthF(f, 7f, true) + 6;
        if (m != null) w += 7 + 10 + Draw.widthF(m, 7f, true) + 6;
        float h = 17, x = sw / 2f - w / 2f, y = 6;
        if (glow.value) Draw.halo(c, x, y, w, h, 8.5f, 8, Theme.accent(), 0.30f * a, 0);
        Draw.rrectV(c, x, y, w, h, 8.5f, Draw.alpha(0xFF1D1D2B, 0.9f * a), Draw.alpha(0xFF0C0C14, 0.92f * a));
        float cx = x + 14;
        Draw.disc(c, cx - 1, y + h / 2f, 3.2f, Draw.alpha(Theme.accent(), a));
        Draw.disc(c, cx + 2.4f, y + h / 2f - 1.6f, 1.6f, Draw.alpha(Theme.accent2(), a));
        Draw.gradTextM(c, "NEBULA VISUAL", cx + 9, y + h / 2f, Theme.accent(), Theme.accent2(), a, 8f, true);
        cx += 9 + nameW + 8;
        if (f != null) {
            Draw.rrect(c, cx, y + 4, 1, h - 8, 0.5f, Draw.alpha(Theme.DIM, 0.6f * a));
            Draw.textM(c, f, cx + 7, y + h / 2f, Draw.alpha(Theme.MUTED, a), 7f, true);
            cx += 7 + Draw.widthF(f, 7f, true) + 6;
        }
        if (m != null) {
            Draw.rrect(c, cx, y + 4, 1, h - 8, 0.5f, Draw.alpha(Theme.DIM, 0.6f * a));
            Draw.textM(c, "♪", cx + 7, y + h / 2f, Draw.alpha(Theme.accent2(), a), 7.5f, true);
            Draw.textM(c, m, cx + 17, y + h / 2f, Draw.alpha(Theme.TEXT, a), 7f, true);
        }
    }
}
