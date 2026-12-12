package dev.nebula.modules;

import dev.nebula.settings.Setting;
import dev.nebula.ui.Notifications;
import dev.nebula.util.Anim;
import net.minecraft.client.MinecraftClient;
import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category {
        VISUAL("Visual"), HUD("HUD"), COSMETICS("Cosmetics"), UTILITY("Utility"),
        PERFORMANCE("Performance"), SETTINGS("Interface");
        public final String label;
        Category(String l) { label = l; }
    }

    public final String name, desc;
    public final Category cat;
    public boolean enabled, alwaysOn, hold, prevDown;
    public int key;
    public final List<Setting> settings = new ArrayList<>();
    // UI state
    public final Anim anim = new Anim(0), expand = new Anim(0), hover = new Anim(0), list = new Anim(0);
    public boolean expandedUi;
    protected final MinecraftClient mc = MinecraftClient.getInstance();

    protected Module(String name, String desc, Category cat) {
        this.name = name; this.desc = desc; this.cat = cat;
    }

    protected <T extends Setting> T add(T s) { settings.add(s); return s; }

    public void setEnabled(boolean e, boolean notify) {
        if (alwaysOn) e = true;
        if (e == enabled) { anim.snap(e ? 1 : 0); return; }
        enabled = e;
        if (e) onEnable(); else onDisable();
        if (notify) Notifications.push(name, e);
    }
    public void toggle() { setEnabled(!enabled, true); }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick(MinecraftClient mc) {}
}
