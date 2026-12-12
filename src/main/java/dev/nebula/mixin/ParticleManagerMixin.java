package dev.nebula.mixin;

import dev.nebula.modules.Modules;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drops far particles and thins the rest according to the density setting. */
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void nebula$thin(Particle particle, CallbackInfo ci) {
        if (Modules.opt != null && Modules.opt.dropParticle(particle)) ci.cancel();
    }
}
