package dev.nebula.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Remembers who you attacked last and fires a "kill" stamp when that entity dies shortly after your hit. */
public final class Tracker {
    private Tracker() {}

    public static LivingEntity last;
    public static volatile long hitTime;
    /** Changes every time you kill something (compare with your own copy to detect a new kill). */
    public static volatile long killStamp;
    /** Last known feet position / size of the victim, valid after a kill. */
    public static double kx, ky, kz, kw, kh;

    public static void onAttack(Entity e) {
        if (e instanceof LivingEntity le) {
            last = le;
            hitTime = System.currentTimeMillis();
        }
    }

    public static void reset() {
        last = null;
    }

    public static void update(MinecraftClient mc) {
        LivingEntity t = last;
        if (t == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        if (t.isDead() || t.getHealth() <= 0f) {
            if (now - hitTime < 8000) {
                kx = t.getX();
                ky = t.getY();
                kz = t.getZ();
                kw = t.getWidth();
                kh = t.getHeight();
                killStamp = now;
            }
            last = null;
        } else if (t.isRemoved() || now - hitTime > 8000) {
            last = null;
        }
    }
}
