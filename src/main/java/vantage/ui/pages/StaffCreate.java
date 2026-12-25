package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import vantage.badge.Capes;
import vantage.coach.CoachMode;
import vantage.config.Option;
import vantage.config.Settings;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.remote.Locks;
import vantage.ui.Cosmetics;
import vantage.ui.Layout;
import vantage.ui.MenuEdits;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widgets;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/**
 * Staff > Create: one editor for everything the owner makes that reaches players without an update (news, guides,
 * polls, challenges, capes, server rules, roles...). Each list only says which boxes it has; saving goes to the server,
 * which checks it again.
 */
final class StaffCreate {
    private StaffCreate() {}

    /** One box. kind: text, num, date, color, on, pick (opts), item, ids (settings and pages), one (a single id), set (my settings), lock, words, perms, replay. */
    private record F(String k, String label, String kind, int max, String... opts) {}

    private record Col(String id, String name, String what, boolean dates, boolean who, F... f) {}

    private static F text(String k, String label, int max) { return new F(k, label, "text", max); }

    private static F n(String k, String label) { return new F(k, label, "num", 9); }

    private static F item(String label) { return new F("item", label, "item", 50); }

    private static final String[] STAT = {"wins", "fights", "points", "challenges", "invites", "friends"};
    private static final String[] GROUPS = {"Pages", "Game", "Events", "Looks", "Team"};
    private static final Col[][] COLS = {
            {
                    new Col("news", "What's new", "A page players see once, after they get this version", true, true, text("v", "Vantage version, like 1.3.15 (empty: everyone)", 24), text("title", "Title", 60), text("text", "Text. Use \\n for a new line, # for a heading", 1500), text("pic", "Picture in the repo, like pictures/new.png", 120)),
                    new Col("welcome", "Welcome", "A page players see once when they open the menu", true, true, text("title", "Title", 60), text("text", "Text. Use \\n for a new line, # for a heading", 1000)),
                    new Col("guides", "Guides", "On Community > Help", true, true, text("title", "Title", 60), text("text", "Text. Use \\n for a new line, # for a heading", 3000)),
                    new Col("training", "Staff training", "Guides only staff can read", true, false, text("title", "Title", 60), text("text", "Text. Use \\n for a new line, # for a heading", 3000)),
                    new Col("sections", "Menu pages", "Your own page in the side menu", true, true, text("title", "Title", 40), text("text", "Text. Use \\n for a new line, # for a heading", 3000), text("button", "Button text", 30), text("link", "Button link, https://...", 200)),
                    new Col("servers", "Servers", "A server page with Join on Community > Servers", true, true, text("name", "Name", 40), text("host", "Address, like play.example.net", 80), text("text", "About it", 500), text("pic", "Picture in the repo, like pictures/server.png", 120)),
                    new Col("langs", "Languages", "The menu in another language", false, true, text("name", "Language name", 30), new F("words", "Words", "words", 0)),
            },
            {
                    new Col("flags", "Turn features off", "Turns a setting, page or mod off for everyone, with a message", true, true, new F("target", "What to turn off", "one", 80), text("text", "Message, like Back tomorrow", 160)),
                    new Col("rules", "Server rules", "Turns settings off while a player is on a server", true, true, new F("host", "Server address, like example.net", "text", 80), new F("off", "What's off there", "ids", 1500), text("text", "Message", 160)),
                    new Col("notices", "Server notices", "A message when a player joins a server", true, true, text("host", "Server address, like example.net", 80), text("text", "Message", 240)),
                    new Col("presets", "Lock presets", "Locks a set of settings with one switch", true, true, text("name", "Name", 40), text("text", "Message", 160), new F("set", "Locked to my values", "lock", 0), new F("on", "On", "on", 0)),
                    new Col("library", "Ready-made settings", "Settings players can pick on Community > Looks", true, true, text("name", "Name", 40), text("text", "About it", 200), new F("set", "Settings", "set", 0)),
                    new Col("kits", "Kits", "Tells Vantage which gamemode a kit is", false, true, text("name", "Name", 24), text("items", "Items, like diamond_sword, golden_apple", 300), new F("mode", "Gamemode", "pick", 24, CoachMode.labels())),
                    new Col("coach", "Coach lines", "Advice the coach gives at the start of a fight", true, true, text("text", "Advice", 160)),
                    new Col("tips", "Tips", "Short tips for players", true, true, text("text", "Tip", 200), new F("when", "Where", "pick", 8, "menu", "loss")),
            },
            {
                    new Col("polls", "Votes", "Players vote on Community > Home", true, true, text("text", "Question", 200), text("opts", "Answers with | between, like Yes|No", 400), new F("kind", "About", "pick", 8, "poll", "update")),
                    new Col("giveaways", "Giveaways", "Players join and the server draws the winner", false, true, text("name", "Name", 60), item("Prize (or empty)"), new F("draw", "Winner drawn", "date", 20), n("winners", "How many winners")),
                    new Col("tours", "Tournaments", "Players sign up; run it on the Board tab", true, true, text("name", "Name", 60), text("text", "About it", 300), new F("start", "Starts", "date", 20), n("size", "Most players")),
                    new Col("challenges", "Daily challenges", "Something to do every day", true, true, text("name", "Name, like Win 3 fights", 40), new F("stat", "Counts", "pick", 16, "wins", "fights"), n("amount", "How many"), item("Prize (or empty)")),
                    new Col("achievements", "Achievements", "Something to work towards", false, true, text("name", "Name", 40), text("text", "About it", 120), new F("stat", "Counts", "pick", 16, STAT), n("amount", "How many"), item("Prize (or empty)")),
                    new Col("codes", "Reward codes", "A code that gives a cosmetic", true, false, text("code", "Code, like SUMMER25", 24), item("What it gives"), n("uses", "How many players can use it (0: no limit)"), n("days", "Days they keep it (0: forever)")),
                    new Col("week", "Player of the week", "On Community > Home", true, true, text("name", "Player", 16), text("text", "Why", 200)),
                    new Col("fight", "Fight of the week", "A shared replay everyone can watch", true, true, new F("replay", "Shared replay", "replay", 24), text("text", "About it", 200)),
            },
            {
                    new Col("themes", "Themes", "Menu colours that move between two colours", true, true, text("name", "Name", 30), new F("a", "First colour", "color", 7), new F("b", "Second colour", "color", 7), new F("bg", "Menu background (or empty)", "color", 7), n("speed", "Seconds for one wave")),
                    new Col("capes", "Capes", "Capes other Vantage players see", true, true, text("name", "Name", 30), new F("a", "First colour", "color", 7), new F("b", "Second colour", "color", 7), new F("style", "Pattern", "pick", 12, Capes.STYLES)),
                    new Col("looks", "Seasonal looks", "Falling snow, leaves and more behind the menu", true, true, new F("kind", "What falls", "pick", 16, "Snow", "Leaves", "Petals", "Confetti", "Hearts"), new F("color", "Colour", "color", 7), text("text", "Name for yourself", 80)),
                    new Col("sounds", "Sound packs", "Which game sounds play on hits and kills", true, true, text("name", "Name", 30), text("hit", "Hit sound, like entity.arrow.hit_player", 80), text("crit", "Critical hit sound", 80), text("kill", "Kill sound", 80), n("pitch", "Pitch (100 is normal)")),
            },
            {
                    new Col("temp", "Temporary staff", "A role that ends by itself", true, false, text("name", "Player", 16), new F("role", "Role", "pick", 12, "mod", "admin", "dev", "manager", "tester", "creator", "partner")),
                    new Col("people", "One person", "Give or take single permissions, on top of their role", true, false, text("name", "Player", 16), new F("add", "Also allowed", "perms", 400), new F("del", "Not allowed", "perms", 400)),
                    new Col("roles", "Your own roles", "A tag with permissions, for the players you list", true, false, text("name", "Role name", 16), new F("color", "Colour", "color", 7), text("names", "Players, with commas", 1000), new F("perms", "Can do", "perms", 400)),
                    new Col("groups", "Groups", "Lists of players you can send things to", false, false, text("name", "Name", 24), text("names", "Players, with commas", 4000)),
                    new Col("verified", "Verified players", "A \u2714 next to their name", false, false, text("name", "Player", 16)),
                    new Col("words", "Word filter", "Words nobody can send on Vantage", false, false, text("word", "Word", 40)),
                    new Col("fixes", "Crash fixes", "Tells a player how to fix a crash they had", false, false, text("match", "Words in the crash report", 160), text("text", "What to do", 300)),
                    new Col("replies", "Saved replies", "Answers you use often", false, false, text("text", "Reply", 256)),
            },
    };

    private static int group, col;
    private static String editing;          // the item's id, "" for a new one, null for the list
    private static JsonObject draft;
    private static String search = "", whoOther = "";
    private static final java.util.Map<String, String> typed = new java.util.HashMap<>();

    static void build(MenuScreen s, Layout l) {
        if (StaffTools.needSignIn(s, l)) return;
        l.card("Create", null);
        l.add(new Widgets.Chips(GROUPS, () -> group, i -> { group = i; col = 0; close(); s.requestRebuild(); }));
        String[] names = new String[COLS[group].length];
        for (int i = 0; i < names.length; i++) names[i] = COLS[group][i].name;
        l.add(new Widgets.Chips(names, () -> col, i -> { col = i; close(); s.requestRebuild(); }));
        l.end();
        Col c = COLS[group][col];
        if (editing != null) { edit(s, l, c); return; }
        JsonObject r = StaffTools.get("col", args("c", c.id), 60_000);
        l.card(c.name, null);
        l.add(new Widgets.Note(() -> c.what));
        if (StaffTools.err(l, r)) { l.end(); return; }
        l.add(new Widgets.Button("New", Theme.Icon.PAGE, true, () -> { open("", new JsonObject()); s.requestRebuild(); }));
        for (JsonElement e : StaffTools.rows(r)) {
            JsonObject o = e.getAsJsonObject();
            l.add(new Widgets.ActionRow(head(c, o), line(c, o), "Edit", false, () -> { open(str(o, "id"), o.deepCopy()); s.requestRebuild(); }));
        }
        if (StaffTools.rows(r).isEmpty()) l.add(new Widgets.Note(() -> "None yet."));
        l.end();
    }

    private static void open(String id, JsonObject o) {
        editing = id;
        draft = o;
        typed.clear();
        search = "";
        whoOther = "";
        Widgets.TextBox.focused = null;
    }

    private static void close() { editing = null; draft = null; sure = false; Widgets.TextBox.focused = null; }

    private static String head(Col c, JsonObject o) {
        String t = str(o, c.f[0].k);
        if (t.isEmpty() || c.id.equals("news")) t = str(o, c.f[1].k).isEmpty() ? t : str(o, c.f[1].k);
        return c.f[0].kind.equals("one") ? Live.nameOf(t) : t;
    }

    private static String line(Col c, JsonObject o) {
        List<String> p = new ArrayList<>();
        long now = System.currentTimeMillis(), from = num(o, "from"), until = num(o, "until");
        if (from > now) p.add("starts " + CommunityPage.when(from));
        else if (until > 0) p.add(until < now ? "ended" : "until " + CommunityPage.when(until));
        if (o.has("on")) p.add(bool(o, "on") ? "on" : "off");
        if (!str(o, "who").isEmpty() && c.who) p.add("for " + whoName(str(o, "who")));
        if (o.has("joined")) p.add(num(o, "joined") + " joined");
        if (!str(o, "drawn").isEmpty()) p.add("won by " + str(o, "drawn"));
        if (o.get("tally") instanceof JsonArray t && c.id.equals("polls")) {
            String[] opts = str(o, "opts").split("\\|");
            for (int i = 0; i < opts.length; i++) p.add(opts[i].trim() + " " + (i < t.size() && !t.get(i).isJsonNull() ? t.get(i).getAsLong() : 0));
        }
        if (c.id.equals("codes")) p.add("used " + num(o, "used") + (num(o, "uses") > 0 ? " of " + num(o, "uses") : " times"));
        if (!str(o, "by").isEmpty()) p.add("by " + str(o, "by"));
        return String.join(", ", p);
    }

    private static boolean sure;

    private static void edit(MenuScreen s, Layout l, Col c) {
        l.card(editing.isEmpty() ? "New: " + c.name : c.name, null);
        for (F f : c.f) field(s, l, c, f);
        if (c.who) {
            String[] keys = whos(c), names = new String[keys.length];
            for (int i = 0; i < keys.length; i++) names[i] = whoName(keys[i]);
            l.add(new Widgets.Heading("Who gets it", null));
            l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(keys).indexOf(str(draft, "who"))), i -> { draft.addProperty("who", keys[i]); s.requestRebuild(); }));
        }
        if (c.dates || c.id.equals("temp")) {
            l.add(new Widgets.Heading("When", null));
            l.row(date("from", "Starts (empty: now)"), date("until", "Ends (empty: stays)"));
            l.add(new Widgets.Note(() -> "Like 2h, 3d or 2026-12-31 18:00. " + dates()));
        }
        if (c.id.equals("capes") || c.id.equals("themes")) l.grid(4, List.of(new MoreWidgets.LookCard(draft, c.id.equals("capes"), false, true, () -> {})));
        if (c.id.equals("news") && !str(draft, "pic").isEmpty()) l.add(new MoreWidgets.Picture(str(draft, "pic"), 120));
        List<Widgets.Button> row = new ArrayList<>();
        row.add(new Widgets.Button("Save", Theme.Icon.PAGE, true, () -> save(s, c)));
        row.add(new Widgets.Button("Back", Theme.Icon.BACK, false, () -> { close(); s.requestRebuild(); }));
        if (!editing.isEmpty()) row.add(new Widgets.Button(() -> sure ? "Sure?" : "Delete", Theme.Icon.TRASH, false, () -> true, () -> {
            if (!sure) { sure = true; s.requestRebuild(); return; }
            Hub.staff("col_set", args("c", c.id, "id", editing, "remove", true), r -> done(s, c, r, "Deleted."));
        }));
        l.row(row.toArray(new Widgets.Button[0]));
        l.end();
    }

    private static void save(MenuScreen s, Col c) {
        for (var e : typed.entrySet()) {
            long t = time(e.getValue());
            if (t < 0) { s.toast("I can't read the time \"" + e.getValue() + "\". Type it like 2h, 3d or 2026-12-31 18:00."); return; }
            draft.addProperty(e.getKey(), t);
        }
        JsonObject a = args("c", c.id, "item", draft.deepCopy());
        if (!editing.isEmpty()) a.addProperty("id", editing);
        Hub.staff("col_set", a, r -> done(s, c, r, "Saved. Players get it within a few minutes."));
    }

    private static void done(MenuScreen s, Col c, JsonObject r, String ok) {
        s.toast(r.has("error") ? "Couldn't: " + str(r, "error") + "." : ok);
        if (!r.has("error")) { close(); StaffTools.stale("col"); Live.soon(); }
        s.requestRebuild();
    }

    // ------------------------------------------------------------------ the boxes

    private static void put(String k, String v) { if (v.isEmpty()) draft.remove(k); else draft.addProperty(k, v); }

    private static void field(MenuScreen s, Layout l, Col c, F f) {
        String id = "create." + c.id + "." + f.k;
        switch (f.kind) {
            case "num" -> l.add(new Widgets.TextBox(id, f.label, () -> draft.has(f.k) ? String.valueOf(num(draft, f.k)) : "", v -> {
                String d = v.replaceAll("\\D", "");
                if (d.isEmpty()) draft.remove(f.k); else draft.addProperty(f.k, Long.parseLong(d));
            }, f.max, Theme.Icon.SORT));
            case "date" -> { l.add(date(f.k, f.label)); l.add(new Widgets.Note(() -> "Like 2h, 3d or 2026-12-31 18:00.")); }
            case "on" -> l.add(new Widgets.SwitchRow(f.label, "", () -> bool(draft, f.k), () -> draft.addProperty(f.k, !bool(draft, f.k))));
            case "pick" -> {
                if (!draft.has(f.k)) draft.addProperty(f.k, f.opts[0]);
                String[] names = new String[f.opts.length];
                for (int i = 0; i < names.length; i++) names[i] = Character.toUpperCase(f.opts[i].charAt(0)) + f.opts[i].substring(1);
                l.add(new Widgets.Heading(f.label, null));
                l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(f.opts).indexOf(str(draft, f.k))), i -> { draft.addProperty(f.k, f.opts[i]); s.requestRebuild(); }));
            }
            case "color" -> l.add(new Widgets.TextBox(id, f.label + ", like #22C3E6", () -> str(draft, f.k), v -> { put(f.k, v.trim().toUpperCase(Locale.ROOT)); s.requestRebuild(); }, 7, Theme.Icon.BRUSH));
            case "item" -> {
                List<String> items = items();
                l.add(new Widgets.CycleRow(f.label, "A theme, cape or crosshair colour. Make themes and capes under Looks", () -> str(draft, f.k).isEmpty() ? "None" : cap(CommunityPage.pretty(str(draft, f.k))), d -> {
                    int at = Math.max(0, items.indexOf(str(draft, f.k)));
                    put(f.k, items.get(Math.floorMod(at + d, items.size())));
                }));
            }
            case "one", "ids" -> ids(s, l, f);
            case "lock" -> {
                ids(s, l, f);
                l.add(new Widgets.Note(() -> "Each one is locked to what it's set to in your game right now."));
            }
            case "set" -> {
                JsonObject set = draft.get(f.k) instanceof JsonObject o ? o : null;
                l.add(new Widgets.InfoRow(f.label, "", () -> set == null ? "None yet" : set.size() + " settings"));
                l.row(mine(s, f.k, "My HUD layout", 0), mine(s, f.k, "My crosshair", 1), mine(s, f.k, "My combat", 2), mine(s, f.k, "Everything", 3));
            }
            case "words" -> {
                JsonObject w = draft.get(f.k) instanceof JsonObject o ? o : null;
                l.add(new Widgets.InfoRow(f.label, "", () -> w == null ? "None yet" : w.size() + " words"));
                l.row(new Widgets.Button("Copy the menu's words", Theme.Icon.PAGE, false, () -> {
                    JsonObject all = new JsonObject();
                    for (String x : MenuEdits.words()) all.addProperty(x, w == null ? "" : str(w, x));
                    Minecraft.getInstance().keyboardHandler.setClipboard(new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(all));
                    s.toast(all.size() + " words copied: every text you've seen in the menu since you started the game. Write the translation after each one.");
                }), new Widgets.Button("Paste translated words", Theme.Icon.RESET, true, () -> {
                    try {
                        JsonObject all = JsonParser.parseString(Minecraft.getInstance().keyboardHandler.getClipboard()).getAsJsonObject(), keep = new JsonObject();
                        for (var e : all.entrySet()) if (e.getValue().isJsonPrimitive() && !e.getValue().getAsString().isBlank()) keep.addProperty(e.getKey(), e.getValue().getAsString());
                        draft.add(f.k, keep);
                        s.toast(keep.size() + " words.");
                    } catch (Exception e) {
                        s.toast("Copy the translated words first.");
                    }
                    s.requestRebuild();
                }));
            }
            case "perms" -> {
                l.add(new Widgets.Heading(f.label, null));
                List<vantage.ui.Widget> cells = new ArrayList<>();
                for (var e : StaffTools.PERM_TEXT.entrySet()) cells.add(new Widgets.SwitchRow(switch (e.getKey()) {
                    case "dm" -> "Message players";
                    case "push" -> "Send settings";
                    case "announce" -> "Popups";
                    case "moderate" -> "Block players";
                    case "spectate" -> "Live view";
                    case "audit" -> "Audit log";
                    case "stats" -> "Export stats";
                    case "chat" -> "Staff chat";
                    case "board" -> "Leaderboard";
                    default -> cap(e.getKey());
                }, e.getValue(), () -> list(f.k).contains(e.getKey()), () -> toggle(f.k, e.getKey())));
                l.grid(l.wide() ? 3 : 2, cells);
            }
            case "replay" -> {
                JsonObject r = StaffTools.get("replays", null, 60_000);
                l.add(new Widgets.Heading(f.label, null));
                if (!StaffTools.err(l, r)) {
                    int shown = 0;
                    for (JsonElement e : StaffTools.rows(r)) {
                        if (++shown > 12) break;
                        JsonObject o = e.getAsJsonObject();
                        boolean on = str(o, "id").equals(str(draft, f.k));
                        l.add(new Widgets.ActionRow(str(o, "by") + " vs " + str(o, "opp"), str(o, "note"), on ? "Picked" : "Pick", on, () -> { put(f.k, str(o, "id")); s.requestRebuild(); }));
                    }
                    if (shown == 0) l.add(new Widgets.Note(() -> "No shared replays yet. Share one from Settings > General first."));
                }
            }
            default -> l.add(new Widgets.TextBox(id, f.label, () -> str(draft, f.k).replace("\n", "\\n"), v -> put(f.k, v.replace("\\n", "\n")), f.max, Theme.Icon.PAGE));
        }
    }

    private static Widgets.Button mine(MenuScreen s, String k, String name, int what) {
        return new Widgets.Button(name, Theme.Icon.PAGE, false, () -> { draft.add(k, StaffTools.mySettings(what)); s.requestRebuild(); });
    }

    /** Settings, pages and mods by name: search, then add. For "lock" they're kept as id: my value. */
    private static void ids(MenuScreen s, Layout l, F f) {
        l.add(new Widgets.Heading(f.label, null));
        List<String> have = new ArrayList<>();
        if (f.kind.equals("lock")) { if (draft.get(f.k) instanceof JsonObject o) have.addAll(o.keySet()); }
        else have.addAll(list(f.k));
        for (String id : have) l.add(new Widgets.ActionRow(Live.nameOf(id), id, "Remove", false, () -> {
            if (draft.get(f.k) instanceof JsonObject o) o.remove(id); else toggle(f.k, id);
            s.requestRebuild();
        }));
        l.add(new Widgets.TextBox("create.find", "Search a setting, page or mod to add", () -> search, v -> { search = v; s.requestRebuild(); }, 40, Theme.Icon.SEARCH));
        String q = search.trim().toLowerCase(Locale.ROOT);
        if (q.length() < 2) return;
        int shown = 0;
        for (String[] x : targets(f.kind.equals("lock"))) {
            if (have.contains(x[0]) || !(x[1] + " " + x[0]).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (++shown > 8) { l.add(new Widgets.Note(() -> "Type more to see the rest.")); break; }
            l.add(new Widgets.ActionRow(x[1], x[0], "Add", false, () -> {
                if (f.kind.equals("lock")) {
                    JsonObject o = draft.get(f.k) instanceof JsonObject y ? y : new JsonObject();
                    for (Option<?> op : Settings.all()) if (op.id.equals(x[0])) o.add(x[0], args("value", op.toJson()));
                    draft.add(f.k, o);
                } else if (f.kind.equals("one")) draft.addProperty(f.k, x[0]);
                else toggle(f.k, x[0]);
                search = "";
                s.requestRebuild();
            }));
        }
    }

    /** What can be turned off or locked: id and name. */
    static List<String[]> targets(boolean settingsOnly) {
        List<String[]> out = new ArrayList<>();
        if (!settingsOnly) {
            for (var p : Pages.LOCKABLE) out.add(new String[]{Locks.PAGE + p.title(), p.title() + " page"});
            for (var m : ModsPage.mods()) out.add(new String[]{Locks.MOD + m.name, m.name + " mod"});
        }
        for (Option<?> o : Settings.all()) {
            if (o.id.startsWith("staff.") || o.id.startsWith("updates.") || !settingsOnly && !(o instanceof vantage.config.BoolOption)) continue;
            String n = Live.nameOf(o.id);
            if (!n.equals(o.id)) out.add(new String[]{o.id, n});
        }
        return out;
    }

    private static List<String> list(String k) {
        List<String> out = new ArrayList<>();
        for (String x : str(draft, k).split(",")) if (!x.isBlank()) out.add(x.trim());
        return out;
    }

    private static void toggle(String k, String v) {
        List<String> l = list(k);
        if (!l.remove(v)) l.add(v);
        put(k, String.join(",", l));
    }

    static List<String> items() {
        List<String> out = new ArrayList<>(List.of(""));
        out.addAll(List.of(Cosmetics.ITEMS));
        for (JsonObject o : Live.all("themes")) out.add("theme:" + slug(str(o, "name")));
        for (JsonObject o : Live.all("capes")) out.add("cape:" + slug(str(o, "name")));
        return out;
    }

    static String slug(String n) {
        String s = n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    private static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    // ------------------------------------------------------------------ who and when

    private static String[] whos(Col c) {
        List<String> out = new ArrayList<>(List.of("", "players", "staff", "testers", "mc:26.3", "mc:26.2", "mc:1.21.11"));
        if (c.id.equals("themes") || c.id.equals("capes")) out.add("given");
        out.addAll(groups());
        String now = str(draft, "who");
        if (!out.contains(now)) out.add(now);
        return out.toArray(new String[0]);
    }

    /** Your groups, as they're written in who. */
    static List<String> groups() {
        List<String> out = new ArrayList<>();
        if (Hub.owner()) for (JsonElement e : StaffTools.rows(StaffTools.get("col", args("c", "groups"), 60_000))) out.add("group:" + str(e.getAsJsonObject(), "name"));
        return out;
    }

    static String whoName(String w) {
        return switch (w) {
            case "", "everyone" -> "Everyone";
            case "players" -> "Players only";
            case "staff" -> "Staff";
            case "testers" -> "Testers";
            case "given" -> "Only who I give it to";
            default -> w.startsWith("mc:") ? w.substring(3) : w.startsWith("group:") ? w.substring(6) : w;
        };
    }

    private static final DateTimeFormatter AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static Widgets.TextBox date(String k, String label) {
        return new Widgets.TextBox("create.date." + k, label, () -> typed.containsKey(k) ? typed.get(k) : num(draft, k) > 0 ? show(num(draft, k)) : "", v -> typed.put(k, v), 20, Theme.Icon.BULB);
    }

    static String show(long at) { return AT.format(java.time.Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())); }

    private static String dates() {
        StringBuilder b = new StringBuilder();
        for (var e : typed.entrySet()) {
            long t = time(e.getValue());
            if (t > 0) b.append(e.getKey().equals("until") ? "Ends " : "Starts ").append(show(t)).append(". ");
        }
        return b.toString();
    }

    /** "2h", "3d", "45m" from now, or a date in your time zone. 0 for empty, -1 when it can't be read. */
    static long time(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return 0;
        var m = java.util.regex.Pattern.compile("(\\d{1,4})\\s*([mhdw])").matcher(t);
        if (m.matches()) return System.currentTimeMillis() + Long.parseLong(m.group(1)) * switch (m.group(2)) {
            case "m" -> 60_000L;
            case "h" -> 3_600_000L;
            case "w" -> 7 * 86_400_000L;
            default -> 86_400_000L;
        };
        try {
            if (t.matches("\\d{4}-\\d{2}-\\d{2}")) t += " 00:00";
            return LocalDateTime.parse(t, AT).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception e) {
            return -1;
        }
    }
}
