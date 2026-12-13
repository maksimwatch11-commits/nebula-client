package dev.nebula.util;

/** Frame-rate independent exponential smoothing. Updates itself every time get() is called. */
public final class Anim {
    private float value;
    private float target;
    private final float speed;
    private long last = System.nanoTime();

    public Anim(float start, float speed) {
        this.value = start;
        this.target = start;
        this.speed = speed;
    }

    public void set(float t) {
        this.target = t;
    }

    public void snap(float v) {
        this.value = v;
        this.target = v;
    }

    public float target() {
        return target;
    }

    public float get() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        value += (target - value) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(target - value) < 0.0005f) value = target;
        return value;
    }
}
