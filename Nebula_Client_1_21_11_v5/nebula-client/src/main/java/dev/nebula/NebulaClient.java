package dev.nebula;

import dev.nebula.modules.Module;
import dev.nebula.modules.Modules;
import dev.nebula.modules.Visuals;
import dev.nebula.ui.Hud;
import dev.nebula.ui.MainMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class NebulaClient implements ClientModInitializer {
    public static final long START = System.currentTimeMillis();

    @Override
    public void onInitializeClient() {
        Modules.init();
        Config.load();

        ClientTickEvents.END_CLIENT_TICK.register(NebulaClient::tick);

        // effects go under the hotbar, widgets on top of everything
        try {
            HudElementRegistry.attachElementBefore(Identifier.of("minecraft", "hotbar"), Identifier.of("nebula", "fx"),
                    (ctx, tickCounter) -> Hud.effects(ctx));
        } catch (Throwable t) {
            HudElementRegistry.addLast(Identifier.of("nebula", "fx"), (ctx, tickCounter) -> Hud.effects(ctx));
        }
        HudElementRegistry.addLast(Identifier.of("nebula", "hud"), (ctx, tickCounter) -> Hud.widgets(ctx));

        // replace vanilla elements while the matching module is enabled
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (ctx, tickCounter) -> {
            if (Modules.crosshair != null && Modules.crosshair.enabled) Modules.crosshair.draw(ctx);
            else original.render(ctx, tickCounter);
        });
        replace("hotbar", () -> Modules.hotbar.enabled, ctx -> Modules.hotbar.draw(ctx));
        replace("health_bar", () -> Modules.bars.enabled, ctx -> Modules.bars.draw(ctx));
        replace("food_bar", () -> Modules.bars.enabled, ctx -> {});
        replace("armor_bar", () -> Modules.bars.enabled, ctx -> {});

        // hit marker + combo + reach
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) Visuals.onAttack(player, entity);
            return ActionResult.PASS;
        });

        try {
            net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.MODIFY_CHAT.register(msg ->
                    Modules.emotes != null && Modules.emotes.chatOn() ? dev.nebula.modules.Pvp.Emotes.replace(msg) : msg);
        } catch (Throwable t) {
            System.err.println("[Nebula] chat emotes unavailable: " + t);
        }

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (Modules.optimization != null) Modules.optimization.restore();
            if (Modules.zoom != null) Modules.zoom.restore();
            Config.save();
        });
    }

    private static void replace(String id, Supplier<Boolean> active, Consumer<DrawContext> draw) {
        try {
            HudElementRegistry.replaceElement(Identifier.of("minecraft", id), original -> (ctx, tickCounter) -> {
                if (active.get()) draw.accept(ctx);
                else original.render(ctx, tickCounter);
            });
        } catch (Throwable t) {
            System.err.println("[Nebula] could not replace HUD element " + id + ": " + t);
        }
    }

    private static void tick(MinecraftClient mc) {
        long win = mc.getWindow().getHandle();
        boolean inWorld = mc.player != null && mc.world != null;
        if (inWorld) MainMenu.vanilla = false;
        if (!inWorld && Modules.menu != null && Modules.menu.enabled && !MainMenu.vanilla
                && mc.currentScreen != null && mc.currentScreen.getClass() == TitleScreen.class) {
            mc.setScreen(new MainMenu());
        }
        if (inWorld) dev.nebula.util.Tracker.update(mc);
        else dev.nebula.util.Tracker.reset();
        for (Module m : Modules.ALL) {
            if (inWorld && m.enabled) m.onTick();
            if (m.key >= 0) {
                boolean d = GLFW.glfwGetKey(win, m.key) == GLFW.GLFW_PRESS;
                if (d && !m.keyDown && inWorld && mc.currentScreen == null) m.onKey();
                m.keyDown = d;
            } else m.keyDown = false;
        }
    }
}
