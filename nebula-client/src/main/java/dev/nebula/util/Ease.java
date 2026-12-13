package dev.nebula.util;

public final class Ease {
    private Ease() {}

    public static float clamp(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    public static float outCubic(float t) {
        t = clamp(t);
        float p = 1f - t;
        return 1f - p * p * p;
    }

    public static float outBack(float t) {
        t = clamp(t);
        float c1 = 1.70158f, c3 = c1 + 1f;
        float p = t - 1f;
        return 1f + c3 * p * p * p + c1 * p * p;
    }

    public static float inOutCubic(float t) {
        t = clamp(t);
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }
}
