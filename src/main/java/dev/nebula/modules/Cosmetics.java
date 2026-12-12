package dev.nebula.modules;

import dev.nebula.settings.Setting.*;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;

/** Client-side 3D particle cosmetics (only you see them). Budgeted per tick for performance. */
public final class Cosmetics {
    private Cosmetics() {}

    static final String[] PARTS = {"End Rod", "Glow", "Flame", "Soul Flame", "Heart", "Cherry", "Crit", "Enchant"};
    static final String[] COLORS = {"Theme", "White", "Gold", "Crimson", "Rainbow", "Ice", "Toxic", "Galaxy", "Sakura"};

    static ParticleEffect fx(int i) {
        return switch (i) {
            case 0 -> ParticleTypes.END_ROD;
            case 1 -> ParticleTypes.GLOW;
            case 2 -> ParticleTypes.FLAME;
            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 4 -> ParticleTypes.HEART;
            case 5 -> ParticleTypes.CHERRY_LEAVES;
            case 6 -> ParticleTypes.CRIT;
            default -> ParticleTypes.ENCHANT;
        };
    }

    // ---------------------------------------------------------------- spawn helpers
    static int budget = 160;
    static void begin(int max) { budget = max; }

    static void spawn(MinecraftClient mc, ParticleEffect e, double x, double y, double z, double vx, double vy, double vz) {
        if (mc.world == null || budget <= 0) return;
        budget--;
        force(mc, e, x, y, z, vx, vy, vz);
    }
    static void force(MinecraftClient mc, ParticleEffect e, double x, double y, double z, double vx, double vy, double vz) {
        if (mc.world == null) return;
        Optimization.bypass = true;
        try { mc.world.addParticleClient(e, x, y, z, vx, vy, vz); }
        finally { Optimization.bypass = false; }
    }
    static ParticleEffect dust(int rgb, float scale) { return new DustParticleEffect(rgb & 0xFFFFFF, scale); }
    static void dustAt(MinecraftClient m, int rgb, float scale, double x, double y, double z) { spawn(m, dust(rgb, scale), x, y, z, 0, 0, 0); }

    /** Colour palette shared by every cosmetic; s = position along the shape (0..1). */
    static int col(int mode, float s) {
        double t = Theme.t();
        return switch (mode) {
            case 1 -> Draw.mix(0xFFFFFFFF, 0xFFBFD8FF, s);
            case 2 -> Draw.mix(0xFFFFD700, 0xFFFFF3A0, s);
            case 3 -> Draw.mix(0xFFDC143C, 0xFFFF8FA3, s);
            case 4 -> Theme.hsv((float) (t * 0.15 + s), 0.7f, 1f);
            case 5 -> Draw.mix(0xFF7DD3FC, 0xFFE0F2FE, s);
            case 6 -> Draw.mix(0xFF84CC16, 0xFFBEF264, s);
            case 7 -> Draw.mix(0xFF7C3AED, 0xFFEC4899, (float) (0.5 + 0.5 * Math.sin(t * 1.5 + s * 6)));
            case 8 -> Draw.mix(0xFFFF7AB6, 0xFFFFC2E2, s);
            default -> Draw.mix(Theme.a1(), Theme.a2(), s);
        };
    }

    static boolean firstPerson(MinecraftClient m) { return m.options.getPerspective().isFirstPerson(); }
    /** {forwardX, forwardZ, rightX, rightZ} of the player's body. */
    static double[] basis(MinecraftClient m) {
        double y = Math.toRadians(m.player.getBodyYaw());
        return new double[]{-Math.sin(y), Math.cos(y), -Math.cos(y), -Math.sin(y)};
    }
    static double headTop(MinecraftClient m) { return m.player.getY() + m.player.getHeight(); }

    // ---------------------------------------------------------------- delayed tasks
    private static final class Task { int ticks; Runnable r; }
    private static final ArrayList<Task> TASKS = new ArrayList<>();
    static void later(int ticks, Runnable r) {
        if (TASKS.size() > 64) return;
        Task t = new Task(); t.ticks = ticks; t.r = r; TASKS.add(t);
    }
    public static void tickFx() {
        for (int i = TASKS.size() - 1; i >= 0; i--) {
            if (i >= TASKS.size()) continue;
            Task t = TASKS.get(i);
            if (--t.ticks <= 0) { TASKS.remove(i); t.r.run(); }
        }
    }

    // ---------------------------------------------------------------- hit effect
    public static void onAttack(Entity target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Modules.hit.enabled || mc.world == null) return;
        var r = ThreadLocalRandom.current();
        HitEffect h = Modules.hit;
        double x = target.getX(), y = target.getBodyY(0.5), z = target.getZ();
        int n = h.count.i(), cm = h.color.index;
        switch (h.style.get()) {
            case "Starburst" -> {
                ParticleEffect e = fx(h.type.index);
                for (int i = 0; i < n * 2; i++) {
                    double a = r.nextDouble() * Math.PI * 2, b = Math.acos(2 * r.nextDouble() - 1);
                    force(mc, e, x, y, z, Math.sin(b) * Math.cos(a) * 0.35, Math.cos(b) * 0.35, Math.sin(b) * Math.sin(a) * 0.35);
                }
            }
            case "Ring" -> {
                for (int step = 0; step < 4; step++) {
                    final double rad = 0.3 + step * 0.25;
                    final int st = step;
                    later(step, () -> {
                        int pts = 14 + st * 4;
                        for (int i = 0; i < pts; i++) {
                            double a = i * Math.PI * 2 / pts;
                            force(mc, dust(col(cm, i / (float) pts), 0.8f), x + Math.cos(a) * rad, y, z + Math.sin(a) * rad, 0, 0, 0);
                        }
                    });
                }
            }
            case "Pillar" -> {
                for (int step = 0; step < 6; step++) {
                    final double yy = y - 0.6 + step * 0.35;
                    later(step, () -> {
                        for (int i = 0; i < 8; i++) {
                            double a = i * Math.PI / 4;
                            force(mc, dust(col(cm, i / 8f), 0.7f), x + Math.cos(a) * 0.35, yy, z + Math.sin(a) * 0.35, 0, 0, 0);
                        }
                    });
                }
            }
            default -> {
                ParticleEffect e = fx(h.type.index);
                for (int i = 0; i < n; i++)
                    force(mc, e, x, y, z, (r.nextDouble() - 0.5) * 0.6, r.nextDouble() * 0.4, (r.nextDouble() - 0.5) * 0.6);
            }
        }
    }

    public static class HitEffect extends Module {
        final Mode style = add(new Mode("Style", 0, "Burst", "Starburst", "Ring", "Pillar"));
        final Mode type = add(new Mode("Particle", 6, PARTS));
        final Mode color = add(new Mode("Color (Ring / Pillar)", 0, COLORS));
        final Num count = add(new Num("Amount", 2, 30, 1, 10));
        public HitEffect() { super("Hit Effect", "Particle burst / ring / pillar when you hit an entity", Category.COSMETICS); }
    }

    // ---------------------------------------------------------------- wings
    public static class Wings extends Module {
        final Mode style = add(new Mode("Style", 0, "Angel", "Dragon", "Fairy", "Cyber", "Phoenix", "Butterfly", "Demon", "Crystal"));
        final Mode color = add(new Mode("Color", 0, COLORS));
        final Num size = add(new Num("Size", 0.6, 1.8, 0.1, 1.0));
        final Num density = add(new Num("Density", 1, 3, 1, 2));
        final Num flap = add(new Num("Flap speed", 1, 10, 1, 4));
        final Bool sparkle = add(new Bool("Sparkles", true));
        static final double[][] ANGEL = {{8, 1.45}, {22, 1.5}, {36, 1.4}, {50, 1.2}, {64, 1.0}, {78, 0.75}};
        static final double[][] DRAGON = {{15, 1.7}, {38, 1.6}, {60, 1.3}, {82, 0.9}};
        static final double[][] FAIRY = {{20, 1.0}, {45, 1.1}, {70, 0.8}, {-25, 0.8}, {-50, 0.6}};
        static final double[][] CYBER = {{10, 1.3}, {30, 1.3}, {50, 1.1}, {70, 0.9}, {-15, 0.9}};
        static final double[][] PHOENIX = {{5, 1.6}, {18, 1.8}, {32, 1.9}, {46, 1.8}, {60, 1.5}, {74, 1.1}, {88, 0.7}};
        static final double[][] BUTTERFLY = {{25, 1.5}, {45, 1.6}, {65, 1.3}, {-20, 1.1}, {-40, 1.0}, {-60, 0.7}};
        static final double[][] DEMON = {{20, 1.8}, {45, 1.5}, {70, 1.0}, {-10, 1.2}, {90, 0.6}};
        static final double[][] CRYSTAL = {{10, 1.2}, {35, 1.5}, {60, 1.1}, {85, 0.8}};
        double t; int tick;
        public Wings() { super("Wings", "Animated 3D particle wings (visible from behind / third person)", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || firstPerson(m)) return;
            t += flap.value * 0.05;
            if (++tick % 2 != 0) return;
            double amp = m.player.isOnGround() ? 0.16 : 0.55;
            double ang = 0.45 + Math.sin(t) * amp;
            if (m.player.isSneaking()) ang *= 0.6;
            double[] b = basis(m);
            double bx = -b[0], bz = -b[1], rx = b[2], rz = b[3];
            double by = m.player.getY() + (m.player.isSneaking() ? 1.15 : 1.4);
            double[][] f = switch (style.get()) {
                case "Dragon" -> DRAGON; case "Fairy" -> FAIRY; case "Cyber" -> CYBER; case "Phoenix" -> PHOENIX;
                case "Butterfly" -> BUTTERFLY; case "Demon" -> DEMON; case "Crystal" -> CRYSTAL; default -> ANGEL;
            };
            int cm = color.index;
            if (cm == 0 && style.is("Phoenix")) cm = 3;
            if (cm == 0 && style.is("Demon")) cm = 3;
            int n = 3 + density.i() * 2;
            double px = m.player.getX(), pz = m.player.getZ();
            for (int side = -1; side <= 1; side += 2) {
                double ox = side * rx * Math.cos(ang) + bx * Math.sin(ang);
                double oz = side * rz * Math.cos(ang) + bz * Math.sin(ang);
                for (int k = 0; k < f.length; k++) {
                    double phi = Math.toRadians(f[k][0]);
                    for (int j = 1; j <= n; j++) {
                        float s = j / (float) n;
                        double u = Math.cos(phi) * f[k][1] * s * size.value + 0.15;
                        double v = Math.sin(phi) * f[k][1] * s * size.value;
                        float sc = j == n ? 0.8f : 0.5f;
                        dustAt(m, col(cm, (k + s) / f.length), sc, px + bx * 0.22 + ox * u, by + v, pz + bz * 0.22 + oz * u);
                        if (j == n && sparkle.value && ThreadLocalRandom.current().nextInt(5) == 0) {
                            ParticleEffect e = style.is("Phoenix") ? ParticleTypes.FLAME : ParticleTypes.END_ROD;
                            spawn(m, e, px + bx * 0.22 + ox * u, by + v, pz + bz * 0.22 + oz * u, 0, 0.02, 0);
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- halo
    public static class Halo extends Module {
        final Mode style = add(new Mode("Style", 0, "Ring", "Double", "Stars"));
        final Mode color = add(new Mode("Color", 2, COLORS));
        final Num radius = add(new Num("Radius", 0.2, 0.6, 0.05, 0.35));
        double t; int tick;
        public Halo() { super("Halo", "Glowing ring above your head", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || firstPerson(m)) return;
            t += 0.12;
            if (++tick % 2 != 0) return;
            double y = headTop(m) + 0.38 + Math.sin(t * 2) * 0.02, r = radius.value, px = m.player.getX(), pz = m.player.getZ();
            int cm = color.index;
            switch (style.get()) {
                case "Double" -> {
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6 + t, b = -i * Math.PI / 6 - t;
                        dustAt(m, col(cm, i / 12f), 0.45f, px + Math.cos(a) * r, y, pz + Math.sin(a) * r);
                        dustAt(m, col(cm, i / 12f), 0.4f, px + Math.cos(b) * r * 0.75, y + 0.12, pz + Math.sin(b) * r * 0.75);
                    }
                }
                case "Stars" -> {
                    for (int s = 0; s < 4; s++) {
                        double a = t * 1.5 + s * Math.PI / 2;
                        for (int k = 0; k < 3; k++) {
                            double aa = a - k * 0.18;
                            dustAt(m, col(cm, s / 4f), 0.9f - k * 0.25f, px + Math.cos(aa) * r * 1.2, y + Math.sin(t * 3 + s) * 0.04, pz + Math.sin(aa) * r * 1.2);
                        }
                    }
                }
                default -> {
                    for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6 + t;
                        dustAt(m, col(cm, i / 12f), 0.45f, px + Math.cos(a) * r, y, pz + Math.sin(a) * r);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- hats
    public static class Hat extends Module {
        final Mode style = add(new Mode("Style", 0, "Crown", "Devil Horns", "Cat Ears", "Wizard Hat", "Bunny Ears"));
        final Mode color = add(new Mode("Color", 2, COLORS));
        int tick; double t;
        public Hat() { super("Hat", "Crown, horns, ears or a wizard hat made of particles", Category.COSMETICS); }

        public void onTick(MinecraftClient m) {
            if (m.player == null || firstPerson(m)) return;
            t += 0.1;
            if (++tick % 2 != 0) return;
            double top = headTop(m) + 0.03, px = m.player.getX(), pz = m.player.getZ();
            double[] b = basis(m);
            int cm = color.index;
            if (cm == 0 && style.is("Devil Horns")) cm = 3;
            if (cm == 0 && style.is("Wizard Hat")) cm = 7;
            switch (style.get()) {
                case "Crown" -> {
                    for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; dustAt(m, col(cm, i / 12f), 0.5f, px + Math.cos(a) * 0.28, top, pz + Math.sin(a) * 0.28); }
                    for (int s = 0; s < 6; s++) {
                        double a = s * Math.PI / 3 + 0.2;
                        for (int k = 1; k <= 3; k++)
                            dustAt(m, col(cm, k / 3f), k == 3 ? 0.8f : 0.5f, px + Math.cos(a) * 0.28, top + k * 0.08, pz + Math.sin(a) * 0.28);
                    }
                }
                case "Devil Horns" -> {
                    for (int side = -1; side <= 1; side += 2)
                        for (int j = 0; j <= 7; j++) {
                            double u = j / 7.0, lat = 0.13 + 0.12 * u, up = 0.36 * u - 0.05 * u * u, fw = -0.06 * u;
                            dustAt(m, col(cm, (float) u), j == 7 ? 0.8f : 0.55f,
                                px + b[2] * side * lat + b[0] * (fw + 0.02), top + up, pz + b[3] * side * lat + b[1] * (fw + 0.02));
                        }
                }
                case "Cat Ears" -> {
                    for (int side = -1; side <= 1; side += 2) {
                        double[][] tri = {{0.07, 0}, {0.27, 0}, {0.18, 0.24}};
                        for (int e = 0; e < 3; e++) {
                            double[] p0 = tri[e], p1 = tri[(e + 1) % 3];
                            for (int j = 0; j < 5; j++) {
                                double u = j / 5.0, lat = p0[0] + (p1[0] - p0[0]) * u, up = p0[1] + (p1[1] - p0[1]) * u;
                                dustAt(m, col(cm, (float) u), 0.5f, px + b[2] * side * lat + b[0] * 0.04, top + up, pz + b[3] * side * lat + b[1] * 0.04);
                            }
                        }
                    }
                }
                case "Wizard Hat" -> {
                    double[][] rings = {{0.42, 0.0, 14}, {0.26, 0.1, 9}, {0.18, 0.24, 7}, {0.11, 0.38, 5}, {0.05, 0.5, 3}};
                    for (double[] rg : rings)
                        for (int i = 0; i < (int) rg[2]; i++) {
                            double a = i * Math.PI * 2 / rg[2] + t * 0.2;
                            dustAt(m, col(cm, (float) (rg[1] * 2)), 0.5f, px + Math.cos(a) * rg[0], top + rg[1], pz + Math.sin(a) * rg[0]);
                        }
                    if (ThreadLocalRandom.current().nextInt(3) == 0) spawn(m, ParticleTypes.END_ROD, px, top + 0.55, pz, 0, 0.03, 0);
                }
                default -> {
                    for (int side = -1; side <= 1; side += 2)
                        for (int j = 0; j <= 8; j++) {
                            double u = j / 8.0, w = 0.055 * Math.sin(Math.PI * u), up = 0.6 * u;
                            double lat = 0.12 + 0.05 * u;
                            for (int e = -1; e <= 1; e += 2)
                                dustAt(m, col(cm, (float) u), 0.45f, px + b[2] * side * (lat + w * e), top + up, pz + b[3] * side * (lat + w * e));
                        }
                }
            }
        }
    }

    // ---------------------------------------------------------------- aura
    public static class Aura extends Module {
        final Mode style = add(new Mode("Style", 0, "Ring", "Helix", "Stars", "Tornado", "DNA", "Galaxy"));
        final Mode type = add(new Mode("Particle (Ring / Helix / Stars)", 0, PARTS));
        final Mode color = add(new Mode("Color (Tornado / DNA / Galaxy)", 0, COLORS));
        final Num radius = add(new Num("Radius", 0.4, 2.0, 0.1, 0.9));
        final Num speed = add(new Num("Speed", 1, 10, 1, 4));
        final Bool firstPerson = add(new Bool("Show in first person", false));
        double t; int tick;
        public Aura() { super("Aura", "Animated particle aura around you", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || (!firstPerson.value && firstPerson(m))) return;
            t += speed.value * 0.08;
            double r = radius.value, px = m.player.getX(), py = m.player.getY(), pz = m.player.getZ();
            ParticleEffect e = fx(type.index);
            int cm = color.index;
            switch (style.get()) {
                case "Ring" -> { for (int i = 0; i < 2; i++) { double a = t + i * Math.PI;
                    spawn(m, e, px + Math.cos(a) * r, py + 1.0, pz + Math.sin(a) * r, 0, 0, 0); } }
                case "Helix" -> { double h = (Math.sin(t * 0.5) * 0.5 + 0.5) * 1.8;
                    for (int i = 0; i < 2; i++) { double a = t * 2 + i * Math.PI;
                        spawn(m, e, px + Math.cos(a) * r, py + h, pz + Math.sin(a) * r, 0, 0, 0); } }
                case "Tornado" -> {
                    if (++tick % 2 != 0) return;
                    for (int k = 0; k < 14; k++) {
                        double u = k / 14.0, a = t * 2 + u * 9, rr = 0.15 + u * r;
                        dustAt(m, col(cm, (float) u), 0.55f, px + Math.cos(a) * rr, py + u * 2.1, pz + Math.sin(a) * rr);
                    }
                }
                case "DNA" -> {
                    if (++tick % 2 != 0) return;
                    for (int k = 0; k < 16; k++) {
                        double u = k / 16.0, a = t * 1.5 + u * 10, y = py + u * 2.0;
                        dustAt(m, col(cm, (float) u), 0.55f, px + Math.cos(a) * r * 0.6, y, pz + Math.sin(a) * r * 0.6);
                        dustAt(m, col(cm, (float) (1 - u)), 0.55f, px + Math.cos(a + Math.PI) * r * 0.6, y, pz + Math.sin(a + Math.PI) * r * 0.6);
                        if (k % 4 == 0) dustAt(m, col(cm, 0.5f), 0.35f, px, y, pz);
                    }
                }
                case "Galaxy" -> {
                    if (++tick % 2 != 0) return;
                    for (int arm = 0; arm < 3; arm++)
                        for (int k = 1; k <= 7; k++) {
                            double u = k / 7.0, a = t * 0.8 + arm * Math.PI * 2 / 3 + u * 3.2, rr = u * r * 1.4;
                            dustAt(m, col(cm, (float) u), 0.5f, px + Math.cos(a) * rr, py + 0.08, pz + Math.sin(a) * rr);
                        }
                }
                default -> { var rn = ThreadLocalRandom.current();
                    spawn(m, e, px + (rn.nextDouble() - 0.5) * r * 2, py + rn.nextDouble() * 1.9, pz + (rn.nextDouble() - 0.5) * r * 2, 0, 0.01, 0); }
            }
        }
    }

    // ---------------------------------------------------------------- orbs
    public static class Orbit extends Module {
        final Mode plane = add(new Mode("Plane", 0, "Flat", "Wave", "Tilted", "Vertical"));
        final Mode color = add(new Mode("Color", 7, COLORS));
        final Num count = add(new Num("Orbs", 1, 6, 1, 3));
        final Num radius = add(new Num("Radius", 0.5, 2.0, 0.1, 1.0));
        final Num speed = add(new Num("Speed", 1, 10, 1, 4));
        final Bool firstPerson = add(new Bool("Show in first person", false));
        double t;
        public Orbit() { super("Orbit", "Glowing orbs with comet tails circling around you", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || (!firstPerson.value && firstPerson(m))) return;
            t += speed.value * 0.05;
            double[] b = basis(m);
            double px = m.player.getX(), py = m.player.getY() + 1.0, pz = m.player.getZ(), R = radius.value;
            int n = count.i();
            for (int o = 0; o < n; o++) {
                for (int tail = 0; tail < 4; tail++) {
                    double a = t - tail * 0.16 + o * Math.PI * 2 / n;
                    double x = Math.cos(a) * R, z = Math.sin(a) * R, y = 0.3;
                    switch (plane.get()) {
                        case "Wave" -> y += Math.sin(a * 2) * 0.3;
                        case "Tilted" -> y += Math.sin(a) * R * 0.45;
                        case "Vertical" -> { double lx = Math.cos(a) * R; x = b[2] * lx; z = b[3] * lx; y = 0.3 + Math.sin(a) * R * 0.8; }
                        default -> {}
                    }
                    dustAt(m, col(color.index, o / (float) n), tail == 0 ? 1.0f : 0.7f - tail * 0.12f, px + x, py + y, pz + z);
                }
            }
        }
    }

    // ---------------------------------------------------------------- familiar
    public static class Familiar extends Module {
        final Mode color = add(new Mode("Color", 0, COLORS));
        final Bool sparks = add(new Bool("Sparks", true));
        double fx, fy, fz, t; boolean init;
        public Familiar() { super("Familiar", "A glowing spirit that floats and follows you", Category.COSMETICS); }
        public void onEnable() { init = false; }
        public void onTick(MinecraftClient m) {
            if (m.player == null) return;
            t += 0.15;
            double[] b = basis(m);
            double tx = m.player.getX() - b[0] * 0.5 + b[2] * 0.9, tz = m.player.getZ() - b[1] * 0.5 + b[3] * 0.9;
            double ty = m.player.getY() + 1.9 + Math.sin(t) * 0.12;
            double d2 = (tx - fx) * (tx - fx) + (tz - fz) * (tz - fz) + (ty - fy) * (ty - fy);
            if (!init || d2 > 64) { fx = tx; fy = ty; fz = tz; init = true; }
            fx += (tx - fx) * 0.18; fy += (ty - fy) * 0.18; fz += (tz - fz) * 0.18;
            if (firstPerson(m) && d2 < 4) return;
            var rn = ThreadLocalRandom.current();
            for (int i = 0; i < 3; i++)
                dustAt(m, col(color.index, i / 3f), 0.9f - i * 0.15f, fx + (rn.nextDouble() - 0.5) * 0.08, fy + (rn.nextDouble() - 0.5) * 0.08, fz + (rn.nextDouble() - 0.5) * 0.08);
            for (int k = 0; k < 3; k++) {
                double a = t * 2 + k * Math.PI * 2 / 3;
                dustAt(m, col(color.index, 0.7f), 0.4f, fx + Math.cos(a) * 0.16, fy + Math.sin(a * 1.3) * 0.08, fz + Math.sin(a) * 0.16);
            }
            if (sparks.value && rn.nextInt(3) == 0) spawn(m, ParticleTypes.END_ROD, fx, fy, fz, (rn.nextDouble() - 0.5) * 0.04, -0.02, (rn.nextDouble() - 0.5) * 0.04);
        }
    }

    // ---------------------------------------------------------------- magic circle
    public static class MagicCircle extends Module {
        final Mode style = add(new Mode("Style", 0, "Pentagram", "Hexagram", "Sun"));
        final Mode color = add(new Mode("Color", 7, COLORS));
        final Num radius = add(new Num("Radius", 0.6, 2.5, 0.1, 1.3));
        final Num speed = add(new Num("Speed", 1, 10, 1, 3));
        final Bool firstPerson = add(new Bool("Show in first person", true));
        double t; int tick;
        public MagicCircle() { super("Magic Circle", "Rotating glowing sigil under your feet", Category.COSMETICS); }

        void poly(MinecraftClient m, int n, int step, double R, double rot, int per, int cm) {
            double px = m.player.getX(), py = m.player.getY() + 0.04, pz = m.player.getZ();
            for (int i = 0; i < n; i++) {
                double a0 = rot + i * Math.PI * 2 / n, a1 = rot + ((i + step) % n) * Math.PI * 2 / n;
                for (int j = 0; j < per; j++) {
                    double u = j / (double) per;
                    dustAt(m, col(cm, (float) u), 0.5f, px + R * (Math.cos(a0) * (1 - u) + Math.cos(a1) * u), py, pz + R * (Math.sin(a0) * (1 - u) + Math.sin(a1) * u));
                }
            }
        }

        public void onTick(MinecraftClient m) {
            if (m.player == null || (!firstPerson.value && firstPerson(m))) return;
            t += speed.value * 0.03;
            if (++tick % 2 != 0) return;
            double R = radius.value, px = m.player.getX(), py = m.player.getY() + 0.04, pz = m.player.getZ();
            int cm = color.index;
            for (int i = 0; i < 28; i++) { double a = i * Math.PI * 2 / 28; dustAt(m, col(cm, i / 28f), 0.45f, px + Math.cos(a) * R, py, pz + Math.sin(a) * R); }
            for (int i = 0; i < 14; i++) { double a = -t + i * Math.PI * 2 / 14; dustAt(m, col(cm, 1 - i / 14f), 0.4f, px + Math.cos(a) * R * 0.5, py, pz + Math.sin(a) * R * 0.5); }
            switch (style.get()) {
                case "Hexagram" -> { poly(m, 3, 1, R * 0.95, t, 5, cm); poly(m, 3, 1, R * 0.95, t + Math.PI, 5, cm); }
                case "Sun" -> {
                    for (int i = 0; i < 12; i++) {
                        double a = t + i * Math.PI / 6;
                        for (int j = 1; j <= 4; j++) dustAt(m, col(cm, j / 4f), 0.45f, px + Math.cos(a) * R * (0.5 + j * 0.12), py, pz + Math.sin(a) * R * (0.5 + j * 0.12));
                    }
                }
                default -> poly(m, 5, 2, R * 0.95, t, 5, cm);
            }
        }
    }

    // ---------------------------------------------------------------- storm cloud
    public static class Cloud extends Module {
        final Bool lightning = add(new Bool("Lightning", true));
        int tick, bolt;
        public Cloud() { super("Storm Cloud", "A little rain cloud that follows your head", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || firstPerson(m)) return;
            var rn = ThreadLocalRandom.current();
            double px = m.player.getX(), pz = m.player.getZ(), cy = headTop(m) + 0.8;
            if (++tick % 2 == 0)
                for (int i = 0; i < 12; i++) {
                    double a = rn.nextDouble() * Math.PI * 2, r = rn.nextDouble() * 0.5;
                    int g = 150 + rn.nextInt(70);
                    dustAt(m, Draw.argb(255, g, g, g + 15), 1.2f, px + Math.cos(a) * r, cy + rn.nextDouble() * 0.2, pz + Math.sin(a) * r);
                }
            for (int i = 0; i < 2; i++) {
                double a = rn.nextDouble() * Math.PI * 2, r = rn.nextDouble() * 0.45;
                spawn(m, ParticleTypes.FALLING_WATER, px + Math.cos(a) * r, cy - 0.05, pz + Math.sin(a) * r, 0, -0.1, 0);
            }
            if (lightning.value && --bolt <= 0) {
                bolt = 50 + rn.nextInt(80);
                double bx = px + (rn.nextDouble() - 0.5) * 0.3, bz = pz + (rn.nextDouble() - 0.5) * 0.3, y = cy;
                for (int k = 0; k < 9 && y > m.player.getY(); k++) {
                    dustAt(m, 0xFFFFF59D, 1.0f, bx, y, bz);
                    bx += (rn.nextDouble() - 0.5) * 0.18; bz += (rn.nextDouble() - 0.5) * 0.18; y -= 0.22;
                }
            }
        }
    }

    // ---------------------------------------------------------------- trails
    public static class Trail extends Module {
        final Mode style = add(new Mode("Style", 0, "Particles", "Comet", "Footsteps", "Rainbow"));
        final Mode type = add(new Mode("Particle (Particles)", 1, PARTS));
        final Mode color = add(new Mode("Color (dust styles)", 0, COLORS));
        final Num amount = add(new Num("Amount", 1, 6, 1, 2));
        final Bool firstPerson = add(new Bool("Show in first person", false));
        double lx, lz, dist; boolean left;
        public Trail() { super("Trail", "Particle / comet / footstep trail while you move", Category.COSMETICS); }
        public void onTick(MinecraftClient m) {
            if (m.player == null) return;
            double d = Math.hypot(m.player.getX() - lx, m.player.getZ() - lz);
            lx = m.player.getX(); lz = m.player.getZ();
            if (d < 0.05 || d > 3 || (!firstPerson.value && firstPerson(m))) return;
            dist += d;
            var rn = ThreadLocalRandom.current();
            double py = m.player.getY();
            switch (style.get()) {
                case "Comet" -> {
                    for (int i = 0; i < amount.i() * 2; i++) {
                        double s = rn.nextDouble();
                        dustAt(m, col(color.index, (float) s), 0.9f - (float) s * 0.5f, lx + (rn.nextDouble() - 0.5) * 0.3, py + 0.9 + (rn.nextDouble() - 0.5) * 0.5, lz + (rn.nextDouble() - 0.5) * 0.3);
                    }
                }
                case "Footsteps" -> {
                    if (dist < 0.65 || !m.player.isOnGround()) return;
                    dist = 0; left = !left;
                    double[] b = basis(m);
                    double cx = lx + b[2] * (left ? 0.16 : -0.16), cz = lz + b[3] * (left ? 0.16 : -0.16);
                    for (int i = 0; i < 6; i++)
                        dustAt(m, col(color.index, i / 6f), 0.7f, cx + b[0] * (i - 2.5) * 0.07 + (rn.nextDouble() - 0.5) * 0.04, py + 0.03, cz + b[1] * (i - 2.5) * 0.07 + (rn.nextDouble() - 0.5) * 0.04);
                }
                case "Rainbow" -> {
                    for (int i = 0; i < amount.i() + 1; i++)
                        dustAt(m, Theme.hsv((float) (dist * 0.25 + i * 0.07), 0.75f, 1f), 0.9f, lx + (rn.nextDouble() - 0.5) * 0.35, py + 0.08 + rn.nextDouble() * 0.08, lz + (rn.nextDouble() - 0.5) * 0.35);
                }
                default -> {
                    ParticleEffect e = fx(type.index);
                    for (int i = 0; i < amount.i(); i++)
                        spawn(m, e, lx + (rn.nextDouble() - 0.5) * 0.4, py + 0.1 + rn.nextDouble() * 0.3, lz + (rn.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
                }
            }
        }
    }
}
