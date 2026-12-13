package dev.nebula.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.nebula.util.Anim;

import java.util.Locale;

public abstract class Setting {
    public final String name;
    /** Drives switch / slider animation in the GUI. */
    public final Anim anim = new Anim(0, 18f);

    protected Setting(String name) {
        this.name = name;
    }

    public abstract JsonElement save();

    public abstract void load(JsonElement e);

    public void reset() {}

    public static final class Bool extends Setting {
        public boolean value;
        private final boolean def;

        public Bool(String name, boolean def) {
            super(name);
            this.def = def;
            value = def;
            anim.snap(def ? 1 : 0);
        }

        public void set(boolean v) {
            value = v;
            anim.set(v ? 1 : 0);
        }

        @Override
        public void reset() {
            set(def);
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement e) {
            value = e.getAsBoolean();
            anim.snap(value ? 1 : 0);
        }
    }

    public static final class Num extends Setting {
        public double value;
        public final double min, max, step;
        private final double def;

        public Num(String name, double def, double min, double max, double step) {
            super(name);
            this.min = min;
            this.max = max;
            this.step = step;
            this.def = def;
            this.value = def;
            anim.snap(norm());
        }

        public float norm() {
            return (float) ((value - min) / (max - min));
        }

        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            if (step > 0) v = min + Math.round((v - min) / step) * step;
            value = Math.max(min, Math.min(max, v));
            anim.set(norm());
        }

        @Override
        public void reset() {
            set(def);
        }

        public String text() {
            return step >= 1 ? String.valueOf((int) Math.round(value)) : String.format(Locale.ROOT, "%.2f", value);
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement e) {
            value = Math.max(min, Math.min(max, e.getAsDouble()));
            anim.snap(norm());
        }
    }

    public static final class Mode extends Setting {
        public int index;
        public final String[] modes;
        private final int def;

        public Mode(String name, int def, String... modes) {
            super(name);
            this.modes = modes;
            this.def = def;
            this.index = def;
        }

        public String get() {
            return modes[index];
        }

        public void cycle(int dir) {
            index = (index + dir + modes.length) % modes.length;
        }

        @Override
        public void reset() {
            index = def;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(index);
        }

        @Override
        public void load(JsonElement e) {
            index = Math.max(0, Math.min(modes.length - 1, e.getAsInt()));
        }
    }

    /** A button: runs an action when clicked in the GUI. */
    public static final class Action extends Setting {
        public final Runnable run;
        public final String label;

        public Action(String name, String label, Runnable run) {
            super(name);
            this.label = label;
            this.run = run;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(0);
        }

        @Override
        public void load(JsonElement e) {}
    }
}
