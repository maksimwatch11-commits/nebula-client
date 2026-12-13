package dev.nebula.util;

import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;

/** Every particle-effect constructor that depends on the exact Minecraft version lives here (one place to fix). */
public final class Fx {
    private Fx() {}

    /** Colored dust particle. rgb = 0xRRGGBB, scale ~0.3..2. */
    public static ParticleEffect dust(int rgb, float scale) {
        return new DustParticleEffect(rgb & 0xFFFFFF, scale);
    }
}
