package dev.nebula.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.nebula.util.Anim;

public abstract class Setting {
    public final String name;
    public final Anim anim = new Anim(0);
    protected Setting(String n) { name = n; }
    public abstract JsonElement save();
    public abstract void load(JsonElement e);

    public static class Bool extends Setting {
        public boolean value;
        public Bool(String n, boolean v) { super(n); value = v; anim.snap(v ? 1 : 0); }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { value = e.getAsBoolean(); anim.snap(value ? 1 : 0); }
    }

    public static class Num extends Setting {
        public final double min, max, step;
        public double value;
        public Num(String n, double min, double max, double step, double v) {
            super(n); this.min = min; this.max = max; this.step = step; set(v);
        }
        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            if (step > 0) v = Math.round(v / step) * step;
            value = v;
        }
        public int i() { return (int) Math.round(value); }
        public float f() { return (float) value; }
        public float frac() { return (float) ((value - min) / (max - min)); }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { set(e.getAsDouble()); }
    }

    public static class Mode extends Setting {
        public final String[] modes;
        public int index;
        public Mode(String n, int def, String... modes) { super(n); this.modes = modes; this.index = def; }
        public String get() { return modes[index]; }
        public boolean is(String s) { return modes[index].equals(s); }
        public void cycle(int d) { index = ((index + d) % modes.length + modes.length) % modes.length; }
        public JsonElement save() { return new JsonPrimitive(get()); }
        public void load(JsonElement e) {
            String s = e.getAsString();
            for (int i = 0; i < modes.length; i++) if (modes[i].equals(s)) index = i;
        }
    }
}
