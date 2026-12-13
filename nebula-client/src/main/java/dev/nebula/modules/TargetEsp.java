package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Perf;
import dev.nebula.util.Project;
import dev.nebula.util.Theme;
import dev.nebula.util.Tracker;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Target ESP in the style of popular PvP visuals: scanning ring, orbiting ghosts, floating playing cards,
 * rotating marker or box. Only drawn for a target you can actually see (never through walls). When you kill
 * the target in Cards mode every card is sliced into four pieces that fall apart.
 */
public final class TargetEsp extends Module {
    private final Setting.Mode style = add(new Setting.Mode("Style", 3, "Ring", "Box", "Ring + Box", "Ghosts", "Cards", "Marker", "Steam"));
    private final Setting.Num steamCount = add(new Setting.Num("Steam Orbs", 18, 6, 40, 1));
    private final Setting.Bool info = add(new Setting.Bool("Name & Health", true));
    private final Setting.Bool healthColor = add(new Setting.Bool("Color by Health", true));
    private final Setting.Bool glow = add(new Setting.Bool("Glow", true));
    private final Setting.Num thick = add(new Setting.Num("Thickness", 1.2, 0.6, 3, 0.1));
    private final Setting.Num speed = add(new Setting.Num("Speed", 1.0, 0.3, 3.0, 0.1));
    private final Setting.Num cardCount = add(new Setting.Num("Cards", 8, 4, 14, 1));
    private final Setting.Num cardSize = add(new Setting.Num("Card Size", 0.34, 0.2, 0.7, 0.02));

    private static final String[] RANKS = {"A", "K", "Q", "J", "10", "9", "8", "7"};

    private final Anim boost = new Anim(0, 3f);
    private final float[] P = new float[2];
    private final List<Shard> shards = new ArrayList<>();
    private final List<Slash> slashes = new ArrayList<>();
    private double ex, ey, ez, spin;
    private LivingEntity last;
    private long lastNs = System.nanoTime(), seenKill, seenHit, snapMs;
    private float[][] snap;

    public TargetEsp() {
        super("Target ESP", "Ring, ghosts, cards or marker on your target (visible targets only)", Category.PVP);
        keyLabel = "Keybind";
    }

    private static final class Shard {
        float x, y, vx, vy, rot, vr, roll, wsc, sc;
        int suit, rank, qx, qy;
        boolean front;
        long born;
    }

    private static final class Slash {
        float x, y, ang;
        long born;
    }

    private LivingEntity pick() {
        LivingEntity t = Pvp.target();
        if (t == null && mc.player != null) {
            LivingEntity a = Tracker.last;
            if (a != null && a.isAlive() && !a.isRemoved() && System.currentTimeMillis() - Tracker.hitTime < 5000
                    && mc.player.distanceTo(a) <= 24f && mc.player.canSee(a)) t = a;
        }
        return t;
    }

    @Override
    public void onOverlay(DrawContext c, int sw, int sh) {
        float k = toggle.get();
        long nowMs = System.currentTimeMillis();
        long ns = System.nanoTime();
        float dt = Math.min(0.1f, (ns - lastNs) / 1.0e9f);
        lastNs = ns;

        if (Tracker.killStamp != seenKill) {
            seenKill = Tracker.killStamp;
            if (snap != null && nowMs - snapMs < 500 && style.index == 4) cut(nowMs);
            snap = null;
        }
        if (!shards.isEmpty() || !slashes.isEmpty()) drawShards(c, nowMs, dt);

        LivingEntity t = pick();
        if (t == null || k < 0.02f || !Project.update(mc, sw, sh)) {
            last = null;
            return;
        }
        if (last != t) {
            last = t;
            ex = t.getX();
            ey = t.getY();
            ez = t.getZ();
        }
        double sm = 1.0 - Math.exp(-dt * 26.0);
        ex += (t.getX() - ex) * sm;
        ey += (t.getY() - ey) * sm;
        ez += (t.getZ() - ez) * sm;
        if (Tracker.hitTime != seenHit) {
            seenHit = Tracker.hitTime;
            boost.snap(1f);
        }
        boost.set(0f);
        spin += dt * speed.value * (1.0 + 2.2 * boost.get());

        float hp = Math.max(0f, Math.min(1f, t.getHealth() / Math.max(1f, t.getMaxHealth())));
        int col = healthColor.value ? Draw.lerp(0xFFFF4D5E, 0xFF4DFF9A, hp) : Theme.accent();
        int c1 = healthColor.value ? col : Theme.accent();
        int c2 = healthColor.value ? Draw.lerp(col, 0xFFFFFFFF, 0.45f) : Theme.accent2();
        double w = t.getWidth() / 2.0, h = t.getHeight();
        float th = (float) thick.value;

        switch (style.index) {
            case 0 -> ring(c, sw, sh, k, w, h, th, c1, c2);
            case 1 -> box(c, sw, sh, w, h, th, Draw.alpha(col, k * 0.85f));
            case 2 -> {
                ring(c, sw, sh, k, w, h, th, c1, c2);
                box(c, sw, sh, w, h, th, Draw.alpha(col, k * 0.7f));
            }
            case 3 -> ghosts(c, sw, sh, k, w, h, c1, c2);
            case 4 -> cards(c, sw, sh, k, w, h, c1, c2);
            case 5 -> marker(c, sw, sh, k, w, h, th, c1, c2);
            default -> steam(c, sw, sh, k, w, h, c1, c2);
        }

        if (info.value && Project.to(ex, ey + h + 0.35, ez, sw, sh, P)) {
            String name = t.getName().getString();
            String hpTxt = String.format(Locale.ROOT, "%.1f", t.getHealth());
            float bw = Math.max(70f, Draw.widthF(name, 8.5f, true) + 16f);
            float bx = P[0] - bw / 2f, by = P[1] - 22f;
            Draw.panel(c, bx, by, bw, 22f, k);
            Draw.textM(c, name, bx + 8, by + 8, Draw.alpha(Theme.TEXT, k), 8.5f, true);
            Draw.textMR(c, hpTxt, bx + bw - 7, by + 8, Draw.alpha(col, k), 8f, true);
            Draw.rrect(c, bx + 8, by + 15, bw - 16, 3, 1.5f, Draw.alpha(Theme.TRACK, k));
            Draw.rrect(c, bx + 8, by + 15, Math.max(3f, (bw - 16) * hp), 3, 1.5f, Draw.alpha(col, k));
        }
    }

    // ------------------------------------------------------------------ ring (scanning circle)
    private void ring(DrawContext c, int sw, int sh, float k, double w, double h, float th, int c1, int c2) {
        double r = w + 0.3;
        int seg = Perf.level >= 1 ? 26 : 44;
        int layers = Perf.level >= 1 ? 2 : 5;
        ringAt(c, sw, sh, ey + 0.03, r, seg, th, c1, c2, k * 0.35f, false);
        for (int l = 0; l < layers; l++) {
            double ph = spin * 0.45 - l * 0.035;
            double y = ey + (0.5 - 0.5 * Math.cos(ph * Math.PI * 2.0)) * h;
            ringAt(c, sw, sh, y, r, seg, th * (1f - l * 0.12f), c1, c2, k * (1f - l / (float) layers), l == 0);
        }
    }

    private void ringAt(DrawContext c, int sw, int sh, double y, double r, int seg, float th, int c1, int c2, float al, boolean glowOn) {
        boolean have = false;
        float px = 0, py = 0;
        for (int i = 0; i <= seg; i++) {
            double a = i * Math.PI * 2.0 / seg + spin * 1.4;
            if (!Project.to(ex + Math.cos(a) * r, y, ez + Math.sin(a) * r, sw, sh, P)) {
                have = false;
                continue;
            }
            if (have) {
                float f = Math.abs(2f * i / seg - 1f);
                int col = Draw.lerp(c1, c2, f);
                if (glowOn && glow.value) Draw.line(c, px, py, P[0], P[1], th * 3.2f, Draw.alpha(col, al * 0.16f));
                Draw.line(c, px, py, P[0], P[1], th, Draw.alpha(col, al));
            }
            px = P[0];
            py = P[1];
            have = true;
        }
    }

    // ------------------------------------------------------------------ ghosts (orbs with fading tails)
    private void ghosts(DrawContext c, int sw, int sh, float k, double w, double h, int c1, int c2) {
        int n = 3;
        int trail = Perf.level >= 1 ? 8 : 16;
        double r = w + 0.5;
        for (int i = 0; i < n; i++) {
            float base = i / (float) n;
            for (int j = trail; j >= 0; j--) {
                double a = spin * 2.2 + i * Math.PI * 2.0 / n - j * 0.075;
                double y = ey + h * (0.52 + 0.38 * Math.sin(spin * 1.6 + i * 2.1 - j * 0.05));
                double x = ex + Math.cos(a) * r, z = ez + Math.sin(a) * r;
                if (!Project.to(x, y, z, sw, sh, P)) continue;
                float ppb = Project.pxPerBlock(x, y, z);
                float f = 1f - j / (float) (trail + 1);
                int col = Draw.lerp(c1, c2, base + (1f - f) * 0.5f);
                float rad = Math.max(0.8f, ppb * 0.11f * (0.35f + 0.65f * f));
                if (j == 0) {
                    if (glow.value) {
                        Draw.discFast(c, P[0], P[1], rad * 3.4f, Draw.alpha(col, k * 0.10f));
                        Draw.discFast(c, P[0], P[1], rad * 2.1f, Draw.alpha(col, k * 0.22f));
                    }
                    Draw.discFast(c, P[0], P[1], rad * 1.2f, Draw.alpha(col, k * 0.9f));
                    Draw.discFast(c, P[0], P[1], rad * 0.55f, Draw.alpha(0xFFFFFFFF, k));
                } else {
                    Draw.discFast(c, P[0], P[1], rad, Draw.alpha(col, k * f * f * 0.85f));
                }
            }
        }
    }

    // ------------------------------------------------------------------ marker (rotating brackets)
    /** Glowing orbs that spiral around the target like steam, each dragging a fading tail. */
    private void steam(DrawContext c, int sw, int sh, float k, double w, double h, int c1, int c2) {
        int n = (int) steamCount.value;
        int tail = Perf.level > 0 ? 3 : 7;
        for (int i = 0; i < n; i++) {
            double ph = i / (double) n;
            double rate = 0.8 + 0.7 * ((i * 37 % 11) / 11.0);
            double h1 = (i * 53 % 17) / 17.0;
            for (int j = tail; j >= 0; j--) {
                double a = spin * rate * 1.6 + ph * Math.PI * 2 - j * 0.11;
                double r = w + 0.22 + 0.16 * Math.sin(spin * 0.9 + i * 1.3 - j * 0.1);
                double yy = ey + h * (0.5 + 0.5 * Math.sin(spin * 0.7 * rate + h1 * 6.28 - j * 0.08));
                if (!Project.to(ex + Math.cos(a) * r, yy, ez + Math.sin(a) * r, sw, sh, P)) continue;
                float f = 1f - j / (float) (tail + 1);
                int col = Draw.lerp(c1, c2, (float) (0.5 + 0.5 * Math.sin(i + spin)));
                float rad = (j == 0 ? 2.4f : 1.9f) * f + 0.4f;
                if (j == 0 && glow.value) Draw.discFast(c, P[0], P[1], 7f, Draw.alpha(col, 0.10f * k));
                if (glow.value) Draw.discFast(c, P[0], P[1], rad * 2.4f, Draw.alpha(col, 0.10f * f * k));
                Draw.discFast(c, P[0], P[1], rad, Draw.alpha(j == 0 ? 0xFFFFFFFF : col, (j == 0 ? 0.95f : 0.55f * f) * k));
            }
        }
    }

    private void marker(DrawContext c, int sw, int sh, float k, double w, double h, float th, int c1, int c2) {
        double cy = ey + h * 0.55;
        if (!Project.to(ex, cy, ez, sw, sh, P)) return;
        float ppb = Project.pxPerBlock(ex, cy, ez);
        float s = Math.max(6f, (float) (Math.max(w, h * 0.35) + 0.25) * ppb) * (0.92f + 0.08f * (float) Math.sin(spin * 5));
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(P[0], P[1]);
        m.rotate((float) (spin * 1.6));
        if (glow.value) Draw.discFast(c, 0, 0, s * 1.1f, Draw.alpha(c1, k * 0.07f));
        for (int i = 0; i < 4; i++) {
            m.pushMatrix();
            m.rotate(i * 1.5707964f);
            int col = Draw.alpha(Draw.lerp(c1, c2, i / 3f), k);
            if (glow.value) {
                Draw.line(c, -s, -s, -s * 0.35f, -s, th * 3.4f, Draw.alpha(c1, k * 0.14f));
                Draw.line(c, -s, -s, -s, -s * 0.35f, th * 3.4f, Draw.alpha(c1, k * 0.14f));
            }
            Draw.line(c, -s, -s, -s * 0.35f, -s, th * 1.5f, col);
            Draw.line(c, -s, -s, -s, -s * 0.35f, th * 1.5f, col);
            m.popMatrix();
        }
        m.popMatrix();
    }

    // ------------------------------------------------------------------ box
    private void box(DrawContext c, int sw, int sh, double w, double h, float th, int col) {
        double[][] v = new double[8][];
        for (int i = 0; i < 8; i++) {
            v[i] = new double[]{(i & 1) == 0 ? ex - w : ex + w, (i & 2) == 0 ? ey : ey + h, (i & 4) == 0 ? ez - w : ez + w};
        }
        int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        float[] q = new float[2];
        for (int[] ed : e) {
            double[] a = v[ed[0]], b = v[ed[1]];
            if (Project.to(a[0], a[1], a[2], sw, sh, P) && Project.to(b[0], b[1], b[2], sw, sh, q)) {
                Draw.line(c, P[0], P[1], q[0], q[1], th * 0.8f, col);
            }
        }
    }

    // ------------------------------------------------------------------ cards
    private void cards(DrawContext c, int sw, int sh, float k, double w, double h, int c1, int c2) {
        int n = (int) cardCount.value;
        if (Perf.level >= 2) n = Math.min(n, 6);
        double radius = w + 0.8;
        double camX = mc.player.getX(), camZ = mc.player.getZ();
        List<float[]> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double a = spin * 1.2 + i * Math.PI * 2.0 / n;
            double y = ey + h * (0.18 + 0.72 * ((i * 0.381966) % 1.0)) + 0.07 * Math.sin(spin * 2.3 + i);
            double x = ex + Math.cos(a) * radius, z = ez + Math.sin(a) * radius;
            if (!Project.to(x, y, z, sw, sh, P)) continue;
            float ppb = Project.pxPerBlock(x, y, z);
            double na = a + spin * 1.5 + i * 0.9;
            double vx = x - camX, vz = z - camZ, vl = Math.max(0.001, Math.hypot(vx, vz));
            double dot = (Math.cos(na) * vx + Math.sin(na) * vz) / vl;
            float wsc = (float) Math.max(0.12, Math.abs(dot));
            float sc = (float) (cardSize.value * ppb / 20.0);
            float roll = (float) (0.28 * Math.sin(spin * 1.7 + i));
            list.add(new float[]{P[0], P[1], wsc, sc, roll, i % 4, (i * 3 + 1) % RANKS.length, dot < 0 ? 1f : 0f, ppb});
        }
        list.sort((a, b) -> Float.compare(a[8], b[8]));
        for (float[] f : list) card(c, f[0], f[1], f[2], f[3], f[4], (int) f[5], (int) f[6], f[7] > 0.5f, k, c1, c2);
        snap = list.toArray(new float[0][]);
        snapMs = System.currentTimeMillis();
    }

    private static boolean red(int suit) {
        return suit == 1 || suit == 2;
    }

    private void card(DrawContext c, float cx, float cy, float wsc, float sc, float roll, int suit, int rank, boolean front,
                      float al, int c1, int c2) {
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(cx, cy);
        m.rotate(roll);
        m.scale(Math.max(0.01f, sc * wsc), Math.max(0.01f, sc));
        if (glow.value) Draw.rrectFast(c, -12.5f, -16.5f, 25f, 33f, 5f, Draw.alpha(c1, 0.20f * al));
        Draw.rrect(c, -10.8f, -14.8f, 21.6f, 29.6f, 3.2f, Draw.alpha(c1, 0.75f * al));
        if (front) {
            Draw.rrect(c, -10, -14, 20, 28, 2.6f, Draw.alpha(0xFFF7F7FB, al));
            int ink = red(suit) ? 0xFFE0334A : 0xFF16161F;
            Draw.textM(c, RANKS[rank], -8f, -9.5f, Draw.alpha(ink, al), 6.5f, true);
            suit(c, suit, -5.2f, -3.6f, 3.6f, Draw.alpha(ink, al));
            Draw.textMR(c, RANKS[rank], 8f, 9.5f, Draw.alpha(ink, al), 6.5f, true);
            suit(c, suit, 5.2f, 3.6f, 3.6f, Draw.alpha(ink, al));
            suit(c, suit, 0f, 0f, 8f, Draw.alpha(ink, al));
        } else {
            Draw.rrect(c, -10, -14, 20, 28, 2.6f, Draw.alpha(0xFF1B1530, al));
            Draw.rrect(c, -8, -12, 16, 24, 1.8f, Draw.alpha(c1, 0.30f * al));
            m.pushMatrix();
            m.rotate(0.7853982f);
            Draw.rrect(c, -4.5f, -4.5f, 9f, 9f, 1.2f, Draw.alpha(c2, 0.85f * al));
            m.popMatrix();
        }
        m.popMatrix();
    }

    /** Vector card suits (0 spade, 1 heart, 2 diamond, 3 club), centered on x/y, s = half size. */
    private static void suit(DrawContext c, int id, float x, float y, float s, int col) {
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        if (id <= 1) {
            m.pushMatrix();
            if (id == 0) m.scale(1f, -1f);
            float l = s * 0.95f, d = l * 0.7071f;
            m.translate(0f, -d * 0.12f);
            Draw.disc(c, -d / 2f, -d / 2f, l / 2f, col);
            Draw.disc(c, d / 2f, -d / 2f, l / 2f, col);
            m.pushMatrix();
            m.rotate(0.7853982f);
            Draw.rrectFast(c, -l / 2f, -l / 2f, l, l, 0f, col);
            m.popMatrix();
            m.popMatrix();
            if (id == 0) Draw.rrectFast(c, -s * 0.09f, s * 0.30f, s * 0.18f, s * 0.55f, 0f, col);
        } else if (id == 2) {
            m.scale(0.74f, 1.08f);
            m.rotate(0.7853982f);
            Draw.rrectFast(c, -s * 0.55f, -s * 0.55f, s * 1.1f, s * 1.1f, 0f, col);
        } else {
            float r = s * 0.30f;
            Draw.disc(c, 0f, -s * 0.30f, r, col);
            Draw.disc(c, -s * 0.32f, s * 0.12f, r, col);
            Draw.disc(c, s * 0.32f, s * 0.12f, r, col);
            Draw.rrectFast(c, -s * 0.08f, s * 0.05f, s * 0.16f, s * 0.8f, 0f, col);
        }
        m.popMatrix();
    }

    // ------------------------------------------------------------------ cut cards into pieces on kill
    private void cut(long now) {
        Random r = new Random();
        for (float[] f : snap) {
            Slash sl = new Slash();
            sl.x = f[0];
            sl.y = f[1];
            sl.ang = -0.9f + r.nextFloat() * 1.8f;
            sl.born = now;
            slashes.add(sl);
            float cr = (float) Math.cos(f[4]), sr = (float) Math.sin(f[4]);
            for (int qy = 0; qy < 2; qy++) {
                for (int qx = 0; qx < 2; qx++) {
                    float sx = qx == 0 ? -1 : 1, sy = qy == 0 ? -1 : 1;
                    float lx = sx * 5f * f[3] * f[2], ly = sy * 7f * f[3];
                    Shard s = new Shard();
                    s.x = f[0] + cr * lx - sr * ly;
                    s.y = f[1] + sr * lx + cr * ly;
                    s.vx = sx * (40f + r.nextFloat() * 80f);
                    s.vy = sy * (30f + r.nextFloat() * 50f) - 70f;
                    s.rot = 0f;
                    s.vr = (r.nextFloat() - 0.5f) * 8f;
                    s.roll = f[4];
                    s.wsc = f[2];
                    s.sc = f[3];
                    s.suit = (int) f[5];
                    s.rank = (int) f[6];
                    s.front = f[7] > 0.5f;
                    s.qx = qx;
                    s.qy = qy;
                    s.born = now;
                    shards.add(s);
                }
            }
        }
    }

    private void drawShards(DrawContext c, long now, float dt) {
        int c1 = Theme.accent();
        for (Iterator<Slash> it = slashes.iterator(); it.hasNext(); ) {
            Slash s = it.next();
            float age = (now - s.born) / 200f;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            float dx = (float) Math.cos(s.ang) * 34f, dy = (float) Math.sin(s.ang) * 34f;
            Draw.line(c, s.x - dx, s.y - dy, s.x + dx, s.y + dy, 5f * (1f - age), Draw.alpha(c1, 0.35f * (1f - age)));
            Draw.line(c, s.x - dx, s.y - dy, s.x + dx, s.y + dy, 1.6f * (1f - age), Draw.alpha(0xFFFFFFFF, 1f - age));
        }
        for (Iterator<Shard> it = shards.iterator(); it.hasNext(); ) {
            Shard s = it.next();
            float age = (now - s.born) / 1100f;
            if (age >= 1f) {
                it.remove();
                continue;
            }
            s.vy += 380f * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.rot += s.vr * dt;
            float al = 1f - Math.max(0f, (age - 0.55f) / 0.45f);
            Matrix3x2fStack m = c.getMatrices();
            m.pushMatrix();
            m.translate(s.x, s.y);
            m.rotate(s.roll + s.rot);
            m.scale(Math.max(0.01f, s.sc * s.wsc), Math.max(0.01f, s.sc));
            quarter(c, s, al, c1);
            m.popMatrix();
        }
    }

    private void quarter(DrawContext c, Shard s, float al, int accent) {
        float x0 = s.qx == 0 ? -10f : 0f, y0 = s.qy == 0 ? -14f : 0f;
        float x1 = x0 + 10f, y1 = y0 + 14f;
        int base = Draw.alpha(s.front ? 0xFFF7F7FB : 0xFF1B1530, al);
        Draw.rrect(c, x0, y0, 10f, 14f, 2.6f, base);
        // square off the three corners that are not the card's own outer corner
        float ox = s.qx == 0 ? x0 : x1, oy = s.qy == 0 ? y0 : y1;
        float[][] corners = {{x0, y0}, {x1, y0}, {x0, y1}, {x1, y1}};
        for (float[] cr : corners) {
            if (cr[0] == ox && cr[1] == oy) continue;
            Draw.fill(c, cr[0] == x0 ? cr[0] : cr[0] - 2.6f, cr[1] == y0 ? cr[1] : cr[1] - 2.6f, 2.6f, 2.6f, base);
        }
        // glowing cut edges
        float ex0 = s.qx == 0 ? x1 - 0.7f : x0, ey0 = s.qy == 0 ? y1 - 0.7f : y0;
        Draw.fill(c, ex0, y0, 0.7f, 14f, Draw.alpha(accent, 0.9f * al));
        Draw.fill(c, x0, ey0, 10f, 0.7f, Draw.alpha(accent, 0.9f * al));
        if (s.front) {
            int ink = Draw.alpha(red(s.suit) ? 0xFFE0334A : 0xFF16161F, al);
            if (s.qx == 0 && s.qy == 0) {
                Draw.textM(c, RANKS[s.rank], -8f, -9.5f, ink, 6.5f, true);
                suit(c, s.suit, -5.2f, -3.6f, 3.6f, ink);
            } else if (s.qx == 1 && s.qy == 1) {
                Draw.textMR(c, RANKS[s.rank], 8f, 9.5f, ink, 6.5f, true);
                suit(c, s.suit, 5.2f, 3.6f, 3.6f, ink);
            }
        }
    }
}
