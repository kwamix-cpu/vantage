package vantage.remote;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.config.Settings;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;

/**
 * Updates Vantage without anyone downloading a jar by hand. Looks at the latest published release of the Vantage repo
 * (never drafts or pre-releases, so only a release KwamiX publishes reaches players; betas are pre-releases, and only
 * people the owner lets in who turned on Beta updates get those), downloads the jar for this
 * Minecraft version into config/vantage/update, and when the game closes a small helper process ({@link Swapper})
 * swaps it into the mods folder. The next launch runs the new version.
 */
public final class Updater {
    private Updater() {}

    public static final String REPO = "kwamix-cpu/vantage"; // its name (matched without case, in case it changes again)
    private static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    /** How often to look for a new release while the game is open (1.3.13: every 30 minutes, was 6 hours). */
    private static final long EVERY_MINUTES = 30;

    public enum State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED, UNSUPPORTED }

    private static volatile State state = State.IDLE;
    private static volatile String latest;      // the newest release's version, once known
    private static volatile String detail = "";
    private static volatile Path downloaded;    // the update jar, ready to swap in
    private static volatile String targetName;  // its file name in the mods folder
    private static final AtomicBoolean busy = new AtomicBoolean();
    private static volatile boolean told;
    private static boolean swapStarted;

    public static State state() { return state; }

    public static String latest() { return latest; }

    /** One line for the General page and /vantage update. */
    public static String status() {
        return switch (state) {
            case IDLE -> "Not checked yet";
            case CHECKING -> "Checking...";
            case UP_TO_DATE -> "Up to date";
            case AVAILABLE -> "Vantage " + latest + " is out";
            case DOWNLOADING -> "Downloading " + latest + "...";
            case READY -> latest + " installs when you close the game";
            case FAILED -> "Couldn't check: " + detail;
            case UNSUPPORTED -> detail;
        };
    }

    private static Path dir() { return Settings.dir().resolve("update"); }

    public static void init() {
        resumeDownloaded();
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Vantage updates");
            t.setDaemon(true);
            return t;
        });
        // a little after start-up, then every few hours for anyone who leaves the game open
        ex.scheduleWithFixedDelay(() -> check(false), 20, EVERY_MINUTES * 60, TimeUnit.SECONDS);
    }

    /** Checks now on a background thread; manual checks download even when auto-update only tells you. */
    public static void checkNow() {
        Thread t = new Thread(() -> check(true), "Vantage update check");
        t.setDaemon(true);
        t.start();
    }

    /** A download from an earlier session that never got swapped in (the game crashed, say): use it again. */
    private static void resumeDownloaded() {
        try {
            if (!Files.isDirectory(dir())) return;
            try (var files = Files.list(dir())) {
                for (Path p : (Iterable<Path>) files::iterator) {
                    String n = p.getFileName().toString();
                    if (!n.startsWith("vantage-") || !n.endsWith(".jar")) continue;
                    String v = jarVersion(p);
                    if (v != null && newer(v, Vantage.VERSION)) {
                        downloaded = p;
                        targetName = n;
                        latest = v;
                        state = State.READY;
                        tell("Vantage " + v + " is ready! Restart Minecraft to install the update.");
                    } else {
                        Files.deleteIfExists(p); // already installed, or not a Vantage jar
                    }
                }
            }
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't look at old Vantage updates", e);
        }
    }

    private static final String ALL_RELEASES = "https://api.github.com/repos/" + REPO + "/releases?per_page=10";

    /**
     * Who may turn on beta updates: the owner, managers, devs and testers in roles.json, and anyone the owner lists
     * under "betas" in client.json.
     */
    public static boolean betaAllowed() {
        vantage.badge.Roles.Role r = vantage.badge.Roles.mine();
        if (r == vantage.badge.Roles.Role.OWNER || r == vantage.badge.Roles.Role.MANAGER || r == vantage.badge.Roles.Role.DEV
                || r == vantage.badge.Roles.Role.TESTER) return true;
        return Remote.listed("betas", net.minecraft.client.Minecraft.getInstance().getUser().getName());
    }

    /** The highest version among releases and betas (GitHub's order isn't always by version); null when there's none. */
    static JsonObject newest(com.google.gson.JsonArray releases) {
        JsonObject best = null;
        String bestVersion = "0.0.0";
        for (JsonElement e : releases) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            if (o.has("draft") && o.get("draft").getAsBoolean() || !o.has("tag_name")) continue;
            String v = o.get("tag_name").getAsString().replaceFirst("^v", "");
            if (newer(v, bestVersion)) { best = o; bestVersion = v; }
        }
        return best;
    }

    private static void check(boolean manual) {
        int mode = Prefs.Updates.AUTO_UPDATE.i(); // 0 install, 1 tell me, 2 off
        if (!manual && mode == 2) return;
        if (state == State.READY && downloaded != null) return;
        if (!busy.compareAndSet(false, true)) return;
        try {
            Path mine = ownJar();
            if (mine == null) {
                state = State.UNSUPPORTED;
                detail = "Auto-update only works for the Vantage jar in your mods folder";
                return;
            }
            state = State.CHECKING;
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            boolean beta = Prefs.Updates.BETA_CHANNEL.on() && betaAllowed();
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(beta ? ALL_RELEASES : LATEST)).timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Vantage").header("Accept", "application/vnd.github+json").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 404) { state = State.UP_TO_DATE; return; } // no releases yet
            if (res.statusCode() != 200) throw new IllegalStateException("GitHub said " + res.statusCode());
            JsonObject rel = null;
            JsonElement got = JsonParser.parseString(res.body());
            if (got.isJsonArray()) {
                rel = newest(got.getAsJsonArray()); // the beta channel
                if (rel == null) { state = State.UP_TO_DATE; return; }
            } else {
                rel = got.getAsJsonObject();
                if (rel.has("draft") && rel.get("draft").getAsBoolean()) { state = State.UP_TO_DATE; return; }
                if (rel.has("prerelease") && rel.get("prerelease").getAsBoolean()) { state = State.UP_TO_DATE; return; }
            }

            // the jar built for this Minecraft version: vantage-1.3.6+26.2.jar
            String mc = mcBuild();
            String name = null, url = null;
            for (JsonElement a : rel.getAsJsonArray("assets")) {
                JsonObject o = a.getAsJsonObject();
                String n = o.get("name").getAsString();
                if (n.startsWith("vantage-") && n.endsWith("+" + mc + ".jar")) {
                    name = n;
                    url = o.get("browser_download_url").getAsString();
                    break;
                }
            }
            // GitHub writes the repo's name as it is now ("Vantage" since the rename), so compare without case:
            // 1.3.6 and 1.3.7 compared it exactly, saw no jar, and said "up to date" to everyone
            String from = ("https://github.com/" + REPO + "/releases/download/").toLowerCase(java.util.Locale.ROOT);
            if (name == null || !url.toLowerCase(java.util.Locale.ROOT).startsWith(from)) {
                state = State.UP_TO_DATE; // this release has nothing for this Minecraft version
                return;
            }
            String version = name.substring("vantage-".length(), name.length() - ".jar".length());
            if (!newer(version, Vantage.VERSION)) { state = State.UP_TO_DATE; latest = version; return; }
            latest = version;
            if (mode != 0 && !manual) {
                state = State.AVAILABLE;
                tell("Vantage " + version + " is out! Open Vantage > General and press Check to download it, then restart Minecraft to install it.");
                return;
            }

            if (!manual && !vantage.net.Quiet.downloads()) {
                state = State.AVAILABLE;   // it downloads once you leave the server (tick)
                waiting = true;
                return;
            }
            waiting = false;

            state = State.DOWNLOADING;
            Files.createDirectories(dir());
            Path part = dir().resolve(name + ".part");
            HttpResponse<Path> dl = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(3))
                    .header("User-Agent", "Vantage").GET().build(), HttpResponse.BodyHandlers.ofFile(part));
            if (dl.statusCode() != 200) throw new IllegalStateException("download failed (" + dl.statusCode() + ")");
            // only swap in a real Vantage jar of the version the release says
            String inJar = jarVersion(part);
            if (inJar == null || !inJar.equals(version)) {
                Files.deleteIfExists(part);
                throw new IllegalStateException("the download wasn't the right Vantage jar");
            }
            Path jar = dir().resolve(name);
            Files.move(part, jar, StandardCopyOption.REPLACE_EXISTING);
            downloaded = jar;
            targetName = name;
            state = State.READY;
            tell("Vantage " + version + " is ready! Restart Minecraft to install the update.");
        } catch (Throwable t) {
            state = State.FAILED;
            detail = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            Vantage.LOG.debug("Vantage update check failed", t);
        } finally {
            busy.set(false);
        }
    }

    /** Said in chat once you're in a world (right away if you already are). */
    private static volatile String toSay;

    /** The last message said, so the same news isn't said twice in a row (a newer version or READY after AVAILABLE is). */
    private static volatile String lastTold;

    private static void tell(String msg) {
        if (msg.equals(lastTold)) return;
        lastTold = msg;
        told = true;
        toSay = msg;
    }

    private static boolean wasInWorld;

    /** An update is out and downloads once that can't slow your game down. */
    private static volatile boolean waiting;

    /**
     * Called every tick: shows an update message once you're in a world, and (1.3.13) says it again each time you
     * join a world or server while an update waits for a restart, so nobody misses it.
     */
    public static void tick(Minecraft mc) {
        boolean inWorld = mc.player != null;
        if (inWorld && !wasInWorld && toSay == null && told) {
            if (state == State.READY && latest != null) toSay = "Vantage " + latest + " is ready! Restart Minecraft to install the update.";
            else if (state == State.AVAILABLE && latest != null) toSay = "Vantage " + latest + " is out! Open Vantage > General and press Check to download it, then restart Minecraft to install it.";
        }
        wasInWorld = inWorld;
        if (waiting && vantage.net.Quiet.downloads()) {
            waiting = false;
            Thread t = new Thread(() -> check(false), "Vantage update check");
            t.setDaemon(true);
            t.start();
        }
        String m = toSay;
        if (m == null || !inWorld) return;
        toSay = null;
        Mc.chat(Component.literal("\u00a75\u00a7l[Vantage] \u00a7e\u00a7lUpdate: \u00a7f" + m));
    }

    /** When the game closes: start the helper that swaps the jar once Minecraft has let go of it. */
    public static void onStopping() {
        if (swapStarted || state != State.READY || downloaded == null || targetName == null) return;
        swapStarted = true;
        try {
            Path mine = ownJar();
            if (mine == null || !Files.isRegularFile(downloaded)) return;
            Path target = mine.resolveSibling(targetName);
            if (target.equals(mine)) return;
            // run the helper from a copy, so the jar being replaced isn't the one it runs from
            Path helper = dir().resolve("vantage-updater.jar.tmp");
            Files.copy(mine, helper, StandardCopyOption.REPLACE_EXISTING);
            String java = ProcessHandle.current().info().command().orElse(null);
            if (java == null) return;
            new ProcessBuilder(List.of(java, "-cp", helper.toString(), Swapper.class.getName(),
                    String.valueOf(ProcessHandle.current().pid()), mine.toString(), downloaded.toString(), target.toString()))
                    .redirectErrorStream(true)
                    .redirectOutput(dir().resolve("update.log").toFile())
                    .start();
            Vantage.LOG.info("Vantage {} will be installed once the game has closed", latest);
        } catch (Throwable t) {
            Vantage.LOG.warn("Couldn't start the Vantage updater", t);
        }
    }

    /** The jar Vantage runs from, when it's a .jar in a folder (not a dev build). */
    static Path ownJar() {
        try {
            var c = FabricLoader.getInstance().getModContainer(Vantage.ID).orElse(null);
            if (c == null) return null;
            for (Path p : c.getOrigin().getPaths()) {
                if (p.getFileName() != null && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar") && Files.isRegularFile(p))
                    return p.toAbsolutePath();
            }
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't find the Vantage jar", t);
        }
        return null;
    }

    /** The Minecraft version this jar was built for: the part of its version after '+'. */
    public static String mcBuild() {
        int plus = Vantage.VERSION.indexOf('+');
        if (plus >= 0) return Vantage.VERSION.substring(plus + 1);
        return FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** True when a is a later version than b (1.3.6 is later than 1.3.6-beta.26). */
    public static boolean newer(String a, String b) {
        try {
            Version va = SemanticVersion.parse(a), vb = SemanticVersion.parse(b);
            return va.compareTo(vb) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** The version in a jar's fabric.mod.json, if it is a Vantage jar; else null. */
    private static String jarVersion(Path jar) {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var e = z.getEntry("fabric.mod.json");
            if (e == null) return null;
            try (InputStream in = z.getInputStream(e)) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!Vantage.ID.equals(o.get("id").getAsString())) return null;
                return o.get("version").getAsString();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
