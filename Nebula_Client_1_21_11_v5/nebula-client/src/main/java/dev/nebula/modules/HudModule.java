package dev.nebula.modules;

import dev.nebula.settings.Setting;
import net.minecraft.client.gui.DrawContext;

/** A widget stacked into one of the four screen corners by {@link dev.nebula.ui.Hud}. */
public abstract class HudModule extends Module {
    public final Setting.Mode corner;

    protected HudModule(String name, String desc, int defaultCorner) {
        super(name, desc, Category.HUD);
        corner = add(new Setting.Mode("Position", defaultCorner, "Top Left", "Top Right", "Bottom Left", "Bottom Right"));
    }

    public abstract int w();

    public abstract int h();

    /** a = fade-in alpha 0..1 */
    public abstract void draw(DrawContext c, int x, int y, float a);
}
