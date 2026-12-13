package dev.nebula.ui;

import dev.nebula.Config;
import dev.nebula.modules.Interface;
import dev.nebula.modules.Module;
import dev.nebula.modules.Module.Category;
import dev.nebula.modules.Modules;
import dev.nebula.settings.Setting;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.KeyNames;
import dev.nebula.util.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Random;

/**
 * Immediate-mode animated ClickGUI rendered in real pixels. Input is polled through GLFW.
 * LMB: toggle / edit. RMB: expand settings (or step a mode backwards).
 */
public final class ClickGui extends Screen {
    private static final int SIDE = 134, HEADER = 38, GAP = 8;
    private static final float VW = 760f, VH = 480f;

    private final Anim open = new Anim(0, 10f);
    private final Anim pill = new Anim(0, 16f);
    private final Anim scrollA = new Anim(0, 18f);
    private final Anim[] catHover = new Anim[Category.values().length];
    private final boolean[] keysPrev = new boolean[350];
    private final float[][] parts = new float[44][5];

    private Category cat;
    private float scrollTarget;
    private boolean prevL, prevR, prevKey = true;
    private Setting dragging;
    private Module binding;
    private long lastFrame = System.nanoTime();

    // per-frame state
    private float o;
    private int mx, my;
    private float fx;
    private float cx, cw, ly, lh;
    private boolean cl, cr, down;

    public ClickGui() {
        this(Category.VISUAL);
    }

    public ClickGui(Category start) {
        super(Text.literal("Nebula"));
        this.cat = start;
        open.set(1);
        for (int i = 0; i < catHover.length; i++) catHover[i] = new Anim(0, 16f);
        Random r = new Random();
        for (float[] p : parts) {
            p[0] = r.nextFloat();
            p[1] = r.nextFloat();
            p[2] = (r.nextFloat() - 0.5f) * 0.03f;
            p[3] = -(0.02f + r.nextFloat() * 0.05f);
            p[4] = r.nextFloat() * 6.28f;
        }
    }

    public boolean shouldPause() {
        return false;
    }

    public boolean shouldCloseOnEsc() {
        return binding == null;
    }

    public void removed() {
        Config.save();
    }

    public boolean mouseScrolled(double x, double y, double h, double v) {
        scrollTarget -= (float) v * 30f;
        return true;
    }

    // ------------------------------------------------------------------ helpers
    private int a(int color) {
        return Draw.alpha(color, o);
    }

    private int ax(int color, float k) {
        return Draw.alpha(color, o * k);
    }

    private boolean in(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Hover restricted to the scrolling list area. */
    private boolean hov(float x, float y, float w, float h) {
        return in(x, y, w, h) && my >= ly && my < ly + lh && mx >= cx - 6 && mx < cx + cw + 6;
    }

    private static boolean keyDown(long win, int k) {
        return GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
    }

    private int settingsHeight(Module m) {
        int h = 10 + 24;
        for (Setting s : m.settings) h += s instanceof Setting.Num ? 34 : 24;
        return h;
    }

    // ------------------------------------------------------------------ render
    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long win = mc.getWindow().getHandle();
        int sw = width, sh = height;
        float k = Math.max(0.4f, Math.min(1.6f, Math.min((sw - 24) / VW, (sh - 24) / VH)));
        float ox = (float) Math.floor((sw - VW * k) / 2f), oy = (float) Math.floor((sh - VH * k) / 2f);
        mx = Math.round((mouseX - ox) / k);
        my = Math.round((mouseY - oy) / k);
        fx = (float) ((mc.mouse.getX() / Draw.realQ() - ox) / k);
        down = GLFW.glfwGetMouseButton(win, 0) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(win, 1) == GLFW.GLFW_PRESS;
        cl = down && !prevL;
        cr = r && !prevR;
        prevL = down;
        prevR = r;
        if (!down) dragging = null;

        int gk = Interface.I.key;
        boolean gdown = gk >= 0 && keyDown(win, gk);
        if (gdown && !prevKey && binding == null) {
            close();
            return;
        }
        prevKey = gdown;
        if (binding != null) pollBinding(win);

        o = Math.min(1f, open.get());
        float W = VW, H = VH;
        float x = 0, y = (1f - o) * 18f;
        float R = 14;

        // background (screen space)
        c.fill(0, 0, sw, sh, a(Draw.alpha(0xFF03030A, (float) Interface.I.dim.value)));
        Draw.vGrad(c, 0, sh * 0.55f, sw, sh * 0.45f, ax(Theme.accent(), 0f), ax(Theme.accent(), 0.16f));
        drawParticles(c, sw, sh);

        Matrix3x2fStack ms = c.getMatrices();
        ms.pushMatrix();
        ms.translate(ox, oy);
        ms.scale(k, k);
        Draw.setUi(ox, oy, k);

        // window
        Draw.shadow(c, x, y, W, H, R, 28, o);
        Draw.halo(c, x, y, W, H, R, 12, Theme.accent(), 0.5f * o, 0);
        Draw.rrectV(c, x, y, W, H, R, a(0xFF181824), a(0xFF0B0B12));
        Draw.hGrad(c, x + R, y, W - 2 * R, 1f, a(Theme.accent()), a(Theme.accent2()));

        drawSidebar(c, x, y, H);

        // content area
        cx = x + SIDE + 14;
        cw = W - SIDE - 32;
        ly = y + 62;
        lh = H - 62 - 14;
        List<Module> mods = Modules.of(cat);
        int on = 0;
        for (Module m : mods) if (m.enabled && !m.alwaysOn) on++;
        Draw.textM(c, cat.label, cx + 2, y + 32, a(Theme.TEXT), 15f, true);
        Draw.textMR(c, on + " of " + mods.size() + " enabled", cx + cw, y + 33, a(Theme.MUTED), 8f, false);
        Draw.fill(c, cx, y + 51, cw, 1f, ax(Theme.TRACK, 0.9f));

        int total = 0;
        for (Module m : mods) total += HEADER + Math.round(m.expand.get() * settingsHeight(m)) + GAP;
        total -= GAP;
        float max = Math.max(0, total - lh);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scrollA.set(scrollTarget);
        float sc = scrollA.get();

        Draw.clip(c, cx - 8, ly, cw + 16, lh);
        float cy = ly - sc;
        for (Module m : mods) {
            float ex = m.expand.get();
            float ch = HEADER + Math.round(ex * settingsHeight(m));
            if (cy + ch > ly - 8 && cy < ly + lh + 8) drawCard(c, m, cy, ch, ex);
            cy += ch + GAP;
        }
        Draw.unclip(c);

        if (max > 0) {
            float bh = Math.max(24, lh * (lh / total));
            float by = ly + (sc / max) * (lh - bh);
            Draw.rrect(c, cx + cw + 8, by, 3, bh, 1.5f, ax(Theme.accent(), 0.75f));
        }
        ms.popMatrix();
        Draw.setUi(0, 0, 1f);
    }

    // ------------------------------------------------------------------ sidebar
    private void drawSidebar(DrawContext c, float x, float y, float H) {
        Draw.rrectV(c, x + 8, y + 8, SIDE - 8, H - 16, 11, a(0xFF1C1C2A), a(0xFF11111A));

        Draw.halo(c, x + 22, y + 22, 24, 24, 8, 5, Theme.accent(), 0.6f * o, 0);
        Draw.rrectV(c, x + 22, y + 22, 24, 24, 8, a(Theme.accent()), a(Theme.accent2()));
        Draw.textMC(c, "N", x + 34, y + 34, a(0xFFFFFFFF), 13f, true);
        Draw.gradTextM(c, "NEBULA", x + 54, y + 29, Theme.accent(), Theme.accent2(), o, 12f, true);
        Draw.textM(c, "CLIENT  1.21.11", x + 54, y + 42, a(Theme.DIM), 6.5f, false);

        Category[] cats = Category.values();
        float top = y + 66;
        for (int i = 0; i < cats.length; i++) if (cats[i] == cat) pill.set(i * 32);
        float py = top + pill.get();
        Draw.halo(c, x + 16, py, SIDE - 24, 28, 9, 6, Theme.accent(), 0.35f * o, 0);
        Draw.rrectV(c, x + 16, py, SIDE - 24, 28, 9, ax(Theme.accent(), 0.32f), ax(Theme.accent2(), 0.12f));
        Draw.rrect(c, x + 16, py + 7, 3, 14, 1.5f, a(Theme.accent()));

        for (int i = 0; i < cats.length; i++) {
            float iy = top + i * 32;
            boolean h = in(x + 16, iy, SIDE - 24, 28);
            catHover[i].set(h ? 1 : 0);
            float hv = catHover[i].get();
            boolean sel = cats[i] == cat;
            int col = sel ? Theme.TEXT : Draw.lerp(Theme.MUTED, Theme.TEXT, hv);
            icon(c, cats[i], x + 30, iy + 8, a(sel ? Theme.accent() : Draw.lerp(Theme.DIM, Theme.MUTED, hv)));
            Draw.textM(c, cats[i].label, x + 52 + hv * 2f, iy + 14, a(col), 9.5f, sel);
            Draw.textMR(c, String.valueOf(Modules.of(cats[i]).size()), x + SIDE - 20, iy + 14, a(Theme.DIM), 7.5f, false);
            if (h && cl && !sel) {
                cat = cats[i];
                scrollTarget = 0;
                dragging = null;
            }
        }

        // quick theme picker
        Draw.textM(c, "THEME", x + 24, y + H - 84, a(Theme.DIM), 6.5f, true);
        for (int i = 0; i < Theme.count(); i++) {
            float dx = x + 29 + (i % 6) * 16.5f, dy = y + H - 66 + (i / 6) * 17f;
            boolean h = in(dx - 8, dy - 8, 16, 16);
            boolean sel = Interface.I.accent.index == i;
            if (sel) Draw.disc(c, dx, dy, 7.4f, a(0xFFFFFFFF));
            if (sel) Draw.disc(c, dx, dy, 6.2f, a(0xFF14141E));
            Draw.disc(c, dx, dy, sel ? 4.6f : (h ? 5.2f : 4.6f), a(Theme.color(i)));
            if (h && cl) Interface.I.accent.index = i;
        }
        Draw.textM(c, "[" + KeyNames.of(Interface.I.key) + "] close  [" + KeyNames.of(cosmeticsKey()) + "] cosmetics", x + 24, y + H - 26, a(Theme.DIM), 6.5f, false);
        Draw.textM(c, "LMB toggle   RMB settings", x + 24, y + H - 16, a(Theme.DIM), 6.5f, false);
    }

    private int cosmeticsKey() {
        for (Module m : Modules.of(Category.COSMETICS)) if (m.alwaysOn) return m.key;
        return -1;
    }

    private void icon(DrawContext c, Category cat, float x, float y, int col) {
        switch (cat) {
            case VISUAL -> {
                Draw.rrect(c, x, y + 2, 12, 8, 4, col);
                Draw.disc(c, x + 6, y + 6, 2.2f, a(0xFF1C1C2A));
            }
            case HUD -> {
                Draw.rrect(c, x, y, 5, 5, 1.5f, col);
                Draw.rrect(c, x + 7, y, 5, 5, 1.5f, col);
                Draw.rrect(c, x, y + 7, 5, 5, 1.5f, col);
                Draw.rrect(c, x + 7, y + 7, 5, 5, 1.5f, col);
            }
            case COSMETICS -> {
                Draw.rrect(c, x + 5, y, 2, 12, 1, col);
                Draw.rrect(c, x, y + 5, 12, 2, 1, col);
                Draw.disc(c, x + 10, y + 2, 1.6f, col);
            }
            case PVP -> {
                Draw.disc(c, x + 6, y + 6, 6f, col);
                Draw.disc(c, x + 6, y + 6, 4f, a(0xFF1C1C2A));
                Draw.disc(c, x + 6, y + 6, 1.8f, col);
            }
            case MOVEMENT -> {
                Draw.rrect(c, x, y + 7, 3, 5, 1, col);
                Draw.rrect(c, x + 4.5f, y + 4, 3, 8, 1, col);
                Draw.rrect(c, x + 9, y, 3, 12, 1, col);
            }
            case MISC -> {
                Draw.disc(c, x + 1.6f, y + 6, 1.7f, col);
                Draw.disc(c, x + 6, y + 6, 1.7f, col);
                Draw.disc(c, x + 10.4f, y + 6, 1.7f, col);
            }
            default -> {
                Draw.rrect(c, x, y + 2.2f, 12, 1.6f, 0.8f, col);
                Draw.disc(c, x + 7.5f, y + 3, 2.4f, col);
                Draw.rrect(c, x, y + 8.2f, 12, 1.6f, 0.8f, col);
                Draw.disc(c, x + 3.5f, y + 9, 2.4f, col);
            }
        }
    }

    private void drawParticles(DrawContext c, int sw, int sh) {
        if (!Interface.I.particles.value) return;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        for (float[] p : parts) {
            p[0] += p[2] * dt;
            p[1] += p[3] * dt;
            p[4] += dt * 1.4f;
            if (p[1] < -0.02f) {
                p[1] = 1.02f;
                p[0] = (float) Math.random();
            }
            if (p[0] < 0f) p[0] += 1f;
            if (p[0] > 1f) p[0] -= 1f;
            float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(p[4]));
            float px = p[0] * sw, py = p[1] * sh;
            Draw.fill(c, px - 1.5f, py - 1.5f, 4f, 4f, ax(Theme.accent(), 0.10f * tw));
            Draw.fill(c, px, py, 1.4f, 1.4f, ax(0xFFFFFFFF, 0.55f * tw));
        }
    }

    // ------------------------------------------------------------------ cards
    private void drawCard(DrawContext c, Module m, float cy, float ch, float ex) {
        boolean hh = hov(cx, cy, cw, HEADER);
        m.hover.set(hh ? 1 : 0);
        float hv = m.hover.get(), t = m.toggle.get();
        float rc = 10;

        if (t > 0.02f) {
            Draw.halo(c, cx, cy, cw, ch, rc, 6, Theme.accent(), 0.30f * t * o, 0);
            Draw.rrectV(c, cx - 1, cy - 1, cw + 2, ch + 2, rc + 1, ax(Theme.accent(), 0.75f * t), ax(Theme.accent2(), 0.45f * t));
        }
        Draw.rrectV(c, cx, cy, cw, ch, rc,
                a(Draw.lerp(0xFF1F1F2E, 0xFF292940, hv)), a(Draw.lerp(0xFF171722, 0xFF1F1F2E, hv)));

        Draw.textM(c, m.name, cx + 16, cy + 13, a(Draw.lerp(Theme.MUTED, Theme.TEXT, Math.max(t, hv * 0.85f))), 10f, true);
        Draw.textM(c, m.desc, cx + 16, cy + 27, a(Theme.DIM), 7.5f, false);

        float right = cx + cw - 14;
        if (!m.alwaysOn) {
            drawSwitch(c, right - 34, cy + HEADER / 2f - 8, 34, 16, t, 1f);
            right -= 46;
        }
        float dx = right - 14;
        int dc = a(Draw.lerp(Theme.DIM, Theme.TEXT, Math.max(ex, hv * 0.7f)));
        for (int i = 0; i < 3; i++) Draw.disc(c, dx + 2 + i * 5, cy + HEADER / 2f, 1.3f, dc);
        if (m.key >= 0 && !m.alwaysOn) {
            Draw.textMR(c, "[" + KeyNames.of(m.key) + "]", dx - 8, cy + HEADER / 2f, a(Theme.DIM), 7.5f, false);
        }

        if (hh) {
            if (cl) {
                if (m.alwaysOn || hov(dx - 6, cy, 26, HEADER)) toggleExpand(m);
                else m.toggle();
            } else if (cr) toggleExpand(m);
        }

        if (ex > 0.01f) {
            Draw.clip(c, cx, cy + HEADER, cw, ch - HEADER);
            boolean live = ex > 0.85f;
            float sy = cy + HEADER + 2, ix = cx + 16, iw = cw - 32;
            for (Setting s : m.settings) sy += drawSetting(c, s, ix, sy, iw, ex, live);
            drawBind(c, m, ix, sy, iw, ex, live);
            Draw.unclip(c);
        }
    }

    private void toggleExpand(Module m) {
        m.expanded = !m.expanded;
        m.expand.set(m.expanded ? 1 : 0);
    }

    private void drawSwitch(DrawContext c, float x, float y, float w, float h, float t, float k) {
        if (t > 0.05f) Draw.halo(c, x, y, w, h, h / 2, 4, Theme.accent(), 0.5f * t * o * k, 0);
        Draw.rrect(c, x, y, w, h, h / 2, ax(Draw.lerp(Theme.TRACK, Theme.accent(), t), k));
        float kn = h - 5;
        Draw.rrect(c, x + 2.5f + t * (w - kn - 5), y + 2.5f, kn, kn, kn / 2, ax(0xFFFFFFFF, k));
    }

    private float drawSetting(DrawContext c, Setting s, float x, float y, float w, float k, boolean live) {
        if (s instanceof Setting.Bool b) {
            boolean h = live && hov(x - 6, y, w + 12, 24);
            Draw.textM(c, b.name, x, y + 12, ax(h ? Theme.TEXT : Theme.MUTED, k), 8.5f, false);
            drawSwitch(c, x + w - 28, y + 5, 28, 14, b.anim.get(), k);
            if (h && cl) b.set(!b.value);
            return 24;
        }
        if (s instanceof Setting.Num n) {
            boolean h = live && hov(x - 6, y + 14, w + 12, 20);
            Draw.textM(c, n.name, x, y + 9, ax(h || dragging == n ? Theme.TEXT : Theme.MUTED, k), 8.5f, false);
            Draw.textMR(c, n.text(), x + w, y + 9, ax(Theme.accent(), k), 8.5f, true);
            float ty = y + 21, tw = Math.max(0f, w * n.anim.get());
            Draw.rrect(c, x, ty, w, 5, 2.5f, ax(Theme.TRACK, k));
            if (tw > 0.5f) {
                Draw.halo(c, x, ty, Math.max(5, tw), 5, 2.5f, 3, Theme.accent(), 0.4f * o * k, 0);
                Draw.rrectV(c, x, ty, Math.max(5, tw), 5, 2.5f, ax(Theme.accent(), k), ax(Theme.accent2(), k));
            }
            Draw.halo(c, x + tw - 5.5f, ty - 3, 11, 11, 5.5f, 3, Theme.accent(), 0.5f * o * k, 0);
            Draw.disc(c, x + tw, ty + 2.5f, 5.2f, ax(0xFFFFFFFF, k));
            if (h && cl) dragging = n;
            if (dragging == n && down) n.set(n.min + (fx - x) / (double) w * (n.max - n.min));
            return 34;
        }
        if (s instanceof Setting.Mode md) {
            boolean h = live && hov(x - 6, y, w + 12, 24);
            Draw.textM(c, md.name, x, y + 12, ax(h ? Theme.TEXT : Theme.MUTED, k), 8.5f, false);
            chip(c, md.get(), x + w, y, k, false);
            if (h && cl) md.cycle(1);
            else if (h && cr) md.cycle(-1);
            return 24;
        }
        if (s instanceof Setting.Action ac) {
            boolean h = live && hov(x - 6, y, w + 12, 24);
            Draw.textM(c, ac.name, x, y + 12, ax(h ? Theme.TEXT : Theme.MUTED, k), 8.5f, false);
            chip(c, ac.label, x + w, y, k, h);
            if (h && cl) ac.run.run();
            return 24;
        }
        return 0;
    }

    private void drawBind(DrawContext c, Module m, float x, float y, float w, float k, boolean live) {
        boolean h = live && hov(x - 6, y, w + 12, 24);
        Draw.textM(c, m.keyLabel, x, y + 12, ax(h ? Theme.TEXT : Theme.MUTED, k), 8.5f, false);
        boolean listening = binding == m;
        chip(c, listening ? "press a key..." : KeyNames.of(m.key), x + w, y, k, listening);
        if (h && cl && !listening) startBinding(m);
        else if (h && cr && !listening) m.key = -1;
    }

    private void chip(DrawContext c, String text, float right, float y, float k, boolean hot) {
        float pw = Draw.widthF(text, 8f, true) + 18;
        Draw.rrectV(c, right - pw, y + 4, pw, 16, 8, ax(Theme.accent(), hot ? 0.45f : 0.22f * k), ax(Theme.accent2(), hot ? 0.3f : 0.12f * k));
        Draw.textMC(c, text, right - pw / 2f, y + 12, ax(Theme.TEXT, k), 8f, true);
    }

    // ------------------------------------------------------------------ key binding
    private void startBinding(Module m) {
        binding = m;
        long win = MinecraftClient.getInstance().getWindow().getHandle();
        for (int k = 32; k < keysPrev.length; k++) keysPrev[k] = keyDown(win, k);
    }

    private void pollBinding(long win) {
        for (int k = 32; k < keysPrev.length; k++) {
            boolean d = keyDown(win, k);
            if (d && !keysPrev[k]) {
                if (k == GLFW.GLFW_KEY_ESCAPE) binding = null;
                else {
                    binding.key = (k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE) ? -1 : k;
                    binding = null;
                }
                prevKey = true;
            }
            keysPrev[k] = d;
        }
    }
}
