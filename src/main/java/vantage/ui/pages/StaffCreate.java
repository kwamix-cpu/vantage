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

    /** One box. kind: text, num, date, color, noColor (can be empty), on, pick (opts), sound, answers, item, ids (settings and pages), one (a single id), set (my settings), lock, words, perms, replay. */
    private record F(String k, String label, String kind, int max, String... opts) {}

    private record Col(String id, String name, String what, boolean dates, boolean who, F... f) {}

    private static F text(String k, String label, int max) { return new F(k, label, "text", max); }

    private static F n(String k, String label) { return new F(k, label, "num", 9); }

    private static F item(String label) { return new F("item", label, "item", 50); }

    private static final String[] STAT = {"wins", "fights", "points", "challenges", "invites", "friends"};
    private static final Col[][] COLS = {
            {
                    new Col("news", "What's new", "A page players see once, after they get this version", true, true, text("v", "Vantage version, like 1.3.15 (empty: everyone)", 24), text("title", "Title", 60), text("text", "Text", 1500), text("pic", "Picture in the repo, like pictures/new.png", 120)),
                    new Col("welcome", "Welcome", "A page players see once when they open the menu", true, true, text("title", "Title", 60), text("text", "Text", 1000)),
                    new Col("guides", "Guides", "On Community > Help", true, true, text("title", "Title", 60), text("text", "Text", 3000)),
                    new Col("training", "Staff training", "Guides only staff can read", true, false, text("title", "Title", 60), text("text", "Text", 3000)),
                    new Col("sections", "Menu pages", "Your own page in the side menu", true, true, text("title", "Title", 40), text("text", "Text", 3000), text("button", "Button text", 30), text("link", "Button link, https://...", 200)),
                    new Col("servers", "Servers", "A server page with Join on Community > Servers", true, true, text("name", "Name", 40), text("host", "Address, like play.example.net", 80), text("text", "About it", 500), text("pic", "Picture in the repo, like pictures/server.png", 120)),
                    new Col("langs", "Languages", "The menu in another language", false, true, text("name", "Language name", 30), new F("words", "Words", "words", 0)),
            },
            {
                    new Col("flags", "Turn features off", "Turns a setting, page or mod off for everyone, with a message", true, true, new F("target", "What to turn off", "one", 80), text("text", "Message, like Back tomorrow", 160)),
                    new Col("rules", "Server rules", "Turns settings off while a player is on a server", true, true, new F("host", "Server address, like example.net", "text", 80), new F("off", "What's off there", "ids", 1500), text("text", "Message", 160)),
                    new Col("notices", "Server notices", "A message when a player joins a server", true, true, text("host", "Server address, like example.net", 80), text("text", "Message", 240)),
                    new Col("presets", "Lock presets", "Locks a set of settings with one switch", true, true, text("name", "Name", 40), text("text", "Message", 160), new F("set", "Locked to my values", "lock", 0), new F("on", "On", "on", 0)),
                    new Col("library", "Ready-made settings", "Settings players can pick on Community > Extras", true, true, text("name", "Name", 40), text("text", "About it", 200), new F("set", "Settings", "set", 0)),
                    new Col("kits", "Kits", "Tells Vantage which gamemode a kit is", false, true, text("name", "Name", 24), text("items", "Items, like diamond_sword, golden_apple", 300), new F("mode", "Gamemode", "pick", 24, CoachMode.labels())),
                    new Col("coach", "Coach lines", "Advice the coach gives at the start of a fight", true, true, text("text", "Advice", 160)),
                    new Col("tips", "Tips", "Short tips for players", true, true, text("text", "Tip", 200), new F("when", "Where", "pick", 8, "menu", "loss")),
            },
            {
                    new Col("polls", "Votes", "Players vote on Community > Home", true, true, text("text", "Question", 200), new F("opts", "Answers", "answers", 400), new F("kind", "About", "pick", 8, "poll", "update")),
                    new Col("giveaways", "Giveaways", "Players join and the server draws the winner", false, true, text("name", "Name", 60), item("Prize (or empty)"), new F("draw", "Winner drawn", "date", 20), n("winners", "How many winners")),
                    new Col("tours", "Tournaments", "Players sign up; run it on the Board tab", true, true, text("name", "Name", 60), text("text", "About it", 300), new F("start", "Starts", "date", 20), n("size", "Most players")),
                    new Col("challenges", "Daily challenges", "Something to do every day", true, true, text("name", "Name, like Win 3 fights", 40), new F("stat", "Counts", "pick", 16, "wins", "fights"), n("amount", "How many"), item("Prize (or empty)")),
                    new Col("achievements", "Achievements", "Something to work towards", false, true, text("name", "Name", 40), text("text", "About it", 120), new F("stat", "Counts", "pick", 16, STAT), n("amount", "How many"), item("Prize (or empty)")),
                    new Col("codes", "Reward codes", "A code that gives a cosmetic", true, false, text("code", "Code, like SUMMER25", 24), item("What it gives"), n("uses", "How many players can use it (0: no limit)"), n("days", "Days they keep it (0: forever)")),
                    new Col("week", "Player of the week", "On Community > Home", true, true, text("name", "Player", 16), text("text", "Why", 200)),
                    new Col("fight", "Fight of the week", "A shared replay everyone can watch", true, true, new F("replay", "Shared replay", "replay", 24), text("text", "About it", 200)),
            },
            {
                    new Col("themes", "Themes", "Menu colours that move between two colours", true, true, text("name", "Name", 30), new F("a", "First colour", "color", 7), new F("b", "Second colour", "color", 7), new F("bg", "Menu background", "noColor", 7), n("speed", "Seconds for one wave")),
                    new Col("capes", "Capes", "Capes other Vantage players see", true, true, text("name", "Name", 30), new F("a", "First colour", "color", 7), new F("b", "Second colour", "color", 7), new F("style", "Pattern", "pick", 16, Capes.STYLES),
                            new F("c", "Third colour", "color", 7), new F("size", "Pattern size", "pick", 8, "Normal", "Small", "Big"), new F("flip", "Turn the pattern around", "on", 0), new F("shade", "Folds, like real cloth", "on", 0),
                            new F("mark", "Symbol", "pick", 16, Capes.symbols()), new F("mc", "Symbol colour", "color", 7), new F("spot", "Where the symbol goes", "pick", 8, "Middle", "Top", "Bottom"), new F("msize", "Symbol size", "pick", 8, "Normal", "Small", "Big"),
                            new F("edge", "Edge", "pick", 8, "None", "Thin", "Thick"), new F("ec", "Edge colour", "color", 7)),
                    new Col("looks", "Seasonal looks", "Falling snow, leaves and more behind the menu", true, true, new F("kind", "What falls", "pick", 16, "Snow", "Leaves", "Petals", "Confetti", "Hearts"), new F("color", "Colour", "color", 7), text("text", "Name for yourself", 80)),
                    new Col("sounds", "Sound packs", "Which game sounds play on hits and kills", true, true, text("name", "Name", 30), new F("hit", "Hit sound", "sound", 80), new F("crit", "Critical hit sound", "sound", 80), new F("kill", "Kill sound", "sound", 80), n("pitch", "Pitch (100 is normal)")),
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

    private static Col col(String id) {
        for (Col[] g : COLS) for (Col c : g) if (c.id.equals(id)) return c;
        throw new IllegalArgumentException(id);
    }

    static String name(String id) { return col(id).name; }

    static String what(String id) { return col(id).what; }

    /** What the item being made is called, null while none is. */
    static String editingName() { return editing == null ? null : editing.isEmpty() ? "New" : name; }

    private static String name;             // the open item's name when it was opened
    private static int step;                // which part of a cape is being changed
    private static boolean whoOpen;         // "Who and when" is open
    private static String editing;          // the item's id, "" for a new one, null for the list
    private static JsonObject draft;
    private static String search = "", whoOther = "";
    private static final java.util.Map<String, String> typed = new java.util.HashMap<>();

    /** One of the lists: what's in it, or the item that's open. */
    static void build(MenuScreen s, Layout l, String id) {
        if (StaffTools.needSignIn(s, l)) return;
        Col c = col(id);
        if (StudioPage.makes(id)) {
            l.add(new Widgets.ActionRow(c.name, c.what, "Open the designer", true, () -> s.open(Pages.STUDIO.on(id))));
            return;
        }
        if (editing != null) { edit(s, l, c); return; }
        JsonObject r = StaffTools.get("col", args("c", c.id), 60_000);
        l.card(c.name, null);
        l.add(new Widgets.Note(() -> c.what));
        if (StaffTools.err(l, r)) { l.end(); return; }
        l.add(new Widgets.Button("New", Theme.Icon.PAGE, true, () -> { open("", new JsonObject()); s.fresh(); }));
        for (JsonElement e : StaffTools.rows(r)) {
            JsonObject o = e.getAsJsonObject();
            l.add(new Widgets.ActionRow(head(c, o), line(c, o), "Edit", false, () -> { edit(c.id, o); s.fresh(); }));
        }
        if (StaffTools.rows(r).isEmpty()) l.add(new Widgets.Note(() -> "None yet."));
        l.end();
    }

    // ------------------------------------------------------------------ for the designer page

    static boolean isOpen() { return editing != null; }

    static JsonObject draft() { return draft; }

    static void create() { open("", new JsonObject()); }

    static void edit(String id, JsonObject o) {
        open(str(o, "id"), o.deepCopy());
        name = head(col(id), o);
    }

    /** Who gets it and when, in one line. */
    static String line(String id, JsonObject o) { return line(col(id), o); }

    /** The parts an item is made in. */
    static String[] steps(String id) { return id.equals("capes") ? STEPS : id.equals("themes") ? new String[]{"Start from", "Colours", "Who and when"} : new String[]{"Design", "Who and when"}; }

    static int step() { return step; }

    static void step(int i) { step = i; }

    /** One part of the open item. */
    static void part(MenuScreen s, Layout l, String id) {
        Col c = col(id);
        String[] steps = steps(id);
        if (id.equals("capes")) capePart(s, l, c);
        else if (step == steps.length - 1) { l.card(null, null); whoWhen(s, l, c); l.end(); }
        else if (id.equals("themes") && step == 0) startTheme(s, l);
        else {
            l.card(steps[step], null);
            for (F f : c.f) field(s, l, c, f);
            if (id.equals("themes")) l.add(swap(s));
            l.end();
        }
        if (step < steps.length - 1) l.add(new Widgets.Button("Next: " + steps[step + 1], Theme.Icon.RIGHT, false, () -> { step++; s.fresh(); }));
    }

    static List<Widgets.Button> buttons(MenuScreen s, String id) { return buttons(s, col(id)); }

    private static void open(String id, JsonObject o) {
        editing = id;
        draft = o;
        typed.clear();
        OTHER.clear();
        search = "";
        whoOther = "";
        name = "";
        step = 0;
        whoOpen = false;
        Widgets.TextBox.focused = null;
    }

    static void close() { editing = null; draft = null; sure = false; Widgets.TextBox.focused = null; }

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
        if (c.id.equals("temp")) whoWhen(s, l, c);
        else if (c.who || c.dates) {
            l.add(new Widgets.ActionRow("Who and when", whoWhenLine(c), whoOpen ? "Close" : "Change", false, () -> { whoOpen = !whoOpen; s.requestRebuild(); }));
            if (whoOpen) whoWhen(s, l, c);
        }
        if (c.id.equals("news") && !str(draft, "pic").isEmpty()) l.add(new MoreWidgets.Picture(str(draft, "pic"), 120));
        l.row(buttons(s, c).toArray(new Widgets.Button[0]));
        l.end();
    }

    private static List<Widgets.Button> buttons(MenuScreen s, Col c) {
        List<Widgets.Button> row = new ArrayList<>();
        row.add(new Widgets.Button("Save", Theme.Icon.PAGE, true, () -> save(s, c)));
        if (!StudioPage.makes(c.id)) row.add(new Widgets.Button("Back", Theme.Icon.BACK, false, () -> { close(); s.fresh(); }));
        if (!editing.isEmpty()) row.add(new Widgets.Button(() -> sure ? "Sure?" : "Delete", Theme.Icon.TRASH, false, () -> true, () -> {
            if (!sure) { sure = true; s.requestRebuild(); return; }
            Hub.staff("col_set", args("c", c.id, "id", editing, "remove", true), r -> done(s, c, r, "Deleted."));
        }));
        return row;
    }

    private static void whoWhen(MenuScreen s, Layout l, Col c) {
        if (c.who) {
            String[] keys = whos(c), names = new String[keys.length];
            for (int i = 0; i < keys.length; i++) names[i] = whoName(keys[i]);
            l.add(new Widgets.Heading("Who gets it", null));
            l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(keys).indexOf(str(draft, "who"))), i -> { draft.addProperty("who", keys[i]); s.requestRebuild(); }));
        }
        if (c.dates || c.id.equals("temp")) {
            when(s, l, "from", "Starts", new String[]{"Now", "In 1 hour", "Tomorrow", "In 3 days", "In a week"}, new String[]{"", "1h", "1d", "3d", "1w"});
            when(s, l, "until", "Lasts", c.id.equals("temp") ? new String[]{"1 day", "3 days", "1 week", "2 weeks", "1 month"} : new String[]{"Until I remove it", "1 hour", "1 day", "3 days", "1 week", "1 month"},
                    c.id.equals("temp") ? new String[]{"1d", "3d", "1w", "2w", "30d"} : new String[]{"", "1h", "1d", "3d", "1w", "30d"});
            if (!dates().isEmpty()) l.add(new Widgets.Note(StaffCreate::dates));
        }
    }

    /** "Everyone, from now until you remove it". */
    private static String whoWhenLine(Col c) {
        long from = at("from"), until = at("until"), now = System.currentTimeMillis();
        if (!typed.containsKey("from")) from = num(draft, "from");
        if (!typed.containsKey("until")) until = num(draft, "until");
        String who = c.who ? whoName(str(draft, "who")) : "";
        String when = !c.dates ? "" : (from > now ? "from " + show(from) : "from now") + (until > 0 ? " until " + show(until) : " until you remove it");
        return who + (who.isEmpty() || when.isEmpty() ? "" : ", ") + when;
    }

    private static void save(MenuScreen s, Col c) {
        for (var e : typed.entrySet()) {
            long t = at(e.getKey());
            if (t < 0) { s.toast("I can't read the time \"" + e.getValue() + "\". Type it like 2h, 3d or 2026-12-31 18:00."); return; }
            draft.addProperty(e.getKey(), t);
        }
        for (F f : c.f) if (f.kind.equals("answers")) {   // boxes left empty in between
            List<String> given = new ArrayList<>();
            for (String x : str(draft, f.k).split("\\|")) if (!x.isBlank()) given.add(x.trim());
            put(f.k, String.join("|", given));
        }
        JsonObject a = args("c", c.id, "item", draft.deepCopy());
        if (!editing.isEmpty()) a.addProperty("id", editing);
        Hub.staff("col_set", a, r -> done(s, c, r, "Saved. Players get it within a few minutes."));
    }

    private static void done(MenuScreen s, Col c, JsonObject r, String ok) {
        s.toast(r.has("error") ? "Couldn't: " + str(r, "error") + "." : ok);
        if (!r.has("error")) { close(); StaffTools.stale("col"); Live.soon(); s.fresh(); }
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
            case "date" -> when(s, l, f.k, f.label, new String[]{"In 1 hour", "Tomorrow", "In 3 days", "In a week"}, new String[]{"1h", "1d", "3d", "1w"});
            case "on" -> l.add(new Widgets.SwitchRow(f.label, "", () -> bool(draft, f.k), () -> draft.addProperty(f.k, !bool(draft, f.k))));
            case "pick" -> {
                if (!draft.has(f.k)) draft.addProperty(f.k, f.opts[0]);
                String[] names = new String[f.opts.length];
                for (int i = 0; i < names.length; i++) names[i] = Character.toUpperCase(f.opts[i].charAt(0)) + f.opts[i].substring(1);
                l.add(new Widgets.Heading(f.label, null));
                l.add(new Widgets.Chips(names, () -> Math.max(0, List.of(f.opts).indexOf(str(draft, f.k))), i -> { draft.addProperty(f.k, f.opts[i]); s.requestRebuild(); }));
            }
            case "color", "noColor" -> l.add(new MoreWidgets.ColorPick(f.label, () -> str(draft, f.k), v -> put(f.k, v), f.kind.equals("noColor")));
            case "sound" -> {
                l.add(new Widgets.CycleRow(f.label, "Click to go through them and hear each one", () -> soundName(str(draft, f.k)), d -> {
                    int at = -1;
                    for (int i = 0; i < SOUNDS.length; i++) if (SOUNDS[i][1].equals(str(draft, f.k))) at = i;
                    put(f.k, SOUNDS[Math.floorMod(at + d, SOUNDS.length)][1]);
                    vantage.remote.SoundPacks.play(draft, str(draft, f.k));
                }));
            }
            case "answers" -> {
                l.add(new Widgets.Heading(f.label, null));
                String[] now = str(draft, f.k).split("\\|", -1);
                int boxes = Math.min(8, Math.max(2, now.length + (now[now.length - 1].isBlank() ? 0 : 1)));
                for (int i = 0; i < boxes; i++) {
                    int n = i;
                    l.add(new Widgets.TextBox(id + i, "Answer " + (i + 1), () -> part(str(draft, f.k), n), v -> { put(f.k, withPart(str(draft, f.k), n, v)); s.requestRebuild(); }, 40, Theme.Icon.CHAT));
                }
            }
            case "item" -> {
                List<String> items = items();
                l.add(new Widgets.CycleRow(f.label, "A theme, cape or crosshair colour. Make themes and capes in the designer", () -> str(draft, f.k).isEmpty() ? "None" : cap(CommunityPage.pretty(str(draft, f.k))), d -> {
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
            default -> {
                l.add(new Widgets.TextBox(id, f.label, () -> str(draft, f.k).replace("\n", "\\n"), v -> put(f.k, v.replace("\\n", "\n")), f.max, Theme.Icon.PAGE));
                if (f.max >= 1000 && f.k.equals("text")) l.row(more(f, id, "New line", "\n"), more(f, id, "Add a heading", "\n# "));
            }
        }
    }

    /** Adds a line or heading to a long text, and carries on typing there. */
    private static Widgets.Button more(F f, String id, String name, String add) {
        return new Widgets.Button(name, Theme.Icon.PAGE, false, () -> {
            String t = str(draft, f.k);
            put(f.k, t + (t.isEmpty() ? add.stripLeading() : add));
            Widgets.TextBox.focused = id;
        });
    }

    static String part(String all, int i) {
        String[] p = all.split("\\|", -1);
        return i < p.length ? p[i] : "";
    }

    /** The answers with one of them changed. */
    static String withPart(String all, int i, String v) {
        List<String> p = new ArrayList<>(List.of(all.split("\\|", -1)));
        while (p.size() <= i) p.add("");
        p.set(i, v.replace("|", "/"));
        while (p.size() > 1 && p.get(p.size() - 1).isEmpty()) p.remove(p.size() - 1);
        return String.join("|", p);
    }

    /** The game's own sounds that work well for hits and kills, by a plain name. */
    private static final String[][] SOUNDS = {{"Normal", ""}, {"Arrow ding", "entity.arrow.hit_player"}, {"Bell", "block.note_block.bell"}, {"Chime", "block.note_block.chime"}, {"Pling", "block.note_block.pling"},
            {"Harp", "block.note_block.harp"}, {"Click", "block.note_block.hat"}, {"Drum", "block.note_block.basedrum"}, {"Snare", "block.note_block.snare"}, {"8-bit", "block.note_block.bit"}, {"Cow bell", "block.note_block.cow_bell"},
            {"Experience", "entity.experience_orb.pickup"}, {"Level up", "entity.player.levelup"}, {"Pop", "entity.item.pickup"}, {"Crystal", "block.amethyst_block.chime"}, {"Glass", "block.glass.break"},
            {"Anvil", "block.anvil.land"}, {"Critical hit", "entity.player.attack.crit"}, {"Strong hit", "entity.player.attack.strong"}, {"Sweep", "entity.player.attack.sweep"}, {"Shield", "item.shield.block"},
            {"Thunder", "entity.lightning_bolt.thunder"}, {"Firework", "entity.firework_rocket.blast"}, {"Explosion", "entity.generic.explode"}, {"Totem", "item.totem.use"}, {"Challenge done", "ui.toast.challenge_complete"}, {"Village bell", "block.bell.use"}};

    private static String soundName(String id) {
        String bare = id.startsWith("minecraft:") ? id.substring(10) : id;
        for (String[] x : SOUNDS) if (x[1].equals(bare)) return x[0];
        return id;
    }

    // ------------------------------------------------------------------ capes and themes

    /** Name, colours and pattern (then symbol, its colour, edge, its colour) to start from. */
    private static final String[][] CAPES = {{"Ocean", "#22C3E6", "#1D4ED8", "Waves", "None", "", "None", ""}, {"Fire", "#EF4444", "#FACC15", "Fade", "Flame", "#FFFFFF", "None", ""},
            {"Royal", "#5B21B6", "#8B5CF6", "Diamonds", "Crown", "#FFAA00", "Thick", "#FFAA00"}, {"Candy", "#EF4444", "#FFFFFF", "Diagonal", "None", "", "None", ""},
            {"Night", "#1E293B", "#000000", "Fade", "Moon", "#FEF08A", "Thin", "#6B7280"}, {"Frost", "#9BE7FF", "#3B82F6", "Fade", "Snowflake", "#FFFFFF", "Thin", "#FFFFFF"},
            {"Love", "#EC4899", "#F9A8D4", "Side fade", "Heart", "#FFFFFF", "None", ""}, {"Logo", "#1E293B", "#22C3E6", "Plain", "Vantage", "#22C3E6", "Thin", "#22C3E6"}};
    private static final String[][] THEMES = {{"Ocean", "#22C3E6", "#1D4ED8"}, {"Sunset", "#F97316", "#EC4899"}, {"Forest", "#84CC16", "#14532D"}, {"Galaxy", "#8B5CF6", "#1D4ED8"},
            {"Fire", "#EF4444", "#FACC15"}, {"Candy", "#EC4899", "#22C3E6"}, {"Gold", "#FFAA00", "#FEF08A"}, {"Silver", "#C0C7D1", "#6B7280"}};

    private static JsonObject cape(String[] x) {
        JsonObject o = args("name", x[0], "a", x[1], "b", x[2], "style", x[3], "mark", x[4], "edge", x[6]);
        if (!x[5].isEmpty()) o.addProperty("mc", x[5]);
        if (!x[7].isEmpty()) o.addProperty("ec", x[7]);
        return o;
    }

    /** Puts a design in the item being made; your own name, players and dates stay. */
    private static void use(MenuScreen s, JsonObject from, String... clear) {
        for (String k : clear) draft.remove(k);
        for (var e : from.entrySet()) if (!e.getKey().equals("name") || str(draft, "name").isBlank()) draft.add(e.getKey(), e.getValue());
        s.requestRebuild();
    }

    private static void startCape(MenuScreen s, Layout l) {
        l.add(new Widgets.Heading("Start from", null));
        List<vantage.ui.Widget> cards = new ArrayList<>();
        for (String[] x : CAPES) { JsonObject o = cape(x); cards.add(new MoreWidgets.LookCard(o, "capes", false, true, "Use this design", () -> use(s, o, "size", "flip", "shade", "spot", "msize"))); }
        l.grid(4, cards);
        l.add(new Widgets.Button("Surprise me", Theme.Icon.STAR, false, () -> surprise(s)));
    }

    /** The parts of a cape, and the boxes on each. */
    private static final String[] STEPS = {"Design", "Colours", "Pattern", "Symbol", "Edge", "Who and when"};
    private static final List<List<String>> STEP_BOXES = List.of(List.of("name"), List.of("a", "b", "c"), List.of("style", "size", "flip", "shade"), List.of("mark", "mc", "spot", "msize"), List.of("edge", "ec"), List.of());

    private static void capePart(MenuScreen s, Layout l, Col c) {
        for (String[] k : new String[][]{{"a", "#22C3E6"}, {"b", "#1E293B"}, {"c", "#FFFFFF"}, {"mc", "#FFFFFF"}, {"ec", "#FFFFFF"}}) if (str(draft, k[0]).isEmpty()) draft.addProperty(k[0], k[1]);
        l.card(step < 2 ? STEPS[step] : null, null);   // the other steps start with a heading of their own
        for (F f : c.f) if (STEP_BOXES.get(step).contains(f.k) && used(f.k)) field(s, l, c, f);
        if (step == 0) startCape(s, l);
        if (step == 1) l.add(swap(s));
        if (step == 5) whoWhen(s, l, c);
        l.end();
    }

    private static void startTheme(MenuScreen s, Layout l) {
        if (str(draft, "a").isEmpty()) draft.addProperty("a", "#22C3E6");
        if (str(draft, "b").isEmpty()) draft.addProperty("b", "#1D4ED8");
        l.add(new Widgets.Heading("Start from", null));
        List<vantage.ui.Widget> cards = new ArrayList<>();
        for (String[] x : THEMES) { JsonObject o = args("name", x[0], "a", x[1], "b", x[2]); cards.add(new MoreWidgets.LookCard(o, "themes", false, true, "Use these colours", () -> use(s, o))); }
        l.grid(3, cards);
    }

    private static Widgets.Button swap(MenuScreen s) {
        return new Widgets.Button("Swap the two colours", Theme.Icon.SWAP, false, () -> {
            String a = str(draft, "a"), b = str(draft, "b");
            put("a", b);
            put("b", a);
        });
    }

    private static void surprise(MenuScreen s) {
        var r = java.util.concurrent.ThreadLocalRandom.current();
        String[] marks = Capes.symbols();
        float hue = r.nextFloat();
        draft.addProperty("a", MoreWidgets.color(hue, 0.55f + r.nextFloat() * 0.4f, 0.6f + r.nextFloat() * 0.4f));
        draft.addProperty("b", MoreWidgets.color(hue + (r.nextBoolean() ? 0.08f : 0.5f), 0.6f, 0.2f + r.nextFloat() * 0.5f));
        draft.addProperty("c", MoreWidgets.color(hue + 0.3f, 0.5f, 0.9f));
        draft.addProperty("style", Capes.STYLES[r.nextInt(Capes.STYLES.length)]);
        draft.addProperty("mark", r.nextInt(3) == 0 ? "None" : marks[1 + r.nextInt(marks.length - 1)]);
        draft.addProperty("mc", r.nextInt(3) == 0 ? "#FFAA00" : "#FFFFFF");
        draft.addProperty("edge", new String[]{"None", "Thin", "Thick"}[r.nextInt(3)]);
        draft.addProperty("ec", str(draft, "mc"));
        s.requestRebuild();
    }

    /** Whether a cape's option does anything with what's picked now. */
    private static boolean used(String k) {
        boolean mark = !str(draft, "mark").isEmpty() && !str(draft, "mark").equals("None"), edge = !str(draft, "edge").isEmpty() && !str(draft, "edge").equals("None");
        return switch (k) {
            case "c" -> Capes.THREE.contains(str(draft, "style"));
            case "size" -> Capes.SIZED.contains(str(draft, "style"));
            case "flip" -> !str(draft, "style").equals("Plain");
            case "mc", "spot", "msize" -> mark;
            case "ec" -> edge;
            default -> true;
        };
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

    /** The times where "Other" is open, to type a date. */
    private static final java.util.Set<String> OTHER = new java.util.HashSet<>();

    /** A time to click, with "Other" to type one. typed holds what it's set to until you save. */
    private static void when(MenuScreen s, Layout l, String k, String label, String[] names, String[] values) {
        if (!typed.containsKey(k) && num(draft, k) > 0) { typed.put(k, show(num(draft, k))); OTHER.add(k); }
        String[] all = java.util.Arrays.copyOf(names, names.length + 1);
        all[names.length] = "Other";
        l.add(new Widgets.Heading(label, null));
        l.add(new Widgets.Chips(all, () -> OTHER.contains(k) ? names.length : List.of(values).indexOf(typed.getOrDefault(k, "")), i -> {
            if (i == names.length) OTHER.add(k); else { OTHER.remove(k); typed.put(k, values[i]); }
            s.requestRebuild();
        }));
        if (OTHER.contains(k)) l.add(new Widgets.TextBox("create.date." + k, "A date and time, like 2026-12-31 18:00", () -> typed.getOrDefault(k, ""), v -> typed.put(k, v), 20, Theme.Icon.BULB));
    }

    /** The time picked for this box. "Lasts 3 days" counts from when it starts. */
    private static long at(String k) {
        long t = time(typed.getOrDefault(k, "")), now = System.currentTimeMillis();
        if (k.equals("until") && t > 0 && !OTHER.contains(k)) t += Math.max(0, time(typed.getOrDefault("from", "")) - now);
        return t;
    }

    static String show(long at) { return AT.format(java.time.Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())); }

    private static String dates() {
        StringBuilder b = new StringBuilder();
        for (var e : typed.entrySet()) {
            long t = at(e.getKey());
            if (t > 0 && (e.getKey().equals("from") || e.getKey().equals("until"))) b.append(e.getKey().equals("until") ? "Ends " : "Starts ").append(show(t)).append(". ");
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
