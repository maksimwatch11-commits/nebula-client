package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.ui.ClickGui;

/** Look & feel settings. Its key (default Right Shift) opens the ClickGUI. */
public final class Interface extends Module {
    public static final Interface I = new Interface();

    public final Setting.Mode accent = add(new Setting.Mode("Accent", 0, "Violet", "Ocean", "Rose", "Emerald", "Amber", "Rainbow", "Sunset", "Mint", "Ice", "Crimson", "Sakura", "Gold"));
    public final Setting.Mode quality = add(new Setting.Mode("GUI Quality", 0, "High", "Medium", "Low"));
    public final Setting.Num radius = add(new Setting.Num("Corner Radius", 7, 2, 12, 1));
    public final Setting.Num hudScale = add(new Setting.Num("HUD Scale", 1.0, 0.6, 1.6, 0.05));
    public final Setting.Num opacity = add(new Setting.Num("HUD Opacity", 0.82, 0.3, 1.0, 0.05));
    public final Setting.Num glow = add(new Setting.Num("Glow Strength", 1.0, 0.0, 2.0, 0.1));
    public final Setting.Num dim = add(new Setting.Num("Background Dim", 0.5, 0.0, 0.85, 0.05));
    public final Setting.Bool shadow = add(new Setting.Bool("Text Shadow", true));
    public final Setting.Bool particles = add(new Setting.Bool("GUI Particles", true));
    public final Setting.Bool toasts = add(new Setting.Bool("Toast Notifications", true));
    public final Setting.Action pack = add(new Setting.Action("Texture Pack Creator", "Open",
            () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new dev.nebula.ui.PackCreator(net.minecraft.client.MinecraftClient.getInstance().currentScreen))));
    public final Setting.Action reset = add(new Setting.Action("Reset everything", "Reset", Modules::resetAll));

    private Interface() {
        super("Interface", "Colors, shapes, scale and quality of the client", Category.CLIENT);
        alwaysOn = true;
        enabled = true;
        toggle.snap(1);
        key = 344; // Right Shift
        keyLabel = "GUI key";
    }

    @Override
    public void onKey() {
        mc.setScreen(new ClickGui());
    }
}
