package vantage.remote;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.Vantage;
import vantage.config.Profiles;
import vantage.config.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * The settings new players start with (1.3.14-beta.22): one of the owner's profiles, HUD layout and colours included, saved
 * to default-profile.json on main from the Profiles page. Someone who hasn't changed a setting yet gets it once, and
 * "Reset everything" and "Reset layout" go back to it. Nobody's own settings are ever replaced. Only what differs from how Vantage
 * ships is in the file, and values are read like a settings file, so it can only hold what the menu offers.
 */
public final class DefaultProfile {
    private DefaultProfile() {}

    private static final String FILE = "default-profile.json";

    /** Written once it's decided whether this player starts with a default: its name, or "own" for someone who had settings already. */
    private static Path marker() { return Settings.dir().resolve("started-with.txt"); }

    private static boolean decided;

    private static void decide(String what) {
        decided = true;
        try {
            Files.createDirectories(Settings.dir());
            Files.writeString(marker(), what);
        } catch (Exception e) {
            Vantage.LOG.warn("Could not write {}", marker(), e);
        }
    }

    private static volatile JsonObject current;
    private static volatile boolean fetched, saving;

    /** The default profile's name, or null when there isn't one. */
    public static String name() {
        JsonObject j = current;
        return j == null ? null : Remote.str(j, "name");
    }

    public static boolean saving() { return saving; }

    /** Once a launch, on the live config's thread; tried again later when GitHub couldn't be reached. */
    static void fetch() throws Exception {
        if (fetched) return;
        JsonObject j = Remote.read(FILE);
        if (!fetched) current = j;
        fetched = true;
    }

    /** Game thread, every tick. */
    static void tick() {
        if (decided || current == null) return;
        if (Files.exists(marker())) {
            decided = true;
        } else if (Settings.untouched()) {
            apply();
            if (vantage.compat.Mc.screen() instanceof vantage.ui.MenuScreen s) s.requestRebuild();
        } else {
            decide("own");   // they have their own settings: never looked at again
        }
    }

    /** Puts the default profile's settings in place; false when there isn't one. */
    public static boolean apply() {
        JsonObject j = current;
        if (j == null || !(j.get("settings") instanceof JsonObject s)) return false;
        String n = name();
        decide(n == null ? "default" : n);
        Settings.start(s);
        Vantage.LOG.info("Started with the default profile {}", n);
        return true;
    }

    private static JsonObject startFrom, startOf;

    /** Puts one setting back to how it starts: as in the default profile, or as Vantage ships when that doesn't say. Game thread. */
    public static void reset(vantage.config.Option<?> o) {
        JsonObject j = current;
        if (j != startOf) {
            startOf = j;
            startFrom = j != null && j.get("settings") instanceof JsonObject s ? vantage.config.Upgrade.run(s.deepCopy()) : null;
        }
        Settings.reset(o, startFrom);
    }

    /** The file for a profile, or null when it can't be read. */
    static JsonObject file(String profile) {
        JsonObject p = Profiles.read(profile);
        if (p == null) return null;
        JsonObject j = new JsonObject();
        j.addProperty("name", profile);
        j.addProperty("version", Vantage.VERSION);
        j.add("settings", Settings.changes(p));
        return j;
    }

    /** Owner: commits this profile to GitHub as the default (null: no default any more). {@code done} gets what happened, on the game thread. */
    public static void save(String profile, Consumer<String> done) {
        if (saving) return;
        if (!GitHubFiles.hasToken()) { done.accept("Paste your GitHub token first: Staff page, Content."); return; }
        JsonObject j = profile == null ? new JsonObject() : file(profile);
        if (j == null) { done.accept("Couldn't read " + profile + "."); return; }
        saving = true;
        Thread t = new Thread(() -> {
            String msg;
            try {
                GitHubFiles.Loaded old = GitHubFiles.load(FILE);
                GitHubFiles.save(FILE, j, old.sha(), profile == null ? "Remove the default profile" : "Set the default profile to " + profile);
                current = profile == null ? null : j;
                fetched = true;
                msg = profile == null ? "New players start with Vantage's own settings again." : "Saved to GitHub. New players now start with " + profile + ".";
            } catch (Throwable e) {
                msg = "Couldn't save: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
            String m = msg;
            Minecraft.getInstance().execute(() -> {
                saving = false;
                done.accept(m);
            });
        }, "Vantage default profile");
        t.setDaemon(true);
        t.start();
    }
}
