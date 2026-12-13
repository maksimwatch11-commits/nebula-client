package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.ui.Notifications;
import dev.nebula.util.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category {
        VISUAL("Visual"), HUD("HUD"), PVP("PvP"), COSMETICS("Cosmetics"), MOVEMENT("Movement"), MISC("Misc"), CLIENT("Client");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public final String name, desc;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    public boolean alwaysOn;
    /** Full-screen effect drawn below the hotbar instead of on top of the HUD. */
    public boolean effect;
    public int key = -1;
    public boolean defEnabled;
    public int defKey = -1;
    public String keyLabel = "Keybind";
    public boolean keyDown;

    // GUI animation state
    public final Anim toggle = new Anim(0, 14f);
    public final Anim hover = new Anim(0, 16f);
    public final Anim expand = new Anim(0, 12f);
    public boolean expanded;

    protected final MinecraftClient mc = MinecraftClient.getInstance();

    protected Module(String name, String desc, Category category) {
        this.name = name;
        this.desc = desc;
        this.category = category;
    }

    protected <T extends Setting> T add(T s) {
        settings.add(s);
        return s;
    }

    /** Enabled by default (no notification, no onEnable call). */
    protected void defaultOn() {
        enabled = true;
        toggle.snap(1);
    }

    public void toggle() {
        setEnabled(!enabled, true);
    }

    public void setEnabled(boolean e, boolean notify) {
        if (alwaysOn) e = true;
        toggle.set(e ? 1 : 0);
        if (e == enabled) return;
        enabled = e;
        if (e) onEnable();
        else onDisable();
        if (notify && dev.nebula.modules.Interface.I.toasts.value) Notifications.push(name, e);
    }

    // hooks
    public void onEnable() {}

    public void onDisable() {}

    /** Called every client tick while enabled and in a world. */
    public void onTick() {}

    /** Called every rendered frame while enabled. */
    public void onFrame() {}

    /** Called on bind key press. */
    public void onKey() {
        toggle();
    }

    /** Full-screen overlay drawing (called while enabled or fading out). */
    public void onOverlay(DrawContext c, int sw, int sh) {}
}
