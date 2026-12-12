package dev.nebula.modules;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;

public final class Utility {
    private Utility() {}

    public static class ToggleSprint extends Module {
        public ToggleSprint() { super("Toggle Sprint", "Sprint automatically while moving forward", Category.UTILITY); }
        public void onTick(MinecraftClient m) {
            if (m.player == null || m.currentScreen != null) return;
            if (m.options.forwardKey.isPressed() && !m.player.isSneaking() && !m.player.isUsingItem()
                && m.player.getHungerManager().getFoodLevel() > 6) m.player.setSprinting(true);
        }
    }

    public static class AutoRespawn extends Module {
        public AutoRespawn() { super("Auto Respawn", "Respawn instantly after death", Category.UTILITY); }
        public void onTick(MinecraftClient m) {
            if (m.player != null && m.currentScreen instanceof DeathScreen) m.player.requestRespawn();
        }
    }

    public static class KeepFocus extends Module {
        boolean saved;
        public KeepFocus() { super("Keep Focus", "Do not pause when the window loses focus", Category.UTILITY); }
        public void onEnable() { saved = mc.options.pauseOnLostFocus; }
        public void onTick(MinecraftClient m) { m.options.pauseOnLostFocus = false; }
        public void onDisable() { mc.options.pauseOnLostFocus = saved; }
    }
}
