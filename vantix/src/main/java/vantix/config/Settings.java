package vantix.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import vantix.Vantix;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vantix's options, saved together in config/vantix/settings.json by option id. The first time, they come from Vantage's
 * settings, where they were until Vantix became its own mod.
 */
public final class Settings {
    private static final Map<String, Option<?>> OPTIONS = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** With Vantage installed, the menu looks the way Vantage's does. */
    public static final boolean VANTAGE = FabricLoader.getInstance().isModLoaded("vantage");
    private static JsonObject loaded = new JsonObject();
    private static boolean dirty;

    private Settings() {}

    static void register(Option<?> o) {
        if (OPTIONS.putIfAbsent(o.id, o) != null) throw new IllegalStateException("Duplicate option id " + o.id);
    }

    public static void markDirty() { dirty = true; }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("vantix/settings.json"); }

    private static Path vantageFile() { return FabricLoader.getInstance().getConfigDir().resolve("vantage/settings.json"); }

    static JsonObject read(Path f) {
        try {
            if (Files.exists(f) && JsonParser.parseString(Files.readString(f)) instanceof JsonObject o) return o;
        } catch (Exception e) {
            Vantix.LOG.warn("Couldn't read {}", f, e);
        }
        return null;
    }

    /** One that's made after the settings were read, such as for something from another mod. */
    static void late(Option<?> o) {
        JsonElement v = loaded.get(o.id);
        if (v != null) o.fromJson(v);
        else Before.use(Map.of(o.id, o), loaded);
    }

    public static void load() {
        Prefs.init();
        JsonObject saved = read(file());
        boolean first = saved == null;
        if (first) saved = read(vantageFile());
        Before.use(OPTIONS, saved == null ? new JsonObject() : saved);
        if (saved == null) return;
        use(saved, "");
        if (first) save();
        else loaded = saved;
    }

    private static void use(JsonObject from, String prefix) {
        for (Option<?> o : OPTIONS.values()) {
            JsonElement v = from.get(o.id);
            if (v != null && o.id.startsWith(prefix)) o.fromJson(v);
        }
    }

    /** Takes over how Vantage's menu looks now. */
    public static void look() {
        if (!VANTAGE) return;
        JsonObject vantage = read(vantageFile());
        if (vantage == null) return;
        // the text shadow is Vantix's own setting, whatever an older Vantage saved
        vantage.remove(Prefs.Video.TEXT_SHADOW.id);
        use(vantage, "app.");
    }

    public static void saveIfDirty() { if (dirty) save(); }

    public static void save() {
        dirty = false;
        for (Option<?> o : OPTIONS.values()) loaded.add(o.id, o.toJson());
        String json = GSON.toJson(loaded);
        Path to = file();
        int mine = ++writes;
        Thread t = new Thread(() -> write(to, json, mine), "Vantix settings");
        t.start();
    }

    private static volatile int writes;

    /** Off the game's thread, since a slider saves often. Only the newest of the writes waiting is done. */
    private static synchronized void write(Path to, String json, int number) {
        if (number != writes) return;
        try {
            Files.createDirectories(to.getParent());
            Path tmp = to.resolveSibling("settings.json.tmp");
            Files.writeString(tmp, json);
            Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Vantix.LOG.warn("Couldn't save settings", e);
        }
    }

    /** Puts every setting of Vantix back to its default. */
    public static void resetAll() {
        for (Option<?> o : OPTIONS.values()) if (!o.id.startsWith("app.") || o == Prefs.Video.TEXT_SHADOW || !VANTAGE) o.reset();
        save();
    }
}
