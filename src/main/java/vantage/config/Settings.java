package vantage.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import vantage.Vantage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every option in the mod, saved together as one flat JSON object (config/vantage/settings.json) keyed
 * by option id. Unknown keys are kept on save, so a setting from a newer or older version is never lost.
 */
public final class Settings {
    private static final Map<String, Option<?>> OPTIONS = new LinkedHashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static JsonObject loaded = new JsonObject();
    private static boolean dirty;

    private Settings() {}

    static void register(Option<?> o) {
        if (OPTIONS.containsKey(o.id)) throw new IllegalStateException("Duplicate option id " + o.id);
        OPTIONS.put(o.id, o);
        JsonElement saved = loaded.get(o.id);
        if (saved != null) o.fromJson(saved); // options created after load() still pick up their saved value
    }

    public static List<Option<?>> all() { return Collections.unmodifiableList(new ArrayList<>(OPTIONS.values())); }

    public static void markDirty() { dirty = true; }

    public static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("vantage"); }

    private static Path file() { return dir().resolve("settings.json"); }

    public static void load() {
        try {
            JsonObject saved = read(file());
            // the game closed or the disk filled up while it was being written: the active profile holds the same
            if (saved == null && Files.exists(file())) {
                keepBroken(file());
                Path profile = Profiles.activeFile();
                saved = profile == null ? null : read(profile);
            }
            if (saved != null) loaded = Upgrade.run(saved);
        } catch (Exception e) {
            Vantage.LOG.warn("Could not read settings, using defaults", e);
        }
        for (Option<?> o : OPTIONS.values()) {
            JsonElement saved = loaded.get(o.id);
            if (saved != null) o.fromJson(saved);
        }
        dirty = false;
    }

    /** A settings file, or null when it isn't there or can't be read. */
    private static JsonObject read(Path f) {
        try {
            JsonElement e = Files.exists(f) ? JsonParser.parseString(Files.readString(f)) : null;
            return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (Exception e) {
            Vantage.LOG.warn("Could not read " + f.getFileName(), e);
            return null;
        }
    }

    /** Puts a copy next to a file that can't be read, because the next save writes over it. */
    private static void keepBroken(Path f) {
        try {
            Files.copy(f, f.resolveSibling(f.getFileName() + ".broken"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Vantage.LOG.warn("Could not keep a copy of " + f.getFileName(), e);
        }
    }

    public static void saveIfDirty() { if (dirty) save(); }

    /**
     * Builds the JSON here (small) and writes it on the IO thread: this runs every tick while a slider
     * is dragged, and a disk write on the game thread each time made the menu stutter.
     */
    public static void save() {
        try {
            JsonObject out = loaded.deepCopy();
            for (Option<?> o : OPTIONS.values()) out.add(o.id, o.toJson());
            loaded = out;
            dirty = false;
            String json = GSON.toJson(out);
            Path profile = Profiles.activeFile();
            vantage.data.Io.run(() -> {
                try {
                    Files.createDirectories(dir());
                    Path tmp = dir().resolve("settings.json.tmp");
                    Files.writeString(tmp, json);
                    Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    // the active profile always holds the same settings, so switching away keeps them
                    if (profile != null) {
                        Files.createDirectories(profile.getParent());
                        Path half = profile.resolveSibling(profile.getFileName() + ".tmp");
                        Files.writeString(half, json);
                        Files.move(half, profile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (Exception e) {
                    Vantage.LOG.warn("Could not save settings", e);
                }
            });
        } catch (Exception e) {
            Vantage.LOG.warn("Could not save settings", e);
        }
    }

    /** Every option's current value, keyed by id (a profile's file). */
    public static JsonObject snapshot() {
        JsonObject out = new JsonObject();
        for (Option<?> o : OPTIONS.values()) out.add(o.id, o.toJson());
        return out;
    }

    /** Sets every option from a profile's file; options it doesn't have go back to their default. What's {@link #yours} stays. Then saves. */
    public static void apply(JsonObject j) {
        Upgrade.run(j);
        for (Option<?> o : OPTIONS.values()) {
            if (yours(o.id)) continue;
            JsonElement e = j.get(o.id);
            if (e != null) o.fromJson(e);
            else o.reset();
        }
        save();
    }

    // ------------------------------------------------------------------ backups and sharing (1.3.14)

    private static Path backupDir() { return dir().resolve("backups"); }

    /** The mark that Ping was split off from FPS (see Hud.migrate). Put back, it would turn Ping on again. */
    private static final String MOVED_PING = "hud.fps.show";

    /** What Vantage has already done or told you, and what you wear: about you, not about how a profile is set up. */
    private static final java.util.Set<String> NOTES = java.util.Set.of(MOVED_PING, "app.accentMovedV20", "app.openKeyMoved", "app.look3", "app.lastServer", "app.modKeys",
            "community.usageTold", "community.install", "community.language", "community.cape", "community.wings", "community.wave");

    /** Stays when you switch profiles: an old copy of it would sign you out, ask you again or take your cape and wings off. */
    static boolean yours(String id) {
        return id.startsWith("updates.") || id.startsWith("staff.") || id.startsWith("share.") || NOTES.contains(id);
    }

    /** Options with no name are Vantage's own notes to itself, and staff and update ones are about you: they're never copied. */
    private static boolean copied(Option<?> o) {
        return !o.label.isEmpty() && !o.id.startsWith("updates.") && !o.id.startsWith("staff.") && !o.id.startsWith("share.")
                && !o.id.equals(MOVED_PING);
    }

    /** Saves every setting to config/vantage/backups, named by the time. Returns its name, or null when it couldn't. */
    public static String backup() {
        String name = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"));
        try {
            Files.createDirectories(backupDir());
            Files.writeString(backupDir().resolve(name + ".json"), GSON.toJson(snapshot()));
            return name;
        } catch (Exception e) {
            Vantage.LOG.warn("Could not back up settings", e);
            return null;
        }
    }

    /** The saved backups' names, newest first. */
    public static List<String> backups() {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(backupDir())) return out;
        try (var s = Files.list(backupDir())) {
            s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).forEach(n -> out.add(n.substring(0, n.length() - 5)));
        } catch (Exception e) {
            Vantage.LOG.warn("Could not list backups", e);
        }
        out.sort(java.util.Comparator.reverseOrder());
        return out;
    }

    public static boolean restore(String name) {
        try {
            return use(Files.readString(backupDir().resolve(name + ".json")));
        } catch (Exception e) {
            Vantage.LOG.warn("Could not restore backup " + name, e);
            return false;
        }
    }

    public static boolean deleteBackup(String name) {
        try {
            return Files.deleteIfExists(backupDir().resolve(name + ".json"));
        } catch (Exception e) {
            return false;
        }
    }

    /** The settings you've changed, as text to paste into another game. */
    public static String export() {
        JsonObject out = new JsonObject();
        out.addProperty("vantage", 1);
        for (Option<?> o : OPTIONS.values()) if (copied(o) && !o.isDefault()) out.add(o.id, o.toJson());
        return new Gson().toJson(out);
    }

    /** Uses settings from {@link #export}; everything they don't mention goes back to default. False when it isn't Vantage's. */
    public static boolean paste(String text) {
        return text != null && text.contains("\"vantage\"") && use(text);
    }

    private static boolean use(String json) {
        try {
            JsonElement e = JsonParser.parseString(json);
            if (!e.isJsonObject()) return false;
            JsonObject j = Upgrade.run(e.getAsJsonObject());
            for (Option<?> o : OPTIONS.values()) {
                if (!copied(o)) continue;
                JsonElement v = j.get(o.id);
                if (v != null) o.fromJson(v);
                else o.reset();
            }
            save();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ the default profile (1.3.14-beta.22)

    /** Settings that can be the default for everyone: not what you typed (nicks, words, paths), and not what only you own. */
    private static boolean shared(Option<?> o) {
        return copied(o) && (!(o instanceof TextOption) || o == Prefs.Crosshair.CUSTOM_GRID) && o != Prefs.Appearance.EXCLUSIVE_THEME;
    }

    /** What a profile changes from how Vantage ships, for the file on GitHub. */
    public static JsonObject changes(JsonObject profile) {
        JsonObject j = Upgrade.run(profile.deepCopy()), out = new JsonObject();
        for (Option<?> o : OPTIONS.values()) {
            JsonElement v = j.get(o.id);
            if (shared(o) && v != null && !v.toString().equals(o.defaultJson().toString())) out.add(o.id, v);
        }
        return out;
    }

    /** Your settings now, with everything that can be shared as in {@code from}, or as Vantage ships where it says nothing. */
    static JsonObject withShared(JsonObject from) {
        JsonObject j = Upgrade.run(from.deepCopy()), out = snapshot();
        for (Option<?> o : OPTIONS.values()) {
            if (!shared(o)) continue;
            JsonElement v = j.get(o.id);
            out.add(o.id, v == null || !v.isJsonPrimitive() ? o.defaultJson() : v);
        }
        return out;
    }

    /** True while nothing has been changed yet: someone new to Vantage. */
    public static boolean untouched() { return changes(snapshot()).size() == 0; }

    /** Starts from the owner's default profile; what it doesn't mention is as Vantage ships. Then saves. */
    public static void start(JsonObject defaults) {
        JsonObject j = Upgrade.run(defaults.deepCopy());
        for (Option<?> o : OPTIONS.values()) {
            if (!shared(o)) continue;
            o.reset();
            JsonElement v = j.get(o.id);
            if (v == null) continue;
            try {
                o.fromJson(v);
            } catch (RuntimeException e) {
                o.reset();
            }
        }
        save();
    }

    /** Puts one option back to what it is in {@code defaults} (already upgraded, may be null), or to how it ships. */
    public static void reset(Option<?> o, JsonObject defaults) {
        o.reset();
        JsonElement v = defaults == null || !shared(o) ? null : defaults.get(o.id);
        if (v == null) return;
        try {
            o.fromJson(v);
        } catch (RuntimeException e) {
            o.reset();
        }
        markDirty();
    }

    static String toJson(JsonObject j) { return GSON.toJson(j); }

    /** Resets every option whose id starts with the prefix ("" = everything). */
    public static void resetAll(String prefix) {
        for (Option<?> o : OPTIONS.values()) if (o.id.startsWith(prefix) && !o.label.isEmpty() && !o.id.equals(MOVED_PING)) o.reset();
        save();
    }
}
