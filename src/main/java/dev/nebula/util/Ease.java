package dev.nebula.util;

public final class Ease {
    private Ease() {}
    public static float clamp(float v) { return v < 0 ? 0 : Math.min(v, 1); }
    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    public static float outCubic(float t) { float p = 1 - clamp(t); return 1 - p * p * p; }
    public static float outBack(float t) {
        t = clamp(t);
        float c1 = 1.70158f, c3 = c1 + 1f, p = t - 1f;
        return 1f + c3 * p * p * p + c1 * p * p;
    }
}
