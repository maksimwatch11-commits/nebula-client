package dev.nebula.util;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayDeque;

public final class ClickTracker {
    private ClickTracker() {}
    private static final ArrayDeque<Long> L = new ArrayDeque<>(), R = new ArrayDeque<>();
    private static boolean pl, pr;

    public static void poll(MinecraftClient mc) {
        if (mc.getWindow() == null) return;
        long win = mc.getWindow().getHandle();
        long now = System.currentTimeMillis();
        boolean l = GLFW.glfwGetMouseButton(win, 0) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(win, 1) == GLFW.GLFW_PRESS;
        if (mc.currentScreen == null) {
            if (l && !pl) L.add(now);
            if (r && !pr) R.add(now);
        }
        pl = l; pr = r;
        while (!L.isEmpty() && now - L.peekFirst() > 1000) L.pollFirst();
        while (!R.isEmpty() && now - R.peekFirst() > 1000) R.pollFirst();
    }
    public static int left() { return L.size(); }
    public static int right() { return R.size(); }
}
