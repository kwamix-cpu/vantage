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
import java.util.zip.ZipFile;

/**
 * Updates Vantage without anyone downloading a jar by hand. Looks at the latest published release of the Vantage repo
 * (never drafts or pre-releases, so only a release KwamiX publishes reaches players) and, for staff and testers,
 * the newest beta on the check-in server ({@link Hub#beta}). A release installs by itself; a beta is offered first
 * ({@link vantage.ui.UpdateScreen}: Update or Skip). The jar for this Minecraft version goes into config/vantage/update, and
 * when the game closes a small helper process ({@link Swapper}) swaps it into the mods folder. The next launch runs the new version.
 */
public final class Updater {
    private Updater() {}

    public static final String REPO = "kwamix-cpu/vantage"; // its name (matched without case, in case it changes again)
    private static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    /** How often to look for a new version while the game is open, and after a check that failed (seconds). */
    private static final long EVERY = 600, RETRY = 90;
    /** Leaving a server checks too, unless the last one was this recent. */
    private static final long LEFT_MS = 120_000;

    /** Why it checks: by itself, a forced update (the release downloads even when you only get told), you pressed Check, or you want the update. */
    private enum How { AUTO, FORCED, LOOK, TAKE }

    public enum State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, READY, FAILED, UNSUPPORTED }

    private static volatile State state = State.IDLE;
    private static volatile String latest;      // the newest release's version, once known
    private static volatile String detail = "";
    private static volatile Path downloaded;    // the update jar, ready to swap in
    /** The version of that jar. */
    private static volatile String ready;
    /** The beta that's out for you to update to or skip, and what's new in it. */
    private static volatile String offer;
    private static volatile List<String> notes = List.of();
    /** You pressed Update and it isn't here yet; you pressed Check, so the window shows even for a beta it showed before. */
    private static volatile boolean taking, looked;
    private static volatile long checkedAt, nextAt;
    private static volatile boolean allowedThen;
    private static int fails;
    /** Checks run here, one after another. */
    private static ScheduledExecutorService runner;
    private static volatile boolean told;
    private static boolean swapStarted;

    public static State state() { return state; }

    public static String latest() { return latest; }

    /** The beta to update to or skip, without the Minecraft version; null for none. */
    public static String offer() { return offer != null && betas() ? base(offer) : null; }

    public static List<String> notes() { return notes; }

    /** You pressed Update and it's on its way. */
    public static boolean taking() { return taking; }

    /** What went wrong with the last check or download. */
    public static String problem() { return detail; }

    /** Something is out that only installs when you say so. */
    public static boolean waitsForYou() { return !taking && (offer() != null || state == State.AVAILABLE && !waiting); }

    /** One line for the General page and /vantage update. */
    public static String status() {
        if (taking) return "Downloading " + (latest == null ? "the update" : base(latest)) + "...";
        if (offer() != null) return offer() + " is out";
        return switch (state) {
            case IDLE -> "Not checked yet";
            case CHECKING -> "Checking...";
            case UP_TO_DATE -> (skipped() ? "You skipped " + Prefs.Updates.BETA_SKIPPED.get() : "Up to date") + ", checked " + ago(checkedAt, System.currentTimeMillis());
            case AVAILABLE -> base(latest) + " is out";
            case DOWNLOADING -> "Downloading " + base(latest) + "...";
            case READY -> base(ready) + " installs when you close the game";
            case FAILED -> "Couldn't check: " + detail;
            case UNSUPPORTED -> detail;
        };
    }

    /** This version, without the Minecraft one. */
    public static String mineNow() { return base(Vantage.VERSION); }

    private static boolean skipped() { return betas() && newer(Prefs.Updates.BETA_SKIPPED.get(), base(Vantage.VERSION)); }

    static String ago(long at, long now) {
        long min = (now - at) / 60_000;
        return min < 1 ? "just now" : min + " min ago";
    }

    /** Seconds until the next check after this many failed ones in a row: soon at first, then as often as always. */
    static long nextCheck(int fails) { return fails <= 0 ? EVERY : Math.min(EVERY, RETRY << Math.min(fails - 1, 10)); }

    /** What to do now: the version to download, and the beta to ask about; null for nothing. */
    record Choice(String install, String offer) {}

    /**
     * Picks from the newest release and beta (null for none). {@code have} is what you run, or what's ready to install.
     * {@code back}: your version was taken back, so an older one is meant. {@code take}: you asked for the update.
     */
    static Choice choose(String have, String release, String beta, String skipped, boolean back, boolean take) {
        if (beta != null && release != null && !newer(beta, release)) beta = null;   // the full release is newer
        String best = beta != null ? beta : release;
        if (back) return new Choice(best == null || best.equals(have) ? null : best, null);
        if (take) return new Choice(best != null && newer(best, have) ? best : null, null);
        return new Choice(release != null && newer(release, have) ? release : null, beta != null && newer(beta, have) && !base(beta).equals(skipped) ? beta : null);
    }

    private static Path dir() { return Settings.dir().resolve("update"); }

    /**
     * Older Vantage jars beside the one that's running, turned off in the launcher or not: from earlier updates, or put there by hand.
     */
    private static java.util.List<Path> oldJars() {
        Path mine = ownJar();
        if (mine == null) return List.of();
        return Swapper.others(mine, true).stream().filter(p -> !newer(String.valueOf(Swapper.version(p)), Vantage.VERSION)).toList();
    }

    /** Removes those; one that Windows still holds goes when the game closes. */
    private static void removeOldJars() {
        for (Path p : oldJars()) {
            try {
                Files.deleteIfExists(p);
                Vantage.LOG.info("Removed the old {}", p.getFileName());
            } catch (Exception e) {
                Vantage.LOG.debug("{} goes when the game closes", p.getFileName(), e);
            }
        }
    }

    public static void init() {
        resumeDownloaded();
        removeOldJars();
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Vantage updates");
            t.setDaemon(true);
            return t;
        });
        runner = ex;
        nextAt = System.currentTimeMillis() + 10_000;   // a little after start-up
        ex.scheduleWithFixedDelay(() -> {
            boolean allowed = betaAllowed();
            if (allowed && !allowedThen && checkedAt != 0) nextAt = 0;   // your role came in after the first check
            allowedThen = allowed;
            if (System.currentTimeMillis() >= nextAt) check(How.AUTO);
        }, 5, 5, TimeUnit.SECONDS);
    }

    private static void start(How how) {
        if (how == How.TAKE) {
            detail = "";
            if (offer != null) latest = offer;
            taking = true;
        } else if (state != State.READY && offer == null) state = State.CHECKING;
        if (runner != null) runner.execute(() -> check(how));
    }

    // ---- going back to an older version on purpose (the owner pulled a beta or a release)

    private static Path backFile() { return dir().resolve("going-back.txt"); }

    /** The older version that was downloaded on purpose, or null. */
    private static String goingBack() {
        try {
            return Files.isRegularFile(backFile()) ? Files.readString(backFile()).trim() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** "1.3.15-beta.4+26.2" as "1.3.15-beta.4". */
    static String base(String version) { return version == null ? "" : version.replaceFirst("\\+.*$", ""); }

    /** Whether this release isn't for you yet: planned for later, or only out for part of the players. Staff and testers get it right away. */
    static boolean notYet(JsonObject upd, String version, String uuid, long now) {
        JsonObject hold = upd.get("hold") instanceof JsonObject o ? o : null, pct = upd.get("pct") instanceof JsonObject o ? o : null;
        if (hold != null && version.equals(Live.str(hold, "v")) && now < Live.num(hold, "at")) return true;
        return pct != null && version.equals(Live.str(pct, "v")) && Math.floorMod((uuid + version).hashCode(), 100) >= Live.num(pct, "n");
    }

    /** Checks now. A new release downloads even when auto-update only tells you; a beta is offered, also one you skipped. */
    public static void checkNow() { start(How.LOOK); }

    /** The owner's forced update: a new release downloads, but a beta still asks. */
    public static void forced() { start(How.FORCED); }

    /** Downloads the newest version you may have, beta or not. */
    public static void take() { start(How.TAKE); }

    /** Hides this beta until there's a newer one. */
    public static void skip() {
        String o = offer;
        if (o == null) return;
        Prefs.Updates.BETA_SKIPPED.set(base(o));
        Settings.save();
        offer = null;
        state = downloaded != null ? State.READY : State.UP_TO_DATE;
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
                    if (v != null && (newer(v, Vantage.VERSION) || !v.equals(Vantage.VERSION) && v.equals(goingBack())) && (ready == null || newer(v, ready))) {
                        if (downloaded != null) Files.deleteIfExists(downloaded);
                        downloaded = p;
                        ready = v;
                        latest = v;
                        state = State.READY;
                        tell("Overglow " + base(v) + " is ready! It installs when you close the game.");
                    } else {
                        Files.deleteIfExists(p); // already installed, or not a Vantage jar
                    }
                }
            }
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't look at old Vantage updates", e);
        }
    }

    /** Who gets asked about betas: staff and testers in roles.json, and anyone the owner lists under "betas" in client.json. */
    public static boolean betaAllowed() {
        vantage.badge.Roles.Role r = vantage.badge.Roles.mine();
        if (vantage.badge.Roles.isStaff(r) || r == vantage.badge.Roles.Role.TESTER) return true;
        return Remote.listed("betas", net.minecraft.client.Minecraft.getInstance().getUser().getName());
    }

    private static boolean betas() { return Prefs.Updates.BETA_CHANNEL.on() && betaAllowed(); }

    private static boolean isBeta(String version) { return version != null && base(version).contains("-beta"); }

    private static void drop() throws java.io.IOException {
        Path p = downloaded;
        downloaded = null;
        ready = null;
        if (p != null) Files.deleteIfExists(p);
    }

    private static void check(How how) {
        int mode = Prefs.Updates.AUTO_UPDATE.i(); // 0 install, 1 tell me, 2 off (betas ask either way)
        boolean ask = how == How.LOOK || how == How.TAKE;
        nextAt = System.currentTimeMillis() + EVERY * 1000;
        if (how == How.AUTO && mode == 2 && !betas()) return;
        try {
            Path mine = ownJar();
            if (mine == null) {
                state = State.UNSUPPORTED;
                detail = "Auto-update only works for the Overglow jar in your mods folder";
                return;
            }
            JsonObject upd = Live.updates(), back = upd.get("back") instanceof JsonObject o ? o : null;
            String bad = back == null ? "" : Live.str(back, "bad"), mineNow = base(Vantage.VERSION), mc = mcBuild();
            if (state == State.IDLE || state == State.FAILED) state = State.CHECKING;
            JsonObject beta = null;
            String betaError = null;
            boolean older = !bad.isEmpty() && mineNow.equals(bad);   // going back is meant
            boolean pulledMine = false, pulledReady = !bad.isEmpty() && base(ready).equals(bad);   // taken back before it was installed
            if (betaAllowed() && (betas() || isBeta(Vantage.VERSION) || isBeta(ready))) {
                try {
                    beta = Hub.beta();
                    if (beta.has("pulled")) for (JsonElement p : beta.getAsJsonArray("pulled")) {
                        pulledMine |= p.getAsString().equals(mineNow);
                        pulledReady |= p.getAsString().equals(base(ready));
                    }
                    if (!beta.has("v") || !betas() && !pulledMine) beta = null;
                } catch (Exception e) {
                    betaError = Hub.msg(e);   // full releases still work without the beta server
                    Vantage.LOG.debug("couldn't ask for betas", e);
                }
            }
            if (pulledReady) drop();
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL).build();
            String want = older ? "https://api.github.com/repos/" + REPO + "/releases/tags/v" + Live.str(back, "to") : LATEST;
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(want)).timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Vantage").header("Accept", "application/vnd.github+json").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200 && res.statusCode() != 404) throw new IllegalStateException("GitHub said " + res.statusCode());
            JsonObject rel = res.statusCode() == 200 ? JsonParser.parseString(res.body()).getAsJsonObject() : new JsonObject(); // 404: no releases yet
            if (rel.has("draft") && rel.get("draft").getAsBoolean() || rel.has("prerelease") && rel.get("prerelease").getAsBoolean()) rel = new JsonObject();

            // the jar built for this Minecraft version: overglow-2.0.0+26.2.jar (releases also carry it as vantage-..., the
            // only name versions before 2.0.0 look for)
            String url = null, release = null;
            // GitHub writes the repo's name as it is now ("Vantage" since the rename), so compare without case:
            // 1.3.6 and 1.3.7 compared it exactly, saw no jar, and said "up to date" to everyone
            String from = ("https://github.com/" + REPO + "/releases/download/").toLowerCase(Locale.ROOT);
            if (rel.has("assets")) for (JsonElement a : rel.getAsJsonArray("assets")) {
                JsonObject o = a.getAsJsonObject();
                String n = o.get("name").getAsString();
                String v = versionIn(n, mc);
                if (v != null) {
                    url = o.get("browser_download_url").getAsString();
                    if (url.toLowerCase(Locale.ROOT).startsWith(from)) release = v;
                    break;
                }
            }
            if (release != null && !older && base(release).equals(bad)) release = null;   // broken: nobody else gets it
            boolean soon = release != null && !older && !betaAllowed() && notYet(upd, base(release), String.valueOf(Minecraft.getInstance().getUser().getProfileId()), System.currentTimeMillis());
            if (soon) release = null;
            String betaV = beta == null ? null : beta.get("v").getAsString() + "+" + mc;
            if (betaV != null && !betaV.matches("[0-9A-Za-z.+-]{1,60}")) throw new IllegalStateException("the beta has a strange version");

            Choice c = choose(ready != null ? ready : Vantage.VERSION, release, betaV, ask ? "" : Prefs.Updates.BETA_SKIPPED.get(), older || pulledMine, how == How.TAKE);
            if (betaError == null && how != How.TAKE) {   // pressing Update keeps it, for Try again, until it's here
                if (c.offer() != null && !c.offer().equals(offer)) notes = notes(beta);
                offer = c.offer();
            }
            looked |= how == How.LOOK && offer != null;
            checkedAt = System.currentTimeMillis();
            String version = how == How.AUTO && mode == 2 ? null : c.install();
            latest = version != null ? version : offer != null ? offer : release;
            if (version == null) {
                if (betaError != null) throw new IllegalStateException(betaError);
                if (how == How.TAKE) {
                    offer = null;
                    if (downloaded == null) toSay = "You have the newest version, " + base(Vantage.VERSION) + ".";
                }
                state = downloaded != null ? State.READY : State.UP_TO_DATE;   // nothing newer, or only a beta to ask about
                fails = 0;
                return;
            }
            if (how == How.AUTO && mode != 0) {
                state = State.AVAILABLE;
                tell("Overglow " + base(version) + " is out! Open Overglow > Settings > General and press Update.");
                fails = 0;
                return;
            }
            if (!ask && !vantage.net.Quiet.downloads()) {
                state = State.AVAILABLE;   // it downloads once you leave the server (tick)
                waiting = true;
                fails = 0;
                return;
            }
            waiting = false;

            state = State.DOWNLOADING;
            Files.createDirectories(dir());
            String name = "vantage-" + version + ".jar";
            Path part = dir().resolve(name + ".part");
            if (version.equals(betaV)) Hub.betaJar(beta, part);
            else {
                HttpResponse<Path> dl = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(3))
                        .header("User-Agent", "Vantage").GET().build(), HttpResponse.BodyHandlers.ofFile(part));
                if (dl.statusCode() != 200) throw new IllegalStateException("download failed (" + dl.statusCode() + ")");
            }
            // only swap in a real Vantage jar of the version the release says
            String inJar = jarVersion(part);
            if (inJar == null || !inJar.equals(version)) {
                Files.deleteIfExists(part);
                throw new IllegalStateException("the download wasn't the right Overglow jar");
            }
            Path jar = dir().resolve(name), before = downloaded;
            Files.move(part, jar, StandardCopyOption.REPLACE_EXISTING);
            if (newer(version, Vantage.VERSION)) Files.deleteIfExists(backFile());
            else Files.writeString(backFile(), version);
            downloaded = jar;
            ready = version;
            if (before != null && !before.equals(jar)) Files.deleteIfExists(before);   // the one it had ready is old now
            if (how == How.TAKE) offer = null;
            state = State.READY;
            fails = 0;
            tell(newer(version, Vantage.VERSION) ? "Overglow " + base(version) + " is ready! It installs when you close the game."
                    : "This version has a problem, so Overglow goes back to " + base(version) + " when you restart Minecraft.");
        } catch (Throwable t) {
            detail = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            state = downloaded != null ? State.READY : State.FAILED;
            fails++;
            nextAt = System.currentTimeMillis() + nextCheck(fails) * 1000;
            Vantage.LOG.debug("Vantage update check failed", t);
        } finally {
            if (how == How.TAKE) taking = false;
        }
    }

    /** What's new in a beta, a line each: sent with it, or from the owner's What's new page for that version. */
    private static List<String> notes(JsonObject beta) {
        String text = Live.str(beta, "notes");
        if (text.isBlank()) for (JsonObject n : Live.all("news")) if (Live.str(n, "v").equals(Live.str(beta, "v"))) text = Live.str(n, "text");
        return lines(text);
    }

    /** The changes in release notes: no headings, empty lines or dashes. */
    static List<String> lines(String text) {
        return text.lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).map(l -> l.replaceFirst("^[-*] +", "").replaceAll("\\*\\*|`", "")).toList();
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
            if (state == State.READY && ready != null) toSay = "Overglow " + base(ready) + " is ready! It installs when you close the game.";
            else if (state == State.AVAILABLE && !waiting && latest != null) toSay = "Overglow " + base(latest) + " is out! Open Overglow > Settings > General and press Update.";
        }
        if (wasInWorld && !inWorld && mc.getConnection() == null && System.currentTimeMillis() - checkedAt > LEFT_MS) nextAt = 0;
        wasInWorld = inWorld;
        if (waiting && vantage.net.Quiet.downloads()) {
            waiting = false;
            nextAt = 0;
        }
        ask(mc);
        String m = toSay;
        if (m == null || !inWorld) return;
        toSay = null;
        Mc.chat(Component.literal("\u00a75\u00a7l[Overglow] \u00a7e\u00a7lUpdate: \u00a7f" + m));
    }

    private static net.minecraft.client.gui.screens.Screen lastScreen;
    private static long openedAt;
    /** The beta the window was already shown for since the game started: Esc means not now. */
    private static String asked;

    /** Opens the Update or Skip window: on the title screen, or as a menu opens, and never in a fight. */
    private static void ask(Minecraft mc) {
        var now = Mc.screen();
        if (now != lastScreen) {
            boolean opened = lastScreen == null || lastScreen instanceof net.minecraft.client.gui.screens.TitleScreen || lastScreen instanceof vantage.ui.TitleMenuScreen;
            lastScreen = now;
            openedAt = opened ? System.currentTimeMillis() : 0;
        }
        String o = offer();
        if (o == null || taking || now == null || now instanceof vantage.ui.UpdateScreen || Mc.loading() || vantage.combat.FightTracker.active()) return;
        boolean menu = now instanceof vantage.ui.MenuScreen || now instanceof net.minecraft.client.gui.screens.PauseScreen;
        boolean title = now instanceof net.minecraft.client.gui.screens.TitleScreen || now instanceof vantage.ui.TitleMenuScreen;
        if (!(looked && (menu || title)) && (o.equals(asked) || !title && !(menu && System.currentTimeMillis() - openedAt < 1000))) return;
        looked = false;
        asked = o;
        Mc.setScreen(new vantage.ui.UpdateScreen(now));
    }

    /** When the game closes: start the helper that swaps the jar once Minecraft has let go of it. */
    public static void onStopping() {
        if (swapStarted) return;
        swapStarted = true;
        try {
            Path mine = ownJar(), update = downloaded;
            if (mine == null) return;
            if (update != null && !Files.isRegularFile(update)) update = null;
            if (update == null && oldJars().isEmpty()) return;
            Files.createDirectories(dir());
            // run the helper from a copy, so the jar being replaced isn't the one it runs from
            Path helper = dir().resolve("vantage-updater.jar.tmp");
            Files.copy(mine, helper, StandardCopyOption.REPLACE_EXISTING);
            String java = ProcessHandle.current().info().command().orElse(null);
            if (java == null) return;
            // the update goes into the file that's there now, whatever its name: under a new name, launchers list a second Vantage (1.3.17)
            List<String> cmd = new java.util.ArrayList<>(List.of(java, "-cp", helper.toString(), Swapper.class.getName(),
                    String.valueOf(ProcessHandle.current().pid()), mine.toString(), update == null ? "-" : update.toString()));
            for (Path p : oldJars()) cmd.add(p.toString());
            new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .redirectOutput(dir().resolve("update.log").toFile())
                    .start();
            if (update != null) Vantage.LOG.info("Vantage {} will be installed once the game has closed", ready);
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

    /** "2.0.0+26.2" from a release's file "overglow-2.0.0+26.2.jar" (or "vantage-...", as before 2.0.0); null for any other file. */
    static String versionIn(String file, String mc) {
        if (!file.endsWith("+" + mc + ".jar")) return null;
        for (String name : new String[]{"overglow-", "vantage-"})
            if (file.startsWith(name)) return file.substring(name.length(), file.length() - ".jar".length());
        return null;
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
