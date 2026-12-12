package dev.nebula.modules;

import dev.nebula.NebulaClient;
import dev.nebula.util.Anim;
import dev.nebula.util.ClickTracker;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Arrays;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import dev.nebula.util.Ease;

public final class HudModules {
    private HudModules() {}
    static final long START = System.currentTimeMillis();

    public static class Watermark extends HudModule {
        public Watermark() { super("Watermark", "Client name badge"); enabled = true; }
        public String value() { return NebulaClient.VERSION; }
        public int width() { return Draw.width("NEBULA") + Draw.width(value()) + 26; }
        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, width(), height(), a);
            Draw.glow(c, x + 6, y + 6, 4, height() - 12, 2, Theme.accent(), 4, 0.5f * a);
            Draw.rrect(c, x + 6, y + 6, 4, height() - 12, 2, Draw.alpha(Theme.accent(), a));
            Draw.gradText(c, "NEBULA", x + 15, y + 5, a);
            Draw.text(c, value(), x + 15 + Draw.width("NEBULA") + 5, y + 5, Draw.alpha(Theme.MUTED, a));
        }
    }

    public static class Fps extends HudModule {
        public Fps() { super("FPS", "Frames per second"); enabled = true; }
        public String value() { return String.valueOf(mc.getCurrentFps()); }
    }

    public static class Ping extends HudModule {
        public Ping() { super("Ping", "Latency to the server"); enabled = true; }
        public String value() {
            if (mc.player == null || mc.getNetworkHandler() == null) return "--";
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            return e == null ? "--" : e.getLatency() + " ms";
        }
    }

    public static class Cps extends HudModule {
        public Cps() { super("CPS", "Clicks per second"); }
        public String value() { return ClickTracker.left() + " | " + ClickTracker.right(); }
    }

    public static class Coords extends HudModule {
        public Coords() { super("XYZ", "Your coordinates"); }
        public String value() {
            if (mc.player == null) return "-";
            return String.format(Locale.ROOT, "%.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
        }
    }

    public static class Speed extends HudModule {
        double px, pz, spd;
        public Speed() { super("Speed", "Horizontal speed in blocks per second"); }
        public void onTick(net.minecraft.client.MinecraftClient m) {
            if (m.player == null) return;
            spd = spd * 0.6 + Math.hypot(m.player.getX() - px, m.player.getZ() - pz) * 20 * 0.4;
            px = m.player.getX(); pz = m.player.getZ();
        }
        public String value() { return String.format(Locale.ROOT, "%.1f b/s", spd); }
    }

    public static class Clock extends HudModule {
        static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm:ss");
        public Clock() { super("Clock", "Real time"); }
        public String value() { return LocalTime.now().format(F); }
    }

    public static class Session extends HudModule {
        public Session() { super("Session", "Time played this launch"); }
        public String value() {
            long s = (System.currentTimeMillis() - START) / 1000;
            return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%02d:%02d", s / 60, s % 60);
        }
    }

    public static class Keystrokes extends HudModule {
        final Anim[] k = new Anim[7];
        public Keystrokes() {
            super("Keystrokes", "Animated WASD / mouse keys");
            for (int i = 0; i < k.length; i++) k[i] = new Anim(0);
        }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 74; }
        public int height() { return 90; }
        public int[] place(int sw, int sh) { return new int[]{8, sh / 2 - 20}; }

        private void key(DrawContext c, int i, boolean down, String s, int x, int y, int w, int h, float a) {
            k[i].set(down ? 1 : 0).update(22);
            float t = k[i].v;
            Draw.rrect(c, x, y, w, h, 4, Draw.mix(Draw.body(a), Draw.alpha(Theme.accent(i), 0.85f * a), t));
            Draw.textCenter(c, s, x + w / 2, y + (h - 8) / 2, Draw.alpha(Draw.mix(Theme.MUTED, 0xFFFFFFFF, t), a));
        }
        public void draw(DrawContext c, int x, int y, float a) {
            var o = mc.options;
            key(c, 0, o.forwardKey.isPressed(), "W", x + 26, y, 22, 22, a);
            key(c, 1, o.leftKey.isPressed(), "A", x, y + 25, 22, 22, a);
            key(c, 2, o.backKey.isPressed(), "S", x + 26, y + 25, 22, 22, a);
            key(c, 3, o.rightKey.isPressed(), "D", x + 52, y + 25, 22, 22, a);
            key(c, 4, o.attackKey.isPressed(), ClickTracker.left() + "", x, y + 50, 35, 18, a);
            key(c, 5, o.useKey.isPressed(), ClickTracker.right() + "", x + 39, y + 50, 35, 18, a);
            key(c, 6, o.jumpKey.isPressed(), "SPACE", x, y + 72, 74, 14, a);
        }
    }

    public static class Armor extends HudModule {
        static final EquipmentSlot[] S = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        public Armor() { super("Armor", "Armor durability"); }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 58; }
        public int height() { return 4 * 22 + 6; }
        public int[] place(int sw, int sh) { return new int[]{sw - 8 - width(), sh / 2 - height() / 2}; }
        public void draw(DrawContext c, int x, int y, float a) {
            if (mc.player == null) return;
            Draw.panel(c, x, y, width(), height(), a);
            for (int i = 0; i < 4; i++) {
                ItemStack st = mc.player.getEquippedStack(S[i]);
                int yy = y + 4 + i * 22;
                if (st.isEmpty()) { Draw.text(c, "-", x + 10, yy + 5, Draw.alpha(Theme.DIM, a)); continue; }
                c.drawItem(st, x + 5, yy + 1);
                if (st.isDamageable()) {
                    float f = 1f - (float) st.getDamage() / st.getMaxDamage();
                    int col = Draw.mix(0xFFEF4444, 0xFF4ADE80, f);
                    Draw.text(c, Math.round(f * 100) + "%", x + 25, yy + 5, Draw.alpha(col, a));
                } else Draw.text(c, "OK", x + 25, yy + 5, Draw.alpha(Theme.MUTED, a));
            }
        }
    }

    public static class Memory extends HudModule {
        public Memory() { super("Memory", "Java heap usage"); }
        public String value() {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) >> 20, max = rt.maxMemory() >> 20;
            return used + " / " + max + " MB";
        }
    }

    public static class Combo extends HudModule {
        static int combo; static long last;
        public Combo() { super("Combo", "Consecutive hits without taking damage"); }
        public static void hit() { combo++; last = System.currentTimeMillis(); }
        public void onTick(net.minecraft.client.MinecraftClient m) {
            if (m.player != null && m.player.hurtTime > 0) combo = 0;
            if (System.currentTimeMillis() - last > 3000) combo = 0;
        }
        public String value() { return combo + "x"; }
    }

    /** Frame-time graph, 1% lows and optimizer status. */
    public static class FpsGraph extends HudModule {
        static final float[] TMP = new float[Anim.HIST.length];
        long lastCalc; int low;
        public FpsGraph() { super("FPS Graph", "Frame-time graph with 1% lows and optimizer status"); }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 120; }
        public int height() { return 54; }
        public int[] place(int sw, int sh) { return new int[]{8, sh - 8 - height()}; }
        private void calc() {
            System.arraycopy(Anim.HIST, 0, TMP, 0, TMP.length);
            for (int i = 0; i < TMP.length; i++) if (TMP[i] <= 0f) TMP[i] = 0.016f;
            Arrays.sort(TMP);
            low = Math.round(1f / TMP[(int) (0.99f * (TMP.length - 1))]);
        }
        public void draw(DrawContext c, int x, int y, float a) {
            long now = System.currentTimeMillis();
            if (now - lastCalc > 500) { lastCalc = now; calc(); }
            Draw.panel(c, x, y, width(), height(), a);
            Draw.text(c, Math.round(Anim.fps()) + " FPS", x + 7, y + 5, Draw.alpha(Theme.accent(), a));
            Draw.textRight(c, "1% " + low, x + width() - 7, y + 5, Draw.alpha(Theme.MUTED, a));
            int n = 52, base = y + 36, maxH = 20, pos = Anim.histPos(), len = Anim.HIST.length;
            for (int i = 0; i < n; i++) {
                float d = Anim.HIST[((pos - n + i) % len + len) % len];
                int hh = Math.max(1, Math.round(Math.min(1f, d / 0.0333f) * maxH));
                int col = d < 0.0175f ? 0xFF4ADE80 : d < 0.0334f ? 0xFFFACC15 : 0xFFEF4444;
                c.fill(x + 7 + i * 2, base - hh, x + 8 + i * 2, base, Draw.alpha(col, a));
            }
            if (Modules.opt != null)
                Draw.text(c, Modules.opt.enabled ? Modules.opt.status() : "optimizer off", x + 7, y + height() - 13, Draw.alpha(Theme.DIM, a));
        }
    }

    /** Health / distance of the last entity you hit. */
    public static class TargetHud extends HudModule {
        static LivingEntity target; static long hitAt;
        final Anim hp = new Anim(-1), vis = new Anim(0);
        public TargetHud() { super("Target HUD", "Animated health card of the entity you last hit"); }
        public static void set(net.minecraft.entity.Entity e) {
            if (e instanceof LivingEntity le) { target = le; hitAt = System.currentTimeMillis(); }
        }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 132; }
        public int height() { return 38; }
        public int[] place(int sw, int sh) { return new int[]{sw / 2 + 26, sh / 2 + 22}; }
        public void draw(DrawContext c, int x, int y, float a) {
            LivingEntity t = target;
            boolean show = t != null && mc.player != null && t.isAlive() && System.currentTimeMillis() - hitAt < 4500;
            vis.set(show ? 1 : 0).update(10);
            float v = Ease.clamp(vis.v) * a;
            if (t == null || v < 0.02f) { hp.snap(-1); return; }
            float mh = Math.max(1f, t.getMaxHealth()), h = Math.max(0f, t.getHealth());
            if (hp.v < 0) hp.snap(h);
            hp.set(h).update(10);
            Draw.panel(c, x, y, width(), height(), v);
            Draw.text(c, Draw.fit(t.getName().getString(), width() - 14), x + 7, y + 6, Draw.alpha(Theme.TEXT, v));
            float f = Ease.clamp(hp.v / mh);
            int bw = width() - 14, fw = Math.round(bw * f);
            Draw.rrect(c, x + 7, y + 19, bw, 6, 3, Draw.alpha(Theme.TRACK, v));
            if (fw > 0) Draw.rrect(c, x + 7, y + 19, Math.max(6, fw), 6, 3, Draw.alpha(Draw.mix(0xFFEF4444, 0xFF4ADE80, f), v));
            Draw.text(c, String.format(Locale.ROOT, "%.1f / %.0f", h, mh), x + 7, y + 28, Draw.alpha(Theme.MUTED, v));
            Draw.textRight(c, String.format(Locale.ROOT, "%.1f m", Math.sqrt(t.squaredDistanceTo(mc.player))), x + width() - 7, y + 28, Draw.alpha(Theme.DIM, v));
        }
    }

    /** Active potion effects with timers. */
    public static class Effects extends HudModule {
        int count;
        public Effects() { super("Effects", "Active potion effects with timers"); }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 118; }
        public int height() { return Math.max(1, count) * 16 + 8; }
        public int[] place(int sw, int sh) { return new int[]{sw - 8 - width(), sh / 2 + 56}; }
        static String roman(int n) {
            String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
            return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
        }
        public void draw(DrawContext c, int x, int y, float a) {
            if (mc.player == null) { count = 0; return; }
            var list = mc.player.getStatusEffects();
            count = Math.min(8, list.size());
            if (count == 0) return;
            Draw.panel(c, x, y, width(), height(), a);
            int i = 0;
            for (StatusEffectInstance e : list) {
                if (i >= 8) break;
                int yy = y + 5 + i * 16;
                var type = e.getEffectType().value();
                int col = 0xFF000000 | type.getColor();
                Draw.circle(c, x + 9, yy + 5, 3f, Draw.alpha(col, a));
                String n = Draw.fit(type.getName().getString() + " " + roman(e.getAmplifier() + 1), width() - 58);
                Draw.text(c, n, x + 17, yy + 1, Draw.alpha(Theme.TEXT, a));
                int s = e.getDuration() / 20;
                String tm = e.isInfinite() ? "inf" : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
                Draw.textRight(c, tm, x + width() - 7, yy + 1, Draw.alpha(s < 10 && !e.isInfinite() ? 0xFFEF4444 : Theme.MUTED, a));
                i++;
            }
        }
    }

    /** Animated list of enabled modules (classic arraylist). */
    public static class ModuleList extends HudModule {
        public ModuleList() { super("Module List", "Animated list of enabled modules"); enabled = true; }
        public String value() { return ""; }
        public boolean standalone() { return true; }
        public int width() { return 0; }
        public int height() { return 0; }
        public int[] place(int sw, int sh) { return new int[]{sw - 6, 6}; }
        public void draw(DrawContext c, int right, int top, float a) {
            java.util.List<Module> l = new java.util.ArrayList<>();
            for (Module m : Modules.ALL) {
                if (m instanceof HudModule || m.alwaysOn) continue;
                m.list.set(m.enabled ? 1 : 0).update(12);
                if (m.list.v > 0.01f) l.add(m);
            }
            l.sort((p, q) -> Draw.width(q.name) - Draw.width(p.name));
            int y = top, i = 0;
            for (Module m : l) {
                float f = Ease.clamp(m.list.v) * a;
                int w = Draw.width(m.name) + 10;
                int off = Math.round((1f - Ease.outCubic(f)) * (w + 8));
                int x = right - w + off;
                Draw.rrect(c, x, y, w, 12, 3, Draw.alpha(Draw.body(1f), f));
                Draw.rrect(c, right - 2 + off, y + 1, 2, 10, 1, Draw.alpha(Theme.accent(i * 0.5f), f));
                Draw.text(c, m.name, x + 4, y + 2, Draw.alpha(Theme.accent(i * 0.5f), f));
                y += Math.round(13 * Ease.clamp(m.list.v));
                i++;
            }
        }
    }
}
