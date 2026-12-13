package dev.nebula.modules;

import dev.nebula.settings.Setting;

/** Settings holder for the animated main menu (see {@link dev.nebula.ui.MainMenu}). */
public final class MenuWallpaper extends Module {
    public final Setting.Mode scene = add(new Setting.Mode("Scene", 0, "Sunset Lake", "Sakura Dusk", "Aurora Night", "Synthwave", "Auto"));
    public final Setting.Num speed = add(new Setting.Num("Animation Speed", 1.0, 0.2, 2.5, 0.1));
    public final Setting.Bool particles = add(new Setting.Bool("Particles", true));
    public final Setting.Bool parallax = add(new Setting.Bool("Mouse Parallax", true));
    public final Setting.Bool clock = add(new Setting.Bool("Clock", true));

    public MenuWallpaper() {
        super("Menu Wallpaper", "Animated vibe wallpaper and a custom main menu", Category.CLIENT);
        defaultOn();
    }
}
