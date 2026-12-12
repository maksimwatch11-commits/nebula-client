package dev.nebula.util;

/** Framerate-independent smoothing value + global frame statistics. */
public class Anim {
    public static float dt = 0.016f, avgDt = 0.016f;
    public static long frameNo;
    public static final float[] HIST = new float[120];
    private static int hp;
    private static long last = System.nanoTime();

    /** Call at the start of every render; safe to call several times per frame. */
    public static void frame() {
        long n = System.nanoTime();
        long d = n - last;
        if (d < 2_000_000L) return;
        last = n;
        dt = Math.min(0.1f, d / 1e9f);
        avgDt += (dt - avgDt) * 0.06f;
        HIST[hp] = dt;
        hp = (hp + 1) % HIST.length;
        frameNo++;
        Theme.setTime(n / 1e9);
    }

    public static float fps() { return 1f / Math.max(0.0005f, avgDt); }
    public static int histPos() { return hp; }

    public float v, t;
    public Anim(float s) { v = t = s; }
    public Anim set(float x) { t = x; return this; }
    public void snap(float x) { v = t = x; }
    public float update(float speed) {
        v += (t - v) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(t - v) < 0.001f) v = t;
        return v;
    }
    public float update() { return update(14f); }
}
