package dev.nebula.modules;

import dev.nebula.util.Draw;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;

public abstract class HudModule extends Module {
    protected String text = "";
    private long lastRefresh;

    protected HudModule(String n, String d) { super(n, d, Category.HUD); }

    public String label() { return name; }
    public abstract String value();
    /** Standalone modules are placed by themselves instead of the corner stack. */
    public boolean standalone() { return false; }
    /** Text is recomputed at 10 Hz instead of every frame (less garbage, same look). */
    public void refresh() {
        long n = System.currentTimeMillis();
        if (n - lastRefresh >= 100) { lastRefresh = n; text = value(); }
    }
    public int width() { return Draw.width(label()) + Draw.width(text) + 24; }
    public int height() { return 18; }
    public int[] place(int sw, int sh) { return new int[]{8, 8}; }

    public void draw(DrawContext c, int x, int y, float a) {
        Draw.pill(c, x, y, width(), height(), a);
        Draw.text(c, label(), x + 11, y + 5, Draw.alpha(Theme.accent(x * 0.02f), a));
        Draw.text(c, text, x + 11 + Draw.width(label()) + 6, y + 5, Draw.alpha(Theme.TEXT, a));
    }
}
