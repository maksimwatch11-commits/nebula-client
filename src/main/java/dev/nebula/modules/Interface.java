package dev.nebula.modules;

import dev.nebula.settings.Setting.*;
import dev.nebula.util.Theme;

public class Interface extends Module {
    public final Mode theme = add(new Mode("Theme", 0, Theme.NAMES));
    public final Num hue = add(new Num("Custom hue", 0, 360, 5, 270));
    public final Num hueShift = add(new Num("Custom shift", 10, 180, 5, 60));
    public final Bool animated = add(new Bool("Animated accent", true));
    public final Mode tint = add(new Mode("Panel tint", 0, Theme.TINTS));
    public final Num radius = add(new Num("Corner radius", 2, 10, 1, 6));
    public final Num opacity = add(new Num("Panel opacity", 30, 100, 1, 78));
    public final Bool shadows = add(new Bool("Soft shadows", true));
    public final Bool particles = add(new Bool("GUI background effects", true));
    public final Mode bg = add(new Mode("GUI background", 0, "Aurora", "Stars", "Snow", "None"));
    public final Mode quality = add(new Mode("UI quality", 0, "Auto", "High", "Medium", "Low"));
    public final Mode hudPos = add(new Mode("HUD position", 0, "Top Left", "Top Right", "Bottom Left", "Bottom Right"));
    public final Bool notify = add(new Bool("Toggle notifications", true));

    /** Set by the optimizer when quality is Auto: 0 low, 1 medium, 2 high. */
    public int autoQ = 2;

    public Interface() {
        super("Interface", "Theme, shapes and animations of the whole client", Category.SETTINGS);
        alwaysOn = true; enabled = true;
    }

    /** Effective UI quality: 0 low, 1 medium, 2 high. */
    public int q() {
        return switch (quality.index) { case 1 -> 2; case 2 -> 1; case 3 -> 0; default -> autoQ; };
    }
}
