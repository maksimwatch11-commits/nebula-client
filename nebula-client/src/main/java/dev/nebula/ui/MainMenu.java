package dev.nebula.ui;

import dev.nebula.Config;
import dev.nebula.modules.MenuWallpaper;
import dev.nebula.modules.Modules;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Perf;
import dev.nebula.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Random;

/**
 * Replaces the vanilla title screen with an animated, procedurally drawn wallpaper (sunset lake, sakura dusk,
 * aurora night, synthwave) and a glass menu. Input is polled through GLFW like the ClickGUI.
 */
public final class MainMenu extends Screen {
    /** True while the player chose the classic menu (until the next world is joined). */
    public static boolean vanilla;

    private static final String[] NAMES = {"Sunset Lake", "Sakura Dusk", "Aurora Night", "Synthwave"};
    private static final int[][] SKY = {
            {0xFF2A1A55, 0xFFD2507F, 0xFFFFA14F},
            {0xFF2B1F6B, 0xFFB467D6, 0xFFFFC2DA},
            {0xFF03051A, 0xFF0A1A3A, 0xFF16405A},
            {0xFF14002F, 0xFF7B1C93, 0xFFFF3F86},
    };
    private static final int[][] MTN = {
            {0xFF7A4A86, 0xFF55306B, 0xFF2E1A47},
            {0xFF8E5AAE, 0xFF65408A, 0xFF3A2860},
            {0xFF0F2447, 0xFF0A1A38, 0xFF061128},
            {0xFF3A0F55, 0xFF260A3F, 0xFF16052B},
    };

    private final Anim intro = new Anim(0, 1.6f);
    private final Anim fade = new Anim(1, 3f);
    private final Anim[] hov = new Anim[6];
    private final float[][] dust = new float[110][6];
    private final Random rnd = new Random();
    private boolean prevL = true;
    private long last = System.nanoTime();
    private float time, shoot = -1f, shootX, shootY;
    private int shown = -1;

    public MainMenu() {
        super(Text.literal("Nebula"));
        for (int i = 0; i < hov.length; i++) hov[i] = new Anim(0, 14f);
        intro.set(1f);
    }

    public boolean shouldPause() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    // ------------------------------------------------------------------ particles
    private void respawn(float[] p, int scene, boolean init) {
        p[0] = rnd.nextFloat();
        p[4] = rnd.nextFloat() * 6.28f;
        if (scene == 1) {
            p[1] = init ? rnd.nextFloat() : -0.05f;
            p[2] = 0.015f + rnd.nextFloat() * 0.03f;
            p[3] = 0.05f + rnd.nextFloat() * 0.07f;
            p[5] = 1.6f + rnd.nextFloat() * 2.2f;
        } else if (scene == 2) {
            p[1] = rnd.nextFloat() * 0.58f;
            p[2] = 0f;
            p[3] = 0f;
            p[5] = 0.5f + rnd.nextFloat() * 1.1f;
        } else {
            p[1] = init ? rnd.nextFloat() : 1.05f;
            p[2] = (rnd.nextFloat() - 0.5f) * 0.01f;
            p[3] = -(0.012f + rnd.nextFloat() * 0.03f);
            p[5] = 0.7f + rnd.nextFloat() * 1.6f;
        }
    }

    private void stepParticles(float dt, int scene) {
        if (scene == 2) return;
        for (float[] p : dust) {
            p[0] += (p[2] + (float) Math.sin(time * 0.7f + p[4]) * 0.012f) * dt;
            p[1] += p[3] * dt;
            if (p[1] > 1.08f || p[1] < -0.1f || p[0] > 1.1f || p[0] < -0.1f) respawn(p, scene, false);
        }
    }

    // ------------------------------------------------------------------ render
    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        MenuWallpaper cfg = Modules.menu;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        float sp = cfg == null ? 1f : (float) cfg.speed.value;
        time += dt * sp;

        int w = width, h = height;
        int scene = cfg == null ? 0 : cfg.scene.index;
        if (scene > 3) scene = ((int) (time / 40f)) % 4;
        if (scene != shown) {
            shown = scene;
            fade.snap(1f);
            for (float[] p : dust) respawn(p, scene, true);
        }
        fade.set(0f);
        float px = cfg != null && cfg.parallax.value ? (mouseX - w / 2f) / w : 0f;
        float py = cfg != null && cfg.parallax.value ? (mouseY - h / 2f) / h : 0f;

        long win = mc.getWindow().getHandle();
        boolean down = GLFW.glfwGetMouseButton(win, 0) == GLFW.GLFW_PRESS;
        boolean click = down && !prevL;
        prevL = down;

        stepParticles(dt, scene);
        scene(c, w, h, px, py, scene, cfg == null || cfg.particles.value);
        float fa = fade.get();
        if (fa > 0.01f) c.fill(0, 0, w, h, Draw.alpha(0xFF000000, fa));
        ui(c, w, h, mouseX, mouseY, click, cfg);
    }

    // ------------------------------------------------------------------ scene
    private void scene(DrawContext c, int w, int h, float px, float py, int s, boolean parts) {
        int[] sky = SKY[s], mt = MTN[s];
        float hz = h * 0.62f;
        boolean fast = Perf.level >= 1 || MinecraftClient.getInstance().getCurrentFps() < 40;

        Draw.vGrad(c, 0, 0, w, hz * 0.55f, sky[0], sky[1]);
        Draw.vGrad(c, 0, hz * 0.55f, w, hz * 0.45f + 1f, sky[1], sky[2]);

        if (s == 2) {
            stars(c, w, h, parts);
            aurora(c, w, h, py);
        }
        float sunX = w * 0.70f - px * 10f, sunY = hz - h * 0.05f - py * 4f;
        if (s == 0) {
            float pulse = 1f + 0.02f * (float) Math.sin(time * 1.3f);
            float[] rr = {0.50f, 0.30f, 0.18f, 0.10f, 0.055f};
            float[] aa = {0.05f, 0.08f, 0.14f, 0.28f, 1f};
            for (int i = 0; i < rr.length; i++) {
                Draw.discFast(c, sunX, sunY, h * rr[i] * pulse, Draw.alpha(i == 4 ? 0xFFFFF1C2 : 0xFFFFC27A, aa[i]));
            }
        } else if (s == 1) {
            float mx = w * 0.28f - px * 8f, my = h * 0.28f - py * 3f;
            Draw.discFast(c, mx, my, h * 0.34f, Draw.alpha(0xFFFFD6F0, 0.06f));
            Draw.discFast(c, mx, my, h * 0.18f, Draw.alpha(0xFFFFD6F0, 0.12f));
            Draw.discFast(c, mx, my, h * 0.075f, Draw.alpha(0xFFFFF2FA, 0.95f));
        } else if (s == 3) {
            synthSun(c, w * 0.5f - px * 6f, hz - h * 0.20f, h * 0.22f);
        }
        if (s == 0 || s == 1) clouds(c, w, h, px, sky[1]);

        if (s == 3) {
            synthFloor(c, w, h, hz);
        } else {
            Draw.vGrad(c, 0, hz, w, h - hz, Draw.lerp(sky[2], 0xFF000000, 0.30f), Draw.lerp(sky[0], 0xFF000000, 0.60f));
            if (s == 0) glitter(c, sunX, hz, h);
        }
        float st = (fast ? 4f : 2f) / Draw.q();
        float cut = s == 3 ? 0f : 1f;
        ridge(c, w, h, hz + 1f, h * 0.16f, 0.0075f, 0.021f, 1.3f, mt[0], -px * 10f, st, s != 3, false);
        ridge(c, w, h, hz + 1f, h * 0.20f, 0.0105f, 0.031f, 4.1f, mt[1], -px * 20f, st, s != 3, false);
        ridge(c, w, h, hz + h * 0.03f, h * 0.15f, 0.0140f, 0.043f, 7.7f, mt[2], -px * 32f, st, s != 3, false);
        if (cut > 0f && s != 2) {
            ridge(c, w, h, h + 6f, h * 0.46f, 0.045f, 0.113f, 2.2f, Draw.lerp(mt[2], 0xFF000000, 0.55f), -px * 60f, st, false, true);
        }
        if (parts) particles(c, w, h, s);
        float t = h * 0.38f;
        Draw.vGrad(c, 0, 0, w, t, 0x66000000, 0);
        Draw.vGrad(c, 0, h - t, w, t, 0, 0x88000000);
    }

    private void ridge(DrawContext c, int w, int h, float base, float amp, float f1, float f2, float ph, int col,
                       float off, float step, boolean mirror, boolean edgeOnly) {
        int dark = Draw.lerp(col, 0xFF000000, 0.25f);
        for (float x = 0; x < w; x += step) {
            float m = 1f;
            if (edgeOnly) {
                float e = Math.abs(x / w - 0.5f) * 2f;
                m = Math.max(0f, (e - 0.60f) / 0.40f);
                if (m <= 0f) continue;
            }
            float xx = x + off;
            float v = 0.55f + 0.30f * (float) Math.sin(xx * f1 + ph) + 0.15f * (float) Math.sin(xx * f2 + ph * 1.7f)
                    + 0.08f * (float) Math.sin(xx * f2 * 2.9f + ph * 0.3f);
            float y = base - amp * v * m;
            Draw.fill(c, x, y, step + 0.4f, base - y + 1f, col);
            if (mirror && base < h) {
                float wob = (float) Math.sin(time * 1.5f + x * 0.03f) * 0.8f;
                Draw.fill(c, x + wob, base + 1f, step, Math.min(h - base, (base - y) * 0.8f), Draw.alpha(dark, 0.5f));
            }
        }
    }

    private void clouds(DrawContext c, int w, int h, float px, int tint) {
        int col = Draw.lerp(tint, 0xFFFFFFFF, 0.28f);
        for (int i = 0; i < 6; i++) {
            float y = h * (0.09f + 0.065f * i);
            float x = ((time * (5f + i * 2.2f) + i * 173f) % (w + 320f)) - 160f - px * (6f + i * 2f);
            float cw = 90f + (i * 37 % 60), ch = 9f + (i * 5 % 8);
            Draw.rrectFast(c, x, y, cw, ch, ch / 2f, Draw.alpha(col, 0.20f));
            Draw.rrectFast(c, x + cw * 0.18f, y - ch * 0.6f, cw * 0.5f, ch, ch / 2f, Draw.alpha(col, 0.17f));
            Draw.rrectFast(c, x + cw * 0.5f, y + ch * 0.4f, cw * 0.55f, ch * 0.8f, ch * 0.4f, Draw.alpha(col, 0.14f));
        }
    }

    private void glitter(DrawContext c, float sx, float hz, int h) {
        for (int i = 0; i < 28; i++) {
            float f = i / 28f;
            float y = hz + 4f + f * (h - hz) * 0.9f;
            float wd = (10f + i * 3.4f) * (0.6f + 0.4f * (float) Math.sin(time * 3f + i * 1.7f));
            Draw.fill(c, sx - wd / 2f + (float) Math.sin(time * 1.2f + i) * 3f, y, wd, 1.5f, Draw.alpha(0xFFFFD79A, 0.5f * (1f - f)));
        }
    }

    private void stars(DrawContext c, int w, int h, boolean parts) {
        if (!parts) return;
        for (float[] p : dust) {
            float tw = 0.45f + 0.55f * (float) Math.sin(time * 2f + p[4] * 3f);
            Draw.fill(c, p[0] * w, p[1] * h, p[5], p[5], Draw.alpha(0xFFFFFFFF, 0.75f * Math.max(0f, tw)));
        }
        if (shoot < 0f && rnd.nextInt(420) == 0) {
            shoot = 0f;
            shootX = rnd.nextFloat() * w * 0.7f;
            shootY = rnd.nextFloat() * h * 0.25f;
        }
        if (shoot >= 0f) {
            shoot += 1f / 60f;
            float x = shootX + shoot * w * 0.5f, y = shootY + shoot * h * 0.22f;
            Draw.line(c, x - 40f, y - 17f, x, y, 1.4f, Draw.alpha(0xFFFFFFFF, 0.8f * (1f - shoot / 1.1f)));
            if (shoot > 1.1f) shoot = -1f;
        }
    }

    private void aurora(DrawContext c, int w, int h, float py) {
        int[] cols = {0xFF39FFB0, 0xFF5AA0FF, 0xFFB070FF};
        float step = 5f;
        for (int b = 0; b < 3; b++) {
            for (float x = 0; x < w; x += step) {
                float y = h * (0.20f + 0.06f * b) + (float) Math.sin(x * 0.012f + time * 0.4f + b * 1.7f) * h * 0.05f - py * 6f;
                float hg = h * 0.14f;
                float a = 0.17f * (0.6f + 0.4f * (float) Math.sin(x * 0.02f + time * 0.9f + b));
                Draw.vGrad(c, x, y - hg, step + 0.5f, hg, Draw.alpha(cols[b], 0f), Draw.alpha(cols[b], a));
                Draw.vGrad(c, x, y, step + 0.5f, hg * 0.8f, Draw.alpha(cols[b], a), Draw.alpha(cols[b], 0f));
            }
        }
    }

    private void synthSun(DrawContext c, float cx, float cy, float r) {
        Draw.discFast(c, cx, cy, r * 1.6f, Draw.alpha(0xFFFF3F86, 0.10f));
        Draw.discFast(c, cx, cy, r * 1.25f, Draw.alpha(0xFFFF3F86, 0.16f));
        int rows = 22;
        for (int i = 0; i < rows; i++) {
            float f = i / (float) rows;
            float dy = -r + f * 2f * r;
            if (f > 0.45f && i % 2 == 1) continue;
            float half = (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            Draw.fill(c, cx - half, cy + dy, half * 2f, 2f * r / rows + 0.5f, Draw.lerp(0xFFFFE066, 0xFFFF2E88, f));
        }
    }

    private void synthFloor(DrawContext c, int w, int h, float hz) {
        Draw.vGrad(c, 0, hz, w, h - hz, 0xFF2B0A4A, 0xFF080018);
        for (int i = 1; i <= 14; i++) {
            float f = (i + (time * 0.6f) % 1f) / 15f;
            float y = hz + (h - hz) * f * f;
            Draw.fill(c, 0, y, w, 1.1f, Draw.alpha(0xFFFF3D9A, 0.5f * f));
        }
        for (int i = -10; i <= 10; i++) {
            Draw.line(c, w / 2f + i * w * 0.012f, hz, w / 2f + i * w * 0.14f, h, 1f, Draw.alpha(0xFFFF3D9A, 0.35f));
        }
    }

    private void particles(DrawContext c, int w, int h, int s) {
        if (s == 2) return;
        Matrix3x2fStack m = c.getMatrices();
        for (float[] p : dust) {
            float x = p[0] * w, y = p[1] * h;
            if (s == 1) {
                m.pushMatrix();
                m.translate(x, y);
                m.rotate(time * 1.4f + p[4]);
                Draw.rrectFast(c, -p[5], -p[5] * 0.5f, p[5] * 2f, p[5], p[5] * 0.5f, Draw.alpha(0xFFFFB6D6, 0.85f));
                m.popMatrix();
            } else {
                float tw = 0.5f + 0.5f * (float) Math.sin(time * 2.4f + p[4]);
                Draw.discFast(c, x, y, p[5] * 2.4f, Draw.alpha(0xFFFFD9A0, 0.10f * tw));
                Draw.discFast(c, x, y, p[5] * 0.8f, Draw.alpha(0xFFFFF1D0, 0.65f * tw));
            }
        }
    }

    // ------------------------------------------------------------------ menu
    private boolean button(DrawContext c, int i, String label, float x, float y, float bw, float bh, int mx, int my, float a) {
        boolean h = mx >= x && mx < x + bw && my >= y && my < y + bh;
        hov[i].set(h ? 1f : 0f);
        float hv = hov[i].get();
        Draw.shadow(c, x, y, bw, bh, 8, 6, 0.5f * a);
        Draw.rrectV(c, x, y, bw, bh, 8, Draw.alpha(0xFF2A2A3C, (0.55f + 0.25f * hv) * a), Draw.alpha(0xFF14141F, (0.62f + 0.2f * hv) * a));
        if (hv > 0.02f) {
            Draw.halo(c, x, y, bw, bh, 8, 6, Theme.accent(), 0.35f * hv * a, 0);
            Draw.hGrad(c, x + 8, y + bh - 1.6f, (bw - 16) * hv, 1.2f, Draw.alpha(Theme.accent(), a), Draw.alpha(Theme.accent2(), a));
        }
        Draw.textMC(c, label, x + bw / 2f, y + bh / 2f, Draw.alpha(Draw.lerp(Theme.MUTED, Theme.TEXT, hv), a), 9f, true);
        return h;
    }

    private void ui(DrawContext c, int w, int h, int mx, int my, boolean click, MenuWallpaper cfg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float a = intro.get();
        float slide = (1f - a) * 16f;
        boolean ready = a > 0.7f;

        if (cfg == null || cfg.clock.value) {
            LocalDateTime now = LocalDateTime.now();
            String clock = now.format(DateTimeFormatter.ofPattern("HH:mm"));
            String date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru")));
            if (!date.isEmpty()) date = date.substring(0, 1).toUpperCase(Locale.ROOT) + date.substring(1);
            Draw.textMC(c, clock, w / 2f, h * 0.10f - slide, Draw.alpha(Theme.TEXT, a), 26f, true);
            Draw.textMC(c, date, w / 2f, h * 0.10f + 19f - slide, Draw.alpha(Theme.MUTED, a), 8.5f, false);
        }

        float logoY = h * 0.30f - slide * 0.6f;
        float lw = Draw.widthF("NEBULA", 30f, true);
        Draw.halo(c, w / 2f - lw / 2f - 6, logoY - 18, lw + 12, 36, 14, 12, Theme.accent(), 0.22f * a, 0);
        Draw.gradTextM(c, "NEBULA", w / 2f - lw / 2f, logoY, Theme.accent(), Theme.accent2(), a, 30f, true);
        Draw.textMC(c, "CLIENT  -  1.21.11", w / 2f, logoY + 22f, Draw.alpha(Theme.MUTED, a), 7.5f, true);

        float bw = 168f, bh = 24f, x = w / 2f - bw / 2f, y0 = h * 0.45f + slide;
        float half = (bw - 6f) / 2f;
        if (button(c, 0, "Одиночная игра", x, y0, bw, bh, mx, my, a) && click && ready) mc.setScreen(new SelectWorldScreen(this));
        if (button(c, 1, "Сетевая игра", x, y0 + 31f, bw, bh, mx, my, a) && click && ready) mc.setScreen(new MultiplayerScreen(this));
        if (button(c, 2, "Настройки", x, y0 + 62f, half, bh, mx, my, a) && click && ready) mc.setScreen(new OptionsScreen(this, mc.options));
        if (button(c, 3, "Выход", x + half + 6f, y0 + 62f, half, bh, mx, my, a) && click && ready) mc.scheduleStop();

        // texture pack creator (top right)
        String tp = "Texture Pack Creator";
        float tpw = Draw.widthF(tp, 8f, true) + 22f;
        float tpx = w - 10 - tpw;
        boolean ht = mx >= tpx && mx < tpx + tpw && my >= 10 && my < 30;
        Draw.rrect(c, tpx, 10, tpw, 20, 10, Draw.alpha(0xFF14141F, (ht ? 0.85f : 0.55f) * a));
        Draw.hGrad(c, tpx + 10, 29, tpw - 20, 1f, Draw.alpha(Theme.accent(), (ht ? 1f : 0.4f) * a), Draw.alpha(Theme.accent2(), (ht ? 1f : 0.4f) * a));
        Draw.textMC(c, tp, tpx + tpw / 2f, 20, Draw.alpha(ht ? Theme.TEXT : Theme.MUTED, a), 8f, true);
        if (ht && click && ready) mc.setScreen(new PackCreator(this));

        // bottom bar: classic menu + scene switcher
        String classic = "Классическое меню";
        float cw = Draw.widthF(classic, 7.5f, false);
        boolean hc = mx >= 8 && mx < 8 + cw && my >= h - 20 && my < h - 6;
        Draw.textM(c, classic, 8, h - 13, Draw.alpha(hc ? Theme.TEXT : Theme.MUTED, a), 7.5f, false);
        if (hc && click && ready) {
            vanilla = true;
            mc.setScreen(new TitleScreen());
        }
        if (cfg != null) {
            String name = cfg.scene.index > 3 ? "Auto" : NAMES[cfg.scene.index];
            String label = "<   " + name + "   >";
            float lw2 = Draw.widthF(label, 8f, true);
            float lx = w - 10 - lw2;
            boolean hs = mx >= lx - 4 && mx < lx + lw2 + 4 && my >= h - 22 && my < h - 4;
            Draw.rrect(c, lx - 8, h - 22, lw2 + 16, 18, 9, Draw.alpha(0xFF14141F, (hs ? 0.8f : 0.55f) * a));
            Draw.textM(c, label, lx, h - 13, Draw.alpha(hs ? Theme.TEXT : Theme.MUTED, a), 8f, true);
            if (hs && click && ready) {
                cfg.scene.cycle(mx < lx + lw2 / 2f ? -1 : 1);
                Config.save();
            }
        }
    }
}
