package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Perf;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Realistic mode: screen-space atmosphere. The real sun is projected from world time + camera angles and
 * drives volumetric rays, bloom, lens flare and a horizon haze that glows toward the sun. Color-grade
 * presets, vignette and rain drops on the lens finish the look. Not a real shader (no terrain occlusion
 * of rays, only an indoor skylight check), but cheap and adaptive to FPS.
 * v4 adds a 5-ray terrain occlusion test toward the sun, eye adaptation, underwater look, lens dispersion
 * and ambient particles (dust motes / fireflies).
 */
public final class Realistic extends Module {
    // sun rays
    private final Setting.Bool rays = add(new Setting.Bool("Sun Rays", true));
    private final Setting.Num power = add(new Setting.Num("Ray Intensity", 1.2, 0.2, 3.0, 0.1));
    private final Setting.Num length = add(new Setting.Num("Ray Length", 1.0, 0.4, 2.0, 0.1));
    private final Setting.Mode quality = add(new Setting.Mode("Ray Quality", 2, "Low", "Medium", "High", "Ultra"));
    // glow
    private final Setting.Bool bloom = add(new Setting.Bool("Bloom", true));
    private final Setting.Num bloomPow = add(new Setting.Num("Bloom Strength", 1.0, 0.2, 2.5, 0.1));
    private final Setting.Bool flare = add(new Setting.Bool("Lens Flare", true));
    private final Setting.Bool haze = add(new Setting.Bool("Horizon Haze", true));
    private final Setting.Num hazePow = add(new Setting.Num("Haze Strength", 1.0, 0.2, 2.5, 0.1));
    // grading
    private final Setting.Mode grade = add(new Setting.Mode("Color Grade", 1, "Off", "Natural", "Golden", "Cinematic", "Cold", "Vivid"));
    private final Setting.Num gradePow = add(new Setting.Num("Grade Strength", 1.0, 0.2, 2.0, 0.1));
    private final Setting.Num vignette = add(new Setting.Num("Vignette", 0.35, 0.0, 0.8, 0.05));
    private final Setting.Bool drops = add(new Setting.Bool("Rain Lens Drops", true));
    private final Setting.Bool adaptive = add(new Setting.Bool("Adaptive Quality", true));
    // v6: sky styles
    private final Setting.Mode skyStyle = add(new Setting.Mode("Sky Style", 0, "Off", "Purple Nebula", "Pink Sunset", "Golden Hour", "Aurora", "Storm Clouds"));
    private final Setting.Num skyPow = add(new Setting.Num("Sky Strength", 1.0, 0.3, 2.0, 0.1));
    // v4: scene awareness
    private final Setting.Bool occlusion = add(new Setting.Bool("Sun Occlusion", true));
    private final Setting.Bool eyes = add(new Setting.Bool("Eye Adaptation", true));
    private final Setting.Bool water = add(new Setting.Bool("Underwater Look", true));
    private final Setting.Num dispersion = add(new Setting.Num("Lens Dispersion", 0.35, 0.0, 1.0, 0.05));
    private final Setting.Bool life = add(new Setting.Bool("Ambient Life", true));
    private final Setting.Num lifeAmt = add(new Setting.Num("Ambient Amount", 1.0, 0.2, 3.0, 0.1));

    private final Anim outdoor = new Anim(1, 3f);
    private final Anim occl = new Anim(1, 3.5f);
    private final Anim adapt = new Anim(1, 0.7f);
    private float occlTarget = 1f;
    private boolean adaptInit;
    private int lifeTick;
    private final List<float[]> dropList = new ArrayList<>();
    private long last = System.nanoTime();

    private static final int[] FLARE = {0xFFFFE2A8, 0xFFA8D4FF, 0xFFFFB4C8, 0xFFB8FFD0, 0xFFFFD1A0};
    private static final float[] FLARE_T = {0.3f, 0.55f, 0.85f, 1.2f, 1.6f};
    private static final int[] RAYS = {8, 14, 22, 34};

    public Realistic() {
        super("Realistic", "Sun rays, bloom, haze, color grading and rain on the lens", Category.VISUAL);
        effect = true;
    }

    private static float hash(int i) {
        double s = Math.sin(i * 127.1 + 311.7) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    private static float clamp01(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    /** Ray-casts from the eye toward the sun (5 rays) so shafts fade behind mountains and trees; spawns ambient particles. */
    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) return;
        boolean over = mc.world.getRegistryKey() == World.OVERWORLD;
        long tod = mc.world.getTimeOfDay();
        double d = (tod % 24000L) / 24000.0 - 0.25;
        d -= Math.floor(d);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        double th = ((d * 2.0 + e) / 3.0) * Math.PI * 2.0;
        double sx = -Math.sin(th), sy = Math.cos(th);

        occlTarget = 1f;
        if (occlusion.value && over && sy > 0.02) {
            Vec3d eye = mc.player.getEyePos();
            double[][] ofs = {{0, 0}, {9, 0}, {-9, 0}, {0, 9}, {0, -9}};
            int clear = 0;
            for (double[] f : ofs) {
                Vec3d to = new Vec3d(eye.x + sx * 80 - sy * f[1], eye.y + sy * 80 + sx * f[1], eye.z + f[0]);
                HitResult hit = mc.world.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.VISUAL,
                        RaycastContext.FluidHandling.NONE, mc.player));
                if (hit.getType() == HitResult.Type.MISS) clear++;
            }
            occlTarget = clear / 5f;
        }
        if (mc.player.isSubmergedInWater()) occlTarget = Math.min(occlTarget, 0.2f);

        // ambient life: sun-lit dust motes by day, fireflies by night (outdoors, dry weather only)
        if (life.value && over && Perf.level < 2 && mc.currentScreen == null) {
            lifeTick++;
            int skyL = mc.world.getLightLevel(LightType.SKY, mc.player.getBlockPos().up());
            if (skyL >= 12 && mc.world.getRainGradient(1f) < 0.2f) {
                boolean daytime = sy > 0.1;
                int every = Math.max(1, Math.round((daytime ? 3f : 7f) / (float) lifeAmt.value));
                if (lifeTick % every == 0) {
                    double r = 3 + Math.random() * 10, a = Math.random() * Math.PI * 2;
                    double px = mc.player.getX() + Math.cos(a) * r, pz = mc.player.getZ() + Math.sin(a) * r;
                    double py = mc.player.getY() + 0.3 + Math.random() * 3.0;
                    double vx = (Math.random() - 0.5) * 0.012, vz = (Math.random() - 0.5) * 0.012;
                    if (daytime) mc.particleManager.addParticle(ParticleTypes.WHITE_ASH, px, py, pz, vx, -0.002, vz);
                    else mc.particleManager.addParticle(ParticleTypes.END_ROD, px, py, pz, vx * 0.6, 0.004, vz * 0.6);
                }
            }
        }
    }

    @Override
    public void onOverlay(DrawContext c, int sw, int sh) {
        if (mc.world == null || mc.player == null) return;
        float k = toggle.get();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;

        boolean over = mc.world.getRegistryKey() == World.OVERWORLD;
        float rain = over ? mc.world.getRainGradient(1f) : 0f;
        int sky = mc.world.getLightLevel(LightType.SKY, mc.player.getBlockPos().up());
        outdoor.set(over ? clamp01((sky - 8) / 7.0) : 0f);
        float out = outdoor.get();

        int fps = mc.getCurrentFps();
        int ql = quality.index;
        if (adaptive.value) {
            if (fps < 35) ql = 0;
            else if (fps < 55) ql = Math.min(ql, 1);
        }
        if (Perf.level >= 2) ql = 0;
        else if (Perf.level == 1) ql = Math.min(ql, 1);
        boolean cheap = ql == 0;

        // ---- sun direction from world time (vanilla sky angle formula)
        long tod = mc.world.getTimeOfDay();
        double d = (tod % 24000L) / 24000.0 - 0.25;
        d -= Math.floor(d);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        double th = ((d * 2.0 + e) / 3.0) * Math.PI * 2.0;
        double sx = -Math.sin(th), sy = Math.cos(th);
        float day = clamp01((sy + 0.12) / 0.4);
        float night = clamp01(-sy * 1.6);
        float warm = 1f - clamp01(sy / 0.55);

        // ---- camera basis
        double yaw = Math.toRadians(mc.player.getYaw()), pitch = Math.toRadians(mc.player.getPitch());
        if (mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) {
            yaw += Math.PI;
            pitch = -pitch;
        }
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double ux = -rz * fy, uy = rz * fx - rx * fz;
        double zf = sx * fx + sy * fy;
        double xr = sx * rx, yu = sx * ux + sy * uy;
        double tanHalf = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        double scale = (sh / 2.0) / tanHalf;
        float px = (float) (sw / 2.0 + xr / Math.max(0.05, zf) * scale);
        float py = (float) (sh / 2.0 - yu / Math.max(0.05, zf) * scale);
        int core = Draw.lerp(0xFFFFF3D0, 0xFFFFA24A, warm);
        float lookSun = (float) Math.pow(Math.max(0, zf), 3.0);
        occl.set(occlusion.value ? occlTarget : 1f);
        float oc = occl.get();

        // ---- color grading
        float gp = (float) gradePow.value * k;
        int g = grade.index;
        if (g > 0 && k > 0.01f) {
            float dv = day * out * gp;
            if (g == 1) {
                c.fill(0, 0, sw, sh, Draw.alpha(0xFFFF9A4D, 0.08f * warm * dv));
            } else if (g == 2) {
                c.fill(0, 0, sw, sh, Draw.alpha(0xFFFFA340, (0.07f + 0.10f * warm) * dv));
            } else if (g == 3) {
                Draw.vGrad(c, 0, 0, sw, sh, Draw.alpha(0xFF0E5A6A, 0.12f * dv), Draw.alpha(0xFFFF8A3D, 0.10f * dv));
            } else if (g == 4) {
                c.fill(0, 0, sw, sh, Draw.alpha(0xFF5AA8FF, 0.10f * dv));
            } else {
                Draw.vGrad(c, 0, 0, sw, sh, Draw.alpha(0xFFFF7AB8, 0.10f * dv), Draw.alpha(0xFFFFC46B, 0.09f * dv));
            }
            c.fill(0, 0, sw, sh, Draw.alpha(0xFF0A1C4A, 0.12f * night * out * gp));
            c.fill(0, 0, sw, sh, Draw.alpha(0xFF2B3138, 0.12f * rain * out * gp));
        }

        // ---- sky style (tint + drifting cloud wisps above the horizon)
        if (skyStyle.index > 0 && k > 0.01f && out > 0.05f) {
            float yh0 = (float) Math.max(0.0, Math.min(sh, sh / 2.0 - Math.tan(pitch) * scale));
            if (yh0 > 4f) {
                int[][] pal = {{0xFF7A4DFF, 0xFFD36BFF, 0xFFFFB0F0}, {0xFFFF6FA0, 0xFFFFB36B, 0xFFFFE0C0},
                        {0xFFFFA83D, 0xFFFFE08A, 0xFFFFF3C8}, {0xFF16C98A, 0xFF7A5CFF, 0xFFB8FFE0}, {0xFF2E3544, 0xFF6B7587, 0xFFB8C0CC}};
                int[] pc = pal[skyStyle.index - 1];
                float sp = (float) skyPow.value * k * out;
                float base = skyStyle.index == 5 ? 0.45f : 0.30f;
                Draw.vGrad(c, 0, 0, sw, yh0, Draw.alpha(pc[0], base * sp), Draw.alpha(pc[1], base * 0.55f * sp));
                double tms = System.currentTimeMillis() / 1000.0;
                int wn = ql == 0 ? 5 : 9;
                for (int i = 0; i < wn; i++) {
                    float h1 = hash(i + 300), h2 = hash(i + 400);
                    float wx = (float) (((h1 + tms * (0.004 + 0.006 * h2)) % 1.4) - 0.2) * sw;
                    float wy = yh0 * (0.08f + 0.72f * h2);
                    float ww = sw * (0.28f + 0.3f * h1), wh = Math.max(6f, yh0 * (0.07f + 0.08f * h2));
                    int wc = Draw.alpha(pc[2 - (i % 2)], 0.20f * sp);
                    for (int j = 0; j < 3; j++) {
                        float f = 1f - j * 0.28f;
                        Draw.hGrad(c, wx - ww * f / 2, wy + j * wh / 3, ww * f / 2, wh / 3, 0, wc);
                        Draw.hGrad(c, wx, wy + j * wh / 3, ww * f / 2, wh / 3, wc, 0);
                    }
                }
            }
        }

        // ---- horizon haze (band at the real horizon, glowing toward the sun)
        if (haze.value && k > 0.01f && out > 0.02f) {
            float hp = (float) hazePow.value * k * out * (1f - 0.5f * rain);
            double hy = sh / 2.0 - Math.tan(pitch) * scale;
            float yh = (float) Math.max(-sh, Math.min(sh * 2.0, hy));
            float band = sh * 0.22f;
            int base = Draw.lerp(Draw.lerp(0xFFCFE2FF, 0xFFFFD2A0, warm), 0xFF1A2650, night);
            float a0 = 0.20f * hp * (0.35f + 0.65f * day) + 0.08f * hp * night;
            Draw.vGrad(c, 0, yh - band, sw, band, Draw.alpha(base, 0f), Draw.alpha(base, a0));
            Draw.vGrad(c, 0, yh, sw, band * 0.7f, Draw.alpha(base, a0), Draw.alpha(base, 0f));
            if (zf > -0.2 && day > 0.02f) {
                float sa = 0.22f * hp * day * (0.4f + 0.6f * oc) * (0.45f + 0.55f * (float) Math.max(0, zf + 0.2));
                int wc = Draw.lerp(0xFFFFF0C8, 0xFFFF9248, warm);
                float spread = sw * 0.55f;
                for (int i = 0; i < 4; i++) {
                    float bh = band * (0.55f - i * 0.1f);
                    float al = sa * (0.45f + i * 0.2f) * 0.5f;
                    Draw.hGrad(c, px - spread, yh - bh, spread, bh * 1.6f, Draw.alpha(wc, 0f), Draw.alpha(wc, al));
                    Draw.hGrad(c, px, yh - bh, spread, bh * 1.6f, Draw.alpha(wc, al), Draw.alpha(wc, 0f));
                }
            }
        }

        // ---- sun glare / rays / bloom / flare
        float inten = (float) (day * out * (1f - 0.85f * rain) * Math.pow(Math.max(0, zf), 2.0)) * k * oc;
        if (zf > 0.05 && inten > 0.01f) {
            float tm = (System.currentTimeMillis() % 100000L) / 1000f;
            float pw = (float) power.value;

            if (bloom.value) {
                float bp = (float) bloomPow.value;
                c.fill(0, 0, sw, sh, Draw.alpha(core, 0.07f * inten * bp * lookSun));
                if (!cheap) Draw.discFast(c, px, py, sh * 0.30f, Draw.alpha(core, 0.05f * inten * bp));
                Draw.discFast(c, px, py, sh * 0.14f, Draw.alpha(core, 0.09f * inten * bp));
                Draw.discFast(c, px, py, sh * 0.05f, Draw.alpha(0xFFFFFFFF, 0.45f * inten * bp));
            }
            if (rays.value) {
                int n = RAYS[ql];
                float len0 = sh * (float) length.value;
                Matrix3x2fStack m = c.getMatrices();
                for (int i = 0; i < n; i++) {
                    float h1 = hash(i), h2 = hash(i + 101);
                    float ang = (float) (i * 2 * Math.PI / n + h1 * 0.5f + tm * 0.012f);
                    float len = len0 * (0.55f + 0.8f * h1), w = 8 + 28 * h2;
                    float al = 0.10f * inten * pw * (0.65f + 0.35f * (float) Math.sin(tm * 0.5 + i * 1.9));
                    m.pushMatrix();
                    m.translate(px, py);
                    m.rotate(ang);
                    c.fillGradient(Math.round(-w / 2), 0, Math.round(w / 2), Math.round(len), Draw.alpha(core, al), Draw.alpha(core, 0f));
                    if (!cheap) c.fillGradient(Math.round(-w / 5), 0, Math.round(w / 5), Math.round(len * 0.8f), Draw.alpha(0xFFFFFFFF, al * 1.4f), Draw.alpha(0xFFFFFFFF, 0f));
                    m.popMatrix();
                }
            }
            if (flare.value && inten > 0.15f) {
                float dx = sw / 2f - px, dy = sh / 2f - py;
                for (int i = 0; i < FLARE_T.length; i++) {
                    float t = FLARE_T[i], r = 5 + 13 * hash(i + 7);
                    Draw.discFast(c, px + dx * t, py + dy * t, r, Draw.alpha(FLARE[i], 0.07f * inten));
                }
            }
        }

        // ---- eye adaptation: dark veil when stepping from sun into shade, bright flash the other way
        if (eyes.value && k > 0.01f) {
            int blk = mc.world.getLightLevel(LightType.BLOCK, mc.player.getBlockPos().up());
            float br = Math.max(sky / 15f * (0.2f + 0.8f * day), blk / 15f);
            if (!adaptInit) {
                adapt.snap(br);
                adaptInit = true;
            }
            adapt.set(br);
            float diff = adapt.get() - br;
            if (diff > 0.02f) c.fill(0, 0, sw, sh, Draw.alpha(0xFF05060C, Math.min(0.5f, diff * 0.7f) * k));
            else if (diff < -0.02f) c.fill(0, 0, sw, sh, Draw.alpha(0xFFFFF4E0, Math.min(0.35f, -diff * 0.5f) * k));
        }

        // ---- underwater: blue grade + drifting light bands
        if (water.value && k > 0.01f && mc.player.isSubmergedInWater()) {
            c.fill(0, 0, sw, sh, Draw.alpha(0xFF1B7FB0, 0.16f * k));
            Draw.vGrad(c, 0, 0, sw, sh, Draw.alpha(0xFF63D0FF, 0.08f * k), Draw.alpha(0xFF04284A, 0.20f * k));
            if (!cheap) {
                float tw = (System.currentTimeMillis() % 100000L) / 1000f;
                for (int i = 0; i < 7; i++) {
                    float yy = (float) ((i / 7.0 + tw * 0.04) % 1.0) * sh;
                    float wob = (float) Math.sin(tw * 1.3 + i * 2.1) * 10f;
                    Draw.fill(c, wob, yy, sw, 2f + (i % 3), Draw.alpha(0xFFBFEFFF, 0.045f * k));
                }
            }
        }

        // ---- lens dispersion (colour fringes at the screen edges)
        float dp = (float) dispersion.value * k * (Perf.level >= 1 ? 0f : 1f);
        if (dp > 0.02f) {
            float fw = sw * 0.06f;
            Draw.hGrad(c, 0, 0, fw, sh, Draw.alpha(0xFFFF2A55, 0.10f * dp), 0);
            Draw.hGrad(c, sw - fw, 0, fw, sh, 0, Draw.alpha(0xFF2AD4FF, 0.10f * dp));
        }

        // ---- vignette
        float v = (float) vignette.value * k * (1f + 0.5f * rain);
        if (g == 3) v += 0.12f * k;
        if (v > 0.01f) {
            float t = sh * 0.38f;
            Draw.vGrad(c, 0, 0, sw, t, Draw.alpha(0xFF000000, v), 0);
            Draw.vGrad(c, 0, sh - t, sw, t, 0, Draw.alpha(0xFF000000, v));
            Draw.hGrad(c, 0, 0, t, sh, Draw.alpha(0xFF000000, v), 0);
            Draw.hGrad(c, sw - t, 0, t, sh, 0, Draw.alpha(0xFF000000, v));
        }

        // ---- rain drops on the lens
        if (drops.value && !cheap && rain > 0.15f && out > 0.5f && dropList.size() < 30 && Math.random() < 0.25 * rain) {
            dropList.add(new float[]{(float) Math.random() * sw, (float) Math.random() * sh,
                    3f + (float) Math.random() * 6f, 1f, 4f + (float) Math.random() * 14f});
        }
        for (Iterator<float[]> it = dropList.iterator(); it.hasNext(); ) {
            float[] p = it.next();
            p[3] -= dt * 0.22f;
            p[1] += p[4] * dt;
            if (p[3] <= 0) {
                it.remove();
                continue;
            }
            float al = Math.min(1f, p[3] * 2f) * k;
            Draw.discFast(c, p[0], p[1], p[2], Draw.alpha(0xFFCFE4FF, 0.10f * al));
            Draw.discFast(c, p[0] - p[2] * 0.3f, p[1] - p[2] * 0.3f, p[2] * 0.28f, Draw.alpha(0xFFFFFFFF, 0.35f * al));
        }
    }
}
