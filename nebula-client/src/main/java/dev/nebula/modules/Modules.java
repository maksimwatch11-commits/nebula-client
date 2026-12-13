package dev.nebula.modules;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    private Modules() {}

    public static final List<Module> ALL = new ArrayList<>();
    public static final List<HudModule> HUD = new ArrayList<>();
    public static Visuals.Crosshair crosshair;
    public static Visuals.Zoom zoom;
    public static Cosmetics.Hotbar hotbar;
    public static Cosmetics.StatusBars bars;
    public static Utility.Optimization optimization;
    public static Pvp.Emotes emotes;
    public static MenuWallpaper menu;

    public static void init() {
        if (!ALL.isEmpty()) return;
        // Visual
        crosshair = new Visuals.Crosshair();
        zoom = new Visuals.Zoom();
        reg(new Realistic());
        reg(crosshair);
        reg(new Visuals.Compass());
        reg(new Visuals.HealthGlow());
        reg(new Visuals.EdgeGlow());
        reg(new Visuals.Fullbright());
        reg(zoom);
        // PvP
        reg(new TargetEsp());
        reg(new KillEffect());
        reg(new Pvp.BlockOverlay());
        reg(new Pvp.DamageNumbers());
        reg(new Pvp.CustomWorld());
        // HUD
        reg(new TopBar());
        reg(new Music());
        reg(new HudModules.Watermark());
        reg(new HudModules.ModuleList());
        reg(new HudModules.Fps());
        reg(new HudModules.FpsGraph());
        reg(new HudModules.Ping());
        reg(new HudModules.Cps());
        reg(new HudModules.Coords());
        reg(new HudModules.Speed());
        reg(new HudModules.Clock());
        reg(new HudModules.Session());
        reg(new HudModules.Memory());
        reg(new HudModules.Combo());
        reg(new HudModules.Reach());
        reg(new HudModules.Keystrokes());
        reg(new HudModules.Armor());
        reg(new HudModules.Potions());
        reg(new HudModules.InventoryView());
        reg(new Pvp.ItemCounter());
        reg(new Pvp.StateInfo());
        // Cosmetics
        hotbar = new Cosmetics.Hotbar();
        bars = new Cosmetics.StatusBars();
        reg(new Cosmetics.Aura());
        reg(hotbar);
        reg(bars);
        reg(new Cosmetics.Cape());
        reg(new Cosmetics.TargetHud());
        reg(new Cosmetics.Menu());
        emotes = new Pvp.Emotes();
        reg(emotes);
        // Movement / Misc
        reg(new Utility.ToggleSprint());
        reg(new Utility.AutoRespawn());
        optimization = new Utility.Optimization();
        reg(optimization);
        // Client
        menu = new MenuWallpaper();
        reg(menu);
        reg(Interface.I);
    }

    private static void reg(Module m) {
        ALL.add(m);
        m.defEnabled = m.enabled;
        m.defKey = m.key;
        if (m instanceof HudModule h) HUD.add(h);
    }

    public static void resetAll() {
        for (Module m : ALL) {
            m.setEnabled(m.defEnabled, false);
            m.toggle.snap(m.enabled ? 1 : 0);
            m.key = m.defKey;
            for (dev.nebula.settings.Setting s : m.settings) s.reset();
        }
        dev.nebula.Config.save();
    }

    public static List<Module> of(Module.Category c) {
        List<Module> l = new ArrayList<>();
        for (Module m : ALL) if (m.category == c) l.add(m);
        return l;
    }
}
