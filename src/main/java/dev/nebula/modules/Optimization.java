package dev.nebula.modules;

import dev.nebula.settings.Setting.*;
import dev.nebula.util.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;

/**
 * Performance module.
 *  - vanilla option tuning with restore on disable / exit
 *  - adaptive governor (frame-time based, 4 levels with hysteresis)
 *  - per-frame entity budget + size-aware distance culling (mixin)
 *  - per-tick particle budget + distance / density culling (mixin)
 *  - the client's own UI quality is lowered automatically when FPS drops
 */
public class Optimization extends Module {
    final Mode preset = add(new Mode("Preset", 2, "Custom", "Quality", "Balanced", "Max FPS", "Potato"));
    final Num view = add(new Num("Render distance", 2, 32, 1, 12));
    final Num sim = add(new Num("Simulation distance", 5, 32, 1, 8));
    final Num entity = add(new Num("Entity distance %", 50, 200, 10, 100));
    final Mode particles = add(new Mode("Particles", 1, "All", "Decreased", "Minimal"));
    final Bool noClouds = add(new Bool("Disable clouds", true));
    final Bool noShadows = add(new Bool("Disable entity shadows", true));
    final Num blend = add(new Num("Biome blend", 0, 7, 1, 2));
    final Num mip = add(new Num("Mipmaps", 0, 4, 1, 2));
    final Bool fast = add(new Bool("Fast graphics", true));
    final Bool noVsync = add(new Bool("Disable VSync", false));
    final Num fpsLimit = add(new Num("FPS limit (260 = untouched)", 30, 260, 10, 260));
    final Bool dynamic = add(new Bool("Adaptive governor", true));
    final Num target = add(new Num("Target FPS", 30, 240, 10, 90));
    final Bool unfocused = add(new Bool("Limit FPS when unfocused", true));
    final Bool cull = add(new Bool("Entity culling", true));
    final Num itemDist = add(new Num("Item / XP distance", 8, 64, 4, 24));
    final Num decoDist = add(new Num("Decor distance", 16, 96, 8, 40));
    final Num mobDist = add(new Num("Mob distance", 24, 128, 8, 64));
    final Num mobBudget = add(new Num("Mob budget / frame", 20, 400, 10, 120));
    final Num itemBudget = add(new Num("Item budget / frame", 10, 300, 10, 60));
    final Num partDensity = add(new Num("Particle density %", 10, 100, 10, 70));
    final Num partDist = add(new Num("Particle distance", 8, 64, 4, 32));
    final Num partBudget = add(new Num("Particle budget / tick", 50, 2000, 50, 500));
    final Num cosBudget = add(new Num("Cosmetic particles / tick", 40, 400, 20, 160));

    private static class Saved {
        int view, sim, blend, mip, fps; double ent; ParticlesMode p; CloudRenderMode c; boolean sh, vs; GraphicsMode g;
    }
    private Saved saved;
    private int lastPreset = -1, ticks, cool;
    private boolean wasUnfocused;

    /** True while the client itself spawns cosmetic particles: they must not be thinned. */
    public static boolean bypass;
    /** 0 = full quality, 3 = most aggressive. */
    public int level;
    private double cullScale = 1, partScale = 1;
    private long cullFrame, cullNano;
    private int mobs, items, culledNow, culledLast, partUsed, droppedNow, droppedLast;

    public Optimization() {
        super("Optimization", "Adaptive FPS booster: governor, entity & particle budgets, smart distances", Category.PERFORMANCE);
        enabled = true;
    }

    public int cosBudget() { return Math.round(cosBudget.i() * (Modules.ui.q() == 0 ? 0.5f : 1f)); }

    public String status() {
        return "Lv" + level + "  -" + culledLast + " ent  -" + droppedLast + " ptc";
    }

    private void capture(GameOptions o) {
        if (saved != null) return;
        Saved s = new Saved();
        s.view = o.getViewDistance().getValue(); s.sim = o.getSimulationDistance().getValue();
        s.ent = o.getEntityDistanceScaling().getValue(); s.p = o.getParticles().getValue();
        s.c = o.getCloudRenderMode().getValue(); s.sh = o.getEntityShadows().getValue();
        s.blend = o.getBiomeBlendRadius().getValue(); s.mip = o.getMipmapLevels().getValue();
        s.g = o.getGraphicsMode().getValue(); s.fps = o.getMaxFps().getValue(); s.vs = o.getEnableVsync().getValue();
        saved = s;
    }

    private void applyPreset() {
        switch (preset.get()) {
            case "Quality" -> set(16, 10, 120, 0, false, false, 3, 3, false, 70, 100);
            case "Balanced" -> set(12, 8, 100, 1, true, true, 2, 2, true, 70, 70);
            case "Max FPS" -> set(8, 6, 75, 2, true, true, 0, 1, true, 50, 50);
            case "Potato" -> set(5, 5, 50, 2, true, true, 0, 0, true, 30, 30);
            default -> {}
        }
    }
    private void set(int v, int s, int e, int p, boolean c, boolean sh, int b, int m, boolean f, int mobB, int dens) {
        view.set(v); sim.set(s); entity.set(e); particles.index = p; noClouds.value = c; noShadows.value = sh;
        blend.set(b); mip.set(m); fast.value = f; mobBudget.set(mobB * 2); partDensity.set(dens);
    }

    @Override public void onTick(MinecraftClient m) {
        if (m.player == null) return;
        partUsed = 0;
        if (lastPreset != preset.index) { lastPreset = preset.index; applyPreset(); }
        if (++ticks % 20 != 0) return;
        droppedLast = droppedNow; droppedNow = 0;
        GameOptions o = m.options;
        capture(o);
        governor(m);

        int base = view.i();
        int eff = Math.max(4, base - level * 2);
        o.getViewDistance().setValue(eff);
        o.getSimulationDistance().setValue(Math.max(5, sim.i() - (level >= 2 ? 1 : 0)));
        o.getEntityDistanceScaling().setValue(Math.max(0.5, entity.value * (1.0 - 0.12 * level) / 100.0));
        o.getParticles().setValue(ParticlesMode.values()[Math.min(2, particles.index + (level >= 3 ? 1 : 0))]);
        if (noClouds.value) o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
        o.getEntityShadows().setValue(!noShadows.value && level < 2);
        o.getBiomeBlendRadius().setValue(blend.i());
        o.getMipmapLevels().setValue(mip.i());
        if (fast.value) o.getGraphicsMode().setValue(GraphicsMode.FAST);
        if (noVsync.value) o.getEnableVsync().setValue(false);
        boolean un = unfocused.value && !m.isWindowFocused();
        int lim = fpsLimit.i() >= 260 ? saved.fps : fpsLimit.i();
        if (un != wasUnfocused || (!un && o.getMaxFps().getValue() != lim)) {
            o.getMaxFps().setValue(un ? 15 : lim);
            wasUnfocused = un;
        }
    }

    /** Frame-time based governor: reacts within ~2 seconds, relaxes slowly (hysteresis). */
    private void governor(MinecraftClient m) {
        if (!dynamic.value) { level = 0; cullScale = 1; partScale = 1; Modules.ui.autoQ = 2; return; }
        if (m.isWindowFocused()) {
            float fps = Anim.fps();
            double goal = Math.min(target.value, fpsLimit.i() >= 260 ? 999 : fpsLimit.value * 0.95);
            cool++;
            if (fps < goal * 0.85 && cool >= 2 && level < 3) { level++; cool = 0; }
            else if (fps > goal * 1.3 && cool >= 6 && level > 0) { level--; cool = 0; }
        }
        cullScale = 1.0 - 0.1 * level;
        partScale = 1.0 - 0.15 * level;
        Modules.ui.autoQ = level >= 2 ? 0 : level == 1 ? 1 : 2;
    }

    /** Called from the render-dispatcher mixin with the camera position. */
    public boolean shouldCull(Entity e, double cx, double cy, double cz) {
        if (!enabled || !cull.value || mc.player == null) return false;
        long fr = Anim.frameNo, now = System.nanoTime();
        if (fr != cullFrame || now - cullNano > 250_000_000L) {
            cullFrame = fr; cullNano = now; culledLast = culledNow; culledNow = 0; mobs = 0; items = 0;
        }
        if (e == mc.player || e == mc.getCameraEntity() || e == mc.player.getVehicle() || e.hasPassengers()) return false;
        if (e instanceof PlayerEntity) return false;
        boolean item = e instanceof ItemEntity || e instanceof ExperienceOrbEntity;
        boolean deco = e instanceof ArmorStandEntity || e instanceof ItemFrameEntity;
        double lim;
        if (item) lim = itemDist.value;
        else if (deco) lim = decoDist.value;
        else if (e instanceof LivingEntity) lim = mobDist.value;
        else return false;
        double size = Math.max(e.getWidth(), e.getHeight());
        lim *= Math.max(1.0, size / 1.8) * cullScale;
        double d = e.squaredDistanceTo(cx, cy, cz);
        if (d > lim * lim) { culledNow++; return true; }
        if (d > 100) {
            if (item && ++items > itemBudget.i()) { culledNow++; return true; }
            if (!item && !deco && ++mobs > mobBudget.i()) { culledNow++; return true; }
        }
        return false;
    }

    /** Called from the particle mixin; true = discard this particle. */
    public boolean dropParticle(Particle p) {
        if (!enabled || bypass || mc.player == null) return false;
        if (++partUsed > partBudget.i()) { droppedNow++; return true; }
        Box b = p.getBoundingBox();
        double dx = (b.minX + b.maxX) * 0.5 - mc.player.getX();
        double dy = (b.minY + b.maxY) * 0.5 - mc.player.getY();
        double dz = (b.minZ + b.maxZ) * 0.5 - mc.player.getZ();
        double pd = partDist.value * cullScale;
        if (dx * dx + dy * dy + dz * dz > pd * pd) { droppedNow++; return true; }
        if (ThreadLocalRandom.current().nextInt(100) >= partDensity.i() * partScale) { droppedNow++; return true; }
        return false;
    }

    @Override public void onDisable() { restore(); Modules.ui.autoQ = 2; level = 0; }

    public void restore() {
        if (saved == null) return;
        GameOptions o = mc.options;
        o.getViewDistance().setValue(saved.view); o.getSimulationDistance().setValue(saved.sim);
        o.getEntityDistanceScaling().setValue(saved.ent); o.getParticles().setValue(saved.p);
        o.getCloudRenderMode().setValue(saved.c); o.getEntityShadows().setValue(saved.sh);
        o.getBiomeBlendRadius().setValue(saved.blend); o.getMipmapLevels().setValue(saved.mip);
        o.getGraphicsMode().setValue(saved.g); o.getMaxFps().setValue(saved.fps);
        o.getEnableVsync().setValue(saved.vs);
        saved = null; lastPreset = -1; wasUnfocused = false;
    }
}
