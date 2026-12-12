package dev.nebula.modules;

import dev.nebula.util.Anim;
import dev.nebula.util.Draw;
import dev.nebula.util.Ease;
import dev.nebula.util.Theme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import java.util.Locale;

/** Glass hotbar and slim animated status bars that replace the vanilla ones. */
public final class ModernHud {
    private ModernHud() {}

    public static class Hotbar extends Module {
        final Anim sel = new Anim(0);
        net.minecraft.item.Item lastItem; int lastSlot = -1; float showT;
        public Hotbar() { super("Custom Hotbar", "Smooth glass hotbar with animated selection", Category.VISUAL); }

        public boolean active() {
            return enabled && mc.player != null && !mc.player.isSpectator() && !mc.options.hudHidden;
        }

        public void render(DrawContext c) {
            int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
            Anim.frame();
            int x = sw / 2 - 111, y = sh - 28;
            Draw.panel(c, x - 5, y - 3, 232, 27, 1f);
            int slot = mc.player.getInventory().getSelectedSlot();
            sel.set(slot * 25).update(20);
            int sx = x + Math.round(sel.v);
            Draw.glow(c, sx, y, 22, 22, 5, Theme.accent(), 5, 0.35f);
            Draw.rrect(c, sx, y, 22, 22, 5, Draw.alpha(Theme.accent(), 0.28f));
            Draw.rrect(c, sx + 2, y + 20, 18, 2, 1, Theme.accent());
            for (int i = 0; i < 9; i++) {
                ItemStack st = mc.player.getInventory().getStack(i);
                if (st.isEmpty()) continue;
                c.drawItem(st, x + i * 25 + 3, y + 3);
                c.drawStackOverlay(mc.textRenderer, st, x + i * 25 + 3, y + 3);
            }
            ItemStack off = mc.player.getOffHandStack();
            if (!off.isEmpty()) {
                Draw.panel(c, x - 33, y - 3, 24, 27, 1f);
                c.drawItem(off, x - 31, y + 3);
                c.drawStackOverlay(mc.textRenderer, off, x - 31, y + 3);
            }
            ItemStack hand = mc.player.getMainHandStack();
            if (slot != lastSlot || hand.getItem() != lastItem) { lastSlot = slot; lastItem = hand.getItem(); showT = 1.8f; }
            if (showT > 0f) {
                showT -= Anim.dt;
                if (!hand.isEmpty()) Draw.textCenter(c, hand.getName().getString(), sw / 2, y - 38, Draw.alpha(Theme.TEXT, Math.min(1f, showT * 1.5f)));
            }
            // experience line on top of the bar
            if (mc.player.experienceLevel > 0 || mc.player.experienceProgress > 0) {
                Draw.rrect(c, x, y - 7, 222, 3, 1.5f, Draw.alpha(0xFFFFFFFF, 0.12f));
                int fw = Math.round(222 * Ease.clamp(mc.player.experienceProgress));
                if (fw > 0) Draw.rrect(c, x, y - 7, Math.max(3, fw), 3, 1.5f, 0xFF7CFC6A);
                if (mc.player.experienceLevel > 0)
                    Draw.textCenter(c, String.valueOf(mc.player.experienceLevel), sw / 2, y - 18, 0xFF9BFF8A);
            }
        }
    }

    public static class Bars extends Module {
        final Anim hp = new Anim(-1), food = new Anim(-1), arm = new Anim(0);
        public Bars() { super("Modern Bars", "Slim animated health / food / armor bars", Category.VISUAL); }

        public boolean active() {
            return enabled && mc.player != null && mc.interactionManager != null
                && mc.interactionManager.hasStatusBars() && !mc.options.hudHidden;
        }

        private void bar(DrawContext c, int x, int y, int w, float f, int c1, int c2, String txt) {
            Draw.rrect(c, x - 1, y - 1, w + 2, 10, 5, Draw.alpha(0xFFFFFFFF, 0.10f));
            Draw.rrect(c, x, y, w, 8, 4, Draw.body(1f));
            int fw = Math.round(w * Ease.clamp(f));
            if (fw > 0) {
                Draw.rrect(c, x, y, Math.max(8, fw), 8, 4, c1);
                Draw.rrect(c, x, y, Math.max(8, fw), 4, 2, Draw.alpha(c2, 0.55f));
            }
            Draw.text(c, txt, x + 6, y, 0xFFFFFFFF);
        }

        public void render(DrawContext c) {
            int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
            Anim.frame();
            float mh = Math.max(1f, mc.player.getMaxHealth());
            float h = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            if (hp.v < 0) hp.snap(h);
            hp.set(h).update(14);
            float fl = mc.player.getHungerManager().getFoodLevel();
            if (food.v < 0) food.snap(fl);
            food.set(fl).update(14);
            arm.set(mc.player.getArmor()).update(14);
            int y = sh - 44;
            int left = sw / 2 - 111, right = sw / 2 + 3;
            bar(c, left, y, 108, hp.v / mh, 0xFFE5365A, 0xFFFFA0B4, String.format(Locale.ROOT, "%.0f", h));
            bar(c, right, y, 108, food.v / 20f, 0xFFF59E0B, 0xFFFFE08A, String.valueOf((int) fl));
            if (arm.v > 0.1f) {
                Draw.rrect(c, left, y - 6, 108, 3, 1.5f, Draw.alpha(0xFFFFFFFF, 0.12f));
                Draw.rrect(c, left, y - 6, Math.max(3, Math.round(108 * Ease.clamp(arm.v / 20f))), 3, 1.5f, 0xFF60A5FA);
            }
        }
    }
}
