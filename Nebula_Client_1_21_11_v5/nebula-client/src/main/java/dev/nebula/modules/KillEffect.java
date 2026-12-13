package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Draw;
import dev.nebula.util.Perf;
import dev.nebula.util.Project;
import dev.nebula.util.Theme;
import dev.nebula.util.Tracker;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

import java.util.Random;

/** Celebration when you kill something: a lightning strike, the soul rising to the sky, or a burst of particles. */
public final class KillEffect extends Module {
    private final Setting.Mode mode = add(new Setting.Mode("Effect", 0, "Lightning", "Ascend", "Soul Burst", "Totem Pop", "Combo"));
    private final Setting.Bool flash = add(new Setting.Bool("Screen Flash", true));
    private final Setting.Num amount = add(new Setting.Num("Particles", 1.0, 0.3, 2.0, 0.1));

    private final float[] P = new float[2], T = new float[2];
    private long seen, start, seed;
    private double kx, ky, kz, kh;
    private int fx;

    public KillEffect() {
        super("Kill Effect", "Lightning, soul ascension or particle burst when you kill something", Category.PVP);
        defaultOn();
    }

    private void part(ParticleEffect p, double x, double y, double z, double vx, double vy, double vz) {
        mc.particleManager.addParticle(p, x, y, z, vx, vy, vz);
    }

    private static double rnd(double r) {
        return (Math.random() * 2 - 1) * r;
    }

    @Override
    public void onTick() {
        if (Tracker.killStamp != seen) {
            seen = Tracker.killStamp;
            start = System.currentTimeMillis();
            seed = start;
            kx = Tracker.kx;
            ky = Tracker.ky;
            kz = Tracker.kz;
            kh = Math.max(0.6, Tracker.kh);
            fx = mode.index;
            burst();
        }
        long age = System.currentTimeMillis() - start;
        if (start > 0 && age < 2000 && (fx == 1 || fx == 4)) {
            for (int i = 0; i < 3; i++) {
                double a = age * 0.012 + i * 2.09, r = 0.45 * (1.0 + age / 4000.0);
                part(ParticleTypes.END_ROD, kx + Math.cos(a) * r, ky + age * 0.0016, kz + Math.sin(a) * r, 0, 0.12 + age * 0.00008, 0);
            }
            part(ParticleTypes.SOUL, kx + rnd(0.25), ky + 0.2 + age * 0.0012, kz + rnd(0.25), 0, 0.06, 0);
        }
    }

    private void burst() {
        double k = amount.value * (Perf.level >= 2 ? 0.5 : 1.0);
        boolean lightning = fx == 0 || fx == 4, souls = fx == 2 || fx == 4;
        if (lightning) {
            int n = (int) (34 * k);
            for (int i = 0; i < n; i++) {
                part(ParticleTypes.ELECTRIC_SPARK, kx + rnd(0.4), ky + Math.random() * kh, kz + rnd(0.4), rnd(0.35), Math.random() * 0.3, rnd(0.35));
            }
            for (int i = 0; i < (int) (14 * k); i++) {
                part(ParticleTypes.CRIT, kx + rnd(0.3), ky + Math.random() * kh, kz + rnd(0.3), rnd(0.4), Math.random() * 0.4, rnd(0.4));
            }
        }
        if (souls) {
            int n = (int) (48 * k);
            for (int i = 0; i < n; i++) {
                double a = Math.random() * Math.PI * 2, e = (Math.random() - 0.3) * Math.PI, sp = 0.12 + Math.random() * 0.2;
                part(i % 3 == 0 ? ParticleTypes.SOUL : ParticleTypes.END_ROD, kx, ky + kh * 0.5, kz,
                        Math.cos(a) * Math.cos(e) * sp, Math.sin(e) * sp + 0.05, Math.sin(a) * Math.cos(e) * sp);
            }
        }
        if (fx == 3) {
            int n = (int) (55 * k);
            for (int i = 0; i < n; i++) {
                part(ParticleTypes.TOTEM_OF_UNDYING, kx + rnd(0.3), ky + Math.random() * kh, kz + rnd(0.3), rnd(0.45), 0.15 + Math.random() * 0.45, rnd(0.45));
            }
        }
    }

    @Override
    public void onOverlay(DrawContext c, int sw, int sh) {
        if (start == 0) return;
        long age = System.currentTimeMillis() - start;
        if (age > 2000) return;
        boolean lightning = fx == 0 || fx == 4;
        if (flash.value && lightning && age < 260) {
            c.fill(0, 0, sw, sh, Draw.alpha(0xFFE8F0FF, 0.5f * (1f - age / 260f) * toggle.get()));
        }
        if (!Project.update(mc, sw, sh)) return;
        if (lightning) bolt(c, sw, sh, age);
        if (fx == 2 || fx == 4) {
            float f = age / 1300f;
            if (f < 1f) circle(c, sw, sh, ky + 0.06, 0.3 + age * 0.0032, 44, 1.6f, Theme.accent(), Theme.accent2(), (1f - f) * 0.9f);
        }
        if (fx == 1 || fx == 4) ascend(c, sw, sh, age);
    }

    private void bolt(DrawContext c, int sw, int sh, long age) {
        if (age > 520) return;
        long frame = age / 70;
        Random rn = new Random(seed * 31 + frame);
        if (!Project.to(kx, ky, kz, sw, sh, P)) return;
        float ppb = Project.pxPerBlock(kx, ky, kz);
        float tx, ty;
        if (Project.to(kx, ky + 40, kz, sw, sh, T)) {
            tx = T[0];
            ty = T[1];
        } else {
            tx = P[0];
            ty = -30f;
        }
        float al = (1f - age / 520f) * (frame % 3 == 2 ? 0.35f : 1f);
        float mul = Math.max(0.6f, Math.min(1.6f, ppb / 45f));
        int n = 16;
        float[] xs = new float[n + 1], ys = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            float j = (i == 0 || i == n) ? 0f : (rn.nextFloat() - 0.5f) * ppb * 0.9f;
            xs[i] = tx + (P[0] - tx) * f + j;
            ys[i] = ty + (P[1] - ty) * f;
        }
        strike(c, xs, ys, n, mul, al);
        for (int b = 0; b < 3; b++) {
            int from = 3 + rn.nextInt(n - 6);
            int m = 5;
            float[] bx = new float[m + 1], by = new float[m + 1];
            float dir = rn.nextBoolean() ? 1f : -1f;
            bx[0] = xs[from];
            by[0] = ys[from];
            for (int i = 1; i <= m; i++) {
                bx[i] = bx[i - 1] + dir * (ppb * 0.25f + rn.nextFloat() * ppb * 0.2f);
                by[i] = by[i - 1] + ppb * 0.35f + rn.nextFloat() * ppb * 0.3f;
            }
            strike(c, bx, by, m, mul * 0.6f, al * 0.8f);
        }
        Draw.discFast(c, P[0], P[1], ppb * 1.6f, Draw.alpha(0xFFBFD8FF, 0.22f * al));
        Draw.discFast(c, P[0], P[1], ppb * 0.7f, Draw.alpha(0xFFFFFFFF, 0.35f * al));
    }

    private void strike(DrawContext c, float[] xs, float[] ys, int n, float mul, float al) {
        for (int i = 0; i < n; i++) {
            Draw.line(c, xs[i], ys[i], xs[i + 1], ys[i + 1], 9f * mul, Draw.alpha(0xFF7FB6FF, 0.16f * al));
            Draw.line(c, xs[i], ys[i], xs[i + 1], ys[i + 1], 4.2f * mul, Draw.alpha(0xFFBFD8FF, 0.45f * al));
            Draw.line(c, xs[i], ys[i], xs[i + 1], ys[i + 1], 1.6f * mul, Draw.alpha(0xFFFFFFFF, al));
        }
    }

    private void ascend(DrawContext c, int sw, int sh, long age) {
        float al = Math.min(1f, age / 150f) * (1f - age / 2000f);
        if (al <= 0f) return;
        if (!Project.to(kx, ky, kz, sw, sh, P)) return;
        float ppb = Project.pxPerBlock(kx, ky, kz);
        float ty = Project.to(kx, ky + 30, kz, sw, sh, T) ? T[1] : -30f;
        float w = Math.max(2f, ppb * 0.45f);
        int seg = 6;
        for (int i = 0; i < seg; i++) {
            float f0 = i / (float) seg, f1 = (i + 1) / (float) seg;
            float a = al * (1f - f0);
            float y0 = P[1] + (ty - P[1]) * f0, y1 = P[1] + (ty - P[1]) * f1;
            Draw.line(c, P[0], y0, P[0], y1, w * 1.6f, Draw.alpha(0xFFFFE9A0, 0.12f * a));
            Draw.line(c, P[0], y0, P[0], y1, w * 0.7f, Draw.alpha(0xFFFFF6D0, 0.35f * a));
            Draw.line(c, P[0], y0, P[0], y1, Math.max(1f, w * 0.25f), Draw.alpha(0xFFFFFFFF, 0.8f * a));
        }
        double up = Math.pow(age / 1000.0, 2.0) * 10.0;
        circle(c, sw, sh, ky + up, Math.max(0.2, 0.9 - age * 0.0003), 36, 1.5f, 0xFFFFE9A0, 0xFFFFFFFF, al);
    }

    private void circle(DrawContext c, int sw, int sh, double y, double r, int seg, float th, int c1, int c2, float al) {
        boolean have = false;
        float px = 0, py = 0;
        float[] q = new float[2];
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2.0 / seg;
            if (!Project.to(kx + Math.cos(a) * r, y, kz + Math.sin(a) * r, sw, sh, q)) {
                have = false;
                continue;
            }
            if (have) {
                int col = Draw.lerp(c1, c2, Math.abs(2f * i / seg - 1f));
                Draw.line(c, px, py, q[0], q[1], th * 3f, Draw.alpha(col, al * 0.15f));
                Draw.line(c, px, py, q[0], q[1], th, Draw.alpha(col, al));
            }
            px = q[0];
            py = q[1];
            have = true;
        }
    }
}
