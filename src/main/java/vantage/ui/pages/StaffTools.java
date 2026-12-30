package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.remote.Hub;
import vantage.remote.SharedReplays;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The Staff page's online tools, run on the check-in server with your Mojang-checked sign-in: the dashboard, staff
 * chat, popups, every Vantage player online, messages, live view, tiers, blocks, reports, shared replays, the
 * leaderboard and events, role permissions and limits, and the audit log. What shows depends on what your role may do.
 */
final class StaffTools {
    private StaffTools() {}

    // ------------------------------------------------------------------ answers from the server

    private static final Map<String, JsonObject> got = new HashMap<>();
    private static final Map<String, Long> gotAt = new HashMap<>();
    private static final Set<String> busy = new HashSet<>();
    private static int cachedFor = -1;

    /** The last answer for this action (null until it comes), asking again when it's older than maxAge. */
    static JsonObject get(String action, JsonObject args, long maxAgeMs) {
        if (cachedFor != Hub.signIns()) { // answers made before this sign-in (like "sign in again") are asked again
            cachedFor = Hub.signIns();
            got.clear();
            gotAt.clear();
        }
        String key = action + (args == null ? "" : args.toString());
        Long at = gotAt.get(key);
        long now = System.currentTimeMillis();
        if (!busy.contains(key) && (at == null || now - at > maxAgeMs)) {
            busy.add(key);
            gotAt.put(key, now);
            Hub.staff(action, args, r -> {
                busy.remove(key);
                got.put(key, r);
                rebuild();
            });
        }
        due(gotAt.getOrDefault(key, now), maxAgeMs);
        return got.get(key);
    }

    /** Chats, live views and other answers that are only good for seconds are asked for again while you look at them. */
    static void due(long askedAt, long maxAgeMs) {
        if (maxAgeMs <= 20_000) MenuScreen.due(askedAt + maxAgeMs + 1);
    }

    /** Asks for fresh answers next time. */
    static void stale(String action) {
        if (action.equals("board")) boardAt = 0;
        gotAt.keySet().removeIf(k -> k.startsWith(action));
    }

    /** You said no to the PIN: what waited for it may be asked again. */
    static void forgetBusy() { busy.clear(); }

    static void rebuild() {
        if (Mc.screen() instanceof MenuScreen ms) ms.requestRebuild();
    }

    /** Runs a staff action, toasts the result, and refreshes the given answers. */
    static void act(MenuScreen s, String action, JsonObject args, String ok, String... refresh) {
        Hub.staff(action, args, r -> {
            if (r.has("error")) s.toast("Couldn't: " + r.get("error").getAsString());
            else s.toast(r.has("pending") && r.get("pending").getAsBoolean() ? "Sent to the owner to approve." : ok);
            for (String a : refresh) stale(a);
            rebuild();
        });
    }

    static JsonObject args(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            Object v = kv[i + 1];
            String k = (String) kv[i];
            if (v == null) continue;
            if (v instanceof Boolean b) o.addProperty(k, b);
            else if (v instanceof Number n) o.addProperty(k, n);
            else if (v instanceof JsonElement e) o.add(k, e);
            else o.addProperty(k, v.toString());
        }
        return o;
    }

    static String str(JsonObject o, String k) {
        if (o == null || !(o.get(k) instanceof JsonElement e) || !e.isJsonPrimitive()) return "";
        return e.getAsString();
    }

    static long num(JsonObject o, String k) {
        try {
            return o != null && o.get(k) instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsLong() : 0;
        } catch (Exception ex) {
            return 0;
        }
    }

    static String ago(long at) {
        if (at <= 0) return "";
        long m = (System.currentTimeMillis() - at) / 60000;
        if (m < 1) return "just now";
        if (m < 60) return m + " min ago";
        if (m < 48 * 60) return (m / 60) + "h ago";
        return Theme.count(m / 1440, "day") + " ago";
    }

    static String until(long at) {
        if (at <= 0) return "forever";
        long m = (at - System.currentTimeMillis()) / 60000;
        if (m <= 0) return "ended";
        if (m < 60) return "for " + m + " min";
        if (m < 48 * 60) return "for " + (m / 60) + "h";
        return "for " + Theme.count(m / 1440, "day");
    }

    /** True (and draws a card saying so) while the automatic sign-in hasn't finished yet. */
    static boolean needSignIn(MenuScreen s, Layout l) {
        if (Hub.signedIn()) return false;
        l.card("Signing in", null);
        signInRows(s, l);
        l.end();
        return true;
    }

    /** Your sign-in status, with Retry only when it failed. */
    static void signInRows(MenuScreen s, Layout l) {
        String account = Minecraft.getInstance().getUser().getName();
        l.add(new Widgets.InfoRow(account, Hub.status(), () -> Hub.signedIn() ? "Signed in" : Hub.signing() ? "Signing in..." : "Not yet",
                () -> Hub.signedIn() ? Theme.GOOD : Theme.WARN));
        if (!Hub.signedIn() && !Hub.signing())
            l.add(new Widgets.Button(() -> "Retry now", Theme.Icon.RESET, true, () -> !Hub.signing(), () -> {
                Hub.signInAndTell();
                s.toast("Signing in...");
                s.requestRebuild();
            }));
    }

    /** One line listing what your role may use. */
    static String permSummary() {
        Set<String> p = Hub.perms();
        if (p.contains("owner")) return "Everything (owner).";
        if (p.isEmpty()) return Hub.signedIn() ? "Mod Mode only. The owner can give your role more on the Permissions page." : "Shown once you're signed in.";
        List<String> out = new ArrayList<>();
        for (List<Perm> g : PERMS.values()) for (Perm x : g) if (p.contains(x.id)) out.add(x.name);
        return String.join(", ", out) + ".";
    }

    static boolean bool(JsonObject o, String k) {
        try {
            return o != null && o.get(k) instanceof JsonElement e && e.isJsonPrimitive() && e.getAsBoolean();
        } catch (Exception ex) {
            return false;
        }
    }

    static JsonArray rows(JsonObject r) {
        return r != null && r.get("rows") instanceof JsonArray a ? a : new JsonArray();
    }

    static boolean err(Layout l, JsonObject r) {
        if (r == null) { l.add(new Widgets.Note(() -> "Loading...")); return true; }
        if (r.has("error")) { String e = r.get("error").getAsString(); l.add(new Widgets.Note(() -> "Couldn't load: " + e)); return true; }
        return false;
    }

    // ------------------------------------------------------------------ Live: dashboard, staff chat, popups, export

    private static String chatText = "", popupText = "";
    private static int popupStyle, popupHours = 2;
    private static final String[] HOURS = {"1 hour", "6 hours", "1 day", "3 days"};
    private static final int[] HOURS_N = {1, 6, 24, 72};

    static void live(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        if (Hub.can("dashboard")) {
            JsonObject d = get("dash", null, 30_000);
            a.card("Dashboard", null);
            if (!err(a, d)) {
                JsonObject today = d.get("today") instanceof JsonObject t ? t : new JsonObject();
                a.add(new Widgets.StatGrid("Right now", () -> new String[]{
                        "Online", String.valueOf(num(d, "online")), "Signed in", String.valueOf(num(d, "signed")),
                        "Vanished", String.valueOf(num(d, "vanished")), "Today", String.valueOf(num(today, "uniq")),
                        "Today's peak", String.valueOf(num(today, "peak")), "Open reports", String.valueOf(num(d, "openReports")),
                        "Blocks to approve", String.valueOf(num(d, "pending"))}));
                a.add(new Widgets.Heading("Overglow versions online", null));
                if (d.get("versions") instanceof JsonObject v) for (var e : sortedByCount(v)) a.add(new Widgets.InfoRow(e.getKey(), "", () -> e.getValue() + " online"));
                a.add(new Widgets.Heading("Minecraft versions online", null));
                if (d.get("mcs") instanceof JsonObject v) for (var e : sortedByCount(v)) a.add(new Widgets.InfoRow(e.getKey(), "", () -> e.getValue() + " online"));
                a.row(new Widgets.Button(() -> "Refresh", Theme.Icon.RESET, false, () -> true, () -> { stale("dash"); rebuild(); }));
            }
            a.end();

        }
        if (Hub.can("announce")) {
            b.card("Popup now", null);
            b.add(new Widgets.TextBox("staff.popup", "Message for every Overglow player", () -> popupText, v -> popupText = v, 240, Theme.Icon.PAGE));
            b.add(new Widgets.Chips(new String[]{"Chat", "Chat + on screen"}, () -> popupStyle, i -> { popupStyle = i; s.requestRebuild(); }));
            b.add(new Widgets.Chips(HOURS, () -> popupHours, i -> { popupHours = i; s.requestRebuild(); }));
            StaffMore.popupMore(s, b);
            b.row(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !popupText.isBlank(), () -> {
                        JsonObject say = args("text", popupText.trim(), "style", popupStyle == 1 ? "screen" : "chat", "hours", HOURS_N[popupHours]);
                        if (!StaffMore.popupArgs(s, say)) return;
                        act(s, "announce", say, "Sent.", "dash", "popups");
                        popupText = "";
                    }),
                    new Widgets.Button(() -> "Clear popups", Theme.Icon.TRASH, false, () -> true, () -> act(s, "announce_clear", null, "Cleared.", "popups")));
            StaffMore.popups(s, b);
            b.end();
        }
        if (Hub.can("stats")) {
            b.card("Stats export", null);
            b.add(new Widgets.ActionRow("Export stats", "",
                    "Export", true, () -> Hub.staff("stats", null, r -> {
                if (r.has("error")) { s.toast("Couldn't: " + r.get("error").getAsString()); return; }
                try {
                    java.nio.file.Path f = exportCsv(r.getAsJsonArray("days"));
                    vantage.compat.Mc.openPath(f.getParent());
                    s.toast("Saved " + f.getFileName());
                } catch (Exception e) {
                    s.toast("Couldn't save: " + e.getMessage());
                }
            })));
            b.end();
        }
        l.join(a, b);
    }

    /** The staff chat, and beside it the one for owners. */
    static void chats(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        l.tight();
        Layout[] c = Hub.owner() && l.width() >= 400 ? l.split(0.5f) : new Layout[]{l, l};
        Layout b = c[0];
        b.card("Staff chat", null);
        List<JsonObject> lines = Hub.chatLines();
        if (lines.isEmpty()) b.add(new Widgets.Note(() -> "No messages yet."));
        for (int i = Math.max(0, lines.size() - 14); i < lines.size(); i++) b.add(new vantage.ui.MoreWidgets.Said(lines.get(i)));
        Runnable send = () -> {
            String t = chatText.trim();
            chatText = "";
            Hub.sendChat(t, e -> { if (e != null) s.toast("Couldn't send: " + e); });
            s.requestRebuild();
        };
        b.add(new Widgets.TextBox("staff.chatText", "Message the staff team", () -> chatText, v -> chatText = v, 256, Theme.Icon.CHAT));
        b.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !chatText.isBlank(), send));
        b.add(Widgets.option(Prefs.Updates.STAFF_CHAT));
        b.end();
        if (Hub.owner()) StaffMore.ownerChat(s, c[1]);
        l.join(c);
    }

    /** Crash reports and feedback from players' games (part of the dashboard answer). */
    private static void inbox(MenuScreen s, Layout a, Layout b) {
        JsonObject d = get("dash", null, 30_000);
        a.card("Crash reports", null);
        if (err(a, d)) { a.end(); return; }
        if (d.get("crashes") instanceof JsonArray cr) {
            if (cr.isEmpty()) a.add(new Widgets.Note(() -> "No crashes reported."));
            for (JsonElement e : cr) {
                JsonObject o = e.getAsJsonObject();
                String text = str(o, "text");
                String first = text.lines().filter(x -> !x.isBlank()).skip(1).findFirst().orElse(text.lines().findFirst().orElse(""));
                a.add(new Widgets.ActionRow(first.trim(), num(o, "n") + "x, " + str(o, "v") + ", last " + ago(num(o, "at")), "Copy", false, () -> {
                    Minecraft.getInstance().keyboardHandler.setClipboard(text);
                    s.toast("Crash report copied.");
                }));
            }
            if (!cr.isEmpty()) a.add(new Widgets.Button(() -> "Clear crash reports", Theme.Icon.TRASH, false, () -> true,
                    () -> act(s, "crash_clear", null, "Cleared.", "dash")));
        }
        a.end();

        b.card("Feedback", null);
        if (d.get("feedback") instanceof JsonArray fb) {
            if (fb.isEmpty()) b.add(new Widgets.Note(() -> "No feedback yet. Players send it from Settings > General > Tell the Overglow team."));
            for (JsonElement e : fb) {
                JsonObject o = e.getAsJsonObject();
                b.add(new Widgets.ActionRow(str(o, "by") + ": " + str(o, "text"), ago(num(o, "at")) + ", " + str(o, "v"), "Done", false,
                        () -> act(s, "feedback_clear", args("id", str(o, "id")), "Removed.", "dash")));
            }
        }
        b.end();
    }

    private static List<Map.Entry<String, Long>> sortedByCount(JsonObject o) {
        List<Map.Entry<String, Long>> out = new ArrayList<>();
        for (var e : o.entrySet()) out.add(Map.entry(e.getKey(), e.getValue().getAsLong()));
        out.sort((x, y) -> Long.compare(y.getValue(), x.getValue()));
        return out;
    }

    private static java.nio.file.Path exportCsv(JsonArray days) throws Exception {
        Set<String> vs = new java.util.TreeSet<>(), mcs = new java.util.TreeSet<>();
        for (JsonElement e : days) {
            JsonObject d = e.getAsJsonObject();
            if (d.get("v") instanceof JsonObject v) vs.addAll(v.keySet());
            if (d.get("mc") instanceof JsonObject m) mcs.addAll(m.keySet());
        }
        StringBuilder b = new StringBuilder("date,players,peak online");
        for (String v : vs) b.append(",Vantage ").append(v);
        for (String m : mcs) b.append(",Minecraft ").append(m);
        b.append('\n');
        for (JsonElement e : days) {
            JsonObject d = e.getAsJsonObject();
            b.append(str(d, "d")).append(',').append(num(d, "uniq")).append(',').append(num(d, "peak"));
            JsonObject v = d.get("v") instanceof JsonObject x ? x : new JsonObject(), m = d.get("mc") instanceof JsonObject x ? x : new JsonObject();
            for (String k : vs) b.append(',').append(num(v, k));
            for (String k : mcs) b.append(',').append(num(m, k));
            b.append('\n');
        }
        java.nio.file.Path dir = Settings.dir().resolve("exports");
        java.nio.file.Files.createDirectories(dir);
        java.nio.file.Path f = dir.resolve("vantage-stats-" + java.time.LocalDate.now() + ".csv");
        java.nio.file.Files.writeString(f, b.toString());
        return f;
    }

    // ------------------------------------------------------------------ Players

    static String selected = "";
    private static String query = "", dmText = "", tierText = "", tierLabel = "", blockReason = "", pushLabel = "", listFilter = "";
    private static int blockScope, blockTime = 3, pushWhat;
    private static final String[] SCOPES = {"Online features", "All of Overglow", "Leaderboard only"};
    private static final String[] SCOPE_KEYS = {"online", "all", "board"};
    private static final String[] TIMES = {"1 day", "7 days", "30 days", "Forever"};
    private static final int[] TIMES_H = {24, 168, 720, 0};
    private static final String[] PUSH = {"My HUD layout", "My crosshair", "My combat settings", "All my settings"};

    static void players(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        if (!selected.isEmpty()) { player(s, l); return; }
        l.card("Find a player", null);
        l.add(new Widgets.TextBox("staff.find", "Player name", () -> query, v -> query = v.trim(), 16, Theme.Icon.SEARCH));
        l.add(new Widgets.Button(() -> "Look up " + (query.isEmpty() ? "" : query), Theme.Icon.SEARCH, true, () -> !query.isEmpty(), () -> {
            selected = query;
            stale("lookup");
            s.requestRebuild();
        }));
        l.end();

        JsonObject r = get("players", null, 30_000);
        l.card("Overglow players online", r != null && r.has("total") ? num(r, "total") + " online" : null);
        l.add(new Widgets.TextBox("staff.filter", "Filter by name or version", () -> listFilter, v -> { listFilter = v; s.requestRebuild(); }, 20, Theme.Icon.SEARCH));
        if (!err(l, r)) {
            int shown = 0;
            String f = listFilter.trim().toLowerCase(Locale.ROOT);
            for (JsonElement e : rows(r)) {
                JsonObject o = e.getAsJsonObject();
                String u = str(o, "u");
                String n = str(o, "n").isEmpty() ? u.substring(0, Math.min(8, u.length())) : str(o, "n");
                String line = (str(o, "v").isEmpty() ? "older Overglow" : str(o, "v")) + " on " + (str(o, "mc").isEmpty() ? "?" : str(o, "mc"))
                        + (str(o, "tier").isEmpty() ? "" : ", " + str(o, "tier") + (o.has("ovr") && o.get("ovr").getAsBoolean() ? " (set)" : ""))
                        + (bool(o, "mod") ? ", Mod Mode" : "") + (bool(o, "van") ? ", vanished" : "")
                        + (o.get("ban") instanceof JsonObject ? ", blocked" : "") + (bool(o, "signed") ? "" : ", not signed in");
                if (!f.isEmpty() && !n.toLowerCase(Locale.ROOT).contains(f) && !line.toLowerCase(Locale.ROOT).contains(f)) continue;
                if (++shown > 60) { l.add(new Widgets.Note(() -> "More players: filter to find them.")); break; }
                String target = str(o, "n").isEmpty() ? str(o, "u") : str(o, "n");
                l.add(new Widgets.ActionRow(n, line, "Open", false, () -> { selected = target; stale("lookup"); s.requestRebuild(); }));
            }
            if (shown == 0) l.add(new Widgets.Note(() -> "Nobody matches."));
            l.add(new Widgets.Button(() -> "Refresh", Theme.Icon.RESET, false, () -> true, () -> { stale("players"); rebuild(); }));
        }
        l.end();
    }

    private static void player(MenuScreen s, Layout l) {
        String who = selected;
        JsonObject p = get("lookup", args("player", who), 20_000);
        l.card(who, "player");
        if (err(l, p)) { l.add(new Widgets.Button(() -> "Close", Theme.Icon.BACK, false, () -> true, () -> { selected = ""; s.requestRebuild(); })); l.end(); return; }
        String name = str(p, "n");
        JsonObject info = p.get("info") instanceof JsonObject i ? i : new JsonObject();
        JsonObject st = info.get("st") instanceof JsonObject x ? x : null;
        JsonObject score = p.get("score") instanceof JsonObject x ? x : null;
        JsonObject rank = p.get("rank") instanceof JsonObject x ? x : null;
        JsonObject ov = p.get("override") instanceof JsonObject x ? x : null;
        JsonObject ban = p.get("ban") instanceof JsonObject x ? x : null;
        l.add(new Widgets.StatGrid("Now", () -> new String[]{
                "Online", bool(p, "online") ? "Yes" : "No",
                "Overglow", str(info, "v").isEmpty() ? "-" : str(info, "v"), "Minecraft", str(info, "mc").isEmpty() ? "-" : str(info, "mc"),
                "Tier", ov != null ? str(ov, "tier") + " (set)" : rank != null && !str(rank, "o").isEmpty() ? str(rank, "o") : p.has("hidden") && p.get("hidden").getAsBoolean() ? "reset" : "-",
                "Fights", st != null ? String.valueOf(num(st, "f")) : "-", "W / L", st != null ? num(st, "w") + " / " + num(st, "l") : "-",
                "Season points", score != null ? String.valueOf(num(score, "pts")) : "0", "Role", vantage.badge.Roles.listed(name) == null ? "-" : vantage.badge.Roles.listed(name).key,
                "Blocked", ban != null ? str(ban, "scope") + " " + until(num(ban, "until")) : "No"}));
        if (ban != null && !str(ban, "reason").isEmpty()) l.add(new Widgets.Note(() -> "Blocked by " + str(ban, "by") + ": " + str(ban, "reason")));
        if (rank != null && rank.get("k") instanceof JsonObject k && !k.isEmpty()) {
            StringBuilder kits = new StringBuilder();
            for (var e : k.entrySet()) kits.append(kits.length() > 0 ? ", " : "").append(e.getKey().toLowerCase(Locale.ROOT)).append(' ').append(e.getValue().getAsString());
            l.add(new Widgets.Note(() -> "Kit tiers: " + kits));
        }
        if (Hub.can("dm")) {
            l.add(new Widgets.Heading("Message", null));
            l.add(new Widgets.TextBox("staff.dm", "Message " + name, () -> dmText, v -> dmText = v, 256, Theme.Icon.PAGE));
            StaffMore.saved(s, l, v -> dmText = v);
            l.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !dmText.isBlank(), () -> {
                act(s, "dm", args("player", name, "text", dmText.trim()), "Sent to " + name + ".");
                dmText = "";
            }));
        }
        if (Hub.can("spectate")) {
            l.add(new Widgets.Heading("Live view", null));
            JsonObject sp = p.has("u") ? get("spectate_get", args("u", str(p, "u")), 3_000) : null;
            String state = sp == null ? "none" : str(sp, "state");
            if ("live".equals(state) && sp.get("data") instanceof JsonObject d) {
                l.add(new Widgets.StatGrid("Live, " + ago(num(sp, "at")), () -> new String[]{
                        "Health", str(d, "hp") + " / " + str(d, "maxhp"), "Food", str(d, "food"), "Armour", str(d, "armor"),
                        "Holding", str(d, "held"), "FPS", str(d, "fps"), "Ping", str(d, "ping").isEmpty() ? "-" : str(d, "ping") + " ms",
                        "CPS", str(d, "cps"), "Fighting", str(d, "opp").isEmpty() ? "nobody" : str(d, "opp"),
                        "Hits / swings", str(d, "opp").isEmpty() ? "-" : str(d, "hits") + " / " + str(d, "swings"),
                        "Combo", str(d, "opp").isEmpty() ? "-" : str(d, "combo"), "Reach", str(d, "opp").isEmpty() ? "-" : str(d, "reach")}).cols(4));
            } else {
                l.add(new Widgets.Note(() -> switch (state) {
                    case "asked" -> "Waiting for " + name + " to allow it (they see the request at their next check-in).";
                    case "denied" -> name + " said no.";
                    case "ended" -> "The live view ended.";
                    default -> "Ask to see their health, armour, held item, FPS, ping, CPS and current fight for up to 5 minutes.";
                }));
            }
            l.row(new Widgets.Button(() -> "Ask to view live", Theme.Icon.SIGNAL, true, () -> bool(p, "online"), () -> {
                        act(s, "spectate", args("player", name), "Asked " + name + ".", "spectate_get");
                    }),
                    new Widgets.Button(() -> "Stop", Theme.Icon.TRASH, false, () -> "live".equals(state) || "asked".equals(state),
                            () -> act(s, "spectate_stop", args("u", str(p, "u")), "Stopped.", "spectate_get")));
        }
        if (Hub.can("tiers")) {
            l.add(new Widgets.Heading("Tier", null));
            l.add(new Widgets.TextBox("staff.tier", "Tier, like HT3", () -> tierText, v -> tierText = v.trim().toUpperCase(Locale.ROOT), 3, Theme.Icon.SHIELD));
            l.add(new Widgets.TextBox("staff.tierLabel", "Why (optional), like Verified", () -> tierLabel, v -> tierLabel = v, 40, Theme.Icon.PAGE));
            l.row(new Widgets.Button(() -> "Set tier", Theme.Icon.SHIELD, true, () -> tierText.matches("(LT|MT|HT)[1-5]"),
                            () -> act(s, "tier_set", args("player", name, "tier", tierText, "label", tierLabel.trim()), name + " is now " + tierText + ".", "lookup", "players", "tiers")),
                    new Widgets.Button(() -> "Clear", Theme.Icon.RESET, false, () -> ov != null,
                            () -> act(s, "tier_set", args("player", name, "tier", ""), "Tier cleared.", "lookup", "players", "tiers")));
        }
        if (Hub.can("moderate")) {
            l.add(new Widgets.Heading("Block", ban != null ? "blocked " + until(num(ban, "until")) : null));
            l.add(new Widgets.Chips(SCOPES, () -> blockScope, i -> { blockScope = i; s.requestRebuild(); }));
            l.add(new Widgets.Chips(TIMES, () -> blockTime, i -> { blockTime = i; s.requestRebuild(); }));
            l.add(new Widgets.TextBox("staff.reason", "Reason (they see it)", () -> blockReason, v -> blockReason = v, 160, Theme.Icon.PAGE));
            l.row(new Widgets.Button(() -> "Block", Theme.Icon.SHIELD, true, () -> true, () -> act(s, "block",
                            args("player", name, "scope", SCOPE_KEYS[blockScope], "hours", TIMES_H[blockTime], "reason", blockReason.trim()),
                            name + " blocked.", "lookup", "players", "blocks", "dash")),
                    new Widgets.Button(() -> "Unblock", Theme.Icon.RESET, false, () -> ban != null,
                            () -> act(s, "unblock", args("player", name), name + " unblocked.", "lookup", "players", "blocks")),
                    new Widgets.Button(() -> "Reset tier", Theme.Icon.TRASH, false, () -> true,
                            () -> act(s, "tier_reset", args("player", name), name + "'s tier is hidden and season points reset.", "lookup", "players")));
        }
        if (Hub.can("push")) {
            l.add(new Widgets.Heading("Send settings", null));
            l.add(new Widgets.Chips(PUSH, () -> pushWhat, i -> { pushWhat = i; s.requestRebuild(); }));
            l.add(new Widgets.TextBox("staff.pushLabel", "What it is, like Recommended PvP HUD", () -> pushLabel, v -> pushLabel = v, 80, Theme.Icon.PAGE));
            l.row(new Widgets.Button(() -> "Send to " + name, Theme.Icon.PLAY, true, () -> true, () -> push(s, name)),
                    new Widgets.Button(() -> "Send to: " + StaffCreate.whoName(pushWhos().get(Math.min(pushWho, pushWhos().size() - 1))), Theme.Icon.PEOPLE, false, () -> true, () -> push(s, "*")),
                    new Widgets.Button(() -> "Change who", Theme.Icon.SORT, false, () -> true, () -> { pushWho = (pushWho + 1) % pushWhos().size(); s.requestRebuild(); }));
        }
        StaffMore.player(s, l, name);
        l.add(new Widgets.Button(() -> "Close", Theme.Icon.BACK, false, () -> true, () -> { selected = ""; s.requestRebuild(); }));
        l.end();
    }

    /** Your own settings of the chosen kind, to push. */
    private static void push(MenuScreen s, String to) {
        JsonObject set = mySettings(pushWhat);
        String label = pushLabel.isBlank() ? PUSH[pushWhat].replace("My", "Recommended").replace("All my settings", "Recommended settings") : pushLabel.trim();
        List<String> who = pushWhos();
        act(s, "push", args("player", to, "settings", set, "label", label, "who", "*".equals(to) && pushWho > 0 && pushWho < who.size() ? who.get(pushWho) : null), "*".equals(to) ? "Sent." : "Sent to " + to + ".");
    }

    private static int pushWho;

    private static List<String> pushWhos() {
        List<String> who = new ArrayList<>(List.of("", "players", "staff", "testers"));
        who.addAll(StaffCreate.groups());
        return who;
    }

    /** Your own settings of one kind (0 HUD layout, 1 crosshair, 2 combat, 3 all of them). */
    static JsonObject mySettings(int what) {
        JsonObject set = new JsonObject();
        for (Option<?> o : Settings.all()) {
            if (o.label.isEmpty() || o.id.startsWith("staff.") || o.id.startsWith("updates.")) continue;
            boolean take = switch (what) {
                case 0 -> o.id.startsWith("hud.");
                case 1 -> o.id.startsWith("crosshair.");
                case 2 -> o.id.startsWith("combat.") || o.id.startsWith("hitreg.") || o.id.startsWith("tweaks.");
                default -> true;
            };
            if (take) set.add(o.id, o.toJson());
        }
        if (what == 0) for (Option<?> o : Settings.all()) if (o.id.startsWith("hud.") && o.label.isEmpty()) set.add(o.id, o.toJson()); // positions too
        return set;
    }

    // ------------------------------------------------------------------ Reports: approvals, reports, blocks, replays

    private static int reportFilter;

    static void reports(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        JsonObject bl = Hub.can("moderate") ? get("blocks", null, 30_000) : null;
        if (Hub.can("dashboard")) inbox(s, a, b);
        if (Hub.owner() && bl != null && bl.get("pending") instanceof JsonArray pend && !pend.isEmpty()) {
            a.card("Blocks to approve", pend.size() + " waiting");
            for (JsonElement e : pend) {
                JsonObject o = e.getAsJsonObject();
                JsonObject ban = o.getAsJsonObject("ban");
                a.add(new Widgets.InfoRow(str(ban, "n"), str(o, "by") + " asks: " + str(ban, "scope") + " " + until(num(ban, "until") == 0 ? 0
                        : System.currentTimeMillis() + (num(ban, "until") - num(ban, "at"))) + (str(ban, "reason").isEmpty() ? "" : ", " + str(ban, "reason")), () -> ago(num(o, "at"))));
                a.row(new Widgets.Button(() -> "Approve", Theme.Icon.SHIELD, true, () -> true,
                                () -> act(s, "approve", args("id", str(o, "id"), "yes", true), "Approved.", "blocks", "dash")),
                        new Widgets.Button(() -> "Deny", Theme.Icon.TRASH, false, () -> true,
                                () -> act(s, "approve", args("id", str(o, "id"), "yes", false), "Denied.", "blocks", "dash")));
            }
            a.end();
        }
        if (Hub.can("reports")) {
            JsonObject r = get("reports", null, 30_000);
            a.card("Reports", null);
            a.add(new Widgets.Chips(new String[]{"Open", "All"}, () -> reportFilter, i -> { reportFilter = i; s.requestRebuild(); }));
            if (!err(a, r)) {
                int n = 0;
                for (JsonElement e : rows(r)) {
                    JsonObject o = e.getAsJsonObject();
                    boolean open = bool(o, "open");
                    if (reportFilter == 0 && !open) continue;
                    n++;
                    String kind = str(o, "kind");
                    String head = (bool(o, "trusted") ? "\u2605 " : "") + (kind.equals("bug") ? "Bug" : kind.equals("chat") ? "Chat" : "Report") + (str(o, "target").isEmpty() ? "" : ": " + str(o, "target")) + " (by " + str(o, "by") + ")";
                    a.add(new Widgets.InfoRow(head, str(o, "text") + (str(o, "server").isEmpty() ? "" : " | " + str(o, "server")) + " | " + str(o, "v"),
                            () -> ago(num(o, "at")) + (open ? "" : ", done"), () -> open ? Theme.TEXT : Theme.DIM));
                    if (o.get("lines") instanceof JsonArray said && !said.isEmpty()) a.add(new Widgets.Note(() -> {
                        StringBuilder t = new StringBuilder();
                        for (JsonElement x : said) t.append(t.isEmpty() ? "" : "\n").append(str(x.getAsJsonObject(), "n")).append(": ").append(str(x.getAsJsonObject(), "t"));
                        return t.toString();
                    }));
                    List<Widgets.Button> btns = new ArrayList<>();
                    if (bool(o, "pic")) btns.add(new Widgets.Button(() -> "See the picture", Theme.Icon.PICTURE, false, () -> true, () -> Hub.staff("report_pic", args("id", str(o, "id")), x -> {
                        if (x.has("error")) s.toast("Couldn't: " + x.get("error").getAsString()); else vantage.ui.PictureScreen.open(str(x, "data"), s);
                    })));
                    btns.add(new Widgets.Button(() -> open ? "Resolve" : "Reopen", open ? Theme.Icon.SHIELD : Theme.Icon.RESET, open, () -> true,
                            () -> act(s, "report_close", args("id", str(o, "id"), "reopen", !open), open ? "Resolved; they're told." : "Reopened.", "reports", "dash")));
                    btns.add(new Widgets.Button(() -> StaffMore.isMe(str(o, "to")) ? "Not mine" : str(o, "to").isEmpty() ? "I'll take it" : str(o, "to") + " has it", Theme.Icon.PEOPLE, false, () -> true,
                            () -> act(s, "report_to", args("id", str(o, "id"), "to", StaffMore.isMe(str(o, "to")) ? "" : StaffMore.me()), "Done.", "reports")));
                    if (!str(o, "replay").isEmpty() && Hub.can("replays")) btns.add(new Widgets.Button(() -> "Watch", Theme.Icon.PLAY, true, () -> true, () -> {
                        s.toast("Downloading the replay...");
                        SharedReplays.open(str(o, "replay"), x -> { if (x != null) s.toast(x); });
                    }));
                    if (!str(o, "target").isEmpty() && Hub.can("players"))
                        btns.add(new Widgets.Button(() -> "Look up " + str(o, "target"), Theme.Icon.SEARCH, false, () -> true, () -> {
                            selected = str(o, "target");
                            StaffPage.show(StaffPage.PLAYERS, "Find a player");
                            s.requestRebuild();
                        }));
                    a.row(btns.toArray(new Widgets.Button[0]));
                }
                if (n == 0) a.add(new Widgets.Note(() -> reportFilter == 0 ? "No open reports." : "No reports yet."));
                a.add(new Widgets.Button(() -> "Refresh", Theme.Icon.RESET, false, () -> true, () -> { stale("reports"); rebuild(); }));
            }
            a.end();
        }
        if (Hub.can("moderate")) {
            b.card("Blocked players", null);
            if (!err(b, bl)) {
                int n = 0;
                for (JsonElement e : rows(bl)) {
                    JsonObject o = e.getAsJsonObject();
                    if (!bool(o, "active")) continue;
                    n++;
                    b.add(new Widgets.ActionRow(str(o, "n"), str(o, "scope") + " " + until(num(o, "until")) + ", by " + str(o, "by")
                            + (str(o, "reason").isEmpty() ? "" : ": " + str(o, "reason")), "Unblock", false,
                            () -> act(s, "unblock", args("player", str(o, "u")), "Unblocked.", "blocks", "players", "lookup")));
                }
                if (n == 0) b.add(new Widgets.Note(() -> "Nobody is blocked."));
            }
            b.end();
        }
        if (Hub.can("replays")) {
            JsonObject r = get("replays", null, 60_000);
            b.card("Shared replays", null);
            if (!err(b, r)) {
                JsonArray rows = rows(r);
                if (rows.isEmpty()) b.add(new Widgets.Note(() -> "No shared replays yet."));
                for (JsonElement e : rows) {
                    JsonObject o = e.getAsJsonObject();
                    b.add(new Widgets.ActionRow(str(o, "by") + " vs " + str(o, "opp") + " (" + str(o, "result") + ")",
                            ago(num(o, "at")) + (str(o, "note").isEmpty() ? "" : ": " + str(o, "note")), "Open", false, () -> {
                        s.toast("Downloading the replay...");
                        SharedReplays.open(str(o, "id"), err -> { if (err != null) s.toast(err); });
                    }));
                }
            }
            b.end();
        }
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Board: leaderboard, seasons, events, tiers

    private static String seasonName = "", eventName = "", pinName = "";
    private static int eventKind, eventLen = 2, seasonLen, eventEvery;
    private static String eventAt = "";
    private static final int[] EVERY = {0, 1, 7, 14};
    private static final String[] EVENT_LEN = {"1 hour", "3 hours", "1 day", "3 days", "7 days"};
    private static final long[] EVENT_MS = {3_600_000L, 3 * 3_600_000L, 86_400_000L, 3 * 86_400_000L, 7 * 86_400_000L};
    private static final String[] SEASON_LEN = {"No end", "2 weeks", "1 month", "3 months"};
    private static final long[] SEASON_MS = {0, 14 * 86_400_000L, 30 * 86_400_000L, 90 * 86_400_000L};
    private static JsonObject board;
    private static long boardAt;
    private static String boardSeason;

    static JsonObject board(String season) {
        long now = System.currentTimeMillis();
        if (now - boardAt > 30_000 || !java.util.Objects.equals(season, boardSeason)) {
            boardAt = now;
            boardSeason = season;
            Hub.call("/board", null, season == null ? new JsonObject() : args("season", season), r -> { board = r; rebuild(); });
        }
        return board;
    }

    static { vantage.remote.Boards.show = StaffTools::boardSaid; }

    /** The server sent a leaderboard that's on screen. Staff ask for theirs, which has more in it. */
    private static void boardSaid(JsonObject b) {
        if (LeaderboardPage.said(b)) { rebuild(); return; }
        if (Hub.can("board")) { if (System.currentTimeMillis() - boardAt > 5_000) { boardAt = 0; rebuild(); } return; }
        if (boardSeason != null && !(b.get("season") instanceof JsonObject so && boardSeason.equals(str(so, "id")))) return;
        board = b;
        boardAt = System.currentTimeMillis();
        rebuild();
    }

    static String season() { return boardSeason; }

    static boolean boardOld() { return System.currentTimeMillis() - boardAt > 30_000; }

    private static String fightsOf = "", fightsTyped = "";

    /** The wins of one player that count for the leaderboard, to watch in 3D. */
    private static void fights(MenuScreen s, Layout l) {
        l.card("Fights", null);
        Runnable look = () -> { fightsOf = fightsTyped; stale("fights"); s.requestRebuild(); };
        l.row(new Widgets.TextBox("staff.fights", "Player name", () -> fightsTyped, v -> fightsTyped = v.trim(), 16, Theme.Icon.SEARCH),
                new Widgets.Button(() -> "Show their fights", Theme.Icon.FILM, true, () -> !fightsTyped.isEmpty(), look));
        if (fightsOf.isEmpty()) l.add(new Widgets.Note(() -> "The 3D replays of the last 20 leaderboard wins of the top 50 players, kept for 30 days. Type a name, or click the film next to a player on the board."));
        else {
            JsonObject r = get("fights", args("player", fightsOf), 60_000);
            if (!err(l, r)) {
                String n = str(r, "n"), u = str(r, "u");
                long place = num(r, "place");
                l.add(new Widgets.InfoRow(n, num(r, "w") + " wins, " + num(r, "l") + " losses, " + num(r, "pts") + " points", () -> bool(r, "held") ? "Taken off" : place > 0 ? "#" + place : "Not on it", () -> bool(r, "held") ? Theme.WARN : Theme.TEXT));
                for (JsonElement e : rows(r)) {
                    JsonObject o = e.getAsJsonObject();
                    l.add(new Widgets.ActionRow("Won against " + str(o, "opp"), ago(num(o, "start")) + ", " + Theme.clock(num(o, "dur")) + " long", "Watch", false, () -> {
                        if (net.minecraft.client.Minecraft.getInstance().level == null) { s.toast("Join a world first: replays play in front of you."); return; }
                        s.toast("Downloading the replay...");
                        Hub.staff("fight_get", args("u", u, "id", str(o, "id")), x -> SharedReplays.show(str(o, "id"), x, why -> { if (why != null) s.toast(why); }));
                    }));
                }
                if (rows(r).isEmpty()) l.add(new Widgets.Note(() -> "No fights kept yet. Their next leaderboard wins show up here by themselves, while they're in the top 50 and play with Overglow 2.0.1 or newer."));
            }
        }
        l.end();
    }

    static void boardTab(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        JsonObject bd = board(boardSeason);
        LeaderboardPage.table(s, a, bd, Hub.can("board") ? n -> act(s, "board_set", args("pin", n), "Pin changed.", "board") : null, Hub.can("fights") ? n -> { fightsOf = n; stale("fights"); StaffPage.show("Leaderboard", "Fights"); s.requestRebuild(); } : null);
        if (Hub.can("fights")) fights(s, b);
        if (bd != null && bd.get("seasons") instanceof JsonArray ss && ss.size() > 1) {
            a.card("Seasons", null);
            List<String> names = new ArrayList<>(), ids = new ArrayList<>();
            for (JsonElement e : ss) { names.add(str(e.getAsJsonObject(), "name")); ids.add(str(e.getAsJsonObject(), "id")); }
            String shown = bd.get("season") instanceof JsonObject so ? str(so, "id") : "";
            a.add(new Widgets.Chips(names.toArray(new String[0]), () -> Math.max(0, ids.indexOf(shown)), i -> { boardAt = 0; boardSeason = ids.get(i); s.requestRebuild(); }));
            if (Hub.can("board")) a.add(new Widgets.Button(() -> "Show this season to everyone", Theme.Icon.SHIELD, false, () -> true,
                    () -> act(s, "board_set", args("show", shown.equals(str(bd, "current")) ? "" : shown), "Done.", "board")));
            a.end();
        }
        if (Hub.can("board")) {
            b.card("Season", bd != null && bd.get("season") instanceof JsonObject so ? str(so, "name") : null);
            b.add(new Widgets.TextBox("staff.seasonName", "New season name, like Season 2", () -> seasonName, v -> seasonName = v, 40, Theme.Icon.PAGE));
            b.add(new Widgets.Chips(SEASON_LEN, () -> seasonLen, i -> { seasonLen = i; s.requestRebuild(); }));
            b.row(new Widgets.Button(() -> "End season, start new", Theme.Icon.RESET, true, () -> true, () -> {
                        long now = System.currentTimeMillis();
                        act(s, "board_set", args("newSeason", true, "name", seasonName.trim(), "start", now, "end", SEASON_MS[seasonLen] == 0 ? 0 : now + SEASON_MS[seasonLen]), "New season started.", "board");
                        boardSeason = null;
                    }),
                    new Widgets.Button(() -> "Set end date", Theme.Icon.PAGE, false, () -> true, () -> {
                        JsonObject so = bd != null && bd.get("season") instanceof JsonObject x ? x : new JsonObject();
                        long start = num(so, "start");
                        act(s, "board_set", args("dates", true, "start", start, "end", SEASON_MS[seasonLen] == 0 ? 0 : System.currentTimeMillis() + SEASON_MS[seasonLen],
                                "name", seasonName.trim()), "Season dates set.", "board");
                    }));
            boolean hidden = bool(bd, "hidden");
            b.add(new Widgets.ActionRow("Leaderboard", hidden ? "Hidden from players" : "Players can see it on the Leaderboard page",
                    hidden ? "Show" : "Hide", false, () -> { act(s, "board_set", args("hidden", !hidden), hidden ? "Shown." : "Hidden.", "board"); }));
            b.add(new Widgets.TextBox("staff.pin", "Pin a player to the top", () -> pinName, v -> pinName = v.trim(), 16, Theme.Icon.PEOPLE));
            b.add(new Widgets.Button(() -> "Pin / unpin", Theme.Icon.SHIELD, false, () -> !pinName.isEmpty(), () -> { act(s, "board_set", args("pin", pinName), "Done.", "board"); }));
            b.end();
        }
        StaffMore.board(s, b);
        if (Hub.can("events")) {
            JsonObject ev = get("events", null, 60_000);
            b.card("Events", null);
            b.add(new Widgets.TextBox("staff.eventName", "Event name, like Weekend Double XP", () -> eventName, v -> eventName = v, 40, Theme.Icon.PAGE));
            b.add(new Widgets.Chips(new String[]{"Double points", "Tournament"}, () -> eventKind, i -> { eventKind = i; s.requestRebuild(); }));
            b.add(new Widgets.Chips(EVENT_LEN, () -> eventLen, i -> { eventLen = i; s.requestRebuild(); }));
            b.add(new Widgets.Chips(new String[]{"Once", "Every day", "Every week", "Every 2 weeks"}, () -> eventEvery, i -> { eventEvery = i; s.requestRebuild(); }));
            b.add(new Widgets.TextBox("staff.eventAt", "Starts (empty: now), like 2h or 2026-12-31 18:00", () -> eventAt, v -> eventAt = v, 20, Theme.Icon.BULB));
            b.add(new Widgets.Button(() -> eventAt.isBlank() ? "Start now" : "Plan it", Theme.Icon.PLAY, true, () -> true, () -> {
                long at = StaffCreate.time(eventAt), now = at > 0 ? at : System.currentTimeMillis();
                if (at < 0) { s.toast("I can't read that time. Type it like 2h, 3d or 2026-12-31 18:00."); return; }
                act(s, "event_set", args("name", eventName.trim(), "kind", eventKind == 0 ? "double" : "tournament", "start", now, "end", now + EVENT_MS[eventLen], "every", EVERY[eventEvery]),
                        at > 0 ? "Planned." : "Event started.", "events", "board");
                eventName = eventAt = "";
            }));
            if (!err(b, ev)) {
                for (JsonElement e : ev.get("events") instanceof JsonArray x ? x : new JsonArray()) {
                    JsonObject o = e.getAsJsonObject();
                    long now = System.currentTimeMillis();
                    String when = now < num(o, "start") ? "starts in " + until(num(o, "start")).replace("for ", "")
                            : now < num(o, "end") ? "running, " + until(num(o, "end")).replace("for ", "") + " left" : "ended";
                    b.add(new Widgets.ActionRow(str(o, "name"), ("double".equals(str(o, "kind")) ? "Double points" : "Tournament") + ", " + when + (num(o, "every") > 0 ? ", every " + (num(o, "every") == 1 ? "day" : num(o, "every") + " days") : ""), "Remove", false,
                            () -> act(s, "event_set", args("remove", str(o, "id")), "Removed.", "events", "board")));
                }
            }
            b.end();
        }
        if (Hub.can("tiers")) {
            JsonObject t = get("tiers", null, 60_000);
            b.card("Tiers set by hand", null);
            if (!err(b, t)) {
                JsonObject ov = t.get("overrides") instanceof JsonObject x ? x : new JsonObject();
                if (ov.isEmpty()) b.add(new Widgets.Note(() -> "None."));
                for (var e : ov.entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    b.add(new Widgets.ActionRow(str(o, "n"), str(o, "tier") + (str(o, "label").isEmpty() ? "" : ", " + str(o, "label")) + ", by " + str(o, "by"),
                            "Clear", false, () -> act(s, "tier_set", args("player", e.getKey(), "tier", ""), "Cleared.", "tiers", "players")));
                }
            }
            b.end();
        }
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Owner: role permissions and limits, audit log

    private static int permRole = 3;
    private static final String[] PERM_ROLES = {"Manager", "Dev", "Admin", "Mod"};
    private static final String[] PERM_KEYS = {"manager", "dev", "admin", "mod"};
    /** Something a role can be allowed to do: its id on the server, a short name, and what it means. */
    record Perm(String id, String name, String what) {}

    /** Every permission, in the groups the Permissions tab shows them in. */
    static final Map<String, List<Perm>> PERMS = new java.util.LinkedHashMap<>();
    static {
        PERMS.put("Players", List.of(
                new Perm("players", "See players", "Every Overglow player online, their version, stats and tier"),
                new Perm("dm", "Message players", "Message any Overglow player"),
                new Perm("spectate", "Live view", "Ask to view a player live"),
                new Perm("replays", "Shared replays", "Open the replays players shared")));
        PERMS.put("Keeping it fair", List.of(
                new Perm("reports", "Reports", "Read and resolve reports and tickets"),
                new Perm("moderate", "Block players", "Warn, mute and block players, and reset tiers"),
                new Perm("vanish", "Vanish", "Hide from other Overglow players"),
                new Perm("audit", "Staff log", "See everything staff did")));
        PERMS.put("For everyone", List.of(
                new Perm("announce", "Popups", "Send a popup to every player"),
                new Perm("push", "Send settings", "Send settings to players"),
                new Perm("events", "Events", "Start leaderboard events")));
        PERMS.put("Leaderboard", List.of(
                new Perm("board", "Leaderboard", "Seasons, points and fixing stats"),
                new Perm("tiers", "Tiers", "Set tiers by hand"),
                new Perm("fights", "Leaderboard fights", "Watch the last wins of the top 50 players in 3D")));
        PERMS.put("Making things", List.of(
                new Perm("design", "Designer", "Make and change capes, themes, looks and sounds, and see and release unreleased capes")));
        PERMS.put("The team", List.of(
                new Perm("chat", "Staff chat", "Read and write in staff chat"),
                new Perm("dashboard", "Dashboard", "Who's online, crash reports and feedback"),
                new Perm("stats", "Export stats", "Save a file with every day's numbers")));
    }

    /** The switches for all of them, under their groups. */
    static void perms(Layout l, java.util.function.Predicate<String> has, java.util.function.Consumer<String> flip) {
        for (var g : PERMS.entrySet()) {
            l.add(new Widgets.Heading(g.getKey(), null));
            List<Widget> cells = new ArrayList<>();
            for (Perm p : g.getValue()) cells.add(new Widgets.SwitchRow(p.name, p.what, () -> has.test(p.id), () -> flip.accept(p.id)));
            l.grid(l.wide() ? 3 : 2, cells);
        }
    }

    private static final String[] LIMITS = {"No limit", "10 a day", "25 a day", "50 a day", "100 a day"};
    private static final int[] LIMITS_N = {0, 10, 25, 50, 100};

    static void owner(MenuScreen s, Layout l) {
        if (needSignIn(s, l)) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        if (Hub.owner()) {
            JsonObject p = get("perms_get", null, 60_000);
            a.card("What each role can do", null);
            a.add(new Widgets.Chips(PERM_ROLES, () -> permRole, i -> { permRole = i; s.requestRebuild(); }));
            if (!err(a, p)) {
                String role = PERM_KEYS[permRole];
                Set<String> has = new HashSet<>();
                if (p.get("perms") instanceof JsonObject pm && pm.get(role) instanceof JsonArray arr) for (JsonElement e : arr) has.add(e.getAsString());
                // the switch moves right away, and goes back if the server says no
                perms(a, has::contains, id -> {
                    if (!has.remove(id)) has.add(id);
                    JsonArray arr = new JsonArray();
                    has.forEach(arr::add);
                    act(s, "perms_set", args("role", role, "perms", arr), PERM_ROLES[permRole] + " updated.", "perms_get");
                });
                JsonObject lim = p.get("limits") instanceof JsonObject lm && lm.get(role) instanceof JsonObject x ? x : new JsonObject();
                int perDay = (int) num(lim, "perDay");
                boolean approval = bool(lim, "approval");
                a.add(new Widgets.Heading("Limits", null));
                int at = 0;
                for (int i = 0; i < LIMITS_N.length; i++) if (LIMITS_N[i] == perDay) at = i;
                int sel = at;
                a.add(new Widgets.Chips(LIMITS, () -> sel, i -> act(s, "perms_set", args("role", role, "limits", args("perDay", LIMITS_N[i], "approval", approval)), "Limit set.", "perms_get")));
                a.add(new Widgets.ActionRow("Blocks need my approval", approval ? "Their blocks wait for you on the Reports page" : "Their blocks happen right away",
                        approval ? "Turn off" : "Turn on", !approval,
                        () -> act(s, "perms_set", args("role", role, "limits", args("perDay", perDay, "approval", !approval)), "Done.", "perms_get")));
            }
            a.end();
        }
        if (Hub.can("audit")) {
            JsonObject r = get("audit", null, 30_000);
            b.card("Audit log", null);
            if (!err(b, r)) {
                JsonArray rows = rows(r);
                if (rows.isEmpty()) b.add(new Widgets.Note(() -> "Nothing yet."));
                int n = 0;
                for (JsonElement e : rows) {
                    if (++n > 60) break;
                    JsonObject o = e.getAsJsonObject();
                    String line = str(o, "by") + " " + str(o, "action") + (str(o, "target").isEmpty() ? "" : " " + str(o, "target"));
                    String desc = ago(num(o, "at")) + (str(o, "detail").isEmpty() ? "" : ": " + str(o, "detail")) + (o.has("undone") ? " (undone by " + str(o, "undone") + ")" : "");
                    if (Hub.owner() && o.has("undo") && !o.has("undone"))
                        b.add(new Widgets.ActionRow(line, desc, "Undo", false, () -> act(s, "undo", args("id", str(o, "id")), "Undone.", "audit", "blocks", "players", "tiers", "events", "perms_get", "dash")));
                    else b.add(new Widgets.InfoRow(line, desc, () -> ""));
                }
                b.add(new Widgets.Button(() -> "Refresh", Theme.Icon.RESET, false, () -> true, () -> { stale("audit"); rebuild(); }));
            }
            b.end();
        }
        l.join(a, b);
    }
}
