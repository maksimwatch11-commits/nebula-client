package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.ui.ClickGui;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Fx;
import dev.nebula.util.Perf;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class Cosmetics {
    private Cosmetics() {}

    // ------------------------------------------------------------------ menu key (J)
    public static final class Menu extends Module {
        public Menu() {
            super("Cosmetics Menu", "Press the key anywhere to open this tab", Category.COSMETICS);
            alwaysOn = true;
            enabled = true;
            toggle.snap(1);
            key = GLFW.GLFW_KEY_J;
            keyLabel = "Open key";
        }

        @Override
        public void onKey() {
            mc.setScreen(new ClickGui(Category.COSMETICS));
        }
    }

    // ------------------------------------------------------------------ 3D particle cosmetics
    /**
     * Real world-space (3D) cosmetics built from particles: wings with flapping feathers, dragon and butterfly
     * wings, halo, crown, orbiting orbs, helix, a flowing cape and trails. Colored dust follows the client
     * theme (or rainbow / custom hue). Everything is computed in the player's local frame, so shapes turn
     * with you, fold when sneaking and flap faster the faster you move.
     */
    public static final class Aura extends Module {
        private final Setting.Mode style = add(new Setting.Mode("Style", 0, "Angel Wings", "Dragon Wings", "Butterfly Wings",
                "Halo", "Crown", "Orbitals", "Helix", "Cape", "Trail", "Rain"));
        private final Setting.Mode particle = add(new Setting.Mode("Particle", 0, "Colored Dust", "End Rod", "Flame", "Soul Fire",
                "Heart", "Enchant", "Snowflake", "Spark", "Cherry"));
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "Theme", "Rainbow", "Custom", "Fire", "Ice", "Gold"));
        private final Setting.Num hue = add(new Setting.Num("Custom Hue", 0.75, 0.0, 1.0, 0.01));
        private final Setting.Num size = add(new Setting.Num("Size", 1.0, 0.5, 1.6, 0.05));
        private final Setting.Num amount = add(new Setting.Num("Density", 3, 1, 6, 1));
        private final Setting.Num flapSpeed = add(new Setting.Num("Flap Speed", 1.0, 0.3, 2.5, 0.1));
        private final Setting.Bool firstPerson = add(new Setting.Bool("First Person", false));

        private int t;
        private double cs, sn, bx, by, bz, h, drop, ph;

        public Aura() {
            super("Particle Aura", "3D wings, halo, crown, orbitals, cape and trails made of particles", Category.COSMETICS);
        }

        // ---- colors & particle types
        private int col(float k) {
            return switch (color.index) {
                case 1 -> 0xFF000000 | (MathHelper.hsvToRgb(((t * 0.01f) + k * 0.35f) % 1f, 0.6f, 1f) & 0xFFFFFF);
                case 2 -> 0xFF000000 | (MathHelper.hsvToRgb((float) hue.value, 0.65f, 1f) & 0xFFFFFF);
                case 3 -> Draw.lerp(0xFFFFE066, 0xFFFF3B1F, k);
                case 4 -> Draw.lerp(0xFFE0FBFF, 0xFF4DA8FF, k);
                case 5 -> Draw.lerp(0xFFFFF3B0, 0xFFE8A317, k);
                default -> Theme.mix(k);
            };
        }

        private ParticleEffect vanilla() {
            return switch (particle.index) {
                case 2 -> ParticleTypes.FLAME;
                case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
                case 4 -> ParticleTypes.HEART;
                case 5 -> ParticleTypes.ENCHANT;
                case 6 -> ParticleTypes.SNOWFLAKE;
                case 7 -> ParticleTypes.ELECTRIC_SPARK;
                case 8 -> ParticleTypes.CHERRY_LEAVES;
                default -> ParticleTypes.END_ROD;
            };
        }

        private ParticleEffect fx(float k, float scale) {
            return particle.index == 0 ? Fx.dust(col(k), scale) : vanilla();
        }

        // ---- placement in the player's local frame (lx = right, ly = up from feet, lz = forward)
        private void put(float k, double lx, double ly, double lz, float scale, double vy) {
            double wx = bx - cs * lx - sn * lz;
            double wz = bz - sn * lx + cs * lz;
            mc.particleManager.addParticle(fx(k, scale), wx, by + ly, wz, 0, vy, 0);
        }

        private void put(float k, double lx, double ly, double lz, float scale) {
            put(k, lx, ly, lz, scale, 0);
        }

        private static double rnd(double r) {
            return (Math.random() * 2 - 1) * r;
        }

        private double step() {
            return 0.17 - amount.value * 0.013;
        }

        @Override
        public void onTick() {
            if (mc.player == null || mc.world == null) return;
            if (!firstPerson.value && mc.options.getPerspective().isFirstPerson()) return;
            t++;
            if (Perf.level >= 2 && (t & 1) == 0) return;
            PlayerEntity pl = mc.player;
            double yaw = Math.toRadians(pl.getYaw());
            cs = Math.cos(yaw);
            sn = Math.sin(yaw);
            bx = pl.getX();
            by = pl.getY();
            bz = pl.getZ();
            h = pl.getHeight();
            drop = pl.isSneaking() ? 0.25 : 0.0;
            var vel = pl.getVelocity();

            // wing opening angle: folded when sneaking, flaps faster with speed
            double mv = Math.min(1.0, vel.length() * 3.0);
            double open = pl.isSneaking() ? 0.0 : 1.0 - 0.15 * (1.0 - mv);
            double amp = (0.08 + 0.26 * mv) * open;
            ph = 1.30 - open * 0.85 + Math.sin(t * 0.12 * flapSpeed.value * (1.0 + mv)) * amp;

            switch (style.index) {
                case 0 -> {
                    if (t % 3 == 0) angel();
                }
                case 1 -> {
                    if (t % 3 == 0) dragon();
                }
                case 2 -> {
                    if (t % 3 == 0) butterfly();
                }
                case 3 -> halo();
                case 4 -> {
                    if (t % 2 == 0) crown();
                }
                case 5 -> orbitals();
                case 6 -> helix();
                case 7 -> {
                    if (t % 2 == 0) cape(vel.x, vel.z);
                }
                case 8 -> trail(vel.horizontalLengthSquared());
                default -> rain();
            }
        }

        // ---- wings -------------------------------------------------------------------
        /** Point in the wing plane: u = outward, v = up. */
        private void wp(int s, double u, double v, float k, float sc) {
            double z = size.value;
            put(k, s * (0.13 + u * z * Math.cos(ph)), 1.30 - drop + v * z, -0.15 - u * z * Math.sin(ph), sc);
        }

        private void seg(int s, double u1, double v1, double u2, double v2, float k1, float k2, float sc, double st) {
            double len = Math.hypot(u2 - u1, v2 - v1) * size.value;
            int n = Math.max(1, (int) Math.ceil(len / st));
            for (int i = 0; i <= n; i++) {
                double f = i / (double) n;
                wp(s, u1 + (u2 - u1) * f, v1 + (v2 - v1) * f, k1 + (k2 - k1) * (float) f, sc);
            }
        }

        private void angel() {
            double st = step();
            int n = 8;
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < n; k++) {
                    float f = k / (n - 1f);
                    double beta = Math.toRadians(72 - f * 128);
                    double len = 0.45 + 0.8 * Math.sin(Math.PI * (0.10 + 0.82 * f));
                    seg(s, 0.15 * Math.cos(beta), 0.15 * Math.sin(beta), len * Math.cos(beta), len * Math.sin(beta),
                            f * 0.6f, f * 0.6f + 0.4f, 0.6f, st);
                }
            }
        }

        private void dragon() {
            double st = step();
            double[][] tip = {{1.7, 0.4}, {1.55, -0.2}, {1.1, -0.7}, {0.5, -0.85}};
            for (int s = -1; s <= 1; s += 2) {
                seg(s, 0, 0, 0.45, 0.5, 0f, 0.2f, 0.8f, st);
                seg(s, 0.45, 0.5, 1.15, 0.85, 0.2f, 0.4f, 0.8f, st);
                for (double[] p : tip) seg(s, 1.15, 0.85, p[0], p[1], 0.4f, 0.8f, 0.65f, st * 1.1);
                for (int i = 0; i < tip.length - 1; i++) seg(s, tip[i][0], tip[i][1], tip[i + 1][0], tip[i + 1][1], 1f, 1f, 0.5f, st * 1.4);
                seg(s, tip[3][0], tip[3][1], 0, -0.1, 1f, 0.6f, 0.5f, st * 1.4);
            }
        }

        private void ellipse(int s, double cu, double cv, double ru, double rv, int n, float k, float sc) {
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                wp(s, cu + Math.cos(a) * ru, cv + Math.sin(a) * rv, k, sc);
            }
        }

        private void butterfly() {
            int n = 10 + 2 * (int) amount.value;
            for (int s = -1; s <= 1; s += 2) {
                ellipse(s, 0.55, 0.5, 0.5, 0.55, n, 0f, 0.65f);
                ellipse(s, 0.42, -0.4, 0.32, 0.4, n * 2 / 3, 0.5f, 0.65f);
                ellipse(s, 0.55, 0.5, 0.26, 0.3, n / 2, 1f, 0.5f);
            }
        }

        // ---- head & body ---------------------------------------------------------------
        private void halo() {
            if (t % 2 != 0) return;
            int n = 12 + 2 * (int) amount.value;
            double y = h - drop * 0.6 + 0.38;
            for (int i = 0; i < n; i++) {
                double a = t * 0.07 + i * Math.PI * 2 / n;
                float k = i / (float) n;
                put(k, Math.cos(a) * 0.34 * size.value, y + Math.sin(t * 0.05 + a * 2) * 0.015, Math.sin(a) * 0.34 * size.value, 0.5f);
            }
            for (int i = 0; i < n / 2; i++) {
                double a = -t * 0.05 + i * Math.PI * 2 / (n / 2.0);
                put(0.9f, Math.cos(a) * 0.28 * size.value, y - 0.05, Math.sin(a) * 0.28 * size.value, 0.4f);
            }
        }

        private void crown() {
            double y = h - drop * 0.6 + 0.03;
            double r = 0.27 * size.value;
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI * 2 / 14;
                put(0.2f, Math.cos(a) * r, y, Math.sin(a) * r, 0.5f);
            }
            for (int s = 0; s < 5; s++) {
                double a = s * Math.PI * 2 / 5 + 0.3;
                for (int j = 1; j <= 3; j++) put(0.4f + j * 0.15f, Math.cos(a) * r, y + j * 0.075, Math.sin(a) * r, 0.45f);
                put(1f, Math.cos(a) * r, y + 0.30, Math.sin(a) * r, 0.85f);
            }
        }

        private void orbitals() {
            double r = 0.95 * size.value;
            for (int i = 0; i < 3; i++) {
                double inc = i * 0.95;
                for (int j = 0; j < 4; j++) {
                    double a = t * 0.08 * flapSpeed.value + i * Math.PI * 2 / 3 - j * 0.16;
                    float sc = j == 0 ? 0.95f : 0.55f - j * 0.08f;
                    put(i / 3f + j * 0.05f, Math.cos(a) * r, 1.0 + Math.sin(a) * Math.sin(inc) * r * 0.8, Math.sin(a) * Math.cos(inc) * r, sc);
                }
            }
        }

        private void helix() {
            int n = 2 + (int) amount.value;
            for (int s = 0; s < 2; s++) {
                for (int j = 0; j < n; j++) {
                    double a = t * 0.18 + s * Math.PI + j * 0.5;
                    double yy = ((t * 0.025 + j / (double) n) % 1.0) * (h + 0.2);
                    put(s * 0.8f, Math.cos(a) * 0.6 * size.value, yy, Math.sin(a) * 0.6 * size.value, 0.5f);
                }
            }
        }

        // ---- cape ----------------------------------------------------------------------
        /** A hanging sheet of particles that streams backwards when you run and sways when you strafe. */
        private void cape(double vx, double vz) {
            double vf = vx * -sn + vz * cs;
            double vl = vx * -cs + vz * -sn;
            double trail = Math.max(0.0, Math.min(0.9, vf * 4.0));
            double sway = Math.max(-0.4, Math.min(0.4, vl * 3.0));
            int cols = 5, rows = 8;
            for (int r = 0; r < rows; r++) {
                float f = r / (rows - 1f);
                double ly = 1.42 - drop - f * 0.95 * size.value + trail * f * 0.12;
                double lz = -0.17 - f * 0.05 - trail * Math.pow(f, 1.4) * 0.75 - 0.03 * Math.sin(t * 0.16 + f * 3.2) * f;
                for (int c = 0; c < cols; c++) {
                    double g = c / (cols - 1.0) - 0.5;
                    double lx = g * (0.52 + 0.06 * f) * size.value + sway * f * 0.5;
                    put(f, lx, ly, lz + Math.abs(g) * 0.05 * (1 - f), r == rows - 1 ? 0.8f : 0.6f);
                }
            }
        }

        // ---- ground & sky --------------------------------------------------------------
        private void trail(double speedSq) {
            if (speedSq < 0.002) return;
            int n = (int) amount.value;
            for (int i = 0; i < n; i++) put(i / (float) n, rnd(0.3), 0.15, rnd(0.3), 0.6f, 0.02);
        }

        private void rain() {
            int n = (int) amount.value * 2;
            for (int i = 0; i < n; i++) put((float) Math.random(), rnd(0.6), h + 0.7, rnd(0.6), 0.5f, -0.04);
        }
    }

    // ------------------------------------------------------------------ custom hotbar
    public static final class Hotbar extends Module {
        private final Anim sel = new Anim(0, 22f);
        private boolean init;

        public Hotbar() {
            super("Custom Hotbar", "Glass hotbar with an animated selector", Category.COSMETICS);
            defaultOn();
        }

        public void draw(DrawContext c) {
            if (mc.player == null) return;
            int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
            float cx = sw / 2f, x0 = cx - 91, y0 = sh - 22;
            Draw.panel(c, x0 - 2, y0 - 2, 186, 25, 1f);
            int slot = mc.player.getInventory().getSelectedSlot();
            if (!init) {
                sel.snap(slot);
                init = true;
            }
            sel.set(slot);
            float sx = x0 + 1 + sel.get() * 20;
            Draw.halo(c, sx, y0 + 1, 20, 20, 7, 5, Theme.accent(), 0.5f, 0);
            Draw.rrectV(c, sx, y0 + 1, 20, 20, 7, Draw.alpha(Theme.accent(), 0.38f), Draw.alpha(Theme.accent2(), 0.18f));
            Draw.rrect(c, sx + 5, y0 + 19.5f, 10, 1.6f, 0.8f, Theme.accent());
            for (int i = 0; i < 9; i++) Draw.item(c, mc.player.getInventory().getStack(i), x0 + 3 + i * 20, y0 + 3, 1f);
            ItemStack off = mc.player.getOffHandStack();
            if (!off.isEmpty()) {
                Draw.panel(c, x0 - 30, y0 - 2, 24, 25, 1f);
                Draw.item(c, off, x0 - 28, y0 + 3, 1f);
            }
        }
    }

    // ------------------------------------------------------------------ status bars
    public static final class StatusBars extends Module {
        private final Anim hp = new Anim(0, 12f), ghost = new Anim(0, 2.2f), food = new Anim(0, 12f), armor = new Anim(0, 10f);
        private boolean init;

        public StatusBars() {
            super("Status Bars", "Smooth health, hunger and armor bars with damage trail", Category.COSMETICS);
            defaultOn();
        }

        public void draw(DrawContext c) {
            if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) return;
            int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
            float cx = sw / 2f, y = sh - 43, bw = 86, bh = 9;
            float max = Math.max(1f, mc.player.getMaxHealth());
            float hpF = Math.min(1f, mc.player.getHealth() / max);
            float foodF = mc.player.getHungerManager().getFoodLevel() / 20f;
            float armF = Math.min(1f, mc.player.getArmor() / 20f);
            if (!init) {
                hp.snap(hpF);
                ghost.snap(hpF);
                food.snap(foodF);
                armor.snap(armF);
                init = true;
            }
            hp.set(hpF);
            ghost.set(hpF);
            food.set(foodF);
            armor.set(armF);

            float low = 1f - Math.min(1f, hpF * 3f);
            int hc1 = Draw.lerp(0xFFFF4D6D, 0xFFFF2040, low), hc2 = 0xFFFF8FA3;
            String hpText = String.valueOf(Math.round(mc.player.getHealth()));
            float abs = mc.player.getAbsorptionAmount();
            if (abs > 0) hpText += "+" + Math.round(abs);
            bar(c, cx - 91, y, bw, bh, hp.get(), ghost.get(), hc1, hc2, hpText);
            bar(c, cx + 5, y, bw, bh, food.get(), 0, 0xFFFF9F43, 0xFFFFD166, String.valueOf(mc.player.getHungerManager().getFoodLevel()));
            if (armor.get() > 0.01f) bar(c, cx - 91, y - 7, bw, 3.5f, armor.get(), 0, 0xFF7AA2F7, 0xFFB4C8FF, null);
            if (abs > 0) bar(c, cx - 91, y - 7 - (armor.get() > 0.01f ? 6 : 0), bw, 3.5f, Math.min(1f, abs / 20f), 0, 0xFFFBBF24, 0xFFFDE68A, null);
        }

        private void bar(DrawContext c, float x, float y, float w, float h, float f, float gf, int c1, int c2, String label) {
            Draw.rrectV(c, x, y, w, h, h / 2f, 0xCC0C0C14, 0xCC181824);
            if (gf > f + 0.005f) Draw.rrect(c, x, y, Math.max(h, w * gf), h, h / 2f, 0x66FFFFFF);
            if (f > 0.005f) {
                Draw.halo(c, x, y, Math.max(h, w * f), h, h / 2f, 3, c1, 0.4f, 0);
                Draw.rrectV(c, x, y, Math.max(h, w * f), h, h / 2f, c2, c1);
            }
            if (label != null) Draw.textMC(c, label, x + w / 2f, y + h / 2f, 0xFFFFFFFF, 7f, true);
        }
    }

    // ------------------------------------------------------------------ target hud
    public static final class TargetHud extends Module {
        private final Anim fade = new Anim(0, 10f), hp = new Anim(0, 10f);
        private LivingEntity last;
        private long seen;

        public TargetHud() {
            super("Target HUD", "Health and distance of the entity you look at", Category.COSMETICS);
            defaultOn();
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            if (mc.player == null) return;
            long now = System.currentTimeMillis();
            Entity e = mc.targetedEntity;
            if (e instanceof LivingEntity le && le != mc.player) {
                if (le != last) hp.snap(le.getHealth() / Math.max(1f, le.getMaxHealth()));
                last = le;
                seen = now;
            }
            boolean show = last != null && last.isAlive() && now - seen < 2200 && mc.currentScreen == null;
            fade.set(show ? 1 : 0);
            float a = fade.get() * toggle.get();
            if (a < 0.02f || last == null) return;
            float max = Math.max(1f, last.getMaxHealth());
            hp.set(Math.min(1f, last.getHealth() / max));
            float w = 138, h = 38, x = sw / 2f + 26, y = sh / 2f + 14;
            Draw.panel(c, x, y, w, h, a);
            String name = last.getDisplayName().getString();
            while (name.length() > 3 && Draw.widthF(name, 9f, true) > w - 20) name = name.substring(0, name.length() - 2);
            Draw.textM(c, name, x + 10, y + 11, Draw.alpha(Theme.TEXT, a), 9f, true);
            float bx = x + 10, bw = w - 20, by = y + 21;
            Draw.rrect(c, bx, by, bw, 6, 3, Draw.alpha(0xFF08080E, 0.8f * a));
            float f = Math.max(0.02f, hp.get());
            int col = Draw.lerp(0xFFFF4D6D, 0xFF34D399, f);
            Draw.rrectV(c, bx, by, Math.max(6f, bw * f), 6, 3, Draw.alpha(col, a), Draw.alpha(Draw.lerp(col, 0xFF000000, 0.25f), a));
            String s = String.format(Locale.ROOT, "%.1f / %.0f", last.getHealth(), max);
            Draw.textM(c, s, x + 10, y + 32, Draw.alpha(Theme.MUTED, a), 7f, false);
            Draw.textMR(c, String.format(Locale.ROOT, "%.1f m", mc.player.distanceTo(last)), x + w - 10, y + 32, Draw.alpha(Theme.MUTED, a), 7f, false);
        }
    }

    // ------------------------------------------------------------------ capes (needs the skin mixin)
    public static final class Cape extends Module {
        private static final String[] NAMES = {"Nebula", "Aurora", "Sunset", "Ocean", "Crimson", "Emerald", "Midnight", "Gold", "Ice", "Rose", "Void"};
        private static Cape inst;
        private final Setting.Mode style = add(new Setting.Mode("Cape", 0, NAMES));

        public Cape() {
            super("Capes", "Custom cape for your character (visible to you)", Category.COSMETICS);
            inst = this;
        }

        public static net.minecraft.entity.player.SkinTextures apply(net.minecraft.entity.player.SkinTextures base) {
            if (inst == null || !inst.enabled || base == null) return null;
            String n = NAMES[inst.style.index].toLowerCase(Locale.ROOT);
            net.minecraft.util.AssetInfo.TextureAssetInfo info = new net.minecraft.util.AssetInfo.TextureAssetInfo(
                    net.minecraft.util.Identifier.of("nebula", "cape/" + n),
                    net.minecraft.util.Identifier.of("nebula", "textures/cape/" + n + ".png"));
            return base.withOverride(new net.minecraft.entity.player.SkinTextures.SkinOverride(
                    java.util.Optional.empty(), java.util.Optional.of(info), java.util.Optional.empty(), java.util.Optional.empty()));
        }
    }
}
