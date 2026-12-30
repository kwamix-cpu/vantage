package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.Minecraft;
import vantage.badge.Presence;
import vantage.badge.Roles;
import vantage.compat.Mc;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.config.TextOption;
import vantage.remote.GitHubFiles;
import vantage.remote.Hub;
import vantage.remote.ModMode;
import vantage.remote.Remote;
import vantage.remote.Updater;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Staff page, only in the sidebar for Vantage staff (roles.json). Staff get the Mod Mode switch. The owner gets tabs
 * for live control of every Vantage client, saved straight to roles.json and client.json in the repo with the owner's
 * own GitHub token: Mod Mode tags, Vantage players on your server, roles, setting locks, news and updates.
 */
public final class StaffPage extends Page {
    private static final Roles.Role[] ROLES = Roles.Role.values();
    private static final String[] ROLE_NAMES = {"Owner", "Manager", "Dev", "Admin", "Mod", "Creator", "Tester", "Partner", "Member"};
    private static final String[] MC = {"All versions", "1.21.11", "26.2", "26.3"};
    private static final String[] EXPIRES = {"Never", "1 hour", "1 day", "7 days", "30 days"};
    private static final long[] EXPIRES_MS = {0, 3_600_000L, 86_400_000L, 7 * 86_400_000L, 30 * 86_400_000L};
    private static final String[] TAG_COLORS = {"Role colour", "Red", "Gold", "Green", "Aqua", "Purple", "White"};
    private static final int[] TAG_COLOR_RGB = {-1, 0xFF5555, 0xFFAA00, 0x55FF55, 0x55FFFF, 0xAA55FF, 0xFFFFFF};

    /** What opens a tool: it puts its cards on the page. */
    private interface Build { void on(StaffPage p, MenuScreen s, Layout l); }

    /**
     * One tool, on a screen of its own. can: the permissions that open it ("" for all staff, "owner" for only the owner).
     * cards: which of the cards {@code build} makes belong to it, all when there are none.
     */
    private record Tool(String name, String what, Theme.Icon icon, String can, Build build, String... cards) {
        boolean open() {
            if (can.isEmpty() || owner()) return true;
            for (String c : can.split(",")) if (!c.equals("owner") && Hub.can(c)) return true;
            return false;
        }
    }

    /** A tab on the Staff page, with its tools. */
    private record Area(String name, Theme.Icon icon, Tool... tools) {
        List<Tool> shown() {
            List<Tool> out = new ArrayList<>();
            for (Tool t : tools) if (t.open()) out.add(t);
            return out;
        }
    }

    /** A tool that edits one of the lists in {@link StaffCreate}. */
    private static Tool list(String id, Theme.Icon icon) {
        return new Tool(StaffCreate.name(id), StaffCreate.what(id), icon, StudioPage.makes(id) && !id.equals("roles") ? "design" : "owner", (p, s, l) -> StaffCreate.build(s, l, id));
    }

    /** A tool that edits roles.json or client.json, under the GitHub buttons. */
    private static Tool file(String name, String what, Theme.Icon icon, Build build, String... cards) {
        return new Tool(name, what, icon, "owner", (p, s, l) -> {
            l.only();
            githubBar(s, l);
            if (needLoad(l, name)) return;
            build.on(p, s, l.only(cards));
        });
    }

    private static final Build LIVE = (p, s, l) -> StaffTools.live(s, l), GROWTH = (p, s, l) -> StaffMore.growth(s, l), REPORTS = (p, s, l) -> StaffTools.reports(s, l),
            SUPPORT = (p, s, l) -> StaffMore.support(s, l), BOARD = (p, s, l) -> StaffTools.boardTab(s, l), SAFETY = (p, s, l) -> StaffMore.safety(s, l), OWNER = (p, s, l) -> StaffTools.owner(s, l),
            UPDATES = (p, s, l) -> p.updates(s, l);

    /** The areas other pages open. */
    static final String PLAYERS = "Players", REPORTS_AREA = "Reports";

    /** Everything staff can do, by what you want to do: a tab for each area (1.3.17-beta.10) and a chip for each tool in it. */
    private static final Area[] AREAS = {
            new Area("Live", Theme.Icon.SIGNAL,
                    new Tool("Right now", "Players online and what's waiting for you", Theme.Icon.SIGNAL, "dashboard", LIVE, "Dashboard"),
                    new Tool("Growth", "Players per day and per week", Theme.Icon.SORT, "owner", GROWTH, "Players per day", "Last 7 days"),
                    new Tool("What players use", "The mods and settings they have on", Theme.Icon.HUD, "owner", GROWTH, "What players use"),
                    new Tool("Server and team", "How busy the server is, and what staff did", Theme.Icon.GLOBE, "owner", GROWTH, "Server", "What staff did"),
                    new Tool("Export stats", "A file with every day's numbers", Theme.Icon.PAGE, "stats", LIVE, "Stats export")),
            new Area(PLAYERS, Theme.Icon.PEOPLE,
                    new Tool("Find a player", "Look someone up, message, give or block", Theme.Icon.SEARCH, "players", (p, s, l) -> StaffTools.players(s, l)),
                    new Tool("Blocked players", "Who's blocked, and blocks to approve", Theme.Icon.POWER, "moderate", REPORTS, "Blocks to approve", "Blocked players"),
                    new Tool("Many at once", "Do one thing for a list of players", Theme.Icon.LIST, "owner", (p, s, l) -> StaffMore.bulk(s, l))),
            new Area(REPORTS_AREA, Theme.Icon.CHAT,
                    new Tool("Reports", "Players reported by others", Theme.Icon.SHIELD, "reports", REPORTS, "Reports"),
                    new Tool("Tickets", "Questions and appeals from players", Theme.Icon.CHAT, "reports", SUPPORT, "Tickets"),
                    new Tool("Crash reports", "Crashes players' games sent", Theme.Icon.BOLT, "dashboard", REPORTS, "Crash reports"),
                    new Tool("Feedback", "What players told you", Theme.Icon.BULB, "dashboard", REPORTS, "Feedback"),
                    new Tool("Shared replays", "Replays players shared", Theme.Icon.FILM, "replays", REPORTS, "Shared replays"),
                    list("words", Theme.Icon.SEARCH), list("fixes", Theme.Icon.BOLT), list("replies", Theme.Icon.NOTE)),
            new Area("Leaderboard", Theme.Icon.LIST,
                    new Tool("The board", "The leaderboard, with pins", Theme.Icon.LIST, "events,board,tiers,fights", BOARD, Layout.FIRST, "Seasons"),
                    new Tool("Season", "Start, end or name a season", Theme.Icon.SUN, "board", BOARD, "Season"),
                    new Tool("Leaderboard events", "An event with its own board", Theme.Icon.STAR, "events", BOARD, "Events"),
                    new Tool("Points rules", "What a win and a streak give", Theme.Icon.SORT, "board", BOARD, "Points rules"),
                    new Tool("Fix stats", "Strange stats, and changing a player's", Theme.Icon.BRUSH, "board", BOARD, "Stats to check", "Fix a player's stats"),
                    new Tool("Fights", "The last wins of the top 50 players, in 3D", Theme.Icon.FILM, "fights", BOARD, "Fights"),
                    new Tool("Tiers set by hand", "Tiers you gave yourself", Theme.Icon.SHIELD, "tiers", BOARD, "Tiers set by hand"),
                    new Tool("Clans", "Every clan", Theme.Icon.PEOPLE, "board", BOARD, "Clans")),
            new Area("Posts", Theme.Icon.PAGE,
                    list("news", Theme.Icon.STAR), list("welcome", Theme.Icon.HOME), list("guides", Theme.Icon.BULB), list("sections", Theme.Icon.PAGE), list("servers", Theme.Icon.GLOBE), list("training", Theme.Icon.SHIELD), list("langs", Theme.Icon.CHAT),
                    new Tool("Popups", "A message for everyone, now or later", Theme.Icon.NOTE, "announce", LIVE, "Popup now"),
                    file("Ask to update", "Tell players on an old version", Theme.Icon.NOTE, (p, s, l) -> p.news(s, l), "Ask old versions to update"),
                    file("Announcement", "A message in chat or on screen", Theme.Icon.NOTE, (p, s, l) -> p.news(s, l), "Announcement")),
            new Area("Events", Theme.Icon.SWORDS,
                    list("polls", Theme.Icon.CHAT), list("giveaways", Theme.Icon.STAR), list("tours", Theme.Icon.SWORD), list("challenges", Theme.Icon.SUN), list("achievements", Theme.Icon.SHIELD), list("codes", Theme.Icon.KEYS), list("week", Theme.Icon.PEOPLE), list("fight", Theme.Icon.FILM)),
            new Area("Looks", Theme.Icon.SHIRT,
                    list("capes", Theme.Icon.SHIRT), list("wings", Theme.Icon.WINGS), list("themes", Theme.Icon.BRUSH), list("looks", Theme.Icon.SUN), list("sounds", Theme.Icon.NOTE),
                    file("Give cosmetics", "Give one to a player, or hold a giveaway", Theme.Icon.STAR, (p, s, l) -> p.cosmetics(s, l))),
            new Area("Game settings", Theme.Icon.GEAR,
                    file("Locks", "Lock a setting for everyone", Theme.Icon.SHIELD, (p, s, l) -> p.locks(s, l)),
                    list("presets", Theme.Icon.LIST), list("flags", Theme.Icon.POWER), list("rules", Theme.Icon.GLOBE), list("notices", Theme.Icon.CHAT), list("library", Theme.Icon.STAR), list("kits", Theme.Icon.SWORD), list("coach", Theme.Icon.BULB), list("tips", Theme.Icon.NOTE),
                    new Tool("Menu and HUD", "Rename, move and hide things, or add your own HUD text", Theme.Icon.HUD, "owner", (p, s, l) -> p.menuAndHud(s, l))),
            new Area("Team", Theme.Icon.SHIELD,
                    new Tool("Chat", "Talk with your team, and with the other owners", Theme.Icon.CHAT, "chat", (p, s, l) -> StaffTools.chats(s, l)),
                    new Tool("To-do", "Jobs for the staff team", Theme.Icon.LIST, "reports,chat,owner", SUPPORT, "Staff to-do list"),
                    file("Roles", "Who's owner, admin, mod or tester", Theme.Icon.PEOPLE, (p, s, l) -> { p.roles(s, l); p.players(s, l); }),
                    new Tool("Permissions", "What each role can do", Theme.Icon.KEYS, "owner", OWNER, "What each role can do"),
                    list("roles", Theme.Icon.STAR), list("temp", Theme.Icon.SUN), list("people", Theme.Icon.BRUSH), list("groups", Theme.Icon.LIST), list("verified", Theme.Icon.SHIELD),
                    file("Tags and flair", "Name tags, titles and banners", Theme.Icon.BRUSH, (p, s, l) -> p.tagsAndFlair(s, l)),
                    new Tool("Applications", "Staff applications, and a prize for inviting", Theme.Icon.PEOPLE, "owner", SAFETY, "Players"),
                    file("Partners", "Servers that work with you", Theme.Icon.GLOBE, (p, s, l) -> p.partners(s, l)),
                    new Tool("Staff log", "Everything staff did", Theme.Icon.PAGE, "audit", OWNER, "Audit log")),
            new Area("Updates", Theme.Icon.RESET,
                    new Tool("Release", "Your version, and sending a new one", Theme.Icon.STAR, "owner", UPDATES, "GitHub", "Updates", "Release"),
                    new Tool("Betas", "The betas testers can get", Theme.Icon.POTION, "owner", UPDATES, "Betas"),
                    new Tool("Go back a version", "Take back a version with a problem", Theme.Icon.BACK, "owner", UPDATES, "Go back a version"),
                    new Tool("Slow rollout", "Give an update to some players first", Theme.Icon.SIGNAL, "owner", UPDATES, "Slow rollout"),
                    new Tool("Planned release", "Pick when an update opens", Theme.Icon.SUN, "owner", UPDATES, "Planned release"),
                    file("Beta testers", "Who can get betas", Theme.Icon.PEOPLE, (p, s, l) -> p.betas(s, l), "Beta testers")),
            new Area("Safety", Theme.Icon.KEYS,
                    new Tool("Pause staff tools", "Turn them off in an emergency", Theme.Icon.POWER, "owner", SAFETY, "Staff tools"),
                    new Tool("Your PIN", "Asked before the big things", Theme.Icon.KEYS, "owner", SAFETY, "Your PIN"),
                    new Tool("Alerts", "What you get told about", Theme.Icon.BULB, "owner", SAFETY, "Alerts"),
                    new Tool("Backups", "Put everything back as it was", Theme.Icon.RESET, "owner", SAFETY, "Backups"),
                    file("History", "Every change, and undoing one", Theme.Icon.FILM, (p, s, l) -> history(s, l)),
                    file("Maintenance", "Close Overglow's online parts for a while", Theme.Icon.POWER, (p, s, l) -> p.betas(s, l), "Maintenance mode"),
                    new Tool("Phone page", "Your tools on your phone", Theme.Icon.GLOBE, "owner", SAFETY, "Phone page"),
                    new Tool("Discord", "Posts in your Discord", Theme.Icon.CHAT, "owner", SAFETY, "Discord posts")),
            new Area("Mod Mode", Theme.Icon.POWER,
                    new Tool("Mod Mode", "", Theme.Icon.POWER, "", (p, s, l) -> p.modMode(s, l)),
                    new Tool("See it as a player", "Hide your tools for a moment", Theme.Icon.EYE, "owner", SAFETY, "Try it as a player")),
    };

    /** What's open: an area, and one of its tools. Static, so another page can send you here. */
    private static Area area;
    private static Tool tool;
    /** You went there yourself. Until then it's the first one you have, which can change when you sign in. */
    private static boolean picked;

    // what's loaded from GitHub and being edited (game thread, except where the worker hands results back)
    private static JsonObject roles, client;
    private static String rolesSha, clientSha;
    private static boolean rolesChanged, clientChanged;
    private static volatile boolean working;
    private static volatile String status = "";

    // Roles tab
    private static String addName = "";
    private static int addRole = Roles.Role.MOD.ordinal();
    // Mod Mode tab
    /** The slot open in Your HUD elements. */
    private static int customSlot;
    private static String tagName = "", tagText = "";
    private static int tagColor;
    // News tab
    private static String announce = "", minVersion = "", minText = "";
    private static int newsStyle, newsMc, newsExpires;
    // Locks tab: the lock being edited
    private static String lockQuery = "";
    private static Option<?> editing;
    private static JsonElement draftValue;
    private static int draftMode, draftMc, draftWho, draftExpires;
    private static long draftKeepUntil;
    private static String draftBelow = "", draftNote = "", draftAllow = "";

    @Override public String title() { return "Staff"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIELD; }

    @Override public String subtitle() { return owner() ? "Owner tools: live control of every Overglow client" : "Mod Mode and staff tools"; }

    /** Every tool you can open, so the command bar finds them by name. */
    private static List<Runnable> opens = List.of();

    @Override public List<String> tabs() {
        List<String> names = new ArrayList<>();
        List<Runnable> run = new ArrayList<>();
        for (Area a : AREAS) for (Tool t : a.shown()) {
            names.add(t.name);
            run.add(() -> { area = a; tool = t; picked = true; });
        }
        opens = run;
        return names;
    }

    @Override public int selectedTab() { return -1; }

    @Override public void selectTab(int i) {
        StaffCreate.close();
        if (i >= 0 && i < opens.size()) opens.get(i).run();
    }

    static List<String> areaNames() { return java.util.Arrays.stream(AREAS).map(Area::name).toList(); }

    /** Every tool in an area, also the ones that aren't for you. */
    static List<String> toolNames(String area) {
        for (Area a : AREAS) if (a.name.equals(area)) return java.util.Arrays.stream(a.tools).map(Tool::name).toList();
        return List.of();
    }

    @Override public List<Section> sections() {
        settle();
        List<Section> out = new ArrayList<>();
        for (Area a : AREAS) if (!a.shown().isEmpty()) out.add(new Section(a.name, a.icon, null, a == area, () -> { up(0); area = a; picked = true; }));
        return out;
    }

    @Override public int levels() { return 2; }

    /** Opens an area; on the tool with this name, or its first one when that's null. */
    static void show(String areaName, String toolName) {
        StaffCreate.close();
        for (Area a : AREAS) if (a.name.equals(areaName)) {
            area = a;
            tool = null;
            picked = true;
            for (Tool t : a.shown()) if (t.name.equals(toolName)) tool = t;
        }
    }

    @Override public List<String> path() {
        settle();
        if (area == null) return List.of();
        List<String> out = new ArrayList<>(List.of(area.name, tool.name));
        String deeper = tool.name.equals("Find a player") ? StaffTools.selected : StudioPage.kindNamed(tool.name) != null ? null : StaffCreate.editingName();
        if (deeper != null && !deeper.isEmpty()) out.add(deeper);
        return out;
    }

    @Override public void up(int keep) {
        StaffTools.selected = "";
        StaffCreate.close();
        if (keep < 2) tool = null;
        if (keep < 1) area = null;
        Hub.chatOpen = false;
    }

    /** Always something open: what you may not open any more gives way to the first tool you have. */
    private static void settle() {
        if (!picked || area == null || area.shown().isEmpty()) {
            picked = false;
            area = null;
            tool = null;
            for (Area a : AREAS) if (!a.shown().isEmpty()) { area = a; break; }
            if (area == null) return;
        }
        List<Tool> t = area.shown();
        if (!t.contains(tool)) tool = t.get(0);
    }

    static boolean visible() { return Hub.isStaff(); }

    private static boolean owner() { return Roles.mine() == Roles.Role.OWNER && !Hub.asPlayer || Hub.owner(); }

    @Override public void build(MenuScreen s, Layout l) {
        settle();
        Hub.chatOpen = tool != null && tool.name.equals("Chat");
        if (tool == null) return;
        List<Tool> tools = area.shown();
        if (tools.size() > 1) l.add(new vantage.ui.MoreWidgets.Picks(tools.stream().map(Tool::name).toList(), tools.stream().map(Tool::icon).toList(), () -> tools.indexOf(tool), i -> { up(2); tool = tools.get(i); picked = true; s.fresh(); }));
        StaffMore.top(s, l);
        String kind = StudioPage.kindNamed(tool.name);
        if (kind != null) { Pages.STUDIO.list(s, l, kind); return; }
        tool.build.on(this, s, l.only(tool.cards));
        l.end();
        l.only();
    }

    // ------------------------------------------------------------------ Mod Mode

    private void modMode(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Mod Mode", null);
        a.add(new Widgets.ActionRow("Mod Mode", "",
                Prefs.Updates.MOD_MODE.on() ? "Turn off" : "Turn on", !Prefs.Updates.MOD_MODE.on(), () -> {
            ModMode.set(!Prefs.Updates.MOD_MODE.on());
            s.toast(Prefs.Updates.MOD_MODE.on() ? "Mod Mode on." : "Mod Mode off.");
            s.requestRebuild();
        }));
        if (owner() || Hub.can("vanish")) {
            a.add(new Widgets.ActionRow("Vanish", "",
                    Prefs.Updates.VANISH.on() ? "Reappear" : "Vanish", !Prefs.Updates.VANISH.on(), () -> {
                Prefs.Updates.VANISH.set(!Prefs.Updates.VANISH.on());
                Settings.save();
                Presence.soon();
                s.toast(Prefs.Updates.VANISH.on() ? "Vanished (from your next check-in)." : "Visible again.");
                s.requestRebuild();
            }));
        }
        if (Hub.can("chat")) a.add(Widgets.option(Prefs.Updates.STAFF_CHAT));
        a.end();

        b.card("Your account", null);
        StaffTools.signInRows(s, b);
        b.add(new Widgets.Heading("What you can use", null));
        b.add(new Widgets.Note(() -> StaffTools.permSummary()));
        b.end();

        b.card("Staff commands", null);
        for (String[] x : new String[][]{{"modmode", "Mod Mode on or off"}, {"vanish", "Vanish or reappear"}, {"sc <text>", "Staff chat"}, {"msg <player> <text>", "Message a player"},
                {"checkin", "Check in now"}, {"signin", "Sign in again"}}) b.add(new Widgets.InfoRow("/overglow " + x[0], "", () -> x[1]));
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Content > Menu & HUD (client.json)

    private void menuAndHud(MenuScreen s, Layout l) {
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Edit the menu", null);
        a.add(new Widgets.ActionRow("Menu edit mode", "",
                vantage.ui.MenuEdits.editing() ? "Editing" : "Edit menu", true, () -> {
            if (!Prefs.Updates.MOD_MODE.on()) ModMode.set(true); // edit mode lives in Mod Mode
            vantage.ui.MenuEdits.start();
            s.toast("Editing the menu. Right-click any text to rename it, drag pages, cards and HUD tiles to move them.");
        }));
        a.end();

        b.card("Your HUD elements", null);
        String[] slots = new String[vantage.ui.MenuEdits.SLOTS];
        for (int i = 0; i < slots.length; i++) slots[i] = (vantage.ui.MenuEdits.custom(i, 1).isBlank() ? "+" : "") + (i + 1);
        b.add(new Widgets.Chips(slots, () -> customSlot, i -> { customSlot = i; Widgets.TextBox.focused = null; s.requestRebuild(); }));
        int slot = customSlot;
        b.add(new Widgets.TextBox("staff.customName" + slot, "Name in the menu, like Server info",
                () -> vantage.ui.MenuEdits.custom(slot, 0), v -> setCustom(s, slot, 0, v),
                32, Theme.Icon.HUD));
        b.add(new Widgets.TextBox("staff.customText" + slot, "Text, like Ping {ping} ms | {server}",
                () -> vantage.ui.MenuEdits.custom(slot, 1), v -> setCustom(s, slot, 1, v),
                160, Theme.Icon.PAGE));
        b.add(new Widgets.TextBox("staff.customDesc" + slot, "What it's for (shown when pointing at it)",
                () -> vantage.ui.MenuEdits.custom(slot, 2), v -> setCustom(s, slot, 2, v),
                120, Theme.Icon.BULB));
        b.row(new Widgets.Button(() -> "Remove element " + (slot + 1), Theme.Icon.TRASH, false,
                () -> !vantage.ui.MenuEdits.custom(slot, 1).isBlank(), () -> { vantage.ui.MenuEdits.clearCustom(slot); s.requestRebuild(); }));
        b.end();
        l.join(a, b);
    }

    private static void setCustom(MenuScreen s, int slot, int field, String v) {
        if (!Prefs.Updates.MOD_MODE.on()) ModMode.set(true);
        if (!vantage.ui.MenuEdits.setCustom(slot, field, v)) s.toast("Only the owner can add HUD elements.");
    }

    /** The Mod Mode tag each staff member shows (roles.json "modmode"). Needs roles loaded. */
    private static void modModeTags(MenuScreen s, Layout b) {
        b.card("Mod Mode tags", null);
        if (tagName.isEmpty()) tagName = Minecraft.getInstance().getUser().getName();
        b.add(new Widgets.TextBox("staff.tagName", "Staff member", () -> tagName, v -> tagName = v.trim(), 16, Theme.Icon.PEOPLE));
        b.add(new Widgets.TextBox("staff.tagText", "Tag text, like OWNER MODE", () -> tagText, v -> tagText = v, 24, Theme.Icon.PAGE));
        b.add(new Widgets.Chips(TAG_COLORS, () -> tagColor, i -> { tagColor = i; s.requestRebuild(); }));
        b.row(new Widgets.Button(() -> "Set tag", Theme.Icon.SHIELD, true, () -> !tagName.isEmpty(), () -> {
                    JsonObject m = roles.get("modmode") instanceof JsonObject x ? x : new JsonObject();
                    JsonObject t = new JsonObject();
                    t.addProperty("text", tagText.isBlank() ? "MOD MODE" : tagText.trim());
                    if (TAG_COLOR_RGB[tagColor] >= 0) t.addProperty("color", String.format("#%06X", TAG_COLOR_RGB[tagColor]));
                    removeKey(m, tagName);
                    m.add(tagName, t);
                    roles.add("modmode", m);
                    rolesChanged = true;
                    s.toast("Tag set for " + tagName + " (not saved yet).");
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Back to MOD MODE", Theme.Icon.RESET, false, () -> !tagName.isEmpty(), () -> {
                    if (roles.get("modmode") instanceof JsonObject m) { removeKey(m, tagName); rolesChanged = true; }
                    s.requestRebuild();
                }));
        if (roles.get("modmode") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                String text = e.getValue() instanceof JsonObject o && o.has("text") ? o.get("text").getAsString() : "MOD MODE";
                b.add(new Widgets.ActionRow(name, text, "Edit", false, () -> {
                    tagName = name;
                    tagText = text;
                    tagColor = colorOf(e.getValue());
                    s.requestRebuild();
                }));
            }
        }
        b.end();
    }

    /** Someone's flair in words: "Animated logo, name in #FFAA00, Founder of Vantage". */
    private static String flair(JsonElement e) {
        if (!(e instanceof JsonObject o)) return "";
        String name = StaffTools.str(o, "name"), banner = StaffTools.str(o, "banner");
        return (StaffTools.bool(o, "animated") ? "Animated logo" : "Still logo") + (name.isEmpty() ? "" : ", name in " + name) + (banner.isEmpty() ? "" : ", " + banner);
    }

    /** Which of the colours to pick a tag has, or the role's when it's none of them. */
    private static int colorOf(JsonElement tag) {
        String c = tag instanceof JsonObject o ? StaffTools.str(o, "color") : "";
        for (int i = 1; i < TAG_COLOR_RGB.length; i++) if (c.equalsIgnoreCase(String.format("#%06X", TAG_COLOR_RGB[i]))) return i;
        return 0;
    }

    private static void removeKey(JsonObject o, String name) {
        for (String k : new ArrayList<>(o.keySet())) if (k.equalsIgnoreCase(name)) o.remove(k);
    }

    // ------------------------------------------------------------------ GitHub bar

    private static void githubBar(MenuScreen s, Layout l) {
        l.card("GitHub", GitHubFiles.hasToken() ? "token saved on this PC" : "no token yet");
        if (!GitHubFiles.hasToken()) {
            l.add(new Widgets.Note(() -> "Make a fine-grained token on GitHub (Settings > Developer settings) with Contents: Read and write on "
                    + Updater.REPO + " only (add Actions: Read and write for the Release button), copy it, then press Paste token. It stays on this PC."));
        }
        l.row(new Widgets.Button(() -> GitHubFiles.hasToken() ? "Forget token" : "Paste token", Theme.Icon.KEYS, !GitHubFiles.hasToken(), () -> true, () -> {
                    if (GitHubFiles.hasToken()) {
                        try { GitHubFiles.forgetToken(); } catch (Exception ignored) {}
                        s.toast("Token removed from this PC.");
                    } else {
                        String t = Minecraft.getInstance().keyboardHandler.getClipboard().trim();
                        if (!t.startsWith("github_pat_") && !t.startsWith("ghp_")) { s.toast("Copy a GitHub token first (starts with github_pat_)."); return; }
                        try {
                            GitHubFiles.saveToken(t);
                            Minecraft.getInstance().keyboardHandler.setClipboard("");
                            s.toast("Token saved. Press Load to start editing.");
                        } catch (Exception e) {
                            s.toast("Couldn't save the token: " + e.getMessage());
                        }
                    }
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> roles == null ? "Load from GitHub" : "Reload", Theme.Icon.RESET, roles == null,
                        () -> !working, StaffPage::load),
                new Widgets.Button(() -> "Save to GitHub" + (rolesChanged || clientChanged ? " *" : ""), Theme.Icon.PAGE, true,
                        () -> !working && GitHubFiles.hasToken() && (rolesChanged || clientChanged), StaffPage::save));
        if (!status.isEmpty()) l.add(new Widgets.Note(() -> status));
        l.end();
    }

    private static boolean needLoad(Layout l, String what) {
        if (roles != null) return false;
        l.card(what);
        l.add(new Widgets.Note(() -> "Press Load from GitHub above to start. Changes reach every Overglow player within about 10 minutes, no new jar needed."));
        l.end();
        return true;
    }

    // ------------------------------------------------------------------ Players

    /** Vantage players you can see right now: you, plus everyone the check-in server says runs Vantage. */
    private void players(MenuScreen s, Layout l) {
        l.card("Overglow players here", null);
        Minecraft mc = Minecraft.getInstance();
        List<String[]> rows = new ArrayList<>(); // name, uuid
        if (mc.player != null) rows.add(new String[]{mc.player.getName().getString(), mc.player.getUUID().toString()});
        var conn = mc.getConnection();
        for (UUID id : Presence.onlineIds()) {
            String n = null;
            if (conn != null && conn.getPlayerInfo(id) != null) n = conn.getPlayerInfo(id).getProfile().name();
            if (n == null && mc.level != null && mc.level.getPlayerByUUID(id) != null) n = mc.level.getPlayerByUUID(id).getName().getString();
            if (n != null) rows.add(new String[]{n, id.toString()});
        }
        if (rows.isEmpty()) l.add(new Widgets.Note(() -> "Join a server to see the Overglow players around you."));
        String[] choices = new String[ROLE_NAMES.length + 1];
        System.arraycopy(ROLE_NAMES, 0, choices, 0, ROLE_NAMES.length);
        choices[ROLE_NAMES.length] = "None";
        for (String[] r : rows) {
            String name = r[0];
            UUID id = UUID.fromString(r[1]);
            Roles.Role role = listedRole(name);
            boolean mod = Presence.isMod(id) || (mc.player != null && mc.player.getUUID().equals(id) && ModMode.active());
            l.add(new Widgets.InfoRow(name, (role != null ? ROLE_NAMES[role.ordinal()] : "Overglow player") + (mod ? ", Mod Mode on" : ""),
                    () -> role != null ? ROLE_NAMES[role.ordinal()] : "No role", () -> role == null ? Theme.DIM : 0xFF000000 | Roles.color(role)));
            if (roles != null) {
                l.add(new Widgets.Chips(choices, () -> {
                    Roles.Role lr = listedRole(name);
                    return lr == null ? ROLE_NAMES.length : lr.ordinal();
                }, i -> {
                    setRole(name, i >= ROLES.length ? null : ROLES[i]);
                    s.toast(name + (i >= ROLES.length ? " has no role" : " is now " + ROLE_NAMES[i]) + " (not saved yet).");
                    s.requestRebuild();
                }));
            }
        }
        if (roles == null && !rows.isEmpty()) l.add(new Widgets.Note(() -> "Load from GitHub above to change roles from here."));
        l.end();
    }

    /** The role a name has in the loaded roles.json (or the live list when nothing's loaded), or null. */
    private static Roles.Role listedRole(String name) {
        if (roles == null) return Roles.listed(name);
        for (Roles.Role r : ROLES) {
            if (!(roles.get(r.key) instanceof JsonArray arr)) continue;
            for (JsonElement n : arr) if (n.isJsonPrimitive() && n.getAsString().equalsIgnoreCase(name)) return r;
        }
        return null;
    }

    // ------------------------------------------------------------------ Roles

    private void roles(MenuScreen s, Layout l) {
        if (needLoad(l, "Roles & badges")) return;
        l.card("Roles & badges", null);
        l.add(new Widgets.TextBox("staff.addName", "Player name", () -> addName, v -> addName = v.trim(), 16, Theme.Icon.PEOPLE));
        l.add(new Widgets.Chips(ROLE_NAMES, () -> addRole, i -> { addRole = i; s.requestRebuild(); }));
        l.add(new Widgets.Button(() -> addName.isEmpty() ? "Type a name to add" : "Make " + addName + " " + ROLE_NAMES[addRole],
                Theme.Icon.PEOPLE, true, () -> !addName.isEmpty(), () -> {
            setRole(addName, ROLES[addRole]);
            s.toast(addName + " is now " + ROLE_NAMES[addRole] + " (not saved yet).");
            addName = "";
            s.requestRebuild();
        }));
        l.end();
        Layout[] c = l.tight().columns();
        int i = 0;
        for (Roles.Role r : ROLES) {
            if (!(roles.get(r.key) instanceof JsonArray arr) || arr.isEmpty()) continue;
            Layout col = c[i++ % c.length];
            col.card(ROLE_NAMES[r.ordinal()], arr.size() + (arr.size() == 1 ? " player" : " players"));
            for (JsonElement n : arr) {
                if (!n.isJsonPrimitive()) continue;
                String name = n.getAsString();
                col.add(new Widgets.ActionRow(name, ROLE_NAMES[r.ordinal()], "Remove", false, () -> {
                    setRole(name, null);
                    s.toast(name + " removed (not saved yet).");
                    s.requestRebuild();
                }));
            }
            col.end();
        }
        l.join(c);
    }

    // ------------------------------------------------------------------ Locks

    private void locks(MenuScreen s, Layout l) {
        if (needLoad(l, "Lock a setting for everyone")) return;
        JsonObject locks = client.get("locks") instanceof JsonObject o ? o : new JsonObject();
        if (editing != null) lockEditor(s, l, locks);

        l.card("Find a setting", null);
        l.add(new Widgets.TextBox("staff.lockQuery", "Search settings", () -> lockQuery, v -> { lockQuery = v; s.requestRebuild(); }, 32, Theme.Icon.SEARCH));
        for (Option<?> o : matches()) {
            boolean has = locks.has(o.id);
            l.add(new Widgets.ActionRow(o.label, has ? summary(Remote.Lock.parse(locks.get(o.id))) : "Yours: " + Widgets.shown(o),
                    has ? "Edit" : "Lock", !has, () -> { edit(o, locks.get(o.id)); s.requestRebuild(); }));
        }
        if (lockQuery.isBlank()) l.add(new Widgets.Note(() -> "Type part of a setting's name, like tint or crosshair."));
        l.end();

        l.card("Side menu pages", null);
        List<Widget> pages = new ArrayList<>();
        for (Page p : Pages.LOCKABLE) pages.add(lockButton(s, locks, "page:" + p.key(), p.title()));
        l.grid(4, pages);
        l.end();
        l.card("HUD mods", null);
        List<Widget> mods = new ArrayList<>();
        for (ModsPage.Mod m : ModsPage.mods()) {
            if (m.module != null && m.module instanceof vantage.hud.CustomText) continue;
            mods.add(lockButton(s, locks, m.on != null ? m.on.id : "mod:" + m.name, m.name));
        }
        l.grid(4, mods);
        l.end();

        l.card("Locked for everyone", locks.size() + (locks.size() == 1 ? " setting" : " settings"));
        if (locks.size() == 0) l.add(new Widgets.Note(() -> "Nothing is locked."));
        for (var e : locks.entrySet()) {
            Option<?> o = option(e.getKey());
            Remote.Lock lk = Remote.Lock.parse(e.getValue());
            l.add(new Widgets.ActionRow(o != null ? o.label : e.getKey(), summary(lk), o != null ? "Edit" : "Remove", false, () -> {
                if (o != null) edit(o, e.getValue());
                else { locks.remove(e.getKey()); putLocks(locks); }
                s.requestRebuild();
            }));
        }
        l.end();
    }

    /** What a lock does, in one line. */
    private static String summary(Remote.Lock lk) {
        if (lk == null) return "Not a valid lock";
        StringBuilder b = new StringBuilder(lk.soft() ? "Default " : "Locked at ").append(lk.value());
        if (!lk.mc().isEmpty()) b.append(", ").append(String.join("/", lk.mc()));
        if (lk.playersOnly()) b.append(", not staff");
        if (lk.below() != null) b.append(", below ").append(lk.below());
        if (lk.until() > 0) {
            long left = lk.until() - System.currentTimeMillis();
            b.append(left <= 0 ? ", expired" : ", ends in " + duration(left));
        }
        if (lk.note() != null) b.append(" (").append(lk.note()).append(")");
        return b.toString();
    }

    private static String duration(long ms) {
        long h = ms / 3_600_000L;
        if (h >= 48) return (h / 24) + " days";
        if (h >= 1) return h + "h";
        return Math.max(1, ms / 60_000L) + " min";
    }

    private static void edit(Option<?> o, JsonElement existing) {
        editing = o;
        Remote.Lock lk = Remote.Lock.parse(existing);
        if (lk != null) {
            draftValue = lk.value();
            draftMode = lk.soft() ? 1 : 0;
            draftMc = lk.mc().size() == 1 ? java.util.Arrays.asList(MC).indexOf(lk.mc().get(0)) : 0;
            if (draftMc < 0) draftMc = 0;
            draftWho = lk.playersOnly() ? 1 : 0;
            draftBelow = lk.below() == null ? "" : lk.below();
            draftNote = lk.note() == null ? "" : lk.note();
            draftAllow = String.join(", ", lk.allow());
            draftKeepUntil = lk.until();
            draftExpires = lk.until() > 0 ? -1 : 0; // -1 keeps the end time it has
        } else {
            draftValue = o.toJson(); // your own value, to start from
            draftMode = draftMc = draftWho = 0;
            draftBelow = draftNote = draftAllow = "";
            draftKeepUntil = 0;
            draftExpires = 0;
        }
    }

    /** One click locks a page or mod off for players (staff keep it), another unlocks it. Goes live with Save. */
    private static Widget lockButton(MenuScreen s, JsonObject locks, String key, String name) {
        boolean on = locks.has(key);
        return new Widgets.Button(() -> (on ? "Locked: " : "") + name, Theme.Icon.SHIELD, on, () -> true, () -> {
            if (on) locks.remove(key);
            else {
                JsonObject lk = new JsonObject();
                lk.addProperty("value", false);
                lk.addProperty("who", "players");
                locks.add(key, lk);
            }
            putLocks(locks);
            s.requestRebuild();
        });
    }

    private void lockEditor(MenuScreen s, Layout l, JsonObject locks) {
        Option<?> o = editing;
        l.card("Lock: " + o.label, o.id);
        l.add(new Widgets.Heading("Value", null));
        valueEditor(s, l, o);
        l.add(new Widgets.Heading("How", null));
        l.add(new Widgets.Chips(new String[]{"Lock it", "Only change the default"}, () -> draftMode, i -> { draftMode = i; s.requestRebuild(); }));
        l.add(new Widgets.Heading("Who", null));
        l.add(new Widgets.Chips(new String[]{"Everyone", "Players, not staff"}, () -> draftWho, i -> { draftWho = i; s.requestRebuild(); }));
        l.add(new Widgets.Chips(MC, () -> draftMc, i -> { draftMc = i; s.requestRebuild(); }));
        l.add(new Widgets.TextBox("staff.below", "Only Overglow versions below... (empty: every version)", () -> draftBelow, v -> draftBelow = v.trim(), 20, Theme.Icon.PAGE));
        l.add(new Widgets.Heading("Ends", draftExpires < 0 ? "now ends in " + duration(Math.max(0, draftKeepUntil - System.currentTimeMillis())) : null));
        l.add(new Widgets.Chips(EXPIRES, () -> draftExpires, i -> { draftExpires = i; s.requestRebuild(); }));
        l.add(new Widgets.TextBox("staff.note", "Note players see on the locked setting (optional)", () -> draftNote, v -> draftNote = v, 80, Theme.Icon.PAGE));
        l.add(new Widgets.Heading("Whitelist", null));
        l.add(new Widgets.TextBox("staff.allow", "Names, separated by commas (empty: nobody)", () -> draftAllow, v -> draftAllow = v, 400, Theme.Icon.PEOPLE));
        l.row(new Widgets.Button(() -> locks.has(o.id) ? "Update lock" : "Lock for everyone", Theme.Icon.SHIELD, true, () -> draftValue != null, () -> {
                    long until = draftExpires < 0 ? draftKeepUntil : draftExpires == 0 ? 0 : System.currentTimeMillis() + EXPIRES_MS[draftExpires];
                    String below = draftBelow.isBlank() ? null : draftBelow.trim();
                    if (below != null && !Updater.newer(below, "0.0.1")) { s.toast("That isn't a version number, like 1.3.7."); return; }
                    if (o instanceof ColorOption co && !co.takes(draftValue.getAsString())) {
                        s.toast("That isn't a colour. Set it on your own menu, then press Use my value.");
                        return;
                    }
                    List<String> allow = new ArrayList<>();
                    for (String n : draftAllow.split(",")) if (!n.isBlank()) allow.add(n.trim());
                    Remote.Lock lk = new Remote.Lock(draftValue, draftMode == 1, draftMc == 0 ? List.of() : List.of(MC[draftMc]),
                            draftWho == 1, below, until, draftNote.isBlank() ? null : draftNote.trim(), allow);
                    // a plain lock stays a plain value, so older Vantage versions read it too
                    boolean plain = !lk.soft() && lk.mc().isEmpty() && !lk.playersOnly() && below == null && until == 0 && lk.note() == null && allow.isEmpty();
                    locks.add(o.id, plain ? draftValue : lk.toJson());
                    putLocks(locks);
                    editing = null;
                    s.toast(o.label + (lk.soft() ? " default changed" : " locked") + " (not saved yet).");
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Unlock", Theme.Icon.TRASH, false, () -> locks.has(o.id), () -> {
                    locks.remove(o.id);
                    putLocks(locks);
                    editing = null;
                    s.toast(o.label + " unlocked (not saved yet).");
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Cancel", Theme.Icon.BACK, false, () -> true, () -> { editing = null; s.requestRebuild(); }));
        l.end();
    }

    /** A control for the lock's value, by the kind of setting. Only values the setting itself offers. */
    private static void valueEditor(MenuScreen s, Layout l, Option<?> o) {
        if (o instanceof BoolOption) {
            l.add(new Widgets.Chips(new String[]{"Off", "On"}, () -> draftValue.isJsonPrimitive() && draftValue.getAsJsonPrimitive().isBoolean() && draftValue.getAsBoolean() ? 1 : 0,
                    i -> { draftValue = new JsonPrimitive(i == 1); s.requestRebuild(); }));
        } else if (o instanceof ChoiceOption ch) {
            l.add(new Widgets.Chips(ch.names, () -> {
                return Math.max(0, ch.find(draftValue.isJsonPrimitive() ? draftValue.getAsString() : ""));
            }, i -> { draftValue = new JsonPrimitive(ch.names[i]); s.requestRebuild(); }));
        } else if (o instanceof IntOption io) {
            java.util.function.IntSupplier cur = () -> {
                try { return Math.max(io.min, Math.min(io.max, draftValue.getAsInt())); } catch (Exception e) { return io.defaultValue; }
            };
            java.util.function.IntConsumer put = v -> { draftValue = new JsonPrimitive(Math.max(io.min, Math.min(io.max, v))); s.requestRebuild(); };
            l.row(new Widgets.Button(() -> "-" + io.step * 10, null, false, () -> true, () -> put.accept(cur.getAsInt() - io.step * 10)),
                    new Widgets.Button(() -> "-" + io.step, null, false, () -> true, () -> put.accept(cur.getAsInt() - io.step)),
                    new Widgets.Button(() -> io.text(cur.getAsInt()), null, true, () -> true, () -> {}),
                    new Widgets.Button(() -> "+" + io.step, null, false, () -> true, () -> put.accept(cur.getAsInt() + io.step)),
                    new Widgets.Button(() -> "+" + io.step * 10, null, false, () -> true, () -> put.accept(cur.getAsInt() + io.step * 10)));
        } else if (o instanceof ColorOption co) {
            l.add(new Widgets.TextBox("staff.lockColor", "#RRGGBB, #AARRGGBB" + (co.allowAccent ? ", accent or accent 50%" : ""),
                    () -> draftValue.isJsonPrimitive() ? draftValue.getAsString() : "", v -> draftValue = new JsonPrimitive(v.trim()), 11, Theme.Icon.BRUSH));
        } else if (o instanceof TextOption) {
            l.add(new Widgets.TextBox("staff.lockText", "Text", () -> draftValue.isJsonPrimitive() ? draftValue.getAsString() : "",
                    v -> draftValue = new JsonPrimitive(v), 120, Theme.Icon.PAGE));
        }
        l.add(new Widgets.Button(() -> "Use my value (" + Widgets.shown(o) + ")", Theme.Icon.RESET, false, () -> true, () -> {
            draftValue = o.toJson();
            s.requestRebuild();
        }));
    }

    private static void putLocks(JsonObject locks) {
        if (locks.size() == 0) client.remove("locks"); else client.add("locks", locks);
        clientChanged = true;
    }

    private static Option<?> option(String id) {
        for (Option<?> o : Settings.all()) if (o.id.equals(id)) return o;
        return null;
    }

    /** Settings that match the search (up to 12). Hidden ones, auto-update and Mod Mode are left out. */
    private static List<Option<?>> matches() {
        List<Option<?>> out = new ArrayList<>();
        String q = lockQuery.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return out;
        for (Option<?> o : Settings.all()) {
            if (o.label.isEmpty() || o == Prefs.Updates.AUTO_UPDATE || o == Prefs.Updates.MOD_MODE) continue;
            if (o.label.toLowerCase(Locale.ROOT).contains(q) || o.id.toLowerCase(Locale.ROOT).contains(q)) out.add(o);
            if (out.size() >= 12) break;
        }
        return out;
    }

    // ------------------------------------------------------------------ News

    private void news(MenuScreen s, Layout l) {
        if (needLoad(l, "News")) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Announcement", null);
        String now = client.get("announcement") instanceof JsonObject an && an.has("text") ? an.get("text").getAsString() : null;
        a.add(new Widgets.Note(() -> now == null ? "No announcement right now." : "Now: " + now));
        a.add(new Widgets.TextBox("staff.announce", "Type a message, or paste one", () -> announce, v -> announce = v, 240, Theme.Icon.PAGE));
        a.add(new Widgets.Chips(new String[]{"Chat", "Chat + on screen"}, () -> newsStyle, i -> { newsStyle = i; s.requestRebuild(); }));
        a.add(new Widgets.Chips(MC, () -> newsMc, i -> { newsMc = i; s.requestRebuild(); }));
        a.add(new Widgets.Heading("Stops showing after", null));
        a.add(new Widgets.Chips(EXPIRES, () -> newsExpires, i -> { newsExpires = i; s.requestRebuild(); }));
        a.row(new Widgets.Button("Paste", Theme.Icon.PAGE, false, () -> {
                    announce = Minecraft.getInstance().keyboardHandler.getClipboard().replace('\n', ' ').trim();
                    if (announce.length() > 240) announce = announce.substring(0, 240);
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Post", Theme.Icon.PLAY, true, () -> !announce.isBlank(), () -> {
                    JsonObject an = new JsonObject();
                    an.addProperty("id", String.valueOf(System.currentTimeMillis()));
                    an.addProperty("text", announce.trim());
                    if (newsStyle == 1) an.addProperty("style", "screen");
                    if (newsMc > 0) { JsonArray m = new JsonArray(); m.add(MC[newsMc]); an.add("mc", m); }
                    if (newsExpires > 0) an.addProperty("until", System.currentTimeMillis() + EXPIRES_MS[newsExpires]);
                    client.add("announcement", an);
                    clientChanged = true;
                    announce = "";
                    s.toast("Announcement ready. Save to GitHub to send it.");
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Clear", Theme.Icon.TRASH, false, () -> client.has("announcement"), () -> {
                    client.remove("announcement");
                    clientChanged = true;
                    s.requestRebuild();
                }));
        a.end();

        b.card("Ask old versions to update", null);
        String min = client.get("min_version") instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsString() : null;
        b.add(new Widgets.Note(() -> min == null ? "Every version is fine right now."
                : "Players on versions below " + min + " are told to update when they join a world, and their auto-update checks right away."));
        if (minVersion.isEmpty() && min != null) minVersion = min;
        b.add(new Widgets.TextBox("staff.minVersion", "Lowest version, like 1.3.6", () -> minVersion, v -> minVersion = v.trim(), 20, Theme.Icon.PAGE));
        b.add(new Widgets.TextBox("staff.minText", "Message (optional)", () -> minText, v -> minText = v, 120, Theme.Icon.PAGE));
        b.row(new Widgets.Button(() -> "My version", Theme.Icon.RESET, false, () -> true, () -> {
                    String v = vantage.Vantage.VERSION;
                    int plus = v.indexOf('+');
                    minVersion = plus >= 0 ? v.substring(0, plus) : v;
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Set", Theme.Icon.SHIELD, true, () -> !minVersion.isBlank(), () -> {
                    if (!Updater.newer(minVersion, "0.0.1")) { s.toast("That isn't a version number, like 1.3.6."); return; }
                    client.addProperty("min_version", minVersion);
                    if (minText.isBlank()) client.remove("min_text"); else client.addProperty("min_text", minText.trim());
                    clientChanged = true;
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Clear", Theme.Icon.TRASH, false, () -> client.has("min_version"), () -> {
                    client.remove("min_version");
                    client.remove("min_text");
                    client.remove("min_force");
                    minVersion = "";
                    clientChanged = true;
                    s.requestRebuild();
                }));
        boolean force = client.get("min_force") instanceof JsonElement f && f.isJsonPrimitive() && f.getAsBoolean();
        b.add(new Widgets.ActionRow("Force the update", force ? "On: older versions download it right away, even with auto-update set to Just tell me or Off"
                : "Off: only players on auto-update download it by themselves", force ? "Turn off" : "Turn on", !force, () -> {
            if (force) client.remove("min_force"); else client.addProperty("min_force", true);
            clientChanged = true;
            s.requestRebuild();
        }));
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Tags & flair (roles.json)

    private static String flairName = "", flairBanner = "", ntName = "", ntText = "";
    private static int flairColor, ntColor = 2;
    private static boolean flairAnim = true;
    private static final String[] NAME_COLORS = {"Rainbow", "Red", "Gold", "Green", "Aqua", "Purple", "White"};
    private static final int[] NAME_RGB = {-1, 0xFF5555, 0xFFAA00, 0x55FF55, 0x55FFFF, 0xAA55FF, 0xFFFFFF};

    private void tagsAndFlair(MenuScreen s, Layout l) {
        if (needLoad(l, "Tags & flair")) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Name tag badges", null);
        a.add(new Widgets.TextBox("staff.ntName", "Player name", () -> ntName, v -> ntName = v.trim(), 16, Theme.Icon.PEOPLE));
        a.add(new Widgets.TextBox("staff.ntText", "Tag, like OG or GOAT (12 letters)", () -> ntText, v -> ntText = v, 12, Theme.Icon.PAGE));
        a.add(new Widgets.Chips(java.util.Arrays.copyOfRange(TAG_COLORS, 1, TAG_COLORS.length), () -> ntColor, i -> { ntColor = i; s.requestRebuild(); }));
        a.row(new Widgets.Button(() -> "Give tag", Theme.Icon.SHIELD, true, () -> !ntName.isEmpty() && !ntText.isBlank(), () -> {
                    JsonObject m = roles.get("tags") instanceof JsonObject x ? x : new JsonObject();
                    JsonObject t = new JsonObject();
                    t.addProperty("text", ntText.trim());
                    t.addProperty("color", String.format("#%06X", TAG_COLOR_RGB[ntColor + 1]));
                    removeKey(m, ntName);
                    m.add(ntName, t);
                    roles.add("tags", m);
                    rolesChanged = true;
                    s.toast(ntName + " gets " + ntText.trim() + " (not saved yet).");
                    s.requestRebuild();
                }));
        if (roles.get("tags") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                String text = e.getValue() instanceof JsonObject o && o.has("text") ? o.get("text").getAsString() : "";
                a.add(new Widgets.ActionRow(name, text, "Remove", false, () -> { removeKey(m, name); rolesChanged = true; s.requestRebuild(); }));
            }
        }
        a.end();
        modModeTags(s, a);

        b.card("Profile flair", null);
        if (flairName.isEmpty()) flairName = Minecraft.getInstance().getUser().getName();
        b.add(new Widgets.TextBox("staff.flairName", "Player name", () -> flairName, v -> flairName = v.trim(), 16, Theme.Icon.PEOPLE));
        b.add(new Widgets.Chips(new String[]{"Animated logo", "Still logo"}, () -> flairAnim ? 0 : 1, i -> { flairAnim = i == 0; s.requestRebuild(); }));
        b.add(new Widgets.Chips(NAME_COLORS, () -> flairColor, i -> { flairColor = i; s.requestRebuild(); }));
        b.add(new Widgets.TextBox("staff.flairBanner", "Banner, like Founder of Overglow (shown on their name card)", () -> flairBanner, v -> flairBanner = v, 48, Theme.Icon.PAGE));
        b.row(new Widgets.Button(() -> "Give flair", Theme.Icon.SHIELD, true, () -> !flairName.isEmpty(), () -> {
                    JsonObject m = roles.get("flair") instanceof JsonObject x ? x : new JsonObject();
                    JsonObject f = new JsonObject();
                    f.addProperty("animated", flairAnim);
                    if (NAME_RGB[flairColor] >= 0) f.addProperty("name", String.format("#%06X", NAME_RGB[flairColor]));
                    if (!flairBanner.isBlank()) f.addProperty("banner", flairBanner.trim());
                    removeKey(m, flairName);
                    m.add(flairName, f);
                    roles.add("flair", m);
                    rolesChanged = true;
                    s.toast(flairName + " gets flair (not saved yet).");
                    s.requestRebuild();
                }));
        if (roles.get("flair") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                b.add(new Widgets.ActionRow(name, flair(e.getValue()), "Remove", false, () -> { removeKey(m, name); rolesChanged = true; s.requestRebuild(); }));
            }
        }
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Cosmetics (client.json)

    private static String cosName = "";
    private static String cosPick = "";
    private static int cosGiveaway = 2;
    private static final String[] GIVEAWAY = {"1 hour", "1 day", "7 days", "Forever"};
    private static final int[] GIVEAWAY_H = {1, 24, 168, 0};

    private void cosmetics(MenuScreen s, Layout l) {
        if (needLoad(l, "Cosmetics")) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Give a cosmetic", null);
        List<vantage.ui.Widget> capes = new ArrayList<>(), wings = new ArrayList<>(), themes = new ArrayList<>();
        for (JsonObject o : vantage.remote.Live.all("capes")) capes.add(cosmetic(s, "capes", "cape:" + StaffCreate.slug(StaffTools.str(o, "name")), o));
        for (JsonObject o : vantage.remote.Live.all("wings")) wings.add(cosmetic(s, "wings", "wings:" + StaffCreate.slug(StaffTools.str(o, "name")), o));
        String[] own = vantage.ui.Cosmetics.THEME_NAMES;
        for (int i = 1; i < own.length; i++) themes.add(cosmetic(s, "themes", "theme:" + own[i].toLowerCase(java.util.Locale.ROOT), StaffTools.args("name", own[i], "a", LockerPage.THEME_COLORS[i][0], "b", LockerPage.THEME_COLORS[i][1])));
        for (JsonObject o : vantage.remote.Live.all("themes")) themes.add(cosmetic(s, "themes", "theme:" + StaffCreate.slug(StaffTools.str(o, "name")), o));
        a.add(new Widgets.Heading("Capes", null));
        if (capes.isEmpty()) a.add(new Widgets.Note(() -> "None yet. Capes you make in the designer show here."));
        else a.grid(a.width() > 250 ? 5 : 3, capes);
        if (!wings.isEmpty()) {
            a.add(new Widgets.Heading("Wings", null));
            a.grid(a.width() > 250 ? 5 : 3, wings);
        }
        a.add(new Widgets.Heading("Themes", null));
        a.grid(a.width() > 250 ? 5 : 3, themes);
        a.gap(4);
        String about = aboutPick();
        if (!about.isEmpty()) a.add(new Widgets.Note(() -> about));
        a.add(new Widgets.TextBox("staff.cosName", "Player name", () -> cosName, v -> cosName = v.trim(), 16, Theme.Icon.PEOPLE));
        a.row(new Widgets.Button(() -> "Give", Theme.Icon.SHIELD, true, () -> !cosName.isEmpty() && !cosPick.isEmpty(), () ->
                StaffTools.act(s, "cos_give", StaffTools.args("player", cosName, "item", cosPick), cosName + " got " + cosmeticName(cosPick) + ".", "cos_list")));
        JsonObject given = StaffTools.get("cos_list", null, 60_000);
        if (given != null && given.has("error")) a.add(new Widgets.Note(() -> "Couldn't load who has what: " + StaffTools.str(given, "error")));
        for (JsonElement e : StaffTools.rows(given)) {
            if (!(e instanceof JsonObject r)) continue;
            String name = StaffTools.str(r, "n");
            a.add(new Widgets.ActionRow(name, cosmeticNames(r.get("items")), "Take all", false, () ->
                    StaffTools.act(s, "cos_take", StaffTools.args("u", StaffTools.str(r, "u")), "Took them back from " + name + ".", "cos_list")));
        }
        // given before 1.3.18, in client.json: these still need Save to GitHub
        if (client.get("cosmetics") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                a.add(new Widgets.ActionRow(name, cosmeticNames(e.getValue()), "Take all", false, () -> { m.remove(name); clientChanged = true; s.toast("Press Save to GitHub to finish."); s.requestRebuild(); }));
            }
        }
        a.end();

        b.card("Giveaway", null);
        JsonObject old = client.get("giveaway") instanceof JsonObject x && !(x.has("until") && x.get("until").getAsLong() <= System.currentTimeMillis()) ? x : null;
        JsonObject g = given != null && given.get("give") instanceof JsonObject x ? x : old;
        long until = vantage.remote.Live.num(g, "until");
        b.add(new Widgets.Note(() -> g == null || until > 0 && until <= System.currentTimeMillis() ? "No giveaway running." : "Now: " + cosmeticNames(g.get("items"))
                + (until > 0 ? ", ends in " + duration(Math.max(0, until - System.currentTimeMillis())) : ", no end")));
        b.add(new Widgets.Chips(GIVEAWAY, () -> cosGiveaway, i -> { cosGiveaway = i; s.requestRebuild(); }));
        b.row(new Widgets.Button(() -> "Unlock for everyone", Theme.Icon.PLAY, true, () -> !cosPick.isEmpty(), () ->
                        StaffTools.act(s, "cos_all", StaffTools.args("item", cosPick, "hours", GIVEAWAY_H[cosGiveaway]), "Everyone has " + cosmeticName(cosPick) + " now.", "cos_list")),
                new Widgets.Button(() -> "End giveaway", Theme.Icon.TRASH, false, () -> g != null, () -> {
                    if (old != null) { client.remove("giveaway"); clientChanged = true; s.toast("Press Save to GitHub to finish."); s.requestRebuild(); }
                    if (g != old) StaffTools.act(s, "cos_all", StaffTools.args("off", true), "The giveaway is over.", "cos_list");
                }));
        b.end();
        l.join(a, b);
    }

    /** One you can pick to give, with how it looks. */
    private static vantage.ui.Widget cosmetic(MenuScreen s, String kind, String item, JsonObject look) {
        return new vantage.ui.MoreWidgets.LookCard(look, kind, item.equals(cosPick), true, item.equals(cosPick) ? "Picked" : "Click to pick it", () -> { cosPick = item; s.requestRebuild(); });
    }

    /** What to know about the picked one before giving it, or nothing. */
    private static String aboutPick() {
        if (cosPick.isEmpty()) return "Pick a cape, wings or a theme, then type who gets it.";
        for (String k : new String[]{"capes", "wings", "themes"}) for (JsonObject o : vantage.remote.Live.all(k)) {
            if (!cosPick.equals((k.equals("capes") ? "cape:" : k.equals("wings") ? "wings:" : "theme:") + StaffCreate.slug(StaffTools.str(o, "name")))) continue;
            if (StaffTools.bool(o, "hid")) return "This one is unreleased. They get it once you release it.";
            String who = StaffTools.str(o, "who");
            if (who.isEmpty() || who.equals("everyone")) return "Everyone has this one already. To give it to some players only, pick \"Only who I give it to\" under Who and when in the designer.";
        }
        return "";
    }

    /** "theme:rainbow" as "Rainbow theme", for any kind of cosmetic (themes, capes and wings). */
    static String cosmeticName(String item) {
        int c = item.indexOf(':');
        if (c < 0) return item;
        String kind = item.substring(0, c), name = item.substring(c + 1).replace('_', ' ').replace('-', ' ');
        if (name.isEmpty()) return item;
        return Character.toUpperCase(name.charAt(0)) + name.substring(1) + " " + kind;
    }

    /** A JSON list of cosmetics as readable names. */
    private static String cosmeticNames(JsonElement e) {
        if (!(e instanceof JsonArray a) || a.isEmpty()) return "none";
        List<String> out = new ArrayList<>();
        for (JsonElement x : a) if (x.isJsonPrimitive()) out.add(cosmeticName(x.getAsString()));
        return String.join(", ", out);
    }

    // ------------------------------------------------------------------ Partners (client.json)

    private static String partnerIp = "", partnerName = "";

    private void partners(MenuScreen s, Layout l) {
        if (needLoad(l, "Server partners")) return;
        l.card("Server partners", null);
        l.add(new Widgets.TextBox("staff.partnerIp", "Server address, like play.example.net", () -> partnerIp, v -> partnerIp = v.trim().toLowerCase(Locale.ROOT), 64, Theme.Icon.SIGNAL));
        l.add(new Widgets.TextBox("staff.partnerName", "Name to show (optional)", () -> partnerName, v -> partnerName = v, 32, Theme.Icon.PAGE));
        l.add(new Widgets.Button(() -> "Add partner", Theme.Icon.SHIELD, true, () -> partnerIp.contains("."), () -> {
            JsonObject m = client.get("partners") instanceof JsonObject x ? x : new JsonObject();
            m.addProperty(partnerIp, partnerName.trim());
            client.add("partners", m);
            clientChanged = true;
            partnerIp = partnerName = "";
            s.requestRebuild();
        }));
        if (client.get("partners") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String ip = e.getKey();
                l.add(new Widgets.ActionRow(ip, e.getValue().getAsString(), "Remove", false, () -> { m.remove(ip); clientChanged = true; s.requestRebuild(); }));
            }
        }
        l.end();
    }

    // ------------------------------------------------------------------ Betas, whitelist and maintenance (client.json)

    private static String betaName = "", maintText = "";
    private static int maintFor = 1;

    private void betas(MenuScreen s, Layout l) {
        if (needLoad(l, "Betas & maintenance")) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Beta testers", null);
        a.add(new Widgets.TextBox("staff.betaName", "Player name", () -> betaName, v -> betaName = v.trim(), 16, Theme.Icon.PEOPLE));
        a.add(new Widgets.Button(() -> "Let them in", Theme.Icon.SHIELD, true, () -> !betaName.isEmpty(), () -> {
            JsonArray arr = client.get("betas") instanceof JsonArray x ? x : new JsonArray();
            boolean has = false;
            for (JsonElement e : arr) if (e.getAsString().equalsIgnoreCase(betaName)) has = true;
            if (has) { s.toast(betaName + " is a beta tester already."); betaName = ""; s.requestRebuild(); return; }
            arr.add(betaName);
            client.add("betas", arr);
            clientChanged = true;
            betaName = "";
            s.requestRebuild();
        }));
        if (client.get("betas") instanceof JsonArray arr) {
            for (int i = 0; i < arr.size(); i++) {
                int k = i;
                a.add(new Widgets.ActionRow(arr.get(i).getAsString(), "Beta tester", "Remove", false, () -> { arr.remove(k); clientChanged = true; s.requestRebuild(); }));
            }
        }
        a.end();

        b.card("Maintenance mode", null);
        String now = client.get("maintenance") instanceof JsonObject m ? (m.has("text") ? m.get("text").getAsString() : "on") : null;
        b.add(new Widgets.Note(() -> now == null ? "Off." : "On: " + now + ". Players' check-in, leaderboard and reports pause; staff keep everything."));
        b.add(new Widgets.TextBox("staff.maint", "Notice, like Back in 30 minutes!", () -> maintText, v -> maintText = v, 160, Theme.Icon.PAGE));
        b.add(new Widgets.Chips(EXPIRES, () -> maintFor, i -> { maintFor = i; s.requestRebuild(); }));
        b.row(new Widgets.Button(() -> "Start maintenance", Theme.Icon.SHIELD, true, () -> true, () -> {
                    JsonObject m = new JsonObject();
                    m.addProperty("id", String.valueOf(System.currentTimeMillis()));
                    m.addProperty("text", maintText.isBlank() ? "Overglow's online features are paused for maintenance." : maintText.trim());
                    if (maintFor > 0) m.addProperty("until", System.currentTimeMillis() + EXPIRES_MS[maintFor]);
                    client.add("maintenance", m);
                    clientChanged = true;
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "End it", Theme.Icon.TRASH, false, () -> client.has("maintenance"), () -> {
                    client.remove("maintenance");
                    clientChanged = true;
                    s.requestRebuild();
                }));
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ GitHub history (undo roles.json / client.json changes)

    private static List<Object[]> hist; // {path, Change}
    private static String histStatus = "";
    static String histConfirm;

    private static void history(MenuScreen s, Layout l) {
        l.card("GitHub history", null);
        if (!GitHubFiles.hasToken()) {
            l.add(new Widgets.Note(() -> "Paste your GitHub token on the Release page first."));
            l.end();
            return;
        }
        if (hist == null) {
            l.add(new Widgets.Button(() -> working ? "Loading..." : "Load history", Theme.Icon.RESET, true, () -> !working, () -> {
                working = true;
                run(() -> {
                    List<Object[]> out = new ArrayList<>();
                    for (String path : new String[]{"roles.json", "client.json"})
                        for (GitHubFiles.Change ch : GitHubFiles.history(path, 15)) out.add(new Object[]{path, ch});
                    out.sort((x, y) -> ((GitHubFiles.Change) y[1]).date().compareTo(((GitHubFiles.Change) x[1]).date()));
                    Minecraft.getInstance().execute(() -> hist = out);
                });
            }));
        } else {
            for (Object[] h : hist) {
                String path = (String) h[0];
                GitHubFiles.Change ch = (GitHubFiles.Change) h[1];
                String key = path + ch.sha();
                boolean sure = key.equals(histConfirm);
                l.add(new Widgets.ActionRow(ch.message(), path + ", " + ch.author() + ", " + ch.date().replace('T', ' ').replace("Z", " UTC"),
                        sure ? "Sure? Undo" : "Undo", false, () -> {
                    if (!sure) { histConfirm = key; s.requestRebuild(); return; }
                    histConfirm = null;
                    if (ch.parent() == null || !GitHubFiles.hasToken()) { s.toast("Paste your GitHub token above first."); return; }
                    working = true;
                    histStatus = "Undoing...";
                    run(() -> {
                        String before = GitHubFiles.textAt(path, ch.parent());
                        GitHubFiles.Text cur = GitHubFiles.loadText(path);
                        if (before == null) throw new IllegalStateException("the file didn't exist before that change");
                        GitHubFiles.saveText(path, before, cur.sha(), "Undo: " + ch.message());
                        Minecraft.getInstance().execute(() -> {
                            histStatus = "Put " + path + " back to before \"" + ch.message() + "\". Every player gets it within 10 minutes.";
                            hist = null;
                            roles = null; // load again before editing
                            Remote.refresh();
                        });
                    });
                }));
            }
            l.add(new Widgets.Button(() -> "Reload history", Theme.Icon.RESET, false, () -> !working, () -> { hist = null; s.requestRebuild(); }));
        }
        if (!histStatus.isEmpty()) l.add(new Widgets.Note(() -> histStatus));
        l.end();
    }

    // ------------------------------------------------------------------ Updates

    private void updates(MenuScreen s, Layout l) {
        githubBar(s, l);
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        a.card("Updates", null);
        a.add(new Widgets.InfoRow("This client", "",
                () -> vantage.Vantage.VERSION));
        a.add(new Widgets.ActionRow("Latest release", Updater.status(), "Check", false, () -> {
            Updater.checkNow();
            s.toast("Checking GitHub for the latest release...");
        }));
        a.add(new Widgets.InfoRow("Live config", "",
                () -> Remote.fetchedAt() == 0 ? "not fetched yet" : ((System.currentTimeMillis() - Remote.fetchedAt()) / 60000) + " min ago"));
        a.add(new Widgets.ActionRow("Fetch live config now", "", "Fetch", false, () -> {
            Remote.refresh();
            s.toast("Fetching client.json...");
        }));
        a.end();
        release(s, b);
        StaffMore.updates(s, a, b);
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Release

    private static String relMain, relVersion = "", relLine = "", relStatus = "";
    private static final List<String> relNotes = new ArrayList<>();
    private static boolean relConfirm;

    /**
     * Publishes a release from the game: saves the version and release notes to main, then starts the repo's release
     * workflow, which builds the jar for every Minecraft version and publishes them together. Players on auto-update
     * get it when they next restart. Pressing Release (twice, to confirm) is the owner saying "release".
     */
    private static void release(MenuScreen s, Layout l) {
        l.card("Release", null);
        if (relMain == null) {
            l.add(new Widgets.Button(() -> working ? "Loading..." : "Load release info", Theme.Icon.RESET, true, () -> !working, () -> {
                working = true;
                relStatus = "";
                run(() -> {
                    GitHubFiles.Text props = GitHubFiles.loadText("gradle.properties");
                    String v = modVersion(props.text());
                    Minecraft.getInstance().execute(() -> {
                        relMain = v;
                        relVersion = v == null ? "" : v.replaceFirst("-.*$", ""); // 1.3.7-beta.1 -> 1.3.7
                    });
                });
            }));
            if (!relStatus.isEmpty()) l.add(new Widgets.Note(() -> relStatus));
            l.end();
            return;
        }
        l.add(new Widgets.InfoRow("On main now", "", () -> relMain));
        l.add(new Widgets.TextBox("staff.relVersion", "Version to release, like 1.3.7", () -> relVersion, v -> { relVersion = v.trim(); relConfirm = false; }, 24, Theme.Icon.PAGE));
        String latest = Updater.latest();
        if (latest != null && latest.replaceFirst("\\+.*$", "").equals(relVersion))
            l.add(new Widgets.Note(() -> relVersion + " is already released: releasing again only replaces its jars."));
        if (relVersion.contains("-")) l.add(new Widgets.Note(() -> "This is a beta: only testers get it, on their next check for updates."));
        l.add(new Widgets.Heading("Release notes", null));
        l.add(new Widgets.TextBox("staff.relLine", "Add a line, like: Mod Mode tags can have their own colour", () -> relLine, v -> relLine = v, 160, Theme.Icon.PAGE));
        l.row(new Widgets.Button(() -> "Add line", Theme.Icon.PAGE, false, () -> !relLine.isBlank(), () -> {
                    relNotes.add(relLine.trim().replaceFirst("^[-*] *", ""));
                    relLine = "";
                    relConfirm = false;
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "Paste line", Theme.Icon.PAGE, false, () -> true, () -> {
                    relLine = Minecraft.getInstance().keyboardHandler.getClipboard().replace('\n', ' ').trim();
                    if (relLine.length() > 160) relLine = relLine.substring(0, 160);
                    s.requestRebuild();
                }));
        for (int i = 0; i < relNotes.size(); i++) {
            int k = i;
            l.add(new Widgets.ActionRow("- " + relNotes.get(i), "", "Remove", false, () -> {
                relNotes.remove(k);
                relConfirm = false;
                s.requestRebuild();
            }));
        }
        if (relNotes.isEmpty()) l.add(new Widgets.Note(() -> "No lines yet. With none, the notes already saved for this version on GitHub are used, if there are any."));
        l.add(new Widgets.Button(() -> working ? "Working..." : relConfirm ? "Sure? " + (relVersion.contains("-") ? "Send " + relVersion + " to testers" : "Release " + relVersion + " to every player") : "Release " + relVersion,
                Theme.Icon.PLAY, true, () -> !working && GitHubFiles.hasToken() && Updater.newer(relVersion, "0.0.1"), () -> {
            if (!relConfirm) { relConfirm = true; s.requestRebuild(); return; }
            relConfirm = false;
            publish(relVersion, List.copyOf(relNotes));
        }));
        if (!GitHubFiles.hasToken()) l.add(new Widgets.Note(() -> "Paste your GitHub token first. It also needs Actions: Read and write to start the release."));
        if (!relStatus.isEmpty()) l.add(new Widgets.Note(() -> relStatus));
        l.end();
    }

    private static String modVersion(String props) {
        if (props == null) return null;
        for (String line : props.split("\n")) {
            String t = line.trim();
            if (t.startsWith("mod_version=")) return t.substring("mod_version=".length()).trim();
        }
        return null;
    }

    /** What a version is called on GitHub: it was Vantage until 2.0.0. */
    private static String clientName(String version) { return Updater.newer("2.0.0-0", version) ? "Vantage" : vantage.ui.Brand.NAME; }

    private static void publish(String version, List<String> lines) {
        working = true;
        relStatus = "Releasing " + version + "...";
        run(() -> {
            // 1. the version on main
            GitHubFiles.Text props = GitHubFiles.loadText("gradle.properties");
            String onMain = modVersion(props.text());
            if (onMain == null) throw new IllegalStateException("couldn't find mod_version in gradle.properties");
            if (!onMain.equals(version)) {
                String text = props.text().replaceFirst("(?m)^mod_version=.*$", "mod_version=" + version);
                GitHubFiles.saveText("gradle.properties", text, props.sha(), clientName(version) + " " + version + ": version");
            }
            // 2. the release notes (plain lines, no names or PR numbers)
            String path = ".github/release-notes/v" + version + ".md";
            GitHubFiles.Text old = GitHubFiles.loadText(path);
            if (!lines.isEmpty()) {
                StringBuilder md = new StringBuilder(clientName(version) + " " + version + " for Minecraft 26.3, 26.2 and 1.21.11.\n\n");
                for (String line : lines) md.append("- ").append(line).append('\n');
                GitHubFiles.saveText(path, md.toString(), old.sha(), clientName(version) + " " + version + ": release notes");
            } else if (old.text() == null) {
                throw new IllegalStateException("add at least one release notes line first");
            }
            // 3. build every Minecraft version and publish
            GitHubFiles.startRelease();
            boolean beta = version.contains("-");
            if (!beta) Hub.staff("released", StaffTools.args("v", version, "text", String.join("\n", lines)), r -> {});
            Minecraft.getInstance().execute(() -> {
                relMain = version;
                relNotes.clear();
                relStatus = beta ? "Started. Testers get " + version + " in about 4 minutes." : "Release started. Overglow " + version + " is on GitHub in about 3 minutes, and players get it when they restart.";
            });
        });
    }

    // ------------------------------------------------------------------ saving

    /** Moves a name to a role (null removes it from every role). Keeps every other key in roles.json. */
    private static void setRole(String name, Roles.Role role) {
        for (Roles.Role r : ROLES) {
            if (!(roles.get(r.key) instanceof JsonArray arr)) continue;
            JsonArray kept = new JsonArray();
            for (JsonElement n : arr) if (!n.isJsonPrimitive() || !n.getAsString().equalsIgnoreCase(name)) kept.add(n);
            roles.add(r.key, kept);
        }
        if (role != null) {
            JsonArray arr = roles.get(role.key) instanceof JsonArray x ? x : new JsonArray();
            arr.add(name);
            roles.add(role.key, arr);
        }
        rolesChanged = true;
    }

    private static void load() {
        working = true;
        status = "Loading from GitHub...";
        run(() -> {
            GitHubFiles.Loaded r = GitHubFiles.load("roles.json"), c = GitHubFiles.load("client.json");
            Minecraft.getInstance().execute(() -> {
                roles = r.json();
                rolesSha = r.sha();
                client = c.json();
                clientSha = c.sha();
                rolesChanged = clientChanged = false;
                editing = null;
                status = "Loaded. Edit, then Save to GitHub.";
            });
        });
    }

    private static void save() {
        working = true;
        status = "Saving to GitHub...";
        JsonObject r = rolesChanged ? roles.deepCopy() : null, c = clientChanged ? client.deepCopy() : null;
        String rs = rolesSha, cs = clientSha;
        run(() -> {
            // each file counts as saved on its own: if the second one fails, saving again doesn't trip over the first. What you
            // changed in the meantime is still to be saved
            if (r != null) {
                String sha = GitHubFiles.save("roles.json", r, rs, "Update roles from the Staff page");
                Minecraft.getInstance().execute(() -> { rolesSha = sha; rolesChanged = !r.equals(roles); Roles.useNow(r); });
            }
            if (c != null) {
                String sha = GitHubFiles.save("client.json", c, cs, "Update client config from the Staff page");
                Minecraft.getInstance().execute(() -> { clientSha = sha; clientChanged = !c.equals(client); Remote.saved(c); });
            }
            Minecraft.getInstance().execute(() -> status = "Saved. Every Overglow player gets it within about 10 minutes.");
        });
    }

    /** Runs GitHub work off the game thread, then rebuilds the menu if it's still open. */
    private static void run(ThrowingRunnable job) {
        Thread t = new Thread(() -> {
            try {
                job.run();
            } catch (Throwable e) {
                status = "Failed: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                relStatus = status;
                if (histStatus.equals("Undoing...")) histStatus = status;
            } finally {
                working = false;
                Minecraft.getInstance().execute(() -> { if (Mc.screen() instanceof MenuScreen ms) ms.requestRebuild(); });
            }
        }, "Vantage staff");
        t.setDaemon(true);
        t.start();
    }

    private interface ThrowingRunnable { void run() throws Exception; }
}
