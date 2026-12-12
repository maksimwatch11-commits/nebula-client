package dev.nebula.ui;

import dev.nebula.Config;
import dev.nebula.NebulaClient;
import dev.nebula.modules.Module;
import dev.nebula.modules.Modules;
import dev.nebula.settings.Setting;
import dev.nebula.settings.Setting.*;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Ease;
import dev.nebula.util.KeyNames;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class ClickGui extends Screen {
    private static final int SIDE = 124, HEAD = 38;
    private static final int BOOL_H = 24, NUM_H = 32, MODE_H = 24, BIND_H = 24;
    private static Module.Category lastCat = Module.Category.VISUAL;
    private static final int P = 48;

    private Module.Category cat = lastCat;
    private final Anim open = new Anim(0), sel = new Anim(0);
    private float scrollT, scrollV, contentH, viewH;
    private boolean pl, pr, firstFrame = true;
    private final boolean[] pk = new boolean[400];
    private final StringBuilder query = new StringBuilder();
    private Module binding;
    private Setting dragging;
    // per-frame input
    private int mx, my, clipT, clipB, hitB;
    private boolean cL, cR, held;
    // background particles
    private final float[] px = new float[P], py = new float[P], ps = new float[P], pv = new float[P];
    private float shootX, shootY, shootLife;
    private final Random rnd = new Random();

    public ClickGui() {
        super(Text.literal("Nebula"));
        for (int i = 0; i < P; i++) {
            px[i] = rnd.nextFloat(); py[i] = rnd.nextFloat();
            ps[i] = 0.7f + rnd.nextFloat() * 1.6f; pv[i] = 0.01f + rnd.nextFloat() * 0.03f;
        }
    }

    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return binding == null; }
    @Override public void close() { lastCat = cat; Config.save(); super.close(); }

    @Override
    public boolean mouseScrolled(double x, double y, double hx, double vy) {
        scrollT = Math.max(0, Math.min(Math.max(0, contentH - viewH), scrollT - (float) vy * 34f));
        return true;
    }

    private boolean hit(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h && my >= clipT && my < clipB && my < hitB;
    }

    private void sampleKeys(long win) {
        for (int k = 32; k < pk.length; k++) pk[k] = GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
    }

    private void scanBinding(long win) {
        for (int k = 32; k < pk.length; k++) {
            boolean d = GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
            if (d && !pk[k]) {
                binding.key = (k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE) ? 0 : k;
                binding.prevDown = true;
                binding = null;
                Config.save();
                sampleKeys(win);
                return;
            }
            pk[k] = d;
        }
    }

    /** Typing anywhere in the menu fills the search box (keys are polled, no input events needed). */
    private void scanSearch(long win) {
        for (int k = 32; k <= 90; k++) {
            boolean d = GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS;
            if (d && !pk[k] && !firstFrame) {
                boolean ok = k == 32 ? query.length() > 0 : (k >= 48 && k <= 57) || (k >= 65 && k <= 90);
                if (ok && query.length() < 20) { query.append((char) Character.toLowerCase(k)); scrollT = scrollV = 0; }
            }
            pk[k] = d;
        }
        boolean bs = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_BACKSPACE) == GLFW.GLFW_PRESS;
        if (bs && !pk[GLFW.GLFW_KEY_BACKSPACE] && query.length() > 0) { query.deleteCharAt(query.length() - 1); scrollT = scrollV = 0; }
        pk[GLFW.GLFW_KEY_BACKSPACE] = bs;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        Anim.frame();
        long win = client.getWindow().getHandle();
        if (firstFrame) sampleKeys(win);
        boolean l = GLFW.glfwGetMouseButton(win, 0) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(win, 1) == GLFW.GLFW_PRESS;
        cL = l && !pl && !firstFrame; cR = r && !pr && !firstFrame; held = l; pl = l; pr = r;
        mx = mouseX; my = mouseY;
        if (!held && dragging != null) { dragging = null; Config.save(); }
        if (binding != null) scanBinding(win); else scanSearch(win);
        firstFrame = false;

        open.set(1).update(9);
        float a = Ease.clamp(open.v);
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        background(c, sw, sh, a);

        int W = Math.min(640, sw - 24), H = Math.min(392, sh - 24);
        int x0 = (sw - W) / 2, y0 = (sh - H) / 2 + Math.round((1 - Ease.outBack(a)) * 22);
        float rad = Modules.ui.radius.f() + 2;
        Draw.glow(c, x0, y0, W, H, rad, Theme.accent(), 10, 0.14f * a);
        Draw.panel(c, x0, y0, W, H, a);
        Draw.rrect(c, x0, y0, W, H, rad, Draw.alpha(0xFF0A0B16, 0.35f * a));
        travelingBorder(c, x0, y0, W, H, a);

        clipT = 0; clipB = sh; hitB = sh;
        drawSidebar(c, x0, y0, W, H, a);

        // header
        int cx = x0 + SIDE + 16, cw = x0 + W - 14 - cx;
        boolean searching = query.length() > 0;
        List<Module> list = new ArrayList<>();
        String q = query.toString().toLowerCase(Locale.ROOT);
        for (Module m : Modules.ALL) {
            if (searching ? (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q)) : m.cat == cat) list.add(m);
        }
        String title = searching ? "Search" : cat.label;
        Draw.text(c, title, cx, y0 + 14, Draw.alpha(Theme.TEXT, a));
        Draw.text(c, list.size() + (list.size() == 1 ? " module" : " modules"), cx + Draw.width(title) + 8, y0 + 14, Draw.alpha(Theme.DIM, a));
        searchBox(c, x0 + W - 16 - 130, y0 + 8, 130, a);
        Draw.hGrad(c, cx, y0 + 30, cw, 1, Draw.alpha(Theme.a1(), 0.55f * a), Draw.alpha(Theme.a2(), 0.0f));

        // content
        int top = y0 + 38, bottom = y0 + H - 10;
        viewH = bottom - top;
        clipT = top; clipB = bottom; hitB = bottom;
        scrollV += (scrollT - scrollV) * (1f - (float) Math.exp(-16 * Anim.dt));
        c.enableScissor(cx - 6, top, cx + cw + 6, bottom);
        int y = top - Math.round(scrollV);
        for (Module m : list) y += drawModule(c, m, cx, y, cw, a) + 8;
        if (list.isEmpty()) Draw.textCenter(c, "No modules found", cx + cw / 2, top + 30, Draw.alpha(Theme.DIM, a));
        c.disableScissor();
        contentH = y + Math.round(scrollV) - top;
        scrollT = Math.min(scrollT, Math.max(0, contentH - viewH));

        // scrollbar
        if (contentH > viewH + 1) {
            float f = viewH / contentH;
            int bh = Math.max(16, Math.round(viewH * f));
            int by = top + Math.round((viewH - bh) * (scrollV / Math.max(1f, contentH - viewH)));
            Draw.rrect(c, x0 + W - 8, by, 3, bh, 1.5f, Draw.alpha(Theme.accent(), 0.6f * a));
        }
    }

    /** A bright segment travelling along the top and bottom edge of the window. */
    private void travelingBorder(DrawContext c, int x0, int y0, int W, int H, float a) {
        if (Modules.ui.q() == 0) return;
        int seg = 150, span = W + seg;
        float p = (float) ((Theme.t() * 90) % span);
        int s1 = Math.round(p) - seg, e1 = s1 + seg;
        int lo = Math.max(s1, 8), hi = Math.min(e1, W - 8);
        if (hi > lo) Draw.hGrad(c, x0 + lo, y0 - 1, hi - lo, 1, Draw.alpha(Theme.a1(), 0f), Draw.alpha(Theme.a2(), 0.9f * a));
        int s2 = W - Math.round(p), e2 = s2 + seg;
        lo = Math.max(s2, 8); hi = Math.min(e2, W - 8);
        if (hi > lo) Draw.hGrad(c, x0 + lo, y0 + H, hi - lo, 1, Draw.alpha(Theme.a2(), 0f), Draw.alpha(Theme.a1(), 0.9f * a));
    }

    private void searchBox(DrawContext c, int x, int y, int w, float a) {
        boolean has = query.length() > 0;
        boolean hov = hit(x, y, w, 17);
        Draw.rrect(c, x, y, w, 17, Modules.ui.radius.f(), Draw.alpha(Draw.mix(0xFF1A1D30, Theme.accent(), has ? 0.12f : 0f), a));
        String t = has ? query.toString() : "Type to search...";
        boolean caret = ((System.currentTimeMillis() / 500) & 1) == 0;
        Draw.text(c, Draw.fit(t, w - 24) + (has && caret ? "_" : ""), x + 6, y + 5, Draw.alpha(has ? Theme.TEXT : Theme.DIM, a));
        if (has) Draw.textRight(c, "x", x + w - 6, y + 5, Draw.alpha(hov ? Theme.TEXT : Theme.MUTED, a));
        if (has && hov && cL) { query.setLength(0); scrollT = scrollV = 0; cL = false; }
    }

    private void background(DrawContext c, int sw, int sh, float a) {
        c.fillGradient(0, 0, sw, sh, Draw.alpha(0xFF04050C, 0.55f * a), Draw.alpha(0xFF0A0618, 0.82f * a));
        if (!Modules.ui.particles.value || Modules.ui.bg.is("None")) return;
        int q = Modules.ui.q();
        double t = Theme.t();
        int n = q == 2 ? P : q == 1 ? 28 : 12;
        // soft glow following the mouse
        if (q > 0) Draw.blob(c, mx, my, 70, Theme.accent(), 0.025f * a, 3);
        String style = Modules.ui.bg.get();
        if (style.equals("Aurora") && q > 0) {
            int blobs = q == 2 ? 3 : 2;
            for (int i = 0; i < blobs; i++) {
                float bx = (float) (sw * (0.2 + 0.3 * i) + Math.sin(t / 4.0 + i * 2.1) * sw * 0.12);
                float by = (float) (sh * 0.5 + Math.cos(t / 5.2 + i * 1.7) * sh * 0.22);
                Draw.blob(c, bx, by, 110, i == 1 ? Theme.a2() : Theme.a1(), 0.035f * a, 4);
            }
        }
        float dt = Anim.dt;
        for (int i = 0; i < n; i++) {
            switch (style) {
                case "Snow" -> {
                    py[i] += pv[i] * 6f * dt; px[i] += (float) Math.sin(t * 0.7 + i) * 0.02f * dt;
                    if (py[i] > 1.02f) { py[i] = -0.02f; px[i] = rnd.nextFloat(); }
                    Draw.dot(c, px[i] * sw, py[i] * sh, ps[i] * 1.3f, Draw.alpha(0xFFFFFFFF, 0.55f * a));
                }
                case "Stars" -> {
                    px[i] = (px[i] + pv[i] * 0.15f * dt) % 1f;
                    float tw = 0.4f + 0.6f * (float) Math.sin(t * 1.5 + i * 1.3);
                    Draw.dot(c, px[i] * sw, py[i] * sh, ps[i], Draw.alpha(0xFFFFFFFF, 0.5f * Math.max(0f, tw) * a));
                }
                default -> {
                    py[i] -= pv[i] * dt;
                    if (py[i] < -0.02f) py[i] = 1.02f;
                    float tw = 0.4f + 0.6f * (float) Math.sin(t / 0.7 + i * 1.3);
                    Draw.dot(c, px[i] * sw, py[i] * sh, ps[i], Draw.alpha(0xFFFFFFFF, 0.35f * tw * a));
                }
            }
        }
        if (style.equals("Stars") && q > 0) {
            if (shootLife <= 0f) {
                if (rnd.nextFloat() < 0.35f * dt) { shootLife = 1f; shootX = sw * (0.4f + rnd.nextFloat() * 0.6f); shootY = rnd.nextFloat() * sh * 0.4f; }
            } else {
                shootLife -= dt * 1.3f; shootX -= 520f * dt; shootY += 260f * dt;
                for (int k = 0; k < 14; k++) {
                    int sx = Math.round(shootX + k * 4.5f), sy = Math.round(shootY - k * 2.25f);
                    c.fill(sx, sy, sx + 2, sy + 1, Draw.alpha(0xFFFFFFFF, (1f - k / 14f) * Math.min(1f, shootLife * 2f) * 0.8f * a));
                }
            }
        }
    }

    private void drawSidebar(DrawContext c, int x0, int y0, int W, int H, float a) {
        Draw.gradText(c, "NEBULA", x0 + 16, y0 + 14, a);
        Draw.text(c, "Client " + NebulaClient.VERSION, x0 + 16, y0 + 26, Draw.alpha(Theme.DIM, a));
        c.fill(x0 + SIDE, y0 + 14, x0 + SIDE + 1, y0 + H - 14, Draw.alpha(0xFFFFFFFF, 0.07f * a));

        Module.Category[] cats = Module.Category.values();
        int start = y0 + 50, rh = 28, idx = cat.ordinal();
        sel.set(idx * rh).update(14);
        int sy = start + Math.round(sel.v);
        boolean searching = query.length() > 0;
        if (!searching) {
            Draw.glow(c, x0 + 8, sy, SIDE - 16, 24, Modules.ui.radius.f(), Theme.accent(), 4, 0.15f * a);
            Draw.rrect(c, x0 + 8, sy, SIDE - 16, 24, Modules.ui.radius.f(), Draw.alpha(Theme.accent(), 0.16f * a));
            Draw.rrect(c, x0 + 8, sy + 5, 2, 14, 1, Draw.alpha(Theme.accent(), a));
        }
        for (Module.Category k : cats) {
            int ry = start + k.ordinal() * rh;
            boolean hov = hit(x0 + 8, ry, SIDE - 16, 24);
            if (hov && cL) { cat = k; query.setLength(0); scrollT = 0; scrollV = 0; cL = false; }
            boolean on = k == cat && !searching;
            int col = on ? Theme.TEXT : (hov ? 0xFFC9CCE0 : Theme.MUTED);
            Draw.circle(c, x0 + 20, ry + 12, 2.5f, Draw.alpha(Draw.mix(Theme.DIM, Theme.accent(k.ordinal()), on ? 1 : 0.5f), a));
            Draw.text(c, k.label, x0 + 30, ry + 8, Draw.alpha(col, a));
            int n = 0, enabledN = 0;
            for (Module m : Modules.ALL) if (m.cat == k) { n++; if (m.enabled) enabledN++; }
            Draw.textRight(c, enabledN + "/" + n, x0 + SIDE - 14, ry + 8, Draw.alpha(Theme.DIM, a));
        }
        Draw.text(c, Math.round(Anim.fps()) + " FPS", x0 + 14, y0 + H - 46, Draw.alpha(Theme.accent(), a));
        Draw.text(c, "RMB  settings", x0 + 14, y0 + H - 34, Draw.alpha(Theme.DIM, a));
        Draw.text(c, "ESC  close", x0 + 14, y0 + H - 22, Draw.alpha(Theme.DIM, a));
    }

    private int settingsHeight(Module m) {
        int h = 8;
        for (Setting s : m.settings) h += s instanceof Num ? NUM_H : s instanceof Mode ? MODE_H : BOOL_H;
        if (!m.alwaysOn) h += BIND_H;
        return h;
    }

    private int drawModule(DrawContext c, Module m, int x, int y, int w, float a) {
        boolean canExpand = !m.settings.isEmpty() || !m.alwaysOn;
        m.expand.set(m.expandedUi ? 1 : 0).update(12);
        m.anim.set(m.enabled ? 1 : 0).update(14);
        int h = HEAD + Math.round(settingsHeight(m) * m.expand.v);
        float rad = Modules.ui.radius.f();

        // off-screen cards are skipped completely (cheap scrolling with many modules)
        if (y + h < clipT || y > clipB) return h;

        boolean hov = hit(x, y, w, HEAD);
        m.hover.set(hov ? 1 : 0).update(16);
        Draw.rrect(c, x, y, w, h, rad, Draw.alpha(Draw.mix(Theme.CARD, Theme.CARD_HOVER, m.hover.v), a));
        float t = m.anim.v;
        if (t > 0.01f) {
            Draw.rrect(c, x, y, w, h, rad, Draw.alpha(Theme.accent(y * 0.01f), 0.08f * t * a));
            Draw.rrect(c, x + 5, y + 10, 3, HEAD - 20, 1.5f, Draw.alpha(Theme.accent(y * 0.01f), t * a));
        }
        Draw.text(c, m.name, x + 17, y + 9, Draw.alpha(Draw.mix(0xFFC9CCE0, Theme.TEXT, t), a));
        Draw.text(c, Draw.fit(m.desc, w - 130), x + 17, y + 22, Draw.alpha(Theme.DIM, a));
        if (!m.alwaysOn) {
            Draw.toggle(c, x + w - 54, y + (HEAD - 14) / 2, 28, 14, t);
            if (m.key > 0) Draw.textRight(c, "[" + KeyNames.of(m.key) + "]", x + w - 62, y + (HEAD - 8) / 2, Draw.alpha(Theme.DIM, a));
        }
        if (canExpand) Draw.textCenter(c, m.expandedUi ? "-" : "+", x + w - 14, y + (HEAD - 8) / 2, Draw.alpha(Theme.MUTED, a));

        if (hov) {
            if (cL) {
                if (canExpand && (mx >= x + w - 24 || m.alwaysOn)) m.expandedUi = !m.expandedUi;
                else if (!m.alwaysOn) { m.toggle(); Config.save(); }
                cL = false;
            } else if (cR && canExpand) { m.expandedUi = !m.expandedUi; cR = false; }
        }

        if (m.expand.v > 0.02f) {
            int oldHit = hitB;
            hitB = Math.min(hitB, y + h);
            c.enableScissor(x, Math.max(y + HEAD, clipT), x + w, Math.min(y + h, clipB));
            float ba = a * Ease.clamp(m.expand.v * 1.4f);
            int ry = y + HEAD + 2;
            for (Setting s : m.settings) ry += row(c, s, x + 16, ry, w - 32, ba);
            if (!m.alwaysOn) bindRow(c, m, x + 16, ry, w - 32, ba);
            c.disableScissor();
            hitB = oldHit;
        }
        return h;
    }

    private int row(DrawContext c, Setting s, int x, int y, int w, float a) {
        if (s instanceof Bool b) {
            b.anim.set(b.value ? 1 : 0).update(16);
            Draw.text(c, b.name, x, y + 8, Draw.alpha(Theme.MUTED, a));
            Draw.toggle(c, x + w - 24, y + 6, 24, 12, b.anim.v);
            if (cL && hit(x, y, w, BOOL_H)) { b.value = !b.value; cL = false; Config.save(); }
            return BOOL_H;
        }
        if (s instanceof Num n) {
            n.anim.set(n.frac()).update(20);
            String val = n.step >= 1 ? String.valueOf(n.i()) : String.format(Locale.ROOT, "%.1f", n.value);
            Draw.text(c, n.name, x, y + 4, Draw.alpha(Theme.MUTED, a));
            Draw.textRight(c, val, x + w, y + 4, Draw.alpha(Theme.TEXT, a));
            int ty = y + 19;
            if (cL && hit(x - 4, y + 12, w + 8, 16)) { dragging = n; cL = false; }
            if (dragging == n && held) n.set(n.min + (n.max - n.min) * Ease.clamp((float) (mx - x) / w));
            int fw = Math.round(w * n.anim.v);
            Draw.rrect(c, x, ty, w, 4, 2, Draw.alpha(Theme.TRACK, a));
            Draw.rrect(c, x, ty, Math.max(4, fw), 4, 2, Draw.alpha(Theme.accent(x * 0.01f), a));
            Draw.glow(c, x + fw - 4, ty - 2, 8, 8, 4, Theme.accent(), 3, 0.3f * a);
            Draw.circle(c, x + fw, ty + 2, 4.5f, Draw.alpha(0xFFFFFFFF, a));
            return NUM_H;
        }
        Mode md = (Mode) s;
        Draw.text(c, md.name, x, y + 8, Draw.alpha(Theme.MUTED, a));
        chip(c, md.get(), x + w, y + 3, a, true, (dir) -> { md.cycle(dir); Config.save(); });
        return MODE_H;
    }

    private void bindRow(DrawContext c, Module m, int x, int y, int w, float a) {
        Draw.text(c, m.hold ? "Hold key" : "Keybind", x, y + 8, Draw.alpha(Theme.MUTED, a));
        String txt = binding == m ? "press a key..." : KeyNames.of(m.key);
        chip(c, txt, x + w, y + 3, a, binding == m, (dir) -> {
            if (dir > 0) { binding = m; sampleKeys(client.getWindow().getHandle()); }
            else { m.key = 0; Config.save(); }
        });
    }

    private interface Click { void on(int dir); }

    private void chip(DrawContext c, String text, int right, int y, float a, boolean active, Click click) {
        int w = Draw.width(text) + 16, x = right - w;
        boolean hov = hit(x, y, w, 18);
        Draw.rrect(c, x, y, w, 18, Modules.ui.radius.f(), Draw.alpha(Draw.mix(0xFF23263A, Theme.accent(), active ? 0.25f : (hov ? 0.12f : 0f)), a));
        Draw.textCenter(c, text, x + w / 2, y + 5, Draw.alpha(active || hov ? Theme.TEXT : Theme.MUTED, a));
        if (hov && cL) { click.on(1); cL = false; }
        else if (hov && cR) { click.on(-1); cR = false; }
    }
}
