package dev.nebula.modules;

import dev.nebula.NebulaClient;
import dev.nebula.util.Anim;
import dev.nebula.util.ClickTracker;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HudModules {
    private HudModules() {}

    /** "• LABEL value" pill. */
    public abstract static class Info extends HudModule {
        protected Info(String name, String desc, int corner) {
            super(name, desc, corner);
        }

        protected abstract String label();

        protected abstract String value();

        @Override
        public int w() {
            return 32 + Draw.width(label(), 7.5f, true) + Draw.width(value(), 9f, true);
        }

        @Override
        public int h() {
            return 18;
        }

        @Override
        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            Draw.disc(c, x + 9.5f, y + 9, 2.4f, Draw.alpha(Theme.accent(), a));
            String l = label();
            Draw.textM(c, l, x + 17, y + 9, Draw.alpha(Theme.MUTED, a), 7.5f, true);
            Draw.textM(c, value(), x + 23 + Draw.widthF(l, 7.5f, true), y + 9, Draw.alpha(Theme.TEXT, a), 9f, true);
        }
    }

    public static final class Watermark extends HudModule {
        public Watermark() {
            super("Watermark", "Client name and version", 0);
            defaultOn();
        }

        @Override
        public int w() {
            return 12 + Draw.width("NEBULA", 11f, true) + 10 + Draw.width("1.21.11", 7.5f, true) + 16;
        }

        @Override
        public int h() {
            return 22;
        }

        @Override
        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            Draw.gradTextM(c, "NEBULA", x + 12, y + 11, Theme.accent(), Theme.accent2(), a, 11f, true);
            float cx = x + 12 + Draw.widthF("NEBULA", 11f, true) + 8;
            float cw = Draw.widthF("1.21.11", 7.5f, true) + 10;
            Draw.rrect(c, cx, y + 5, cw, 12, 6, Draw.alpha(Theme.accent(), 0.22f * a));
            Draw.textMC(c, "1.21.11", cx + cw / 2f, y + 11, Draw.alpha(Theme.TEXT, a), 7.5f, true);
        }
    }

    public static final class Fps extends Info {
        public Fps() {
            super("FPS", "Frames per second", 0);
            defaultOn();
        }

        protected String label() {
            return "FPS";
        }

        protected String value() {
            return String.valueOf(mc.getCurrentFps());
        }
    }

    public static final class Ping extends Info {
        public Ping() {
            super("Ping", "Latency to the server", 0);
            defaultOn();
        }

        protected String label() {
            return "PING";
        }

        protected String value() {
            if (mc.player == null || mc.getNetworkHandler() == null) return "-";
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            return e == null ? "-" : e.getLatency() + " ms";
        }
    }

    public static final class Cps extends Info {
        public Cps() {
            super("CPS", "Clicks per second (left | right)", 0);
            defaultOn();
        }

        protected String label() {
            return "CPS";
        }

        protected String value() {
            return ClickTracker.left() + " | " + ClickTracker.right();
        }
    }

    public static final class Coords extends Info {
        public Coords() {
            super("Coordinates", "XYZ and facing direction", 1);
            defaultOn();
        }

        protected String label() {
            return "XYZ";
        }

        protected String value() {
            if (mc.player == null) return "";
            return mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()
                    + "  " + Visuals.dir(mc.player.getYaw());
        }
    }

    public static final class Speed extends Info {
        private double px, pz, speed;
        private boolean init;

        public Speed() {
            super("Speed", "Horizontal speed in blocks per second", 1);
        }

        @Override
        public void onTick() {
            if (mc.player == null) return;
            double x = mc.player.getX(), z = mc.player.getZ();
            if (init) speed += (Math.hypot(x - px, z - pz) * 20.0 - speed) * 0.35;
            px = x;
            pz = z;
            init = true;
        }

        protected String label() {
            return "SPEED";
        }

        protected String value() {
            return String.format(Locale.ROOT, "%.1f b/s", speed);
        }
    }

    public static final class Clock extends Info {
        private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm:ss");

        public Clock() {
            super("Clock", "Real-world time", 1);
        }

        protected String label() {
            return "TIME";
        }

        protected String value() {
            return LocalTime.now().format(F);
        }
    }

    public static final class Session extends Info {
        public Session() {
            super("Session", "Play time since the game started", 1);
        }

        protected String label() {
            return "SESSION";
        }

        protected String value() {
            long s = (System.currentTimeMillis() - NebulaClient.START) / 1000;
            return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        }
    }

    public static final class Memory extends Info {
        public Memory() {
            super("Memory", "Used / allocated RAM", 1);
        }

        protected String label() {
            return "RAM";
        }

        protected String value() {
            Runtime r = Runtime.getRuntime();
            return ((r.totalMemory() - r.freeMemory()) >> 20) + " / " + (r.maxMemory() >> 20) + " MB";
        }
    }

    public static final class Combo extends Info {
        public Combo() {
            super("Combo", "Hits in a row without a 2.5s pause", 0);
        }

        protected String label() {
            return "COMBO";
        }

        protected String value() {
            return Visuals.comboNow() + "x";
        }
    }

    public static final class Reach extends Info {
        public Reach() {
            super("Reach", "Distance of your last attack", 0);
        }

        protected String label() {
            return "REACH";
        }

        protected String value() {
            return String.format(Locale.ROOT, "%.2f", Visuals.reach);
        }
    }

    // ------------------------------------------------------------------ FPS graph
    public static final class FpsGraph extends HudModule {
        private final int[] hist = new int[44];
        private int hi;
        private long lastSample;

        public FpsGraph() {
            super("FPS Graph", "Live frame-rate history", 0);
        }

        @Override
        public void onFrame() {
            long now = System.currentTimeMillis();
            if (now - lastSample >= 120) {
                hist[hi++ % hist.length] = mc.getCurrentFps();
                lastSample = now;
            }
        }

        public int w() {
            return 124;
        }

        public int h() {
            return 46;
        }

        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            Draw.textM(c, "FPS", x + 10, y + 11, Draw.alpha(Theme.MUTED, a), 7.5f, true);
            Draw.textMR(c, String.valueOf(mc.getCurrentFps()), x + w() - 10, y + 11, Draw.alpha(Theme.TEXT, a), 9.5f, true);
            int n = hist.length, peak = 60;
            for (int v : hist) peak = Math.max(peak, v);
            float bw = (w() - 20) / (float) n;
            for (int i = 0; i < n; i++) {
                int v = hist[(hi + i) % n];
                float bh = Math.max(1.5f, v / (float) peak * (h() - 28));
                int col = Draw.lerp(0xFFF87171, Theme.accent(), Math.min(1f, v / 60f));
                Draw.rrect(c, x + 10 + i * bw, y + h() - 8 - bh, Math.max(1f, bw - 0.9f), bh, 0.8f, Draw.alpha(col, a * 0.9f));
            }
        }
    }

    // ------------------------------------------------------------------ Keystrokes
    public static final class Keystrokes extends HudModule {
        private static final int K = 22, G = 3, W = 3 * K + 2 * G;
        private final Anim[] anims = new Anim[8];

        public Keystrokes() {
            super("Keystrokes", "WASD, mouse buttons and jump with live CPS", 3);
            for (int i = 0; i < anims.length; i++) anims[i] = new Anim(0, 22f);
            defaultOn();
        }

        public int w() {
            return W;
        }

        public int h() {
            return 3 * K + 10 + 3 * G;
        }

        public void draw(DrawContext c, int x, int y, float a) {
            var o = mc.options;
            tile(c, 0, "W", null, x + K + G, y, K, K, o.forwardKey.isPressed(), a);
            tile(c, 1, "A", null, x, y + K + G, K, K, o.leftKey.isPressed(), a);
            tile(c, 2, "S", null, x + K + G, y + K + G, K, K, o.backKey.isPressed(), a);
            tile(c, 3, "D", null, x + 2 * (K + G), y + K + G, K, K, o.rightKey.isPressed(), a);
            int my = y + 2 * (K + G), mw = (W - G) / 2;
            tile(c, 4, "LMB", String.valueOf(ClickTracker.left()), x, my, mw, K, ClickTracker.leftDown, a);
            tile(c, 5, "RMB", String.valueOf(ClickTracker.right()), x + mw + G, my, W - mw - G, K, ClickTracker.rightDown, a);
            tile(c, 6, null, null, x, my + K + G, W, 10, o.jumpKey.isPressed(), a);
        }

        private void tile(DrawContext c, int i, String label, String sub, float x, float y, float w, float h, boolean down, float a) {
            Anim an = anims[i];
            an.set(down ? 1 : 0);
            float p = an.get();
            float op = (float) Interface.I.opacity.value * a;
            float r = Math.min(Draw.radius() - 1, h / 2f);
            if (p > 0.05f) Draw.halo(c, x, y, w, h, r, 4, Theme.accent(), 0.55f * p * a, 0);
            int top = Draw.lerp(Draw.alpha(0xFF1D1D2B, op), Draw.alpha(Theme.accent(), 0.95f * a), p);
            int bot = Draw.lerp(Draw.alpha(0xFF0D0D15, op), Draw.alpha(Theme.accent2(), 0.85f * a), p);
            Draw.rrectV(c, x, y, w, h, r, top, bot);
            int tc = Draw.alpha(Draw.lerp(Theme.MUTED, 0xFFFFFFFF, p), a);
            if (label == null) {
                Draw.rrect(c, x + w / 2f - 10, y + h / 2f - 0.8f, 20, 1.6f, 0.8f, tc);
            } else if (sub == null) {
                Draw.textMC(c, label, x + w / 2f, y + h / 2f, tc, 9f, true);
            } else {
                Draw.textMC(c, label, x + w / 2f, y + 7.5f, tc, 7.5f, true);
                Draw.textMC(c, sub, x + w / 2f, y + 16.5f, Draw.alpha(Draw.lerp(Theme.DIM, 0xFFFFFFFF, p), a), 7.5f, false);
            }
        }
    }

    // ------------------------------------------------------------------ Armor
    public static final class Armor extends HudModule {
        private static final EquipmentSlot[] SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
        };

        public Armor() {
            super("Armor Status", "Armor and held item with durability", 3);
        }

        public int w() {
            return 12 + SLOTS.length * 18;
        }

        public int h() {
            return 26;
        }

        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            if (mc.player == null || a < 0.6f) return;
            for (int i = 0; i < SLOTS.length; i++) Draw.item(c, mc.player.getEquippedStack(SLOTS[i]), x + 6 + i * 18, y + 5, 1f);
        }
    }

    // ------------------------------------------------------------------ Potion HUD
    public static final class Potions extends HudModule {
        private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

        public Potions() {
            super("Potion HUD", "Active effects with timers", 1);
        }

        private List<StatusEffectInstance> list() {
            return mc.player == null ? new ArrayList<>() : new ArrayList<>(mc.player.getStatusEffects());
        }

        private String name(StatusEffectInstance e) {
            int a = e.getAmplifier();
            return e.getEffectType().value().getName().getString() + " " + (a < ROMAN.length ? ROMAN[a] : String.valueOf(a + 1));
        }

        private String time(StatusEffectInstance e) {
            int d = e.getDuration();
            if (d < 0 || d > 1_000_000) return "inf";
            int s = d / 20;
            return (s / 60) + ":" + String.format(Locale.ROOT, "%02d", s % 60);
        }

        public int w() {
            int w = 0;
            for (StatusEffectInstance e : list()) w = Math.max(w, 36 + Draw.width(name(e), 8.5f, true) + Draw.width(time(e), 8f, false));
            return w;
        }

        public int h() {
            int n = list().size();
            return n == 0 ? 0 : 10 + n * 15;
        }

        public void draw(DrawContext c, int x, int y, float a) {
            List<StatusEffectInstance> l = list();
            if (l.isEmpty()) return;
            Draw.panel(c, x, y, w(), h(), a);
            for (int i = 0; i < l.size(); i++) {
                StatusEffectInstance e = l.get(i);
                float cy = y + 5 + i * 15 + 7.5f;
                Draw.disc(c, x + 10, cy, 3, Draw.alpha(0xFF000000 | e.getEffectType().value().getColor(), a));
                Draw.textM(c, name(e), x + 19, cy, Draw.alpha(Theme.TEXT, a), 8.5f, true);
                Draw.textMR(c, time(e), x + w() - 9, cy, Draw.alpha(Theme.MUTED, a), 8f, false);
            }
        }
    }

    // ------------------------------------------------------------------ Inventory
    public static final class InventoryView extends HudModule {
        public InventoryView() {
            super("Inventory", "Your main inventory on screen", 2);
        }

        public int w() {
            return 9 * 18 + 12;
        }

        public int h() {
            return 3 * 18 + 12;
        }

        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            if (mc.player == null || a < 0.6f) return;
            for (int i = 0; i < 27; i++) {
                Draw.item(c, mc.player.getInventory().getStack(9 + i), x + 6 + (i % 9) * 18 + 1, y + 6 + (i / 9) * 18 + 1, 1f);
            }
        }
    }

    /** Active-module list (like the arraylist in other clients), longest name first, theme-gradient dots. */
    public static final class ModuleList extends HudModule {
        public ModuleList() {
            super("Module List", "Shows your enabled modules, longest name first", 1);
        }

        private List<Module> list() {
            List<Module> l = new ArrayList<>();
            for (Module m : Modules.ALL) {
                if (m.enabled && !m.alwaysOn && !(m instanceof HudModule) && m.category != Category.CLIENT) l.add(m);
            }
            l.sort((a, b) -> Float.compare(Draw.widthF(b.name, 8.5f, true), Draw.widthF(a.name, 8.5f, true)));
            return l;
        }

        @Override
        public int w() {
            int w = 0;
            for (Module m : list()) w = Math.max(w, Draw.width(m.name, 8.5f, true));
            return w == 0 ? 0 : w + 24;
        }

        @Override
        public int h() {
            int n = list().size();
            return n == 0 ? 0 : n * 13 + 6;
        }

        @Override
        public void draw(DrawContext c, int x, int y, float a) {
            List<Module> l = list();
            Draw.panel(c, x, y, w(), h(), a);
            for (int i = 0; i < l.size(); i++) {
                float cy = y + 3 + i * 13 + 6.5f;
                float k = l.size() <= 1 ? 0f : i / (float) (l.size() - 1);
                Draw.disc(c, x + 9, cy, 2f, Draw.alpha(Theme.mix(k), a));
                Draw.textM(c, l.get(i).name, x + 16, cy, Draw.alpha(Theme.TEXT, a), 8.5f, true);
            }
        }
    }
}
