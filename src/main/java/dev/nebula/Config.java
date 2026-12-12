package dev.nebula;

import com.google.gson.*;
import dev.nebula.modules.Module;
import dev.nebula.modules.Modules;
import dev.nebula.settings.Setting;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private Config() {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nebula.json");

    public static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Module m : Modules.ALL) {
                JsonObject o = new JsonObject();
                o.addProperty("enabled", m.enabled);
                o.addProperty("key", m.key);
                JsonObject st = new JsonObject();
                for (Setting s : m.settings) st.add(s.name, s.save());
                o.add("settings", st);
                root.add(m.name, o);
            }
            Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (Exception e) { System.err.println("[Nebula] save failed: " + e); }
    }

    public static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Module m : Modules.ALL) {
                if (!root.has(m.name)) continue;
                JsonObject o = root.getAsJsonObject(m.name);
                if (o.has("key")) m.key = o.get("key").getAsInt();
                if (o.has("settings")) {
                    JsonObject st = o.getAsJsonObject("settings");
                    for (Setting s : m.settings) if (st.has(s.name)) try { s.load(st.get(s.name)); } catch (Exception ignored) {}
                }
                if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean(), false);
                m.anim.snap(m.enabled ? 1 : 0);
            }
        } catch (Exception e) { System.err.println("[Nebula] load failed: " + e); }
    }
}
