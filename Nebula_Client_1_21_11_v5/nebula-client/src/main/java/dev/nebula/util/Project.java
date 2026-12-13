package dev.nebula.util;

import net.minecraft.client.MinecraftClient;

/** World -> screen projection for first person (camera position is lightly smoothed to hide 20 Hz jitter). */
public final class Project {
    private Project() {}

    private static double cx, cy, cz, fx, fy, fz, rx, rz, ux, uy, uz, scale;
    private static boolean init, ok;
    private static long last;

    public static boolean update(MinecraftClient mc, int sw, int sh) {
        long now = System.nanoTime();
        if (init && now - last < 1_000_000L) return ok;
        ok = calc(mc, sw, sh, now);
        return ok;
    }

    private static boolean calc(MinecraftClient mc, int sw, int sh, long now) {
        if (mc.player == null || !mc.options.getPerspective().isFirstPerson()) return false;
        double dt = init ? Math.min(0.1, (now - last) / 1.0e9) : 1.0;
        last = now;
        double k = init ? 1.0 - Math.exp(-45.0 * dt) : 1.0;
        init = true;
        cx += (mc.player.getX() - cx) * k;
        cy += (mc.player.getEyeY() - cy) * k;
        cz += (mc.player.getZ() - cz) * k;
        double yaw = Math.toRadians(mc.player.getYaw()), pitch = Math.toRadians(mc.player.getPitch());
        fx = -Math.sin(yaw) * Math.cos(pitch);
        fy = -Math.sin(pitch);
        fz = Math.cos(yaw) * Math.cos(pitch);
        rx = -Math.cos(yaw);
        rz = -Math.sin(yaw);
        ux = -rz * fy;
        uy = rz * fx - rx * fz;
        uz = rx * fy;
        scale = (sh / 2.0) / Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
        return true;
    }

    /** Projects a world point; returns false when it is behind the camera. */
    public static boolean to(double x, double y, double z, int sw, int sh, float[] out) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double zf = dx * fx + dy * fy + dz * fz;
        if (zf < 0.05) return false;
        double xr = dx * rx + dz * rz;
        double yu = dx * ux + dy * uy + dz * uz;
        out[0] = (float) (sw / 2.0 + xr / zf * scale);
        out[1] = (float) (sh / 2.0 - yu / zf * scale);
        return true;
    }

    /** Screen pixels (GUI units) that one block covers at the given world point. */
    public static float pxPerBlock(double x, double y, double z) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double zf = dx * fx + dy * fy + dz * fz;
        return (float) (scale / Math.max(0.05, zf));
    }
}
