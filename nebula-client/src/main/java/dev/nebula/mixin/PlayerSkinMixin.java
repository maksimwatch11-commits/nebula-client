package dev.nebula.mixin;

import dev.nebula.modules.Cosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swaps the local player's cape texture for the selected Nebula cape. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void nebula$cape(CallbackInfoReturnable<SkinTextures> cir) {
        try {
            AbstractClientPlayerEntity self = (AbstractClientPlayerEntity) (Object) this;
            if (self != MinecraftClient.getInstance().player) return;
            SkinTextures o = Cosmetics.Cape.apply(cir.getReturnValue());
            if (o != null) cir.setReturnValue(o);
        } catch (Throwable ignored) {
        }
    }
}
