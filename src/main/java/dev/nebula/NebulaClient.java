package dev.nebula;

import dev.nebula.modules.Modules;
import dev.nebula.ui.Hud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class NebulaClient implements ClientModInitializer {
    public static final String VERSION = "v3.0";

    @Override
    public void onInitializeClient() {
        Modules.init();
        Config.load();

        ClientTickEvents.END_CLIENT_TICK.register(Modules::tick);

        HudElementRegistry.addLast(Identifier.of("nebula", "hud"), (ctx, tick) -> Hud.render(ctx));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (ctx, tick) -> {
            if (Modules.crosshair.enabled) Modules.crosshair.render(ctx);
            else original.render(ctx, tick);
        });

        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (ctx, tick) -> {
            if (Modules.hotbar.active()) Modules.hotbar.render(ctx); else original.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, original -> (ctx, tick) -> {
            if (!Modules.hotbar.active()) original.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, original -> (ctx, tick) -> {
            if (!Modules.hotbar.active()) original.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, original -> (ctx, tick) -> {
            if (Modules.bars.active()) Modules.bars.render(ctx); else original.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, original -> (ctx, tick) -> {
            if (!Modules.bars.active()) original.render(ctx, tick);
        });
        HudElementRegistry.replaceElement(VanillaHudElements.ARMOR_BAR, original -> (ctx, tick) -> {
            if (!Modules.bars.active()) original.render(ctx, tick);
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) Modules.onAttack(entity);
            return ActionResult.PASS;
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Modules.shutdown();
            Config.save();
        });
    }
}
