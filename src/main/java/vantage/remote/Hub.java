package vantage.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import vantage.Vantage;
import vantage.badge.Roles;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Store;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Vantage's online side, on the check-in server (presence/ in the repo): signing in, private messages, staff chat,
 * popups, blocks, reports, config pushes, live view requests and the leaderboard.
 * <p>
 * Signing in uses the game's chat signing key: Mojang signed its public key with your UUID, and the private key
 * signs a code from the server (nothing secret leaves the game). The server checks both signatures with Mojang's
 * published keys. So nobody can use staff tools or read your messages by pretending to be you. Roles still come
 * from roles.json, and what each staff role can do is set by the owner on the Staff page.
 */
public final class Hub {
    private Hub() {}

    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    // sign-in
    private static volatile String token;
    private static volatile long tokenExp;
    private static volatile String role = "member";
    private static volatile Set<String> perms = Set.of();
    private static volatile long nextTry;
    private static volatile String signInStatus = "signing in automatically...";
    /** The account the token belongs to (no dashes), so switching accounts signs in again. */
    private static volatile String tokenFor;
    /** Failed automatic sign-ins in a row, for the wait before the next try. */
    private static volatile int fails;
    /** Goes up with every sign-in, so cached staff answers from before it are asked again. */
    private static volatile int signIns;
    private static final java.util.concurrent.atomic.AtomicBoolean signing = new java.util.concurrent.atomic.AtomicBoolean();

    // what the last check-in said about you
    private static volatile JsonObject ban;
    private static volatile String tierOverride;
    private static volatile boolean tierHidden;

    // wins and losses not yet sent for the leaderboard
    private static long scoredUpTo = Store.SESSION_START;
    private static long sendingUpTo;
    private static volatile List<FightRecord> sendingWins = List.of();

    // staff chat
    private static volatile long chatSeen = -1;
    private static volatile long chatLatest;
    private static long lastChatPoll;
    private static final List<JsonObject> chatLines = new ArrayList<>();
    /** The Staff page's chat tab is open: poll faster. */
    public static volatile boolean chatOpen;

    // staff member you can reply to
    private static volatile String replyTo, replyName;

    // live view: the staff member who asked, the request id, until when, and when we last sent
    private static volatile String specId, specBy;
    private static volatile long specUntil, specSent;
    private static volatile boolean specOn;

    /** Pushed settings waiting for you to apply them, by id. */
    private static final java.util.Map<String, JsonObject> pushes = new java.util.concurrent.ConcurrentHashMap<>();
    /** Popups and pushes already shown, so each shows once. */
    private static final Set<String> shown = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // ------------------------------------------------------------------ sign-in

    public static boolean signedIn() { return token != null && System.currentTimeMillis() < tokenExp && sameAccount(); }

    /** True while the token belongs to the account the game is using now. */
    private static boolean sameAccount() {
        try {
            return tokenFor == null || tokenFor.equals(Minecraft.getInstance().getUser().getProfileId().toString().replace("-", ""));
        } catch (Throwable e) {
            return true;
        }
    }

    private static java.util.UUID account;

    /** The account switcher can change who you are: then forget what belonged to the last account. Game thread. */
    private static void checkAccount(Minecraft mc) {
        java.util.UUID now = mc.getUser().getProfileId();
        if (now.equals(account)) return;
        boolean switched = account != null;
        account = now;
        if (!switched) return;
        token = null;
        role = "member";
        perms = Set.of();
        nextTry = 0;
        fails = 0;
        tierOverride = null;
        tierHidden = false;
        scoredUpTo = sendingUpTo = System.currentTimeMillis(); // the last account's fights aren't this one's points
    }

    /** True while an automatic sign-in is running. */
    public static boolean signing() { return signing.get(); }

    /** Counts sign-ins, so cached answers made with an older one can be refreshed. */
    public static int signIns() { return signIns; }

    /** The owner looks at Vantage the way a player sees it: no staff role, tools or cosmetics until it's turned off or the game restarts. */
    public static volatile boolean asPlayer;

    /** Why your staff tools are off (signed out by the owner, or everyone's are paused), or null. */
    private static volatile String out;

    public static String staffOff() { return out; }

    public static String token() { return signedIn() ? token : null; }

    public static String role() { return role; }

    /** True when your signed-in role may do this (the owner can do everything). */
    public static boolean can(String perm) { return !asPlayer && signedIn() && (perms.contains("owner") || perms.contains(perm)); }

    public static boolean owner() { return !asPlayer && signedIn() && perms.contains("owner"); }

    /** Vantage staff: listed as staff in roles.json, or given a staff role by your automatic sign-in. */
    public static boolean isStaff() {
        if (asPlayer || out != null) return false;
        if (Roles.isStaff(Roles.mine())) return true;
        String r = role;
        return signedIn() && (r != null && Set.of("owner", "manager", "dev", "admin", "mod").contains(r) || !perms.isEmpty());
    }

    /** What your sign-in lets you use, for the Staff page. */
    public static Set<String> perms() { return signedIn() && !asPlayer ? perms : Set.of(); }

    public static String status() { return signInStatus; }

    private static String base() {
        String url = Roles.presenceUrl();
        if (url == null) return null;
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /** The check-in server's address, for the phone page. */
    public static String address() { return base() == null ? "" : base(); }

    /**
     * Signs in on a background thread with whatever Minecraft account the game is using, when not signed in, soon to
     * expire, or after switching accounts. Runs by itself every tick, so nobody has to press anything. Safe to call often.
     */
    public static void ensureSignedIn() {
        long now = System.currentTimeMillis();
        if (token != null && !sameAccount()) { token = null; role = "member"; perms = Set.of(); nextTry = 0; fails = 0; }
        if (signedIn() && tokenExp - now > 30 * 60_000L) return;
        if (now < nextTry || base() == null) return;
        signIn();
    }

    /** Signs in now (again) and says how it went in chat: the Retry button and /vantage signin. */
    public static void signInAndTell() {
        nextTry = 0;
        tellResult = true;
        signIn();
    }

    private static volatile boolean tellResult;

    /** Signs in now (again). */
    public static void signIn() {
        if (!signing.compareAndSet(false, true)) return;
        // a failed sign-in waits before the next try: 30 seconds, then 2, 5 and 10 minutes
        long[] wait = {30_000L, 120_000L, 300_000L, 600_000L};
        nextTry = System.currentTimeMillis() + wait[Math.min(fails, wait.length - 1)];
        Thread t = new Thread(() -> {
            try {
                String b = base();
                if (b == null) throw new IllegalStateException("no check-in server set");
                Minecraft mc = Minecraft.getInstance();
                var user = mc.getUser();
                String name = user.getName();
                JsonObject start = new JsonObject();
                start.addProperty("name", name);
                JsonObject r = post(b + "/auth/start", start);
                String sid = r.get("sid").getAsString();
                JsonObject ok = signWithKey(mc, b, name, sid);
                tokenFor = user.getProfileId().toString().replace("-", "");
                token = ok.get("tok").getAsString();
                tokenExp = ok.get("exp").getAsLong();
                role = ok.has("role") ? ok.get("role").getAsString() : "member";
                perms = readPerms(ok.get("perms"));
                signInStatus = "signed in as " + ok.get("name").getAsString() + " (" + role + ")"
                        + (ok.has("note") ? ", " + ok.get("note").getAsString() : "");
                nextTry = 0;
                fails = 0;
                signIns++;
                vantage.badge.Presence.soon();
            } catch (Throwable e) {
                fails++;
                signInStatus = "couldn't sign in: " + msg(e) + " (trying again by itself)";
                Vantage.LOG.debug("Vantage sign-in failed", e);
            } finally {
                signing.set(false);
                boolean tell = tellResult;
                tellResult = false;
                String st = signInStatus;
                Minecraft.getInstance().execute(() -> {
                    if (tell) Mc.chat(Component.literal("\u00a75[Overglow] \u00a7fStaff tools: " + st + "."));
                    if (Mc.screen() instanceof vantage.ui.MenuScreen ms) ms.requestRebuild();
                });
            }
        }, "Vantage sign-in");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Proves you own the account with the game's chat signing key: Mojang signed its public key with your UUID, and
     * the private key signs the server's code. Nothing secret leaves the game. Check-in server thread.
     */
    private static JsonObject signWithKey(Minecraft mc, String b, String name, String sid) throws Exception {
        var kp = mc.getProfileKeyPairManager().prepareKeyPair().get(30, java.util.concurrent.TimeUnit.SECONDS)
                .orElseThrow(() -> new IllegalStateException("your game has no signing key (offline account, or Mojang's key service is down)"));
        var d = kp.publicKey().data();
        java.security.Signature sg = java.security.Signature.getInstance("SHA256withRSA");
        sg.initSign(kp.privateKey());
        sg.update(("vantage-sign-in:" + sid).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var enc = java.util.Base64.getEncoder();
        JsonObject a = new JsonObject();
        a.addProperty("name", name);
        a.addProperty("sid", sid);
        a.addProperty("pc", install());
        a.addProperty("uuid", mc.getUser().getProfileId().toString().replace("-", ""));
        a.addProperty("exp", d.expiresAt().toEpochMilli());
        a.addProperty("pub", enc.encodeToString(d.key().getEncoded()));
        a.addProperty("ksig", enc.encodeToString(d.keySignature()));
        a.addProperty("sig", enc.encodeToString(sg.sign()));
        return post(b + "/auth/key", a);
    }

    /** A random name for this copy of the game, made once; it says nothing about the PC. */
    private static String install() {
        String had = Prefs.Community.INSTALL.get();
        if (had.matches("[0-9a-f]{32}")) return had;
        String made = java.util.UUID.randomUUID().toString().replace("-", "");
        Prefs.Community.INSTALL.set(made);
        return made;
    }

    public static JsonObject args(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String k = (String) kv[i];
            if (kv[i + 1] instanceof Boolean b) o.addProperty(k, b);
            else if (kv[i + 1] instanceof Number n) o.addProperty(k, n);
            else if (kv[i + 1] instanceof JsonElement e) o.add(k, e);
            else if (kv[i + 1] != null) o.addProperty(k, kv[i + 1].toString());
        }
        return o;
    }

    private static Set<String> readPerms(JsonElement e) {
        Set<String> out = new HashSet<>();
        if (e instanceof JsonArray a) for (JsonElement p : a) if (p.isJsonPrimitive()) out.add(p.getAsString());
        return Set.copyOf(out);
    }

    public static String msg(Throwable e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    /** POSTs JSON and returns the answer; an {"error"} answer or a bad status throws with the server's words. */
    static JsonObject post(String url, JsonObject body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                .header("content-type", "application/json").header("User-Agent", "Vantage")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        JsonObject o;
        try {
            JsonElement j = JsonParser.parseString(res.body());
            o = j.isJsonObject() ? j.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            throw new IllegalStateException("the server said " + res.statusCode() + " (is it updated? see presence/DEPLOY.md)");
        }
        if (res.statusCode() == 401) { token = null; nextTry = 0; fails = 0; }
        if (o.has("error") && o.has("pin")) throw new PinNeeded(o.get("error").getAsString());
        if (o.has("error")) throw new IllegalStateException(o.get("error").getAsString());
        if (res.statusCode() != 200) throw new IllegalStateException("the server said " + res.statusCode());
        return o;
    }

    /** The server wants the owner's PIN before it does this. */
    private static final class PinNeeded extends IllegalStateException {
        PinNeeded(String why) { super(why); }
    }

    /** A staff action waiting for your PIN: why it's asked, and what to do once it's typed. */
    public record PinAsk(String why, Consumer<String> with) {}

    public static volatile PinAsk pinAsk;

    /** Calls a staff tool on a background thread; the answer (or {"error": ...}) comes back on the game thread. */
    public static void staff(String action, JsonObject args, Consumer<JsonObject> done) {
        call("/staff", action, args, done);
    }

    /** Calls a player endpoint (/report, /reply, /board ...) with your sign-in. */
    public static void call(String path, String action, JsonObject args, Consumer<JsonObject> done) {
        JsonObject body = args == null ? new JsonObject() : args.deepCopy();
        boolean open = "/board".equals(path) || "/crash".equals(path) || "/live".equals(path);   // these work without signing in
        Thread t = new Thread(() -> {
            JsonObject out;
            try {
                String b = base();
                if (b == null) throw new IllegalStateException("no check-in server set in roles.json");
                if (!signedIn() && !open) {
                    signInNowBlocking();
                    if (!signedIn()) throw new IllegalStateException(signInStatus);
                }
                if (token != null) body.addProperty("tok", token);
                if (action != null) body.addProperty("do", action);
                out = post(b + path, body);
            } catch (PinNeeded e) {
                Minecraft.getInstance().execute(() -> {
                    pinAsk = new PinAsk(msg(e), pin -> {
                        pinAsk = null;
                        body.addProperty("pin", pin);
                        call(path, action, body, done);
                    });
                    if (Mc.screen() instanceof vantage.ui.MenuScreen ms) {
                        ms.toast("Type your PIN at the top of the Staff page.");
                        ms.requestRebuild();
                    }
                });
                return;
            } catch (Throwable e) {
                out = new JsonObject();
                out.addProperty("error", msg(e));
            }
            JsonObject r = out;
            if (done != null) Minecraft.getInstance().execute(() -> done.accept(r));
        }, "Vantage " + (action != null ? action : path));
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ betas (only the server decides who gets them)

    /** The newest beta for this Minecraft version ({"v", "size", "sha", "parts"}, without "v" when there's none) and the "pulled" ones. Background threads only. */
    static JsonObject beta() throws Exception { return post(base() + "/beta/latest", betaAsk()); }

    private static JsonObject betaAsk() {
        if (base() == null) throw new IllegalStateException("no check-in server set in roles.json");
        if (!signedIn()) signInNowBlocking();
        if (!signedIn()) throw new IllegalStateException(signInStatus);
        JsonObject o = new JsonObject();
        o.addProperty("tok", token);
        o.addProperty("mc", Updater.mcBuild());
        return o;
    }

    /** Downloads that beta piece by piece and checks it's whole. */
    static void betaJar(JsonObject beta, java.nio.file.Path to) throws Exception {
        var sha = java.security.MessageDigest.getInstance("SHA-256");
        try (var out = java.nio.file.Files.newOutputStream(to)) {
            for (int i = 0; i < beta.get("parts").getAsInt(); i++) {
                JsonObject ask = betaAsk();
                ask.addProperty("v", beta.get("v").getAsString());
                ask.addProperty("i", i);
                HttpResponse<byte[]> res = HTTP.send(HttpRequest.newBuilder(URI.create(base() + "/beta/part")).timeout(Duration.ofSeconds(60))
                        .header("content-type", "application/json").header("User-Agent", "Vantage")
                        .POST(HttpRequest.BodyPublishers.ofString(ask.toString())).build(), HttpResponse.BodyHandlers.ofByteArray());
                if (res.statusCode() != 200) throw new IllegalStateException("the beta download stopped (" + res.statusCode() + ")");
                sha.update(res.body());
                out.write(res.body());
            }
        }
        if (!java.util.HexFormat.of().formatHex(sha.digest()).equals(beta.get("sha").getAsString())) {
            java.nio.file.Files.deleteIfExists(to);
            throw new IllegalStateException("the beta didn't arrive whole, try again");
        }
    }

    private static void signInNowBlocking() {
        nextTry = 0;
        signIn();
        for (int i = 0; i < 200 && signing.get(); i++) {
            try { Thread.sleep(100); } catch (InterruptedException e) { return; }
        }
    }

    // ------------------------------------------------------------------ check-in

    /** Adds your sign-in, version, vanish, stats and new wins to a check-in. Game thread. */
    public static void fillSync(JsonObject body, Minecraft mc) {
        ensureSignedIn();
        String t = token();
        if (t != null) body.addProperty("tok", t);
        body.addProperty("name", mc.getUser().getName());
        String v = Vantage.VERSION;
        int plus = v.indexOf('+');
        body.addProperty("v", plus >= 0 ? v.substring(0, plus) : v);
        body.addProperty("mc", Updater.mcBuild());
        if (Prefs.Updates.VANISH.on() && Roles.isStaff(Roles.mine())) body.addProperty("vanish", true);
        int show = Prefs.Community.SHOW.i();
        body.addProperty("fs", show);
        var sd = mc.getCurrentServer();
        if (show == 2 && sd != null) body.addProperty("srv", sd.ip);
        if (!Prefs.Community.CAPE.get().isEmpty()) body.addProperty("cape", Prefs.Community.CAPE.get());
        if (Live.waving()) body.addProperty("wave", true);
        if (!Prefs.Community.WINGS.get().isEmpty()) body.addProperty("wings", Prefs.Community.WINGS.get());
        if (Prefs.Tweaks.SHARE_TIER.on()) {
            int[] all = Store.record(false);
            JsonObject st = new JsonObject();
            st.addProperty("f", all.length > 0 ? all[0] + all[1] + (all.length > 2 ? all[2] : 0) : 0);
            st.addProperty("w", all.length > 0 ? all[0] : 0);
            st.addProperty("l", all.length > 1 ? all[1] : 0);
            body.add("st", st);
        }
        if (t != null) {
            int w = 0, l = 0;
            List<FightRecord> wins = new ArrayList<>();
            long upTo = scoredUpTo, settled = System.currentTimeMillis() - 20_000;   // a late message can still change newer results
            for (FightRecord f : Store.fights()) {
                if (f.start <= scoredUpTo || f.start + f.durationMs > settled) continue;
                if (f.result == FightRecord.WIN) { w++; wins.add(f); }
                else if (f.result == FightRecord.LOSS) l++;
                upTo = Math.max(upTo, f.start);
            }
            sendingUpTo = upTo;
            sendingWins = wins;
            if (w > 0) body.addProperty("fw", Math.min(w, 20));
            if (l > 0) body.addProperty("fl", Math.min(l, 20));
        }
    }

    /** Reads what a check-in answered beyond who's online. Check-in thread. */
    public static void readSync(JsonObject j) {
        if (sendingUpTo > scoredUpTo) scoredUpTo = sendingUpTo;
        ban = j.get("ban") instanceof JsonObject b ? b : null;
        if (j.get("self") instanceof JsonObject s) {
            tierOverride = s.get("tier") instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsString() : null;
            tierHidden = s.has("hidetier") && s.get("hidetier").getAsBoolean();
        }
        if (j.has("role")) role = j.get("role").getAsString();
        if (j.has("perms")) perms = readPerms(j.get("perms"));
        out = Remote.str(j, "out");
        List<FightRecord> wins = sendingWins;
        sendingWins = List.of();
        if (Live.bool(j, "keep") && !wins.isEmpty()) Minecraft.getInstance().execute(() -> Boards.keep(wins));
        if (Live.bool(j, "msg")) Minecraft.getInstance().execute(Chats::soon);
        Live.version(Live.num(j, "lv"));
        Live.people(j);
        if (j.get("chat") instanceof JsonElement c && c.isJsonPrimitive()) chatLatest = c.getAsLong();
        List<JsonObject> msgs = new ArrayList<>();
        if (j.get("inbox") instanceof JsonArray in) for (JsonElement e : in) if (e instanceof JsonObject o) msgs.add(o);
        if (j.get("bc") instanceof JsonArray bc) for (JsonElement e : bc) if (e instanceof JsonObject o) { o.addProperty("k", "bc"); msgs.add(o); }
        if (j.get("pushAll") instanceof JsonObject p) msgs.add(p);
        if (!msgs.isEmpty()) Minecraft.getInstance().execute(() -> msgs.forEach(Hub::receive));
    }

    // ------------------------------------------------------------------ what you're told

    /** Your block, if staff blocked you: {"scope": "online"|"all"|"board", "reason", "until"}. */
    public static JsonObject ban() { return ban; }

    /** Blocked from every Vantage feature (HUD and menu). */
    public static boolean blockedAll() {
        JsonObject b = ban;
        return b != null && "all".equals(Remote.str(b, "scope"));
    }

    /** Blocked from online features (check-in, tiers, leaderboard, reports). */
    public static boolean blockedOnline() {
        JsonObject b = ban;
        return b != null && !"board".equals(Remote.str(b, "scope"));
    }

    /** Your tier as set by the owner, or null. */
    public static String tierOverride() { return tierOverride; }

    /** The owner reset your tier: it isn't shown to anyone. */
    public static boolean tierHidden() { return tierHidden; }

    private static String seenKey(String kind, String id) { return kind + ":" + id; }

    private static boolean seenBefore(String key) {
        if (shown.contains(key)) return true;
        String saved = Prefs.Updates.HUB_SEEN.get();
        for (String s : saved.split(",")) if (s.equals(key)) { shown.add(key); return true; }
        return false;
    }

    /** Already shown to you before. */
    static boolean seen(String key) { return seenBefore(key); }

    /** True the first time, and remembered from then on. */
    static boolean seenOnce(String key) {
        if (seenBefore(key)) return false;
        markSeen(key);
        return true;
    }

    private static void markSeen(String key) {
        shown.add(key);
        List<String> keep = new ArrayList<>(List.of(Prefs.Updates.HUB_SEEN.get().split(",")));
        keep.removeIf(String::isBlank);
        keep.add(key);
        while (keep.size() > 120) keep.remove(0);
        Prefs.Updates.HUB_SEEN.set(String.join(",", keep));
        Settings.save();
    }

    private static MutableComponent tag() { return Component.literal("\u00a75[Overglow] "); }

    private static MutableComponent button(String label, int color, String command, String hover) {
        return Component.literal("[" + label + "]").withStyle(Style.EMPTY.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
    }

    /** Game thread. */
    private static void receive(JsonObject m) {
        String k = Remote.str(m, "k");
        if (k == null) return;
        switch (k) {
            case "dm" -> {
                String from = Remote.str(m, "from");
                replyTo = Remote.str(m, "fu");
                replyName = from;
                Mc.chat(tag().append(Component.literal("\u00a7d" + from + (m.has("staff") ? " \u00a77(Overglow staff)" : "") + " \u00a77\u2192 you: \u00a7f"
                        + Remote.str(m, "text") + " ")).append(Component.literal("[Reply]").withStyle(Style.EMPTY.withColor(0x55FFFF).withBold(true)
                        .withClickEvent(new ClickEvent.SuggestCommand("/overglow r "))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Reply with /overglow r <message>"))))));
            }
            case "sys" -> { Chats.friendsSoon(); Mc.chat(tag().append(Component.literal("\u00a7f" + Remote.str(m, "text")))); }
            case "alert" -> Mc.chat(tag().append(Component.literal("\u00a7e\u00a7lAlert\u00a7r\u00a7f " + Remote.str(m, "text"))));
            case "warn" -> {
                String text = Remote.str(m, "text");
                Mc.chat(tag().append(Component.literal("\u00a7c\u00a7lWarning from the Overglow team\u00a7r\u00a7f " + text)));
                Mc.title(Component.literal("Warning").withStyle(st -> st.withColor(0xFF5555).withBold(true)), Component.literal(text));
            }
            case "duel" -> Live.duel(Remote.str(m, "n"), Remote.str(m, "text"));
            case "ask" -> {   // a party invite or a duel
                String id = Remote.str(m, "id"), what = Remote.str(m, "what");
                if (id == null || what == null) return;
                if (what.equals("party")) Community.soon(); else Chats.duelsSoon();
                Mc.chat(tag().append(Component.literal("\u00a7f" + Remote.str(m, "text") + " "))
                        .append(button("Accept", 0x55FF55, "/vantage hub " + what + "yes " + id, "Say yes"))
                        .append(Component.literal(" "))
                        .append(button("No thanks", 0xAAAAAA, "/vantage hub " + what + "no " + id, "Say no")));
            }
            case "bc" -> {
                String id = Remote.str(m, "id");
                if (id == null || seenBefore(seenKey("bc", id)) || !Prefs.Updates.ANNOUNCEMENTS.on()) return;
                if (Minecraft.getInstance().player == null) return; // shown at the next check-in in a world
                markSeen(seenKey("bc", id));
                String text = Remote.str(m, "text");
                Mc.chat(Component.literal("\u00a75[Overglow] \u00a7d\u00a7lNews\u00a7r\u00a7f " + text));
                if ("screen".equals(Remote.str(m, "style")))
                    Mc.title(Component.literal("Overglow").withStyle(st -> st.withColor(0x22C3E6).withBold(true)), Component.literal(text));
            }
            case "push" -> {
                String id = Remote.str(m, "id");
                if (id == null || seenBefore(seenKey("push", id))) return;
                if (Minecraft.getInstance().player == null) return;
                markSeen(seenKey("push", id));
                pushes.put(id, m);
                int n = m.get("settings") instanceof JsonObject s ? s.size() : 0;
                Mc.chat(tag().append(Component.literal("\u00a7f" + Remote.str(m, "from") + " from the Overglow team sent you \u00a7b"
                        + Remote.str(m, "label") + "\u00a7f (" + vantage.ui.Theme.count(n, "setting") + "). "))
                        .append(button("Apply", 0x55FF55, "/vantage hub apply " + id, "Use these settings. Your old ones are saved so you can undo."))
                        .append(Component.literal(" "))
                        .append(button("No thanks", 0xAAAAAA, "/vantage hub ignore " + id, "Keep your own settings")));
            }
            case "spec" -> {
                String id = Remote.str(m, "id");
                if (id == null) return;
                specId = id;
                specBy = Remote.str(m, "from");
                specOn = false;
                specUntil = System.currentTimeMillis() + 5 * 60_000L;
                Mc.chat(tag().append(Component.literal("\u00a7f" + specBy + " (Overglow staff) asks to see your live stats for a few minutes "
                        + "(health, armour, held item, FPS, ping, CPS and your current fight). Nothing else is shared. "))
                        .append(button("Allow", 0x55FF55, "/vantage hub allow " + id, "Share for up to 5 minutes. /overglow hub stop ends it."))
                        .append(Component.literal(" "))
                        .append(button("Deny", 0xFF5555, "/vantage hub deny " + id, "Don't share")));
            }
            default -> { }
        }
    }

    /** /vantage hub apply|ignore|allow|deny|stop <id>. */
    public static String command(String what, String id) {
        switch (what) {
            case "apply" -> {
                JsonObject m = pushes.remove(id);
                if (m == null || !(m.get("settings") instanceof JsonObject s)) return "That push is gone.";
                return "Applied " + vantage.ui.Theme.count(applySettings(s), "setting") + ". /overglow hub undo puts yours back.";
            }
            case "ignore" -> { pushes.remove(id); return "Kept your own settings."; }
            case "undo" -> { return undoPush(); }
            case "partyyes", "partyno", "duelyes", "duelno" -> {
                boolean party = what.startsWith("party"), no = what.endsWith("no");
                Live.act(party ? "party_join" : "duel_answer", args("id", id, "no", no), r -> {
                    if (r.has("error")) Live.say("\u00a7f" + r.get("error").getAsString() + ".");
                    else if (!no && party) { Community.joined(); Live.say("\u00a7aYou're in the party. \u00a7fTalk with /overglow p <message>."); }
                    else if (!no) { Live.dueling(Remote.str(r, "with")); Live.say("\u00a7aDuel accepted. \u00a7fFight whenever you're both ready."); }
                });
                return no ? "Said no." : "Accepting...";
            }
            case "allow" -> {
                if (!id.equals(specId)) return "That request ended.";
                specOn = true;
                specSent = 0;
                return "Sharing your live stats with " + specBy + " for up to 5 minutes. /overglow hub stop ends it.";
            }
            case "deny", "stop" -> {
                String sid = specId;
                boolean was = specOn;
                specOn = false;
                specId = null;
                if (sid != null) {
                    JsonObject b = new JsonObject();
                    b.addProperty("id", sid);
                    b.addProperty("deny", true);
                    call("/spectate/push", null, b, null);
                }
                return was ? "Stopped sharing." : "Said no.";
            }
            default -> { return "Unknown."; }
        }
    }

    private static JsonObject undo;

    /** Applies pushed settings (only values each setting accepts), keeping your old ones for undo. Game thread. */
    public static int applySettings(JsonObject s) {
        JsonObject before = new JsonObject();
        int n = 0;
        for (Option<?> o : Settings.all()) {
            if (!s.has(o.id) || o == Prefs.Updates.AUTO_UPDATE || o == Prefs.Updates.MOD_MODE || o.id.startsWith("staff.")) continue;
            before.add(o.id, o.toJson());
            try {
                o.fromJson(s.get(o.id));
                n++;
            } catch (Throwable t) {
                o.fromJson(before.get(o.id));
            }
        }
        undo = before;
        Settings.markDirty();
        Settings.save();
        return n;
    }

    private static String undoPush() {
        if (undo == null) return "Nothing to undo.";
        for (Option<?> o : Settings.all()) if (undo.has(o.id)) try { o.fromJson(undo.get(o.id)); } catch (Throwable ignored) {}
        undo = null;
        Settings.markDirty();
        Settings.save();
        return "Your settings are back.";
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        checkAccount(mc);
        ensureSignedIn();
        Push.tick(mc);
        if (crashFix != null && mc.player != null) {
            Live.say("\u00a7fAbout your last crash: \u00a7e" + crashFix);
            crashFix = null;
        }
        // staff chat: every 5 seconds while the chat tab is open, every 20 with live staff chat on
        if (can("chat")) {
            boolean open = chatOpen && Mc.screen() instanceof vantage.ui.MenuScreen;
            long gap = open ? 5_000 : Prefs.Updates.STAFF_CHAT.on() ? 20_000 : -1;
            boolean news = chatLatest > chatSeen && chatSeen >= 0;
            if ((gap > 0 && now - lastChatPoll > gap) || (news && now - lastChatPoll > 5_000) || chatSeen < 0 && now - lastChatPoll > 60_000) {
                lastChatPoll = now;
                pollChat();
            }
        }
        // live view: send your stats every 3 seconds while you allow it
        if (specOn && specId != null) {
            if (now > specUntil) { specOn = false; specId = null; Mc.chat(tag().append("\u00a77Stopped sharing your live stats.")); }
            else if (now - specSent > 3_000 && mc.player != null) {
                specSent = now;
                JsonObject b = new JsonObject();
                b.addProperty("id", specId);
                b.add("data", LiveStats.snapshot(mc));
                call("/spectate/push", null, b, r -> { if (r.has("stop") && specOn) { specOn = false; specId = null; } });
            }
        }
    }

    private static volatile boolean polling;

    private static void pollChat() {
        if (polling) return;
        polling = true;
        JsonObject a = new JsonObject();
        a.addProperty("since", Math.max(0, chatSeen));
        staff("chat_read", a, r -> {
            polling = false;
            if (!(r.get("lines") instanceof JsonArray lines)) return;
            boolean first = chatSeen < 0;
            String me = Minecraft.getInstance().getUser().getName();
            for (JsonElement e : lines) {
                if (!(e instanceof JsonObject o)) continue;
                long id = o.get("id").getAsLong();
                if (id <= chatSeen) continue;
                chatSeen = id;
                synchronized (chatLines) {
                    chatLines.add(o);
                    while (chatLines.size() > 100) chatLines.remove(0);
                }
                if (!first && !me.equalsIgnoreCase(Remote.str(o, "n")) && Prefs.Updates.STAFF_CHAT.on())
                    Mc.chat(Component.literal("\u00a7c[Staff] \u00a7f" + Remote.str(o, "n") + "\u00a77: \u00a7f" + Remote.str(o, "text")));
            }
            if (chatSeen < 0) chatSeen = 0;
            if (Mc.screen() instanceof vantage.ui.MenuScreen ms) ms.requestRebuild();
        });
    }

    public static List<JsonObject> chatLines() {
        synchronized (chatLines) { return List.copyOf(chatLines); }
    }

    /** Sends a staff chat line. */
    public static void sendChat(String text, Consumer<String> done) {
        JsonObject a = new JsonObject();
        a.addProperty("text", text);
        staff("chat_send", a, r -> {
            lastChatPoll = 0;
            pollChat();
            if (done != null) done.accept(r.has("error") ? r.get("error").getAsString() : null);
        });
    }

    /** /vantage r: answers the last staff member who messaged you. */
    public static void reply(String text, Consumer<String> done) {
        if (replyTo == null) { done.accept("Nobody from the Overglow team has messaged you this session."); return; }
        JsonObject a = new JsonObject();
        a.addProperty("to", replyTo);
        a.addProperty("text", text);
        String to = replyName;
        call("/reply", null, a, r -> done.accept(r.has("error") ? "Couldn't send: " + r.get("error").getAsString() : "To " + to + ": " + text));
    }

    /** Sends a report (cheat, bug, player) or feedback. */
    public static void report(String kind, String target, String text, Consumer<String> done) { report(kind, target, text, null, done); }

    /** replay: the id of a replay you shared, as evidence, or null. */
    public static void report(String kind, String target, String text, String replay, Consumer<String> done) {
        if (blockedOnline()) { done.accept("You're blocked from Overglow's online features."); return; }
        JsonObject a = new JsonObject();
        a.addProperty("kind", kind);
        if (target != null) a.addProperty("target", target);
        a.addProperty("text", text);
        if (replay != null) a.addProperty("replay", replay);
        a.addProperty("v", Vantage.VERSION);
        a.addProperty("mc", Updater.mcBuild());
        var sd = Minecraft.getInstance().getCurrentServer();
        if (sd != null && ("cheat".equals(kind) || "player".equals(kind))) a.addProperty("server", sd.ip);
        call("/report", null, a, r -> done.accept(r.has("error") ? "Couldn't send: " + r.get("error").getAsString()
                : "feedback".equals(kind) ? "Thanks! Your feedback went to the Overglow team." : "Thanks! Overglow staff will look at it."));
    }

    // ------------------------------------------------------------------ crash reports

    /**
     * Sends the newest crash report that mentions Vantage, once, at start-up, if you allow it (Settings). Only the
     * description and the stack trace go, with your user folder taken out.
     */
    private static String crashFix;

    public static void sendCrashReports() {
        if (!Prefs.Updates.CRASH_REPORTS.on()) return;
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(30_000);
                java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("crash-reports");
                if (!java.nio.file.Files.isDirectory(dir) || base() == null) return;
                java.nio.file.Path newest = null;
                try (var files = java.nio.file.Files.list(dir)) {
                    for (java.nio.file.Path p : (Iterable<java.nio.file.Path>) files::iterator) {
                        if (!p.getFileName().toString().endsWith(".txt")) continue;
                        if (newest == null || java.nio.file.Files.getLastModifiedTime(p).compareTo(java.nio.file.Files.getLastModifiedTime(newest)) > 0) newest = p;
                    }
                }
                if (newest == null) return;
                String name = newest.getFileName().toString();
                if (name.equals(Prefs.Updates.CRASH_SENT.get())) return;
                long age = System.currentTimeMillis() - java.nio.file.Files.getLastModifiedTime(newest).toMillis();
                String all = java.nio.file.Files.readString(newest);
                Minecraft.getInstance().execute(() -> { Prefs.Updates.CRASH_SENT.set(name); Settings.save(); });
                if (age > 7 * 86_400_000L || !all.contains("vantage")) return;
                StringBuilder out = new StringBuilder();
                boolean in = false;
                int lines = 0;
                for (String line : all.split("\n")) {
                    if (line.startsWith("Description:")) in = true;
                    if (in && line.startsWith("A detailed walkthrough")) break;
                    if (in) { out.append(line).append('\n'); if (++lines > 80) break; }
                }
                String home = System.getProperty("user.home");
                String text = out.toString();
                if (home != null && !home.isBlank()) text = text.replace(home, "~");
                text = text.replace(Minecraft.getInstance().getUser().getName(), "<you>");
                JsonObject b = new JsonObject();
                b.addProperty("text", text);
                b.addProperty("v", Vantage.VERSION);
                b.addProperty("mc", Updater.mcBuild());
                JsonObject r = post(base() + "/crash", b);
                String fix = Remote.str(r, "fix");   // the owner wrote down what helps with this one
                if (fix != null) Minecraft.getInstance().execute(() -> crashFix = fix);
            } catch (Throwable e) {
                Vantage.LOG.debug("couldn't send the crash report", e);
            }
        }, "Vantage crash report");
        t.setDaemon(true);
        t.start();
    }
}
