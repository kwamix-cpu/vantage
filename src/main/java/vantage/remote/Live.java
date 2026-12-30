package vantage.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.badge.Roles;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Store;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * What the owner writes in game for players (1.3.15-beta.4): switches, server rules, guides, tips, looks, themes, capes,
 * polls, giveaways and the rest, kept on the check-in server (presence/src/more.js). The server only sends what's meant
 * for you, and says at each check-in whether something changed, so it's asked for again only then. The last answer is
 * kept on disk, so the menu has it before the server answers.
 */
public final class Live {
    private Live() {}

    private static volatile JsonObject now = new JsonObject();
    private static volatile Map<String, List<JsonObject>> cols = Map.of();
    private static volatile Map<String, Roles.Tag> tags = Map.of();
    private static volatile Map<String, Temp> temp = Map.of();
    private static volatile Set<String> verified = Set.of();
    /** Players around you whose cape waves, as the check-in server says. */
    private static volatile Set<UUID> waves = Set.of();
    private static volatile Map<UUID, String> clans = Map.of(), capes = Map.of(), wings = Map.of();
    /** Unreleased capes and wings that players around you wear, by id. They come with the check-in and are never in your own list. */
    private static volatile Map<String, JsonObject> looks = Map.of();
    private static volatile long version = -1, wanted = -1;
    private static volatile boolean asking;
    private static long nextAsk;
    private static int signIns = -1;
    /** Goes up with new content, so locks and open menus are worked out again. */
    private static volatile int revision;

    private record Temp(Roles.Role role, long until) {}

    public static int revision() { return revision; }

    // ------------------------------------------------------------------ getting it

    private static Path file() { return Settings.dir().resolve("live.json"); }

    public static void init() {
        try {
            if (Files.exists(file()) && JsonParser.parseString(Files.readString(file())) instanceof JsonObject o) take(o, false);
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't read the kept live content", e);
        }
    }

    /** The version the server has, from a check-in. Any thread. */
    static void version(long v) { wanted = v; }

    /** Asks again as soon as it can (after you did something that changes it). */
    public static void soon() {
        version = -1;
        nextAsk = 0;
    }

    public static void tick(Minecraft mc) {
        long t = System.currentTimeMillis();
        if (signIns != Hub.signIns()) {   // signed in: some of it is only for you
            signIns = Hub.signIns();
            version = -1;
        }
        if (nextAsk == 0) nextAsk = t + 1;
        boolean stale = version < 0 || version != wanted && wanted >= 0 || t - askedAt > 30 * 60_000L;
        if (stale && !asking && t >= nextAsk && !Hub.signing()) ask();
        joined(mc);
        duelSaid(mc);
        usage();
    }

    private static long askedAt;

    private static void ask() {
        asking = true;
        askedAt = System.currentTimeMillis();
        nextAsk = askedAt + 60_000;
        JsonObject a = new JsonObject();
        a.addProperty("mc", Updater.mcBuild());
        Hub.call("/live", null, a, r -> {
            asking = false;
            if (r.has("error") || !r.has("c")) return;
            nextAsk = System.currentTimeMillis() + 5_000;
            take(r, true);
        });
    }

    private static void take(JsonObject o, boolean fresh) {
        Map<String, List<JsonObject>> m = new HashMap<>();
        if (o.get("c") instanceof JsonObject c) for (var e : c.entrySet()) {
            List<JsonObject> rows = new ArrayList<>();
            if (e.getValue() instanceof JsonArray a) for (JsonElement x : a) if (x instanceof JsonObject j) rows.add(j);
            m.put(e.getKey(), List.copyOf(rows));
        }
        cols = Map.copyOf(m);
        Map<String, Roles.Tag> tg = new HashMap<>();
        if (o.get("tags") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject t && Remote.str(t, "n") != null && Remote.str(t, "text") != null)
            tg.putIfAbsent(low(Remote.str(t, "n")), new Roles.Tag(Remote.str(t, "text"), color(t, "color", 0xFFFFFF), vantage.badge.RoleLook.of(Remote.str(t, "text"), color(t, "color", 0xFFFFFF), t.get("look") instanceof JsonObject l ? l : null)));
        Map<Roles.Role, vantage.badge.RoleLook> lk = new java.util.EnumMap<>(Roles.Role.class);
        if (o.get("rl") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject t) for (Roles.Role r : Roles.Role.values())
            if (r.key.equals(Remote.str(t, "base"))) lk.putIfAbsent(r, vantage.badge.RoleLook.of(t.get("look") instanceof JsonObject l && bool(l, "word") ? str(t, "text") : "", color(t, "color", r.color), t.get("look") instanceof JsonObject l ? l : null));
        roleLooks = lk;
        tags = Map.copyOf(tg);
        Map<String, Temp> tp = new HashMap<>();
        if (o.get("temp") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject t && Remote.str(t, "n") != null)
            for (Roles.Role r : Roles.Role.values()) if (r.key.equals(Remote.str(t, "role"))) tp.put(low(Remote.str(t, "n")), new Temp(r, num(t, "until")));
        temp = Map.copyOf(tp);
        Set<String> v = new HashSet<>();
        for (JsonObject x : all("verified")) v.add(low(str(x, "name")));
        verified = Set.copyOf(v);
        now = o;
        revision++;
        if (!fresh) return;
        version = num(o, "v");
        if (wanted < 0) wanted = version;
        String text = o.toString();
        vantage.data.Io.run(() -> {
            try {
                Files.createDirectories(Settings.dir());
                Files.writeString(file(), text);
            } catch (java.io.IOException e) {
                Vantage.LOG.debug("couldn't keep the live content", e);
            }
        });
        language();
        if (Mc.screen() instanceof vantage.ui.MenuScreen ms) ms.requestRebuild();
    }

    /** Clan tags and capes of the players around you. Check-in thread. */
    static void people(JsonObject j) {
        Community.inParty(bool(j, "party"));
        clans = people(j, "clans", clans);
        Map<String, JsonObject> l = new HashMap<>();
        if (j.get("looks") instanceof JsonObject o) for (var e : o.entrySet())
            if (e.getValue() instanceof JsonObject c) l.put(e.getKey(), c.equals(looks.get(e.getKey())) ? looks.get(e.getKey()) : c);   // the same one stays the same object: it's painted already
        looks = Map.copyOf(l);
        capes = people(j, "capes", capes);
        wings = people(j, "wings", wings);
        Set<UUID> w = new HashSet<>();
        if (j.get("waves") instanceof JsonArray a) for (JsonElement e : a) if (e.isJsonPrimitive() && vantage.badge.Presence.id(e.getAsString()) instanceof UUID id) w.add(id);
        waves = Set.copyOf(w);
        if (j.has("fresh")) version = -1;
    }

    private static Map<UUID, String> people(JsonObject j, String key, Map<UUID, String> was) {
        Map<UUID, String> out = new HashMap<>();
        if (j.get(key) instanceof JsonObject o) for (var e : o.entrySet()) {
            UUID id = vantage.badge.Presence.id(e.getKey());
            if (id != null && e.getValue().isJsonPrimitive()) out.put(id, e.getValue().getAsString());
        }
        return out.equals(was) ? was : Map.copyOf(out);
    }

    // ------------------------------------------------------------------ reading it

    public static String str(JsonObject o, String k) {
        String s = o == null ? null : Remote.str(o, k);
        return s == null ? "" : s;
    }

    public static long num(JsonObject o, String k) {
        try {
            return o != null && o.get(k) instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsLong() : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public static boolean bool(JsonObject o, String k) { return o != null && o.get(k) instanceof JsonElement e && e.isJsonPrimitive() && e.getAsBoolean(); }

    /** "#22C3E6" as 0x22C3E6, or def. */
    public static int color(JsonObject o, String k, int def) {
        try {
            return Integer.parseInt(str(o, k).replace("#", ""), 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String low(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }

    private static boolean running(JsonObject o) {
        long t = System.currentTimeMillis(), until = num(o, "until");
        return num(o, "from") <= t && (until == 0 || t < until);
    }

    /** Everything in this list that's on now. */
    public static List<JsonObject> all(String col) {
        List<JsonObject> rows = cols.get(col);
        if (rows == null) return List.of();
        for (JsonObject o : rows) if (!running(o)) return rows.stream().filter(Live::running).toList();
        return rows;
    }

    public static JsonObject byId(String col, String id) {
        if (id == null || id.isEmpty()) return null;
        for (JsonObject o : all(col)) if (id.equals(str(o, "id"))) return o;
        return null;
    }

    /** The top of the answer: points, invite, ach, done, cos, upd, groups... */
    public static JsonObject top() { return now; }

    public static JsonObject updates() { return now.get("upd") instanceof JsonObject o ? o : new JsonObject(); }

    public static boolean applyOpen() { return bool(now, "apply"); }

    public static Roles.Tag tag(String name) { return name == null || tags.isEmpty() ? null : tags.get(low(name)); }

    private static volatile Map<Roles.Role, vantage.badge.RoleLook> roleLooks = Map.of();

    /** The look the owner gave one of Vantage's own roles, or null. */
    public static vantage.badge.RoleLook look(Roles.Role r) { return r == null || roleLooks.isEmpty() ? null : roleLooks.get(r); }

    /** A role given for a while, or null. */
    public static Roles.Role role(String name) {
        if (name == null || temp.isEmpty()) return null;
        Temp t = temp.get(low(name));
        return t == null || t.until < System.currentTimeMillis() ? null : t.role;
    }

    public static boolean verified(String name) { return name != null && !verified.isEmpty() && verified.contains(low(name)); }

    public static String clan(UUID id) { return id == null ? null : clans.get(id); }

    /** Given to you by the server: a code, a prize, a challenge ("theme:gold"). */
    public static boolean given(String item) {
        if (now.get("cos") instanceof JsonArray a) for (JsonElement e : a)
            if (e instanceof JsonObject c && item.equalsIgnoreCase(str(c, "item")) && (num(c, "until") == 0 || num(c, "until") > System.currentTimeMillis())) return true;
        return false;
    }

    // ------------------------------------------------------------------ capes

    /** The cape this player shows: yours as picked, others' as their check-in said. Null for none. */
    public static JsonObject cape(UUID id) {
        return id == null || !Prefs.Community.CAPES.on() ? null : worn(id, "capes", Prefs.Community.CAPE.get(), capes);
    }

    /** The wings this player shows, the same way. */
    public static JsonObject wings(UUID id) {
        return id == null || !Prefs.Community.SHOW_WINGS.on() ? null : worn(id, "wings", Prefs.Community.WINGS.get(), wings);
    }

    /** You're verified and didn't turn your cape's wave off. */
    public static boolean waving() { return Prefs.Community.WAVE.on() && verified(Minecraft.getInstance().getUser().getName()); }

    /** Whether this player's Vantage cape waves: yours as you set it, others' as their check-in said. */
    public static boolean waves(UUID id) { return id != null && (mine(id) ? waving() : waves.contains(id)); }

    /** It's you. On a server without Mojang accounts you have another id than your own. */
    private static boolean mine(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        return mc.getUser() != null && id.equals(mc.getUser().getProfileId()) || mc.player != null && id.equals(mc.player.getUUID());
    }

    private static JsonObject worn(UUID id, String list, String mine, Map<UUID, String> others) {
        if (mine(id)) {
            JsonObject c = byId(list, mine);
            return bool(c, "own") ? c : null;
        }
        String c = others.get(id);
        if (c == null) return null;
        JsonObject released = byId(list, c);
        return released != null ? released : looks.get(c);
    }

    // ------------------------------------------------------------------ switches, rules and lock presets

    private static String host;

    private static boolean here(String rule) {
        String r = low(rule).trim(), h = host;
        return !r.isEmpty() && h != null && (h.equals(r) || h.endsWith("." + r));
    }

    /** Locks from switches, the rules of the server you're on and lock presets, on top of client.json's. */
    static JsonObject withLocks(JsonObject locks) {
        if (cols.isEmpty()) return locks;
        JsonObject out = locks.deepCopy();
        for (JsonObject p : all("presets")) if (p.get("set") instanceof JsonObject set) for (var e : set.entrySet()) out.add(e.getKey(), e.getValue());
        for (JsonObject f : all("flags")) off(out, str(f, "target"), str(f, "text"));
        for (JsonObject r : all("rules")) if (here(str(r, "host")))
            for (String id : str(r, "off").split(",")) off(out, id.trim(), str(r, "text").isEmpty() ? "Not allowed on this server" : str(r, "text"));
        return out;
    }

    private static void off(JsonObject out, String id, String note) {
        if (id.isEmpty()) return;
        JsonObject l = new JsonObject();
        l.addProperty("value", false);
        if (!note.isEmpty()) l.addProperty("note", note);
        out.add(id, l);
    }

    // ------------------------------------------------------------------ joining a server

    private static Object toldFor;

    private static void joined(Minecraft mc) {
        var conn = mc.getConnection();
        var sd = conn == null ? null : mc.getCurrentServer();
        String h = sd == null || sd.ip == null ? null : low(sd.ip).replaceFirst(":\\d+$", "");
        if (!java.util.Objects.equals(h, host)) {
            host = h;
            revision++;   // its rules start or stop
        }
        if (mc.player == null || conn == null || conn == toldFor) return;
        toldFor = conn;
        for (JsonObject n : all("notices")) if (here(str(n, "host"))) say("\u00a7f" + str(n, "text"));
        for (JsonObject r : all("rules")) if (here(str(r, "host"))) {
            List<String> names = new ArrayList<>();
            for (String id : str(r, "off").split(",")) names.add(nameOf(id.trim()));
            names.removeIf(String::isEmpty);
            if (!names.isEmpty()) say("\u00a7fOff on this server: \u00a7e" + String.join(", ", names) + "\u00a7f. " + str(r, "text"));
        }
        for (JsonObject f : all("flags")) if (!str(f, "text").isEmpty()) {
            String key = "flag:" + str(f, "id");
            if (Hub.seenOnce(key)) say("\u00a7e" + nameOf(str(f, "target")) + "\u00a7f is off for now: " + str(f, "text"));
        }
    }

    /** What a setting, page or mod id is called in the menu. */
    public static String nameOf(String id) {
        if (id.equals(Locks.PAGE + "Locker")) return "Cosmetics";   // renamed in 1.3.17
        if (id.startsWith(Locks.PAGE) || id.startsWith(Locks.MOD)) return id.substring(id.indexOf(':') + 1);
        for (Option<?> o : Settings.all()) if (o.id.equals(id)) {
            if (id.startsWith("hud.") && id.endsWith(".enabled"))
                for (var m : vantage.hud.Hud.MODULES) if (m.enabled == o) return m.name;
            return o.label.isEmpty() ? id : o.label;
        }
        return id;
    }

    public static void say(String text) { Mc.chat(Component.literal("\u00a75[Overglow] " + text)); }

    // ------------------------------------------------------------------ fights: tips, the coach, duels, sounds

    /** A fight started: one of the owner's coach lines for it, or null. */
    public static String coachLine(String when) {
        List<JsonObject> fit = new ArrayList<>();
        for (JsonObject c : all("coach")) if (when.equals(str(c, "when")) || when.equals("start") && str(c, "when").isEmpty()) fit.add(c);
        return fit.isEmpty() ? null : str(fit.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(fit.size())), "text");
    }

    public static String tip(String when) {
        List<JsonObject> fit = new ArrayList<>();
        for (JsonObject c : all("tips")) if (when.equals(str(c, "when")) || str(c, "when").isEmpty()) fit.add(c);
        if (fit.isEmpty()) return null;
        return str(fit.get((int) ((System.currentTimeMillis() / 20_000) % fit.size())), "text");
    }

    /** Opponents you agreed to duel, and when. */
    private static final Map<String, Long> duels = new java.util.concurrent.ConcurrentHashMap<>();

    public static void dueling(String name) { duels.put(low(name), System.currentTimeMillis()); }

    /** Game thread, once a fight is saved with its result. */
    public static void fightEnded(FightRecord r) {
        if (r.result == FightRecord.WIN) SoundPacks.kill();
        if (r.result == FightRecord.LOSS && Prefs.Community.TIPS.on()) {
            String t = tip("loss");
            if (t != null) say("\u00a7bTip: \u00a7f" + t);
        }
        if (r.result != FightRecord.WIN && r.result != FightRecord.LOSS || r.opponent == null) return;
        Boards.fightEnded();
        Long since = duels.get(low(r.opponent));
        if (since != null && System.currentTimeMillis() - since < 3_600_000L) {
            duels.remove(low(r.opponent));
            act("duel_result", Hub.args("opp", r.opponent, "won", r.result == FightRecord.WIN), null);
        }
        challenges();
    }

    /** Fights or wins since midnight UTC, which is when the daily challenges change. */
    public static int today(String stat) {
        long start = System.currentTimeMillis() / 86_400_000L * 86_400_000L;
        int n = 0;
        for (FightRecord f : Store.fights()) if (f.start >= start && (stat.equals("wins") ? f.result == FightRecord.WIN : f.result == FightRecord.WIN || f.result == FightRecord.LOSS)) n++;
        return n;
    }

    public static boolean done(String challenge) {
        if (now.get("done") instanceof JsonArray a) for (JsonElement e : a) if (e.getAsString().equals(challenge)) return true;
        return false;
    }

    private static long triedAt;

    /** For the Rewards tab: a challenge you had already done when it was added counts too. */
    public static void checkChallenges() {
        if (System.currentTimeMillis() - triedAt < 30_000) return;
        triedAt = System.currentTimeMillis();
        challenges();
    }

    private static void challenges() {
        if (!Hub.signedIn()) return;
        for (JsonObject c : all("challenges")) {
            int have = today(str(c, "stat"));
            String id = str(c, "id");
            if (done(id) || have < num(c, "amount")) continue;
            act("challenge", Hub.args("id", id, "val", have), r -> {
                if (r.has("error")) return;
                say("\u00a7aChallenge done: \u00a7f" + str(c, "name") + (str(r, "item").isEmpty() ? "" : ". You got a cosmetic!"));
                soon();
            });
        }
    }

    // ------------------------------------------------------------------ doing things

    /** One of the player actions on the server ({"error"} when it didn't work). Answers on the game thread. */
    public static void act(String what, JsonObject args, Consumer<JsonObject> done) {
        JsonObject a = args == null ? new JsonObject() : args;
        a.addProperty("mc", Updater.mcBuild());
        Hub.call("/do", what, a, done);
    }

    // ------------------------------------------------------------------ the menu's language

    private static volatile Map<String, String> words = Map.of();
    private static String wordsFor = "";

    /** The word in the language you picked, or null. */
    public static String word(String s) { return words.isEmpty() ? null : words.get(s); }

    /** Loads the picked language's words. Game thread. */
    public static void language() {
        String want = Prefs.Community.LANGUAGE.get();
        if (want.isEmpty()) { words = Map.of(); wordsFor = ""; return; }
        if (want.equals(wordsFor)) return;
        wordsFor = want;
        JsonObject a = new JsonObject();
        a.addProperty("lang", want);
        a.addProperty("mc", Updater.mcBuild());
        Hub.call("/live", null, a, r -> {
            if (!(r.get("words") instanceof JsonObject w)) { wordsFor = ""; return; }
            Map<String, String> m = new HashMap<>();
            for (var e : w.entrySet()) if (e.getValue().isJsonPrimitive() && !e.getValue().getAsString().isBlank()) m.put(e.getKey(), e.getValue().getAsString().replace('\u00a7', ' '));
            words = Map.copyOf(m);
            if (Mc.screen() instanceof vantage.ui.MenuScreen ms) ms.requestRebuild();
        });
    }

    // ------------------------------------------------------------------ the welcome and What's new pages

    /** The page to show before the menu, once each: a welcome, or what's new in this version. Null for none. */
    public static JsonObject unread() {
        for (JsonObject w : all("welcome")) if (!Hub.seen("page:" + str(w, "id"))) return w;
        String mine = Vantage.VERSION.replaceFirst("\\+.*$", "");
        for (JsonObject n : all("news")) if ((str(n, "v").isEmpty() || mine.equals(str(n, "v"))) && !Hub.seen("page:" + str(n, "id"))) return n;
        return null;
    }

    public static void read(JsonObject page) { Hub.seenOnce("page:" + str(page, "id")); }

    private static volatile String duelNews;

    private static void duelSaid(Minecraft mc) {
        if (duelNews == null || mc.player == null) return;
        say(duelNews);
        duelNews = null;
    }

    static void duel(String name, String text) {
        dueling(name);
        duelNews = "\u00a7a" + text;
    }

    // ------------------------------------------------------------------ which features are used

    private static boolean usageSent;
    private static long started = System.currentTimeMillis();

    /** Once a week: which Vantage mods are on and which settings were changed. The server only adds them to totals. */
    private static void usage() {
        if (usageSent || System.currentTimeMillis() - started < 5 * 60_000L || !Hub.signedIn() || Hub.blockedOnline()) return;
        usageSent = true;
        if (!Prefs.Community.USAGE.on()) return;
        if (!Prefs.Community.USAGE_TOLD.on()) {   // said first; counted from the next time you play
            Prefs.Community.USAGE_TOLD.set(true);
            Settings.save();
            say("\u00a7fOverglow now counts which of its mods are on and which settings get changed, so we know what to improve. "
                    + "The totals don't say who. Turn it off in Settings > General > Privacy.");
            return;
        }
        JsonArray mods = new JsonArray(), set = new JsonArray();
        for (var m : vantage.hud.Hud.MODULES) if (m.enabled.own() && !m.id.startsWith("custom")) mods.add(m.name);
        for (Option<?> o : Settings.all()) if (!o.label.isEmpty() && !o.isDefault() && !o.id.startsWith("staff.") && set.size() < 300) set.add(o.id);
        act("usage", Hub.args("mods", mods, "set", set), null);
    }
}
