package dev.nebula.modules;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import dev.nebula.util.ClickTracker;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    private Modules() {}
    public static final List<Module> ALL = new ArrayList<>();
    public static Interface ui;
    public static Visuals.Crosshair crosshair;
    public static Visuals.EdgeGlow edge;
    public static Visuals.HealthGlow health;
    public static Visuals.Compass compass;
    public static Optimization opt;
    public static Visuals.Zoom zoom;
    public static Cosmetics.HitEffect hit;
    public static ModernHud.Hotbar hotbar;
    public static ModernHud.Bars bars;
    public static Visuals.Vignette vignette;
    public static Visuals.DamageFlash dmgFlash;
    public static Visuals.Cinematic cinematic;
    public static Visuals.HitMarker hitMarker;
    public static Visuals.Overlay overlay;
    private static boolean prevShift;

    private static <T extends Module> T reg(T m) { ALL.add(m); return m; }

    public static void init() {
        if (!ALL.isEmpty()) return;
        ui = reg(new Interface());
        zoom = reg(new Visuals.Zoom());
        reg(new Visuals.Fullbright());
        crosshair = reg(new Visuals.Crosshair());
        edge = reg(new Visuals.EdgeGlow());
        health = reg(new Visuals.HealthGlow());
        vignette = reg(new Visuals.Vignette());
        dmgFlash = reg(new Visuals.DamageFlash());
        hotbar = reg(new ModernHud.Hotbar());
        bars = reg(new ModernHud.Bars());
        compass = reg(new Visuals.Compass());
        hitMarker = reg(new Visuals.HitMarker());
        cinematic = reg(new Visuals.Cinematic());
        overlay = reg(new Visuals.Overlay());
        reg(new HudModules.Watermark()); reg(new HudModules.Fps()); reg(new HudModules.Ping());
        reg(new HudModules.Cps()); reg(new HudModules.Coords()); reg(new HudModules.Speed());
        reg(new HudModules.Clock()); reg(new HudModules.Session());
        reg(new HudModules.Keystrokes()); reg(new HudModules.Armor());
        reg(new HudModules.ModuleList()); reg(new HudModules.TargetHud()); reg(new HudModules.Effects());
        reg(new HudModules.FpsGraph()); reg(new HudModules.Memory()); reg(new HudModules.Combo());
        reg(new Cosmetics.Wings()); reg(new Cosmetics.Halo()); reg(new Cosmetics.Hat()); reg(new Cosmetics.Aura());
        reg(new Cosmetics.Orbit()); reg(new Cosmetics.Familiar()); reg(new Cosmetics.MagicCircle()); reg(new Cosmetics.Cloud());
        reg(new Cosmetics.Trail()); hit = reg(new Cosmetics.HitEffect());
        reg(new Utility.ToggleSprint()); reg(new Utility.AutoRespawn()); reg(new Utility.KeepFocus());
        opt = reg(new Optimization());
        for (Module m : ALL) m.anim.snap(m.enabled ? 1 : 0);
    }

    public static Module byName(String n) {
        for (Module m : ALL) if (m.name.equals(n)) return m;
        return null;
    }

    public static void tick(MinecraftClient mc) {
        ClickTracker.poll(mc);
        if (mc.getWindow() == null) return;
        Cosmetics.begin(opt != null && opt.enabled ? opt.cosBudget() : 160);
        Cosmetics.tickFx();
        long win = mc.getWindow().getHandle();
        boolean shift = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (shift && !prevShift && mc.currentScreen == null && mc.player != null)
            mc.setScreen(new dev.nebula.ui.ClickGui());
        prevShift = shift;
        for (Module m : ALL) {
            if (m.key > 0 && !m.hold && mc.currentScreen == null) {
                boolean d = GLFW.glfwGetKey(win, m.key) == GLFW.GLFW_PRESS;
                if (d && !m.prevDown) m.toggle();
                m.prevDown = d;
            }
            if (m.enabled) m.onTick(mc);
        }
    }

    /** Fired when the local player attacks an entity. */
    public static void onAttack(net.minecraft.entity.Entity e) {
        Cosmetics.onAttack(e);
        hitMarker.hit();
        HudModules.Combo.hit();
        HudModules.TargetHud.set(e);
    }

    public static void shutdown() {
        zoom.restore();
        opt.restore();
    }
}
