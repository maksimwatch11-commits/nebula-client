package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Draw;
import dev.nebula.util.Project;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * PvP helpers. Everything here is fair-play: world markers are only drawn for the entity / block you are
 * actually looking at (and can see), never through walls.
 */
public final class Pvp {
    private Pvp() {}

    // ------------------------------------------------------------------ shared current target
    private static LivingEntity target;
    private static long targetTime;

    /** The entity under the crosshair, remembered for a few seconds, only while it is visible. */
    public static LivingEntity target() {
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.player == null) return null;
        Entity t = mc.targetedEntity;
        long now = System.currentTimeMillis();
        if (t instanceof LivingEntity le && le.isAlive() && t != mc.player) {
            target = le;
            targetTime = now;
        }
        if (target != null && (now - targetTime > 3000 || !target.isAlive() || target.isRemoved()
                || mc.player.distanceTo(target) > 24f || !mc.player.canSee(target))) target = null;
        return target;
    }

    private static final float[] P = new float[2], Q = new float[2];

    private static void edge(DrawContext c, double[] a, double[] b, int sw, int sh, float th, int col) {
        if (!Project.to(a[0], a[1], a[2], sw, sh, P) || !Project.to(b[0], b[1], b[2], sw, sh, Q)) return;
        Draw.line(c, P[0], P[1], Q[0], Q[1], th, col);
    }

    private static void box(DrawContext c, double x0, double y0, double z0, double x1, double y1, double z1,
                            int sw, int sh, float th, int col) {
        double[][] v = new double[8][];
        for (int i = 0; i < 8; i++) v[i] = new double[]{(i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1};
        int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] ed : e) edge(c, v[ed[0]], v[ed[1]], sw, sh, th, col);
    }

    // ------------------------------------------------------------------ Target ESP
    public static final class BlockOverlay extends Module {
        private final Setting.Bool glow = add(new Setting.Bool("Pulse", true));
        private final Setting.Num thick = add(new Setting.Num("Thickness", 1.4, 0.6, 3, 0.1));
        private final Setting.Num alpha = add(new Setting.Num("Opacity", 0.9, 0.2, 1, 0.05));
        private BlockPos lastPos;
        private double cx, cy, cz;

        public BlockOverlay() {
            super("Block Overlay", "Smooth accent outline on the block you look at", Category.PVP);
            keyLabel = "Keybind";
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            float k = toggle.get();
            if (k < 0.02f || mc.world == null || !(mc.crosshairTarget instanceof BlockHitResult bhr)
                    || bhr.getType() != HitResult.Type.BLOCK || !Project.update(mc, sw, sh)) return;
            BlockPos p = bhr.getBlockPos();
            double x0 = 0, y0 = 0, z0 = 0, x1 = 1, y1 = 1, z1 = 1;
            try {
                Box b = mc.world.getBlockState(p).getOutlineShape(mc.world, p).getBoundingBox();
                x0 = b.minX;
                y0 = b.minY;
                z0 = b.minZ;
                x1 = b.maxX;
                y1 = b.maxY;
                z1 = b.maxZ;
            } catch (Throwable ignored) {
            }
            if (lastPos == null || lastPos.getSquaredDistance(p) > 400) {
                cx = p.getX();
                cy = p.getY();
                cz = p.getZ();
            }
            lastPos = p;
            cx += (p.getX() - cx) * 0.5;
            cy += (p.getY() - cy) * 0.5;
            cz += (p.getZ() - cz) * 0.5;
            float pulse = glow.value ? 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() / 260.0) : 1f;
            int col = Draw.alpha(Theme.accent(), k * (float) alpha.value * pulse);
            double e = 0.002;
            box(c, cx + x0 - e, cy + y0 - e, cz + z0 - e, cx + x1 + e, cy + y1 + e, cz + z1 + e, sw, sh, (float) thick.value, col);
        }
    }

    // ------------------------------------------------------------------ Damage numbers
    public static final class DamageNumbers extends Module {
        private final Setting.Num life = add(new Setting.Num("Duration (s)", 1.0, 0.4, 2.5, 0.1));
        private final Setting.Num size = add(new Setting.Num("Size", 10, 7, 16, 1));
        private final List<double[]> list = new ArrayList<>(); // x,y,z,dmg,age
        private LivingEntity watched;
        private float lastHp;
        private long lastNs = System.nanoTime();

        public DamageNumbers() {
            super("Damage Numbers", "Floating damage numbers over the target", Category.PVP);
        }

        @Override
        public void onTick() {
            LivingEntity t = target();
            if (t != watched) {
                watched = t;
                lastHp = t == null ? 0 : t.getHealth();
                return;
            }
            if (t == null) return;
            float hp = t.getHealth();
            if (lastHp - hp >= 0.4f) {
                list.add(new double[]{t.getX() + (Math.random() - 0.5) * 0.5, t.getY() + t.getHeight() * 0.9,
                        t.getZ() + (Math.random() - 0.5) * 0.5, lastHp - hp, 0});
            }
            lastHp = hp;
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - lastNs) / 1.0e9f);
            lastNs = now;
            if (list.isEmpty() || !Project.update(mc, sw, sh)) return;
            float dur = (float) life.value;
            for (Iterator<double[]> it = list.iterator(); it.hasNext(); ) {
                double[] d = it.next();
                d[4] += dt / dur;
                if (d[4] >= 1) {
                    it.remove();
                    continue;
                }
                double rise = d[4] * 0.9;
                if (!Project.to(d[0], d[1] + rise, d[2], sw, sh, P)) continue;
                float a = (float) Math.min(1.0, (1 - d[4]) * 2.2) * toggle.get();
                float pop = d[4] < 0.12 ? 0.7f + (float) d[4] * 2.5f : 1f;
                String s = "-" + String.format(java.util.Locale.ROOT, d[3] >= 10 ? "%.0f" : "%.1f", d[3]);
                int col = Draw.lerp(0xFFFFD166, 0xFFFF4D5E, (float) Math.min(1.0, d[3] / 10.0));
                Draw.textMC(c, s, P[0], P[1], Draw.alpha(col, a), (float) size.value * pop, true);
            }
        }
    }

    // ------------------------------------------------------------------ item counter
    public static final class ItemCounter extends HudModule {
        private final Setting.Bool totem = add(new Setting.Bool("Totems", true));
        private final Setting.Bool gapple = add(new Setting.Bool("Golden Apples", true));
        private final Setting.Bool pearl = add(new Setting.Bool("Ender Pearls", true));
        private final Setting.Bool crystal = add(new Setting.Bool("End Crystals", true));
        private final ItemStack[] icons = {new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.GOLDEN_APPLE),
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.END_CRYSTAL)};

        public ItemCounter() {
            super("Item Counter", "Totems, apples, pearls and crystals in your inventory", 2);
        }

        private boolean on(int i) {
            return i == 0 ? totem.value : i == 1 ? gapple.value : i == 2 ? pearl.value : crystal.value;
        }

        private int count(int i) {
            if (mc.player == null) return 0;
            int n = 0;
            for (int s = 0; s < 36; s++) {
                ItemStack st = mc.player.getInventory().getStack(s);
                if (st.isOf(icons[i].getItem())) n += st.getCount();
            }
            ItemStack off = mc.player.getOffHandStack();
            if (off.isOf(icons[i].getItem())) n += off.getCount();
            return n;
        }

        private int shown() {
            int n = 0;
            for (int i = 0; i < 4; i++) if (on(i)) n++;
            return n;
        }

        @Override
        public int w() {
            return 10 + shown() * 34;
        }

        @Override
        public int h() {
            return shown() == 0 ? 0 : 24;
        }

        @Override
        public void draw(DrawContext c, int x, int y, float a) {
            Draw.panel(c, x, y, w(), h(), a);
            if (a < 0.6f) return;
            int px = x + 7;
            for (int i = 0; i < 4; i++) {
                if (!on(i)) continue;
                int n = count(i);
                Draw.item(c, icons[i], px, y + 4, 1f);
                Draw.textM(c, String.valueOf(n), px + 17, y + 12, Draw.alpha(n == 0 ? Theme.DIM : Theme.TEXT, a), 8.5f, true);
                px += 34;
            }
        }
    }

    // ------------------------------------------------------------------ Player state
    public static final class StateInfo extends HudModules.Info {
        public StateInfo() {
            super("Player State", "Sprinting / sneaking / flying / swimming", 0);
        }

        @Override
        protected String label() {
            return "STATE";
        }

        @Override
        protected String value() {
            if (mc.player == null) return "-";
            if (mc.player.getAbilities().flying) return "Flying";
            if (mc.player.isSwimming()) return "Swimming";
            if (mc.player.isSneaking()) return "Sneaking";
            if (mc.player.isSprinting()) return "Sprinting";
            return "Walking";
        }
    }

    // ------------------------------------------------------------------ Custom World
    public static final class CustomWorld extends Module {
        private final Setting.Bool rain = add(new Setting.Bool("No Rain", true));
        private final Setting.Bool thunder = add(new Setting.Bool("No Thunder", true));

        public CustomWorld() {
            super("Custom World", "Client-side clear weather (does not change the server)", Category.PVP);
        }

        @Override
        public void onFrame() {
            if (mc.world == null) return;
            if (rain.value) mc.world.setRainGradient(0f);
            if (thunder.value) mc.world.setThunderGradient(0f);
        }
    }

    // ------------------------------------------------------------------ Emotes
    public static final class Emotes extends Module {
        public static final String[] NAMES = {"Heart", "Note", "Angry", "Happy", "Fire", "Sparkle"};
        private final Setting.Mode emote = add(new Setting.Mode("Emote", 0, NAMES));
        private final Setting.Num amount = add(new Setting.Num("Amount", 14, 4, 40, 1));
        private final Setting.Bool chat = add(new Setting.Bool("Chat Shortcuts (:heart:)", true));

        public Emotes() {
            super("Emotes", "Press the key for a particle emote; :heart: :star: :skull: in chat", Category.COSMETICS);
            key = org.lwjgl.glfw.GLFW.GLFW_KEY_G;
            keyLabel = "Emote key";
            defaultOn();
        }

        public boolean chatOn() {
            return enabled && chat.value;
        }

        public static String replace(String s) {
            return s.replace(":heart:", "❤").replace(":star:", "★").replace(":skull:", "☠")
                    .replace(":smile:", "☺").replace(":sun:", "☀").replace(":note:", "♫")
                    .replace(":check:", "✔").replace(":x:", "✖").replace(":arrow:", "➜")
                    .replace(":fire:", "♨").replace(":crown:", "♛").replace(":flower:", "❀");
        }

        private ParticleEffect type() {
            return switch (emote.index) {
                case 1 -> ParticleTypes.NOTE;
                case 2 -> ParticleTypes.ANGRY_VILLAGER;
                case 3 -> ParticleTypes.HAPPY_VILLAGER;
                case 4 -> ParticleTypes.FLAME;
                case 5 -> ParticleTypes.END_ROD;
                default -> ParticleTypes.HEART;
            };
        }

        @Override
        public void onKey() {
            if (mc.player == null || mc.world == null) return;
            double x = mc.player.getX(), y = mc.player.getY() + mc.player.getHeight() + 0.35, z = mc.player.getZ();
            int n = (int) amount.value;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                double r = 0.35 + Math.random() * 0.2;
                mc.particleManager.addParticle(type(), x + Math.cos(a) * r, y + Math.random() * 0.3, z + Math.sin(a) * r,
                        Math.cos(a) * 0.02, 0.06 + Math.random() * 0.04, Math.sin(a) * 0.02);
            }
        }
    }
}
