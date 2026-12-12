package dev.nebula.modules;

import dev.nebula.settings.Setting.*;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Ease;
import dev.nebula.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import java.util.Random;

public final class Visuals {
    private Visuals() {}

    static void edge(DrawContext c, int w, int h, int color, int thick, float intensity) {
        for (int i = 0; i < thick; i += 2) {
            float f = 1f - (float) i / thick;
            int col = Draw.alpha(color, f * f * intensity);
            c.fill(0, i, w, i + 2, col);
            c.fill(0, h - i - 2, w, h - i, col);
            c.fill(i, i + 2, i + 2, h - i - 2, col);
            c.fill(w - i - 2, i + 2, w - i, h - i - 2, col);
        }
    }

    public static class Zoom extends Module {
        final Num fov = add(new Num("Zoom FOV", 30, 60, 1, 30));
        final Bool smooth = add(new Bool("Smooth", true));
        Integer saved = null;
        public Zoom() {
            super("Zoom", "Hold the key to zoom in", Category.VISUAL);
            enabled = true; hold = true; key = GLFW.GLFW_KEY_C;
        }
        public void onTick(MinecraftClient m) {
            if (m.player == null || m.getWindow() == null) return;
            boolean d = m.currentScreen == null && key > 0
                && GLFW.glfwGetKey(m.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
            var opt = m.options.getFov();
            int cur = opt.getValue();
            if (d) {
                if (saved == null) saved = cur;
                opt.setValue(step(cur, fov.i()));
            } else if (saved != null) {
                int n = step(cur, saved);
                opt.setValue(n);
                if (n == saved) saved = null;
            }
        }
        int step(int cur, int target) {
            if (!smooth.value || cur == target) return target;
            int diff = target - cur;
            int s = Math.max(1, Math.round(Math.abs(diff) * 0.3f));
            return Math.abs(diff) <= s ? target : cur + Integer.signum(diff) * s;
        }
        public void onDisable() { restore(); }
        public void restore() { if (saved != null) { mc.options.getFov().setValue(saved); saved = null; } }
    }

    public static class Fullbright extends Module {
        public Fullbright() { super("Fullbright", "Full brightness everywhere (client-side night vision)", Category.VISUAL); }
        public void onTick(MinecraftClient m) {
            if (m.player == null) return;
            StatusEffectInstance e = m.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (e == null || e.getDuration() < 260)
                m.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, false));
        }
        public void onDisable() { if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION); }
    }

    public static class Crosshair extends Module {
        final Mode style = add(new Mode("Style", 1, "Cross", "Cross + Dot", "Dot", "Corners", "Ring"));
        final Num size = add(new Num("Size", 2, 14, 1, 5));
        final Num gap = add(new Num("Gap", 0, 10, 1, 3));
        final Num thick = add(new Num("Thickness", 1, 4, 1, 1));
        final Bool dynamic = add(new Bool("Dynamic gap", true));
        final Bool outline = add(new Bool("Outline", true));
        final Mode color = add(new Mode("Color", 0, "Accent", "White", "Rainbow", "Health"));
        final Anim dyn = new Anim(0);
        public Crosshair() { super("Crosshair", "Custom animated crosshair", Category.VISUAL); }

        public void render(DrawContext c) {
            if (mc.player == null || mc.options.hudHidden || !mc.options.getPerspective().isFirstPerson()) return;
            Anim.frame();
            float move = (float) Math.min(1.0, Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z) * 6);
            float cd = 1f - mc.player.getAttackCooldownProgress(0f);
            dyn.set(dynamic.value ? Math.max(move, cd) : 0).update(16);
            int cx = c.getScaledWindowWidth() / 2, cy = c.getScaledWindowHeight() / 2;
            int col = switch (color.get()) {
                case "Accent" -> Theme.accent();
                case "Rainbow" -> Theme.hsv((float) (Theme.t() * 0.2), 0.7f, 1f);
                case "Health" -> Draw.mix(0xFFEF4444, 0xFF4ADE80, mc.player.getHealth() / Math.max(1f, mc.player.getMaxHealth()));
                default -> 0xFFFFFFFF;
            };
            int g = gap.i() + Math.round(dyn.v * 4), s = size.i(), t = thick.i();
            int lo = t / 2, hi = t - lo;
            switch (style.get()) {
                case "Dot" -> dot(c, cx, cy, Math.max(1, t + 1), col);
                case "Ring" -> {
                    if (outline.value) Draw.ring(c, cx, cy, g + s * 0.5f + 1, t + 2, 0xB0000000);
                    Draw.ring(c, cx, cy, g + s * 0.5f + 1, t, col);
                    dot(c, cx, cy, 2, col);
                }
                case "Corners" -> {
                    int o = g + s;
                    int[][] sg = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
                    for (int[] p : sg) {
                        int x = cx + p[0] * o, y = cy + p[1] * o;
                        bar(c, p[0] < 0 ? x : x - s, y, s, t, col);
                        bar(c, x, p[1] < 0 ? y : y - s, t, s, col);
                    }
                }
                default -> {
                    bar(c, cx - g - s, cy - lo, s, t, col);
                    bar(c, cx + g, cy - lo, s, t, col);
                    bar(c, cx - lo, cy - g - s, t, s, col);
                    bar(c, cx - lo, cy + g, t, s, col);
                    if (style.is("Cross + Dot")) dot(c, cx, cy, Math.max(1, t), col);
                }
            }
        }
        void bar(DrawContext c, int x, int y, int w, int h, int col) {
            if (outline.value) c.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xB0000000);
            c.fill(x, y, x + w, y + h, col);
        }
        void dot(DrawContext c, int cx, int cy, int d, int col) {
            if (outline.value) Draw.circle(c, cx, cy, d / 2f + 1.2f, 0xB0000000);
            Draw.circle(c, cx, cy, Math.max(0.8f, d / 2f), col);
        }
    }

    public static class EdgeGlow extends Module {
        final Num thick = add(new Num("Thickness", 10, 60, 2, 28));
        final Num power = add(new Num("Intensity", 10, 100, 5, 45));
        final Bool pulse = add(new Bool("Pulse", true));
        final Mode color = add(new Mode("Color", 0, "Accent", "Rainbow"));
        public EdgeGlow() { super("Edge Glow", "Soft accent glow around the screen edges", Category.VISUAL); }
        public void render(DrawContext c, int w, int h, float a) {
            float p = pulse.value ? 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 600.0) : 1f;
            edge(c, w, h, color.is("Rainbow") ? Theme.hsv((float) (Theme.t() * 0.15), 0.7f, 1f) : Theme.accent(), thick.i(), power.f() / 100f * p * a);
        }
    }

    public static class HealthGlow extends Module {
        final Num below = add(new Num("Below hearts", 2, 20, 1, 6));
        final Anim a = new Anim(0);
        public HealthGlow() { super("Health Glow", "Red pulse when your health is low", Category.VISUAL); }
        public void render(DrawContext c, int w, int h) {
            if (mc.player == null) return;
            boolean low = mc.player.getHealth() <= below.value * 2 && mc.player.isAlive();
            a.set(low ? 1 : 0).update(6);
            if (a.v < 0.01f) return;
            float pulse = 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 220.0);
            edge(c, w, h, 0xFFEF1B3A, 36, 0.7f * pulse * a.v);
        }
    }

    public static class Compass extends Module {
        final Bool degrees = add(new Bool("Show degrees", true));
        public Compass() { super("Compass", "Scrolling direction bar", Category.VISUAL); }
        static final String[] N = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        public void render(DrawContext c, int sw, float a) {
            if (mc.player == null) return;
            int w = 220, x = sw / 2 - w / 2, y = 6, h = 20;
            Draw.panel(c, x, y, w, h, a);
            float heading = MathHelper.wrapDegrees(mc.player.getYaw() + 180f);
            if (heading < 0) heading += 360f;
            float ppd = 1.5f;
            c.enableScissor(x + 2, y, x + w - 2, y + h);
            for (int d = -90; d <= 90; d += 5) {
                int ang = Math.round(heading / 5f) * 5 + d;
                float off = (ang - heading) * ppd;
                int px = Math.round(sw / 2f + off);
                float fade = Ease.clamp(1f - Math.abs(off) / (w / 2f)) ;
                int norm = ((ang % 360) + 360) % 360;
                if (norm % 45 == 0) {
                    String s = N[norm / 45];
                    int col = s.length() == 1 ? Theme.accent(norm) : Theme.TEXT;
                    Draw.textCenter(c, s, px, y + 6, Draw.alpha(col, fade * a));
                } else if (norm % 15 == 0) {
                    c.fill(px, y + 8, px + 1, y + 12, Draw.alpha(Theme.DIM, fade * a));
                }
            }
            c.disableScissor();
            c.fill(sw / 2, y + h - 3, sw / 2 + 1, y + h, Draw.alpha(Theme.accent(), a));
            if (degrees.value)
                Draw.textCenter(c, Math.round(heading) + "°", sw / 2, y + h + 4, Draw.alpha(Theme.MUTED, a));
        }
    }

    public static class Vignette extends Module {
        final Num power = add(new Num("Intensity", 10, 100, 5, 55));
        final Num thick = add(new Num("Size", 20, 120, 10, 70));
        final Mode color = add(new Mode("Color", 0, "Dark", "Accent"));
        public Vignette() { super("Vignette", "Soft cinematic darkening of the screen edges", Category.VISUAL); }
        public void render(DrawContext c, int w, int h) {
            edge(c, w, h, color.is("Accent") ? Theme.accent() : 0xFF000000, thick.i(), power.f() / 100f);
        }
    }

    public static class DamageFlash extends Module {
        final Anim a = new Anim(0);
        public DamageFlash() { super("Damage Flash", "Red flash around the screen when you get hurt", Category.VISUAL); }
        public void render(DrawContext c, int w, int h) {
            if (mc.player == null) return;
            if (mc.player.hurtTime > 0) a.snap(1f);
            a.set(0).update(5);
            if (a.v > 0.01f) edge(c, w, h, 0xFFFF2A3F, 46, 0.85f * a.v);
        }
    }

    public static class Cinematic extends Module {
        final Num size = add(new Num("Bar size %", 4, 20, 1, 11));
        final Anim a = new Anim(0);
        public Cinematic() { super("Cinematic Bars", "Smooth black bars for a movie look", Category.VISUAL); }
        public void render(DrawContext c, int w, int h) {
            a.set(enabled ? 1 : 0).update(7);
            if (a.v < 0.01f) return;
            int bh = Math.round(h * size.f() / 100f * Ease.outCubic(a.v));
            c.fill(0, 0, w, bh, 0xFF000000);
            c.fill(0, h - bh, w, h, 0xFF000000);
        }
    }

    public static class HitMarker extends Module {
        final Mode color = add(new Mode("Color", 0, "White", "Accent", "Red"));
        final Num size = add(new Num("Size", 3, 10, 1, 5));
        float t;
        public HitMarker() { super("Hit Marker", "Animated marker on the crosshair when you hit something", Category.VISUAL); }
        public void hit() { t = 1f; }
        public void render(DrawContext c, int w, int h) {
            if (t <= 0f) return;
            t = Math.max(0f, t - Anim.dt / 0.32f);
            int col = color.is("Accent") ? Theme.accent() : color.is("Red") ? 0xFFFF4455 : 0xFFFFFFFF;
            col = Draw.alpha(col, t);
            int cx = w / 2, cy = h / 2, off = 3 + Math.round((1f - t) * 5), len = size.i();
            for (int sx = -1; sx <= 1; sx += 2)
                for (int sy = -1; sy <= 1; sy += 2)
                    for (int i = 0; i < len; i++) {
                        int px = cx + sx * (off + i), py = cy + sy * (off + i);
                        c.fill(px, py, px + 1, py + 1, col);
                    }
        }
    }

    /** Falling / floating particles across the whole screen (snow, embers, fireflies, stars, rain). */
    public static class Overlay extends Module {
        final Mode style = add(new Mode("Style", 0, "Snow", "Embers", "Fireflies", "Stars", "Rain"));
        final Num amount = add(new Num("Amount", 10, 120, 10, 50));
        final Num speed = add(new Num("Speed", 1, 10, 1, 4));
        final float[] x = new float[120], y = new float[120], s = new float[120], p = new float[120];
        boolean init;
        public Overlay() { super("Screen Particles", "Animated snow, embers, fireflies, stars or rain over the screen", Category.VISUAL); }

        public void render(DrawContext c, int w, int h, float a) {
            if (!init) {
                Random r = new Random();
                for (int i = 0; i < x.length; i++) { x[i] = r.nextFloat(); y[i] = r.nextFloat(); s[i] = r.nextFloat(); p[i] = r.nextFloat(); }
                init = true;
            }
            int q = Modules.ui.q();
            int n = Math.round(amount.i() * (q == 2 ? 1f : q == 1 ? 0.7f : 0.4f));
            float dt = Anim.dt, base = speed.f() * 0.05f;
            double t = Theme.t();
            for (int i = 0; i < n; i++) {
                switch (style.get()) {
                    case "Embers" -> {
                        y[i] -= base * (0.5f + s[i]) * dt * 3f;
                        x[i] += (float) Math.sin(t * 2 + p[i] * 8) * 0.03f * dt;
                        if (y[i] < -0.02f) { y[i] = 1.02f; x[i] = (float) Math.random(); }
                        float fl = 0.6f + 0.4f * (float) Math.sin(t * 9 + p[i] * 30);
                        Draw.dot(c, x[i] * w, y[i] * h, 1f + s[i] * 1.6f, Draw.alpha(Draw.mix(0xFFFF8A3D, 0xFFFFE08A, s[i]), (0.3f + 0.6f * y[i]) * fl * a));
                    }
                    case "Fireflies" -> {
                        x[i] += (float) Math.cos(t * 0.5 + p[i] * 10) * 0.012f * base * 20f * dt;
                        y[i] += (float) Math.sin(t * 0.4 + p[i] * 7) * 0.012f * base * 20f * dt;
                        x[i] = (x[i] + 1f) % 1f; y[i] = (y[i] + 1f) % 1f;
                        float pu = 0.5f + 0.5f * (float) Math.sin(t * 2 + p[i] * 9);
                        Draw.circle(c, x[i] * w, y[i] * h, 3.5f, Draw.alpha(0xFFE8FF6A, 0.10f * pu * a));
                        Draw.dot(c, x[i] * w, y[i] * h, 2f, Draw.alpha(0xFFF4FFA8, (0.35f + 0.6f * pu) * a));
                    }
                    case "Stars" -> {
                        x[i] = (x[i] + base * 0.02f * dt + 1f) % 1f;
                        float tw = 0.35f + 0.65f * (float) Math.sin(t * 1.5 + p[i] * 20);
                        Draw.dot(c, x[i] * w, y[i] * h, 1f + (s[i] > 0.85f ? 1f : 0f), Draw.alpha(0xFFFFFFFF, Math.max(0f, tw) * a));
                    }
                    case "Rain" -> {
                        y[i] += base * 6f * (0.7f + s[i]) * dt;
                        x[i] -= base * 0.4f * dt;
                        if (y[i] > 1.02f) { y[i] = -0.05f; x[i] = (float) Math.random() * 1.1f; }
                        int px = Math.round(x[i] * w), py = Math.round(y[i] * h);
                        c.fill(px, py, px + 1, py + 5 + Math.round(s[i] * 4), Draw.alpha(0xFF9CC8FF, (0.18f + 0.22f * s[i]) * a));
                    }
                    default -> {
                        y[i] += base * (0.3f + 0.7f * s[i]) * dt * 2f;
                        x[i] += (float) Math.sin(t * 0.8 + p[i] * 6) * 0.02f * dt;
                        if (y[i] > 1.02f) { y[i] = -0.02f; x[i] = (float) Math.random(); }
                        Draw.dot(c, x[i] * w, y[i] * h, 1f + s[i] * 2f, Draw.alpha(0xFFFFFFFF, (0.35f + 0.5f * s[i]) * a));
                    }
                }
            }
        }
    }
}
