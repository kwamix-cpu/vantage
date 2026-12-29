package vantage.remote;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.config.TextOption;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Live control of every Vantage client from client.json on the main branch of the Vantage repo, so the owner can
 * change things without a new jar. Only whoever can push to the repo can change it (the in-game Staff page does that
 * with the owner's GitHub token). It can:
 * <ul>
 *   <li>lock any setting for everyone ("locks"), e.g. turn a broken feature off. Only values the setting already
 *       offers can be locked, the same as picking them in the menu. Each lock is either a plain value, or
 *       {"value": v, "mode": "lock"|"default", "mc": ["26.2"], "who": "everyone"|"players", "below": "1.3.7",
 *       "until": epoch ms, "note": "why"}: "default" only changes the setting for players who never changed it,
 *       "players" leaves staff out, "below" only reaches older Vantage versions, and "until" makes it expire.</li>
 *   <li>edit the menu itself ("menu": new words, order and hidden pages, cards and HUD tiles; see MenuEdits).</li>
 *   <li>post an announcement ("announcement": {"id", "text", "style": "chat"|"screen", "until", "mc"}), shown once.</li>
 *   <li>ask old clients to update ("min_version": "1.3.6", "min_text": "...").</li>
 * </ul>
 */
public final class Remote {
    private Remote() {}

    public static final String URL = "https://raw.githubusercontent.com/" + Updater.REPO + "/main/client.json";

    /** The last announcement you were shown, so each one shows once. Not on any page. */
    private static final TextOption SEEN = new TextOption("updates.seenAnnouncement", "", "", "");

    /** The last client.json read (fetched, or saved from the Staff page), or an empty object. */
    private static volatile JsonObject current = new JsonObject();
    /** Waiting to be applied on the game thread. */
    private static volatile JsonObject pending;
    private static volatile long fetchedAt;

    public static JsonObject current() { return current.deepCopy(); }

    public static long fetchedAt() { return fetchedAt; }

    public static void init() {
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Vantage remote config");
            t.setDaemon(true);
            return t;
        });
        try {
            Kept.load();
            vantage.ui.MenuEdits.useLive(Kept.menu);
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't read the kept menu words", t);
        }
        ex.scheduleWithFixedDelay(() -> {
            vantage.net.Quiet.waitForBreak(5 * 60_000);
            fetch();
        }, 2, 5 * 60, TimeUnit.SECONDS);
    }

    /** Fetch again now (after the Staff page saved, say). */
    public static void refresh() {
        Thread t = new Thread(Remote::fetch, "Vantage remote config");
        t.setDaemon(true);
        t.start();
    }

    /** One client for every fetch: each new one starts its own threads, which then hang around until collected. */
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    /** A JSON file on main as every player reads it; null when it isn't there (or says nothing). */
    static JsonObject read(String file) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://raw.githubusercontent.com/" + Updater.REPO + "/main/" + file + "?t=" + System.currentTimeMillis() / 60000))
                .timeout(Duration.ofSeconds(15)).header("User-Agent", "Vantage").GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 404) return null;
        if (res.statusCode() != 200) throw new java.io.IOException("GitHub said " + res.statusCode());
        return JsonParser.parseString(res.body()) instanceof JsonObject o && o.size() > 0 ? o : null;
    }

    private static void fetch() {
        try {
            DefaultProfile.fetch();
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't fetch the default profile, trying again later", t);
        }
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(URL + "?t=" + System.currentTimeMillis() / 60000))
                    .timeout(Duration.ofSeconds(15)).header("User-Agent", "Vantage").GET().build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 404) { use(new JsonObject()); return; } // no client.json: nothing locked
            if (res.statusCode() != 200) return;
            JsonElement j = JsonParser.parseString(res.body());
            if (j.isJsonObject() && !Kept.outdated(j.getAsJsonObject(), System.currentTimeMillis())) use(j.getAsJsonObject());
        } catch (Throwable t) {
            Vantage.LOG.debug("couldn't fetch Vantage's client.json, keeping the last one", t);
        }
    }

    /**
     * The menu's words from last time, so the old names don't show until GitHub answers, and the client.json files
     * the owner just replaced: GitHub keeps handing those out for some minutes, which put the old names back for a
     * while (1.3.14-beta.26).
     */
    static final class Kept {
        private Kept() {}

        static final long STALE_MS = 10 * 60_000;
        static JsonElement menu;
        /** Replaced versions, and until when they're not believed. */
        static final java.util.List<JsonObject> replaced = new java.util.ArrayList<>();
        static long until;

        private static java.nio.file.Path file() { return Settings.dir().resolve("menu-words.json"); }

        static synchronized boolean outdated(JsonObject j, long now) {
            if (now >= until) replaced.clear();
            return replaced.contains(j);
        }

        static synchronized void replace(JsonObject before, JsonObject after, long now) {
            if (now >= until) replaced.clear();
            if (before.size() > 0 && !replaced.contains(before)) replaced.add(before.deepCopy());
            replaced.remove(after);   // put back to how it was: that one counts again
            until = now + STALE_MS;
        }

        static synchronized void load() throws java.io.IOException {
            if (!java.nio.file.Files.exists(file())) return;
            if (!(JsonParser.parseString(java.nio.file.Files.readString(file())) instanceof JsonObject o)) return;
            menu = o.get("menu");
            until = o.get("until") instanceof JsonElement u && u.isJsonPrimitive() ? u.getAsLong() : 0;
            if (o.get("replaced") instanceof com.google.gson.JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject r) replaced.add(r);
            if (System.currentTimeMillis() >= until) replaced.clear();
        }

        /** Writes it when the words changed or something was replaced. */
        static synchronized void save(JsonElement now, boolean always) {
            if (!always && java.util.Objects.equals(menu, now)) return;
            menu = now;
            JsonObject o = new JsonObject();
            if (now != null) o.add("menu", now.deepCopy());
            if (!replaced.isEmpty()) {
                o.addProperty("until", until);
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                replaced.forEach(a::add);
                o.add("replaced", a);
            }
            String text = o.toString();
            vantage.data.Io.run(() -> {
                try {
                    java.nio.file.Files.createDirectories(Settings.dir());
                    java.nio.file.Files.writeString(file(), text);
                } catch (java.io.IOException e) {
                    Vantage.LOG.debug("couldn't keep the menu words", e);
                }
            });
        }
    }

    /** Takes the client.json that was just saved to GitHub from this game. Game thread. */
    public static void saved(JsonObject j) {
        JsonObject p = pending;
        Kept.replace(p != null ? p : current, j, System.currentTimeMillis());
        Kept.save(j.get("menu"), true);
        use(j);
    }

    /** Takes a new client.json; applied on the next game tick. */
    public static void use(JsonObject j) {
        fetchedAt = System.currentTimeMillis();
        pending = j;
    }

    private static long appliedAt;
    /** The live content the locks were last worked out with. */
    private static int builtLive = -1;

    /** Game thread, every tick. */
    public static void tick(Minecraft mc) {
        JsonObject j = pending;
        long now = System.currentTimeMillis();
        if (j != null) {
            pending = null;
            current = j;
            applyLocks(j);
            vantage.ui.MenuEdits.useLive(j.get("menu"));
            Kept.save(j.get("menu"), false);
            appliedAt = now;
        } else if (now - appliedAt > 30_000 || builtLive != Live.revision()) {
            applyLocks(current); // locks with an end time run out, and your role can change
            appliedAt = now;
        }
        DefaultProfile.tick();
        announce(mc);
        minVersion(mc);
        maintenanceNotice(mc);
        partnerNotice(mc);
    }

    // ------------------------------------------------------------------ owner extras in client.json

    /** True when this name is in the client.json list under this key ("betas", ...). */
    public static boolean listed(String key, String name) {
        if (name == null || !(current.get(key) instanceof com.google.gson.JsonArray a)) return false;
        for (JsonElement e : a) if (e.isJsonPrimitive() && e.getAsString().equalsIgnoreCase(name)) return true;
        return false;
    }

    /**
     * Maintenance mode ("maintenance": {"text", "until", "id"}): a notice for everyone, and online features (check-in,
     * staff tools, leaderboard) pause for players. Staff keep them. Null when off or over.
     */
    public static String maintenance() {
        if (!(current.get("maintenance") instanceof JsonObject m)) return null;
        if (m.get("until") instanceof JsonElement u && u.isJsonPrimitive() && u.getAsLong() > 0 && System.currentTimeMillis() > u.getAsLong()) return null;
        String t = str(m, "text");
        return t == null ? "Overglow's online features are paused for maintenance." : t;
    }

    /** Online features are paused for you: maintenance and you're not staff. */
    public static boolean paused() {
        return maintenance() != null && (Hub.asPlayer || !vantage.badge.Roles.isStaff(vantage.badge.Roles.mine()));
    }

    private static String toldMaintenance;

    private static void maintenanceNotice(Minecraft mc) {
        if (mc.player == null) return;
        String t = maintenance();
        if (t == null || t.equals(toldMaintenance)) return;
        toldMaintenance = t;
        Mc.chat(Component.literal("\u00a75[Overglow] \u00a7e\u00a7lMaintenance\u00a7r\u00a7f " + t));
    }

    /** The partner name for a server address ("partners": {"play.example.net": "Example"}), or null. */
    public static String partner(String ip) {
        if (ip == null || !(current.get("partners") instanceof JsonObject p)) return null;
        String host = ip.toLowerCase(java.util.Locale.ROOT).replaceFirst(":\\d+$", "");
        for (var e : p.entrySet()) {
            String k = e.getKey().toLowerCase(java.util.Locale.ROOT);
            if (host.equals(k) || host.endsWith("." + k)) {
                String n = e.getValue().isJsonPrimitive() ? e.getValue().getAsString().trim() : "";
                return n.isEmpty() ? e.getKey() : n;
            }
        }
        return null;
    }

    private static Object toldPartnerFor;

    private static void partnerNotice(Minecraft mc) {
        var conn = mc.getConnection();
        if (mc.player == null || conn == null || conn == toldPartnerFor) return;
        toldPartnerFor = conn;
        var sd = mc.getCurrentServer();
        String p = sd == null ? null : partner(sd.ip);
        if (p != null) Mc.chat(Component.literal("\u00a75[Overglow] \u00a7d\u2726 " + p + " is an Overglow partner server."));
    }

    /**
     * Cosmetics the owner gave out ("cosmetics": {"Name": ["theme:gold", "crosshair:crown"]}) or unlocked for
     * everyone for a while ("giveaway": {"items": [...], "until": ms}).
     */
    public static boolean hasCosmetic(String item) {
        String me = Minecraft.getInstance().getUser().getName();
        if (current.get("cosmetics") instanceof JsonObject c) {
            for (var e : c.entrySet()) {
                if (!e.getKey().equalsIgnoreCase(me) || !(e.getValue() instanceof com.google.gson.JsonArray a)) continue;
                for (JsonElement i : a) if (i.isJsonPrimitive() && i.getAsString().equalsIgnoreCase(item)) return true;
            }
        }
        if (current.get("giveaway") instanceof JsonObject g && g.get("items") instanceof com.google.gson.JsonArray a) {
            long until = g.get("until") instanceof JsonElement u && u.isJsonPrimitive() ? u.getAsLong() : 0;
            if (until == 0 || System.currentTimeMillis() < until)
                for (JsonElement i : a) if (i.isJsonPrimitive() && i.getAsString().equalsIgnoreCase(item)) return true;
        }
        return Live.given(item) || !Hub.asPlayer && vantage.badge.Roles.mine() == vantage.badge.Roles.Role.OWNER;
    }

    /** One lock, however it was written. */
    public record Lock(JsonElement value, boolean soft, java.util.List<String> mc, boolean playersOnly, String below,
                       long until, String note, java.util.List<String> allow) {
        public Lock(JsonElement value, boolean soft, java.util.List<String> mc, boolean playersOnly, String below, long until, String note) {
            this(value, soft, mc, playersOnly, below, until, note, java.util.List.of());
        }

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            o.add("value", value);
            if (soft) o.addProperty("mode", "default");
            if (!mc.isEmpty()) {
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                mc.forEach(a::add);
                o.add("mc", a);
            }
            if (playersOnly) o.addProperty("who", "players");
            if (below != null) o.addProperty("below", below);
            if (until > 0) o.addProperty("until", until);
            if (note != null) o.addProperty("note", note);
            if (allow != null && !allow.isEmpty()) {
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                allow.forEach(a::add);
                o.add("allow", a);
            }
            return o;
        }

        /** Whether it reaches this client right now. */
        public boolean applies() {
            if (!live()) return false;
            // the whitelist: players named here are left out of the lock (a feature only they keep)
            if (allow != null && !allow.isEmpty()) {
                String me = Minecraft.getInstance().getUser().getName();
                for (String n : allow) if (n.equalsIgnoreCase(me)) return false;
            }
            return !playersOnly || Hub.asPlayer || !vantage.badge.Roles.isStaff(vantage.badge.Roles.mine());
        }

        /** Whether it's on at all right now for this version, whoever it's for. */
        public boolean live() {
            if (until > 0 && System.currentTimeMillis() > until) return false;
            if (!mc.isEmpty() && !mc.contains(Updater.mcBuild())) return false;
            return below == null || Updater.newer(below, Vantage.VERSION);
        }

        public static Lock parse(JsonElement e) {
            if (e == null || e.isJsonNull()) return null;
            if (!(e instanceof JsonObject o)) return new Lock(e, false, java.util.List.of(), false, null, 0, null, java.util.List.of());
            if (!o.has("value")) return null;
            java.util.List<String> mc = new java.util.ArrayList<>();
            if (o.get("mc") instanceof com.google.gson.JsonArray a) for (JsonElement m : a) if (m.isJsonPrimitive()) mc.add(m.getAsString());
            long until = o.get("until") instanceof JsonElement u && u.isJsonPrimitive() ? u.getAsLong() : 0;
            java.util.List<String> allow = new java.util.ArrayList<>();
            if (o.get("allow") instanceof com.google.gson.JsonArray a) for (JsonElement m : a) if (m.isJsonPrimitive()) allow.add(m.getAsString());
            return new Lock(o.get("value"), "default".equals(str(o, "mode")), mc, "players".equals(str(o, "who")),
                    str(o, "below"), until, str(o, "note"), allow);
        }
    }

    static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        if (e == null || !e.isJsonPrimitive()) return null;
        String s = e.getAsString().trim();
        return s.isEmpty() ? null : s;
    }

    private static void applyLocks(JsonObject j) {
        builtLive = Live.revision();
        JsonObject locks = Live.withLocks(j.get("locks") instanceof JsonObject o ? o : new JsonObject());
        for (Option<?> o : Settings.all()) {
            if (o == SEEN || o == Prefs.Updates.AUTO_UPDATE) continue; // never lock anyone out of turning updates off
            Lock l = null;
            try {
                l = Lock.parse(locks.get(o.id));
            } catch (Throwable t) {
                Vantage.LOG.debug("bad lock for {}", o.id, t);
            }
            boolean was = o.locked();
            if (l == null || !l.applies()) o.lock(null, false, null);
            else o.lock(l.value(), l.soft(), l.note());
            if (was != o.locked()) Settings.markDirty();
        }
        Locks.use(locks);
    }

    /** The announcement's text, or null for none. */
    public static String announcement() {
        if (!(current.get("announcement") instanceof JsonObject a)) return null;
        JsonElement t = a.get("text");
        if (t == null || !t.isJsonPrimitive()) return null;
        String s = t.getAsString().trim();
        return s.isEmpty() ? null : s;
    }

    private static String announcementId() {
        if (!(current.get("announcement") instanceof JsonObject a)) return "";
        JsonElement id = a.get("id");
        return id != null && id.isJsonPrimitive() ? id.getAsString() : String.valueOf(announcement());
    }

    private static void announce(Minecraft mc) {
        if (mc.player == null || !Prefs.Updates.ANNOUNCEMENTS.on()) return;
        String text = announcement();
        if (text == null || !(current.get("announcement") instanceof JsonObject a)) return;
        String id = announcementId();
        if (id.equals(SEEN.get())) return;
        // expired, or for another Minecraft version: never shown
        if (a.get("until") instanceof JsonElement u && u.isJsonPrimitive() && u.getAsLong() > 0 && System.currentTimeMillis() > u.getAsLong()) return;
        if (a.get("mc") instanceof com.google.gson.JsonArray ma && !ma.isEmpty()) {
            boolean mine = false;
            for (JsonElement m : ma) if (m.isJsonPrimitive() && m.getAsString().equals(Updater.mcBuild())) mine = true;
            if (!mine) return;
        }
        SEEN.set(id);
        Mc.chat(Component.literal("§5[Overglow] §d§lNews§r§f " + text));
        if ("screen".equals(str(a, "style"))) {
            Mc.title(Component.literal("Overglow").withStyle(st -> st.withColor(0x22C3E6).withBold(true)), Component.literal(text));
        }
    }

    private static String toldMin;
    /** The min_version last compared with this version, and whether this version is older: compared once, not every tick. */
    private static String checkedMin;
    private static boolean belowMin;

    /** Clients older than "min_version" are asked to update once per version, and checked for one straight away. */
    private static void minVersion(Minecraft mc) {
        if (mc.player == null) return;
        String min = str(current, "min_version");
        if (min == null || min.equals(toldMin)) return;
        if (!min.equals(checkedMin)) {
            checkedMin = min;
            belowMin = Updater.newer(min, Vantage.VERSION);
        }
        if (!belowMin) return;
        toldMin = min;
        String why = str(current, "min_text");
        Mc.chat(Component.literal("§5[Overglow] §cThis Overglow is out of date. §f"
                + (why != null ? why : "Please update to " + min + " or newer.")
                + (Prefs.Updates.AUTO_UPDATE.i() != 2 ? " Open Settings > General > Check for updates." : "")));
        // "min_force": the owner forces the update, so it downloads even for players who only get told
        boolean force = current.get("min_force") instanceof JsonElement f && f.isJsonPrimitive() && f.getAsBoolean();
        if (Prefs.Updates.AUTO_UPDATE.i() == 0 || force) Updater.forced();
        if (force) Mc.chat(Component.literal("\u00a75[Overglow] \u00a7fThe Overglow team requires this update: it's downloading now and installs when you close Minecraft."));
    }

    /** Every locked setting and the value it's locked to. */
    public static Map<String, JsonElement> locks() {
        Map<String, JsonElement> out = new java.util.TreeMap<>();
        if (current.get("locks") instanceof JsonObject o) for (var e : o.entrySet()) out.put(e.getKey(), e.getValue());
        return out;
    }
}
