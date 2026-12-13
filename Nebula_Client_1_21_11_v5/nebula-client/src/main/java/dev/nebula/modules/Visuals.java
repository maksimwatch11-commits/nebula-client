package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

public final class Visuals {
    private Visuals() {}

    private static final String[] DIRS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    public static volatile long lastHit;
    public static volatile int combo;
    public static volatile long comboTime;
    public static volatile float reach;

    /** Compass bearing: 0 = north, 90 = east. */
    public static float bearing(float yaw) {
        return ((yaw + 180f) % 360f + 360f) % 360f;
    }

    public static String dir(float yaw) {
        return DIRS[Math.round(bearing(yaw) / 45f) % 8];
    }

    public static void onAttack(PlayerEntity p, Entity e) {
        long now = System.currentTimeMillis();
        combo = now - comboTime < 2500 ? combo + 1 : 1;
        comboTime = now;
        lastHit = now;
        reach = p.distanceTo(e);
        dev.nebula.util.Tracker.onAttack(e);
    }

    public static int comboNow() {
        return System.currentTimeMillis() - comboTime < 2500 ? combo : 0;
    }

    // ------------------------------------------------------------------ Crosshair
    public static final class Crosshair extends Module {
        private final Setting.Num size = add(new Setting.Num("Size", 5, 1, 14, 1));
        private final Setting.Num gap = add(new Setting.Num("Gap", 3, 0, 10, 1));
        private final Setting.Num thick = add(new Setting.Num("Thickness", 1, 0.5, 3, 0.5));
        private final Setting.Bool dot = add(new Setting.Bool("Center Dot", false));
        private final Setting.Bool outline = add(new Setting.Bool("Outline", true));
        private final Setting.Bool dynamic = add(new Setting.Bool("Dynamic Gap", true));
        private final Setting.Bool hitMarker = add(new Setting.Bool("Hit Marker", true));
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "Accent", "White", "Green"));
        private final Anim extra = new Anim(0, 14f);

        public Crosshair() {
            super("Crosshair", "Smooth animated crosshair with hit marker", Category.VISUAL);
            defaultOn();
        }

        public void draw(DrawContext c) {
            if (mc.player == null || mc.currentScreen != null || !mc.options.getPerspective().isFirstPerson()) return;
            float cx = c.getScaledWindowWidth() / 2f, cy = c.getScaledWindowHeight() / 2f;
            float e = 0;
            if (dynamic.value) {
                if (mc.player.getVelocity().horizontalLengthSquared() > 0.0004) e += 2;
                if (mc.player.isSprinting()) e += 2;
                if (!mc.player.isOnGround()) e += 2;
            }
            extra.set(e);
            float g = (float) gap.value + extra.get(), s = (float) size.value, t = (float) thick.value, h = t / 2f;
            int col = color.index == 0 ? Theme.accent() : color.index == 1 ? 0xFFFFFFFF : 0xFF4ADE80;
            bar(c, cx - g - s, cy - h, s, t, col);
            bar(c, cx + g, cy - h, s, t, col);
            bar(c, cx - h, cy - g - s, t, s, col);
            bar(c, cx - h, cy + g, t, s, col);
            if (dot.value) bar(c, cx - h, cy - h, t, t, col);
            if (hitMarker.value) {
                long age = System.currentTimeMillis() - lastHit;
                if (age < 280) {
                    float k = 1f - age / 280f, o = 4f + (1f - k) * 2f;
                    int hc = Draw.alpha(0xFFFF6B6B, k);
                    for (int i = 0; i < 4; i++) {
                        float d = o + i * 1.1f;
                        Draw.fill(c, cx + d, cy - d, 1.1f, 1.1f, hc);
                        Draw.fill(c, cx - d - 1.1f, cy - d, 1.1f, 1.1f, hc);
                        Draw.fill(c, cx - d - 1.1f, cy + d, 1.1f, 1.1f, hc);
                        Draw.fill(c, cx + d, cy + d, 1.1f, 1.1f, hc);
                    }
                }
            }
        }

        private void bar(DrawContext c, float x, float y, float w, float h, int col) {
            if (outline.value) Draw.fill(c, x - 0.5f, y - 0.5f, w + 1f, h + 1f, 0xAA000000);
            Draw.fill(c, x, y, w, h, col);
        }
    }

    // ------------------------------------------------------------------ Compass
    public static final class Compass extends Module {
        private static final String[] N = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

        public Compass() {
            super("Compass", "Scrolling heading bar at the top of the screen", Category.VISUAL);
            defaultOn();
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            if (mc.player == null) return;
            float a = toggle.get();
            float w = 230, h = 20, x = sw / 2f - w / 2f, y = 6;
            Draw.panel(c, x, y, w, h, a);
            float cur = bearing(mc.player.getYaw());
            float range = 85f;
            for (int b = 0; b < 360; b += 15) {
                float d = ((b - cur + 540f) % 360f) - 180f;
                if (Math.abs(d) > range) continue;
                float f = 1f - Math.abs(d) / range;
                float px = sw / 2f + d / range * (w / 2f - 10);
                if (b % 45 == 0) {
                    int col = b % 90 == 0 ? Theme.accent() : Theme.TEXT;
                    Draw.textMC(c, N[b / 45], px, y + h / 2f, Draw.alpha(col, a * f), 8f, true);
                } else {
                    Draw.fill(c, px - 0.4f, y + h / 2f - 2, 0.8f, 4, Draw.alpha(Theme.MUTED, a * f * 0.9f));
                }
            }
            Draw.rrect(c, sw / 2f - 5, y + h - 2.2f, 10, 2f, 1f, Draw.alpha(Theme.accent(), a));
            Draw.textMC(c, Math.round(cur) + "°", sw / 2f, y + h + 8, Draw.alpha(Theme.MUTED, a), 7.5f, false);
        }
    }

    // ------------------------------------------------------------------ Health glow
    public static final class HealthGlow extends Module {
        private final Setting.Num threshold = add(new Setting.Num("Threshold (hearts)", 5, 2, 10, 1));
        private final Anim level = new Anim(0, 8f);

        public HealthGlow() {
            super("Health Glow", "Pulsing red screen edges at low health", Category.VISUAL);
            effect = true;
            defaultOn();
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            if (mc.player == null) return;
            float hp = mc.player.getHealth();
            float lim = (float) threshold.value * 2f;
            level.set(mc.player.isAlive() ? Math.max(0f, 1f - hp / lim) : 0f);
            float l = level.get();
            if (l < 0.01f) return;
            float pulse = 0.65f + 0.35f * (float) Math.sin(System.currentTimeMillis() / (260.0 - 120.0 * l));
            Draw.edgeGlow(c, sw, sh, Math.max(30, sh / 7), 0xFFFF2040, 0.6f * l * pulse * toggle.get());
        }
    }

    // ------------------------------------------------------------------ Edge glow
    public static final class EdgeGlow extends Module {
        private final Setting.Num power = add(new Setting.Num("Intensity", 0.25, 0.05, 0.6, 0.05));
        private final Setting.Bool pulse = add(new Setting.Bool("Pulse", true));

        public EdgeGlow() {
            super("Edge Glow", "Soft pulsing accent glow around the screen", Category.VISUAL);
            effect = true;
        }

        @Override
        public void onOverlay(DrawContext c, int sw, int sh) {
            float p = pulse.value ? 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 700.0) : 1f;
            Draw.edgeGlow(c, sw, sh, Math.max(26, sh / 9), Theme.accent(), (float) power.value * toggle.get() * p);
        }
    }

    // ------------------------------------------------------------------ Fullbright
    public static final class Fullbright extends Module {
        public Fullbright() {
            super("Fullbright", "See clearly in caves and at night (client-side)", Category.VISUAL);
        }

        @Override
        public void onTick() {
            if (mc.player != null && !mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 32767, 0, false, false, false));
            }
        }

        @Override
        public void onDisable() {
            if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }

    // ------------------------------------------------------------------ Zoom
    public static final class Zoom extends Module {
        private final Setting.Num fov = add(new Setting.Num("Zoom FOV", 30, 30, 70, 1));
        private final Anim t = new Anim(0, 12f);
        private boolean active;
        private int base;

        public Zoom() {
            super("Zoom", "Hold the key to smoothly zoom in", Category.VISUAL);
            key = GLFW.GLFW_KEY_C;
            keyLabel = "Zoom key (hold)";
            defaultOn();
        }

        @Override
        public void onKey() {
            // hold-to-zoom, the key is polled in onFrame
        }

        @Override
        public void onFrame() {
            boolean held = key >= 0 && mc.currentScreen == null
                    && GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
            t.set(held ? 1 : 0);
            float v = t.get();
            if (v > 0.002f) {
                if (!active) {
                    base = mc.options.getFov().getValue();
                    active = true;
                }
                int f = Math.round(base + ((float) fov.value - base) * v);
                if (f != mc.options.getFov().getValue()) mc.options.getFov().setValue(f);
            } else restore();
        }

        public void restore() {
            if (active) {
                mc.options.getFov().setValue(base);
                active = false;
            }
        }

        @Override
        public void onDisable() {
            restore();
        }
    }
}
