package dev.nebula.util;

import dev.nebula.modules.Interface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

/**
 * Drawing toolkit that renders in real screen pixels (not blocky GUI pixels):
 * anti-aliased rounded shapes, soft shadows/glows, gradients and smooth TTF text.
 * All coordinates are in GUI units (floats), converted to device pixels internally.
 */
public final class Draw {
    private Draw() {}

    private static final Style REG = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nebula", "ui")));
    private static final Style BOLD = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nebula", "bold")));
    /** Font size declared in the font json. */
    public static final float S0 = 11f;
    /** Default UI text size in GUI units. */
    public static final float FS = 9f;
    private static final float LINE = 9f, BASE = 7f, CAP = 0.70f;

    private static TextRenderer tr() {
        return MinecraftClient.getInstance().textRenderer;
    }

    public static float realQ() {
        return (float) Math.max(1.0, MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    /** Device pixels per local unit (includes the ClickGUI virtual scale so everything stays pixel-aligned). */
    public static float q() {
        return realQ() * uiK;
    }

    private static int px(float v, float q) {
        return Math.round(v * q);
    }

    public static int radius() {
        return (int) Interface.I.radius.value;
    }

    // ------------------------------------------------------------------ colors
    public static int alpha(int argb, float a) {
        int al = Math.round((argb >>> 24) * Ease.clamp(a));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int lerp(int a, int b, float t) {
        t = Ease.clamp(t);
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    // ------------------------------------------------------------------ rectangles
    public static void fill(DrawContext c, float x, float y, float w, float h, int col) {
        if ((col >>> 24) == 0) return;
        float q = q();
        int X = px(x, q), Y = px(y, q), X2 = px(x + w, q), Y2 = px(y + h, q);
        if (X2 <= X || Y2 <= Y) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(1f / q, 1f / q);
        c.fill(X, Y, X2, Y2, col);
        m.popMatrix();
    }

    public static void vGrad(DrawContext c, float x, float y, float w, float h, int top, int bot) {
        float q = q();
        int X = px(x, q), Y = px(y, q), X2 = px(x + w, q), Y2 = px(y + h, q);
        if (X2 <= X || Y2 <= Y) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(1f / q, 1f / q);
        c.fillGradient(X, Y, X2, Y2, top, bot);
        m.popMatrix();
    }

    public static void hGrad(DrawContext c, float x, float y, float w, float h, int c1, int c2) {
        float q = q();
        int X = px(x, q), Y = px(y, q), W = px(x + w, q) - X, H = px(y + h, q) - Y;
        if (W <= 0 || H <= 0) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(1f / q, 1f / q);
        int step = Math.max(2, W / 56);
        for (int i = 0; i < W; i += step) {
            c.fill(X + i, Y, X + Math.min(W, i + step), Y + H, lerp(c1, c2, (i + step / 2f) / W));
        }
        m.popMatrix();
    }

    public static void rrect(DrawContext c, float x, float y, float w, float h, float r, int col) {
        rr(c, x, y, w, h, r, col, col, true);
    }

    public static void rrectV(DrawContext c, float x, float y, float w, float h, float r, int top, int bot) {
        rr(c, x, y, w, h, r, top, bot, true);
    }

    /** Cheaper variant without edge anti-aliasing (used for glows and big translucent shapes). */
    public static void rrectFast(DrawContext c, float x, float y, float w, float h, float r, int col) {
        rr(c, x, y, w, h, r, col, col, false);
    }

    public static void disc(DrawContext c, float cx, float cy, float r, int col) {
        rr(c, cx - r, cy - r, 2 * r, 2 * r, r, col, col, true);
    }

    public static void discFast(DrawContext c, float cx, float cy, float r, int col) {
        rr(c, cx - r, cy - r, 2 * r, 2 * r, r, col, col, false);
    }

    private static void rr(DrawContext c, float x, float y, float w, float h, float r, int top, int bot, boolean aa) {
        if (w <= 0 || h <= 0 || ((top >>> 24) == 0 && (bot >>> 24) == 0)) return;
        float q = q();
        int X = px(x, q), Y = px(y, q), W = px(x + w, q) - X, H = px(y + h, q) - Y;
        if (W <= 0 || H <= 0) return;
        int R = Math.min(px(r, q), Math.min(W, H) / 2);
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(1f / q, 1f / q);
        if (R < 2) {
            band(c, X, Y, X + W, Y + H, top, bot);
        } else {
            band(c, X, Y + R, X + W, Y + H - R, lerp(top, bot, (float) R / H), lerp(top, bot, (float) (H - R) / H));
            for (int i = 0; i < R; i++) {
                double dy = R - i - 0.5;
                double inset = R - Math.sqrt(R * (double) R - dy * dy);
                int full = (int) Math.ceil(inset);
                float cov = (float) (full - inset);
                row(c, X, Y + i, W, full, cov, lerp(top, bot, (i + 0.5f) / H), aa);
                row(c, X, Y + H - 1 - i, W, full, cov, lerp(top, bot, (H - i - 0.5f) / H), aa);
            }
        }
        m.popMatrix();
    }

    private static void band(DrawContext c, int x1, int y1, int x2, int y2, int a, int b) {
        if (y2 <= y1 || x2 <= x1) return;
        if (a == b) c.fill(x1, y1, x2, y2, a);
        else c.fillGradient(x1, y1, x2, y2, a, b);
    }

    private static void row(DrawContext c, int X, int y, int W, int full, float cov, int col, boolean aa) {
        if (!aa) {
            int s = cov >= 0.5f ? Math.max(0, full - 1) : full;
            if (s * 2 < W) c.fill(X + s, y, X + W - s, y + 1, col);
            return;
        }
        if (full * 2 < W) c.fill(X + full, y, X + W - full, y + 1, col);
        if (full > 0 && cov > 0.05f && (full - 1) * 2 < W) {
            int e = alpha(col, cov);
            c.fill(X + full - 1, y, X + full, y + 1, e);
            c.fill(X + W - full, y, X + W - full + 1, y + 1, e);
        }
    }

    // ------------------------------------------------------------------ glow & shadow
    public static void halo(DrawContext c, float x, float y, float w, float h, float r, float spread, int color, float k, float dy) {
        k *= (float) Interface.I.glow.value;
        if (k <= 0.01f || (color >>> 24) == 0) return;
        int ql = Math.max(Interface.I.quality.index, Perf.level);
        int n = ql == 0 ? Math.max(5, Math.min(9, Math.round(spread / 2f))) : ql == 1 ? 4 : 2;
        int col = alpha(color, k * 0.44f / n);
        for (int i = n; i >= 1; i--) {
            float e = spread * i / n;
            rr(c, x - e, y - e + dy, w + 2 * e, h + 2 * e, r + e, col, col, false);
        }
    }

    public static void shadow(DrawContext c, float x, float y, float w, float h, float r, float spread, float k) {
        halo(c, x, y, w, h, r, spread, 0xFF000000, k * 1.5f, spread * 0.3f);
    }

    // ------------------------------------------------------------------ clipping & items
    /** Virtual-UI transform used by the ClickGUI (absolute = offset + virtual * scale). */
    private static float uiX, uiY, uiK = 1f;

    public static void setUi(float x, float y, float k) {
        uiX = x;
        uiY = y;
        uiK = k;
    }

    public static void clip(DrawContext c, float x, float y, float w, float h) {
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.identity();
        c.enableScissor(Math.round(uiX + x * uiK), Math.round(uiY + y * uiK),
                Math.round(uiX + (x + w) * uiK), Math.round(uiY + (y + h) * uiK));
        m.popMatrix();
    }

    /** Anti-aliased-ish thin line between two points (GUI units). */
    public static void line(DrawContext c, float x1, float y1, float x2, float y2, float th, int col) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.hypot(dx, dy);
        if (len < 0.4f || (col >>> 24) == 0) return;
        float q = q();
        int T = Math.max(1, Math.round(th * q));
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(x1, y1);
        m.rotate((float) Math.atan2(dy, dx));
        m.scale(1f / q, 1f / q);
        c.fill(0, -(T / 2), Math.round(len * q), T - T / 2, col);
        m.popMatrix();
    }

    public static void unclip(DrawContext c) {
        c.disableScissor();
    }

    public static void item(DrawContext c, ItemStack st, float x, float y, float scale) {
        if (st == null || st.isEmpty()) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        c.drawItem(st, 0, 0);
        c.drawStackOverlay(tr(), st, 0, 0);
        m.popMatrix();
    }

    // ------------------------------------------------------------------ text
    private static Text t(String s, boolean bold) {
        return Text.literal(s).setStyle(bold ? BOLD : REG);
    }

    public static float widthF(String s, float size, boolean bold) {
        return tr().getWidth(t(s, bold)) * size / S0;
    }

    public static int width(String s, float size, boolean bold) {
        return (int) Math.ceil(widthF(s, size, bold));
    }

    public static int width(String s) {
        return width(s, FS, false);
    }

    /** y = top of a 9-unit line box. */
    public static void text(DrawContext c, String s, float x, float y, int col, float size, boolean bold) {
        if (s == null || s.isEmpty() || (col >>> 24) < 6) return;
        float q = q(), ts = size / S0;
        float oy = y + LINE / 2f + CAP * size / 2f - BASE * ts;
        Text tx = t(s, bold);
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(1f / q, 1f / q);
        float X = Math.round(x * q), Y = Math.round(oy * q), sc = ts * q;
        if (Interface.I.shadow.value) {
            int sa = Math.round(0.42f * (col >>> 24));
            if (sa >= 5) {
                m.pushMatrix();
                m.translate(X, Y + Math.max(1f, q * 0.55f));
                m.scale(sc, sc);
                c.drawText(tr(), tx, 0, 0, sa << 24, false);
                m.popMatrix();
            }
        }
        m.pushMatrix();
        m.translate(X, Y);
        m.scale(sc, sc);
        c.drawText(tr(), tx, 0, 0, col, false);
        m.popMatrix();
        m.popMatrix();
    }

    public static void text(DrawContext c, String s, float x, float y, int col) {
        text(c, s, x, y, col, FS, false);
    }

    /** Text vertically centered on cy. */
    public static void textM(DrawContext c, String s, float x, float cy, int col, float size, boolean bold) {
        text(c, s, x, cy - LINE / 2f, col, size, bold);
    }

    public static void textMR(DrawContext c, String s, float right, float cy, int col, float size, boolean bold) {
        text(c, s, right - widthF(s, size, bold), cy - LINE / 2f, col, size, bold);
    }

    public static void textMC(DrawContext c, String s, float cx, float cy, int col, float size, boolean bold) {
        text(c, s, cx - widthF(s, size, bold) / 2f, cy - LINE / 2f, col, size, bold);
    }

    public static void gradTextM(DrawContext c, String s, float x, float cy, int c1, int c2, float a, float size, boolean bold) {
        float cx = x;
        int n = s.length();
        for (int i = 0; i < n; i++) {
            String ch = String.valueOf(s.charAt(i));
            float k = n <= 1 ? 0f : i / (float) (n - 1);
            textM(c, ch, cx, cy, alpha(lerp(c1, c2, k), a), size, bold);
            cx += widthF(ch, size, bold);
        }
    }

    // ------------------------------------------------------------------ composites
    /** Glass HUD panel: soft shadow, vertical gradient body and an accent hairline on top. */
    public static void panel(DrawContext c, float x, float y, float w, float h, float a) {
        float r = Math.min(radius(), h / 2f);
        float op = (float) Interface.I.opacity.value * a;
        shadow(c, x, y, w, h, r, 5, 0.55f * a);
        rrectV(c, x, y, w, h, r, alpha(0xFF1D1D2B, op), alpha(0xFF0D0D15, op));
        hGrad(c, x + r, y, Math.max(1f, w - 2 * r), 0.8f, alpha(Theme.accent(), a), alpha(Theme.accent2(), a));
    }

    /** Soft coloured glow along all four screen edges. */
    public static void edgeGlow(DrawContext c, int w, int h, int thickness, int color, float a) {
        int solid = alpha(color, a), clear = alpha(color, 0f);
        c.fillGradient(0, 0, w, thickness, solid, clear);
        c.fillGradient(0, h - thickness, w, h, clear, solid);
        hGrad(c, 0, thickness, thickness, h - 2 * thickness, solid, clear);
        hGrad(c, w - thickness, thickness, thickness, h - 2 * thickness, clear, solid);
    }
}
