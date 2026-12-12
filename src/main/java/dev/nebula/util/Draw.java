package dev.nebula.util;

import dev.nebula.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import java.util.HashMap;

/** Anti-aliased rounded shapes, soft shadows, glow and text helpers (quality aware). */
public final class Draw {
    private Draw() {}
    private static final HashMap<String, int[]> WIDTHS = new HashMap<>();

    private static TextRenderer font() { return MinecraftClient.getInstance().textRenderer; }

    public static int argb(int a, int r, int g, int b) { return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255); }
    public static int alpha(int c, float f) {
        int a = Math.round((c >>> 24) * Ease.clamp(f));
        return (a << 24) | (c & 0xFFFFFF);
    }
    public static int mix(int a, int b, float t) {
        t = Ease.clamp(t);
        int ra = (int) Ease.lerp(a >>> 24, b >>> 24, t);
        int rr = (int) Ease.lerp((a >> 16) & 255, (b >> 16) & 255, t);
        int rg = (int) Ease.lerp((a >> 8) & 255, (b >> 8) & 255, t);
        int rb = (int) Ease.lerp(a & 255, b & 255, t);
        return argb(ra, rr, rg, rb);
    }

    /** Rounded rectangle with anti-aliased corners. */
    public static void rrect(DrawContext c, int x, int y, int w, int h, float r, int col) {
        if (w <= 0 || h <= 0 || (col >>> 24) == 0) return;
        r = Math.min(r, Math.min(w, h) / 2f);
        if (r < 0.75f) { c.fill(x, y, x + w, y + h, col); return; }
        int rows = Math.min((int) Math.ceil(r), h / 2);
        c.fill(x, y + rows, x + w, y + h - rows, col);
        for (int i = 0; i < rows; i++) {
            float dy = r - (i + 0.5f);
            float inset = r - (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            int full = (int) Math.ceil(inset);
            int part = (int) Math.floor(inset);
            int top = y + i, bot = y + h - 1 - i;
            c.fill(x + full, top, x + w - full, top + 1, col);
            c.fill(x + full, bot, x + w - full, bot + 1, col);
            if (full > part) {
                int pc = alpha(col, full - inset);
                c.fill(x + part, top, x + part + 1, top + 1, pc);
                c.fill(x + w - part - 1, top, x + w - part, top + 1, pc);
                c.fill(x + part, bot, x + part + 1, bot + 1, pc);
                c.fill(x + w - part - 1, bot, x + w - part, bot + 1, pc);
            }
        }
    }

    public static void circle(DrawContext c, float cx, float cy, float r, int col) {
        rrect(c, Math.round(cx - r), Math.round(cy - r), Math.round(2 * r), Math.round(2 * r), r, col);
    }

    /** Tiny dot: a plain square for very small sizes (much cheaper than a circle). */
    public static void dot(DrawContext c, float x, float y, float s, int col) {
        if (s <= 1.6f) { int ix = Math.round(x), iy = Math.round(y), is = Math.max(1, Math.round(s)); c.fill(ix, iy, ix + is, iy + is, col); }
        else circle(c, x, y, s / 2f, col);
    }

    /** Cheap un-antialiased disc for big soft glows (2px scanlines). */
    public static void disc(DrawContext c, float cx, float cy, float r, int col) {
        int ir = (int) r, icx = Math.round(cx), icy = Math.round(cy);
        for (int dy = -ir; dy < ir; dy += 2) {
            float yy = dy + 1f;
            int hw = (int) Math.sqrt(Math.max(0f, r * r - yy * yy));
            c.fill(icx - hw, icy + dy, icx + hw, icy + dy + 2, col);
        }
    }

    /** Soft radial blob made of a few stacked discs. */
    public static void blob(DrawContext c, float cx, float cy, float r, int col, float strength, int layers) {
        for (int k = 0; k < layers; k++) disc(c, cx, cy, r * (1f - (float) k / layers), alpha(col, strength));
    }

    public static void ring(DrawContext c, float cx, float cy, float r, float thick, int col) {
        float ro = r + thick / 2f, ri = Math.max(0f, r - thick / 2f);
        int icx = Math.round(cx), icy = Math.round(cy), R = (int) Math.ceil(ro);
        for (int dy = -R; dy <= R; dy++) {
            float yy = dy + 0.5f;
            float o2 = ro * ro - yy * yy;
            if (o2 <= 0) continue;
            int ho = (int) Math.sqrt(o2);
            float i2 = ri * ri - yy * yy;
            if (i2 <= 0) { c.fill(icx - ho, icy + dy, icx + ho, icy + dy + 1, col); continue; }
            int hi = (int) Math.sqrt(i2);
            c.fill(icx - ho, icy + dy, icx - hi, icy + dy + 1, col);
            c.fill(icx + hi, icy + dy, icx + ho, icy + dy + 1, col);
        }
    }

    public static void line(DrawContext c, float x1, float y1, float x2, float y2, int col) {
        int n = (int) Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (n < 1) n = 1;
        for (int i = 0; i <= n; i++) {
            int px = Math.round(x1 + (x2 - x1) * i / n), py = Math.round(y1 + (y2 - y1) * i / n);
            c.fill(px, py, px + 1, py + 1, col);
        }
    }

    public static void shadow(DrawContext c, int x, int y, int w, int h, float r, int col, int size) {
        int q = Modules.ui.q();
        if (q == 0) return;
        int n = q == 1 ? Math.min(size, 3) : size;
        for (int i = n; i >= 1; i--) {
            float f = 1f - (float) i / (n + 1);
            rrect(c, x - i, y - i + 1, w + 2 * i, h + 2 * i, r + i, alpha(col, f * f * 0.20f * size / n));
        }
    }

    public static void glow(DrawContext c, int x, int y, int w, int h, float r, int col, int size, float strength) {
        int q = Modules.ui.q();
        if (q == 0) return;
        int n = q == 1 ? Math.max(2, size / 2) : size;
        for (int i = n; i >= 1; i--) {
            float f = 1f - (float) i / (n + 1);
            rrect(c, x - i, y - i, w + 2 * i, h + 2 * i, r + i, alpha(col, f * f * strength * size / n));
        }
    }

    public static void hGrad(DrawContext c, int x, int y, int w, int h, int c1, int c2) {
        int step = Math.max(2, w / 48);
        for (int i = 0; i < w; i += step) {
            int sw = Math.min(step, w - i);
            c.fill(x + i, y, x + i + sw, y + h, mix(c1, c2, (float) i / Math.max(1, w)));
        }
    }

    public static int body(float a) {
        float op = (float) (Modules.ui.opacity.value / 100.0);
        int[] t = Theme.tint();
        return argb(Math.round(255 * op * Ease.clamp(a)), t[0], t[1], t[2]);
    }

    /** Glass panel: soft shadow, thin light border, translucent body. */
    public static void panel(DrawContext c, int x, int y, int w, int h, float a) {
        float r = Modules.ui.radius.f();
        if (Modules.ui.shadows.value) shadow(c, x, y, w, h, r, 0xFF000000, 5);
        rrect(c, x - 1, y - 1, w + 2, h + 2, r + 1, alpha(0xFFFFFFFF, 0.10f * a));
        rrect(c, x, y, w, h, r, body(a));
    }

    public static void pill(DrawContext c, int x, int y, int w, int h, float a) {
        panel(c, x, y, w, h, a);
        rrect(c, x + 4, y + 4, 2, h - 8, 1, alpha(Theme.accent(x * 0.02f), a));
    }

    public static void toggle(DrawContext c, int x, int y, int w, int h, float t) {
        rrect(c, x, y, w, h, h / 2f, mix(Theme.TRACK, Theme.accent(), t));
        float kx = x + h / 2f + (w - h) * t;
        circle(c, kx, y + h / 2f, h / 2f - 2, 0xFFFFFFFF);
    }

    // ---- text ----
    public static int width(String s) { return font().getWidth(s); }
    public static void text(DrawContext c, String s, int x, int y, int col) {
        if ((col >>> 24) < 8) return;
        c.drawText(font(), s, x, y, col, true);
    }
    public static void textRight(DrawContext c, String s, int right, int y, int col) { text(c, s, right - width(s), y, col); }
    public static void textCenter(DrawContext c, String s, int cx, int y, int col) { text(c, s, cx - width(s) / 2, y, col); }
    public static String fit(String s, int maxW) {
        if (width(s) <= maxW) return s;
        while (s.length() > 1 && width(s + "..") > maxW) s = s.substring(0, s.length() - 1);
        return s + "..";
    }
    public static void gradText(DrawContext c, String s, int x, int y, float a) {
        int[] w = WIDTHS.get(s);
        if (w == null) {
            w = new int[s.length()];
            for (int i = 0; i < w.length; i++) w[i] = width(String.valueOf(s.charAt(i)));
            WIDTHS.put(s, w);
        }
        int cx = x;
        for (int i = 0; i < s.length(); i++) {
            int col = Theme.animatedMix((float) i / Math.max(1, s.length()));
            text(c, String.valueOf(s.charAt(i)), cx, y, alpha(col, a));
            cx += w[i];
        }
    }
}
