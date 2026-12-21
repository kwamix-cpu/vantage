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
    static final int T_MOD = 0, T_LIVE = 1, T_PLAYERS = 2, T_REPORTS = 3, T_CONTENT = 4, T_BOARD = 5, T_OWNER = 6, T_UPDATES = 7;
    private static final String[] TAB_NAMES = {"You", "Dashboard", "Players", "Reports", "Content", "Leaderboard", "Permissions", "Updates"};
    private static final String[] MC = {"All versions", "1.21.11", "26.2", "26.3"};
    private static final String[] EXPIRES = {"Never", "1 hour", "1 day", "7 days", "30 days"};
    private static final long[] EXPIRES_MS = {0, 3_600_000L, 86_400_000L, 7 * 86_400_000L, 30 * 86_400_000L};
    private static final String[] TAG_COLORS = {"Role colour", "Red", "Gold", "Green", "Aqua", "Purple", "White"};
    private static final int[] TAG_COLOR_RGB = {-1, 0xFF5555, 0xFFAA00, 0x55FF55, 0x55FFFF, 0xAA55FF, 0xFFFFFF};

    /** The tab shown (one of T_...). Static, so another tab can send you here. */
    private static int tabId;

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

    @Override public String subtitle() { return owner() ? "Owner tools: live control of every Vantage client" : "Mod Mode and staff tools"; }

    /** The tabs you can open, by your role and what the owner lets it do. */
    private static List<Integer> shown() {
        List<Integer> t = new ArrayList<>();
        boolean o = owner();
        t.add(T_MOD);
        if (o || Hub.can("dashboard") || Hub.can("chat") || Hub.can("announce") || Hub.can("stats")) t.add(T_LIVE);
        if (o || Hub.can("players")) t.add(T_PLAYERS);
        if (o || Hub.can("reports") || Hub.can("moderate") || Hub.can("replays") || Hub.can("dashboard")) t.add(T_REPORTS);
        if (o) t.add(T_CONTENT);
        if (o || Hub.can("events") || Hub.can("board") || Hub.can("tiers")) t.add(T_BOARD);
        if (o || Hub.can("audit")) t.add(T_OWNER);
        if (o) t.add(T_UPDATES);
        return t;
    }

    @Override public List<String> tabs() {
        List<Integer> t = shown();
        if (t.size() <= 1) return null;
        List<String> out = new ArrayList<>();
        for (int i : t) out.add(TAB_NAMES[i]);
        return out;
    }

    @Override public int selectedTab() { return Math.max(0, shown().indexOf(tabId)); }

    @Override public void selectTab(int i) {
        List<Integer> t = shown();
        tabId = t.get(Math.max(0, Math.min(t.size() - 1, i)));
    }

    static void showTab(int id) { tabId = id; }

    static boolean visible() { return Hub.isStaff(); }

    private static boolean owner() { return Roles.mine() == Roles.Role.OWNER || Hub.owner(); }

    @Override public void build(MenuScreen s, Layout l) {
        if (!shown().contains(tabId)) tabId = T_MOD;
        Hub.chatOpen = tabId == T_LIVE;
        switch (tabId) {
            case T_LIVE -> StaffTools.live(s, l);
            case T_PLAYERS -> StaffTools.players(s, l);
            case T_REPORTS -> StaffTools.reports(s, l);
            case T_CONTENT -> content(s, l);
            case T_BOARD -> StaffTools.boardTab(s, l);
            case T_OWNER -> StaffTools.owner(s, l);
            case T_UPDATES -> updates(s, l);
            default -> modMode(s, l);
        }
    }

    // ------------------------------------------------------------------ Content (GitHub: roles.json and client.json)

    private static final String[] CONTENT = {"Roles", "Tags & flair", "Menu & HUD", "Cosmetics", "Partners", "Locks", "News", "Betas & maintenance", "History"};
    private static int contentTab;

    private void content(MenuScreen s, Layout l) {
        githubBar(s, l);
        l.card("Edit", "saved to GitHub with Save to GitHub above");
        l.add(new Widgets.Chips(CONTENT, () -> contentTab, i -> { contentTab = i; Widgets.TextBox.focused = null; s.requestRebuild(); }));
        l.end();
        switch (contentTab) {
            case 1 -> tagsAndFlair(s, l);
            case 2 -> menuAndHud(s, l);
            case 3 -> cosmetics(s, l);
            case 4 -> partners(s, l);
            case 5 -> locks(s, l);
            case 6 -> news(s, l);
            case 7 -> betas(s, l);
            case 8 -> history(s, l);
            default -> { roles(s, l); players(s, l); }
        }
    }

    // ------------------------------------------------------------------ Mod Mode

    private void modMode(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Mod Mode", "seen by every Vantage player");
        a.add(new Widgets.ActionRow("Mod Mode", "Shows a tag above your name to Vantage players.",
                Prefs.Updates.MOD_MODE.on() ? "Turn off" : "Turn on", !Prefs.Updates.MOD_MODE.on(), () -> {
            ModMode.set(!Prefs.Updates.MOD_MODE.on());
            s.toast(Prefs.Updates.MOD_MODE.on() ? "Mod Mode on." : "Mod Mode off.");
            s.requestRebuild();
        }));
        a.add(new Widgets.Note(() -> "Others see it at their next check-in (within about two minutes)."));
        if (owner() || Hub.can("vanish")) {
            a.add(new Widgets.ActionRow("Vanish", "No logo, tier or Mod Mode tag for you, and you're left out of the online list and leaderboard.",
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

        b.card("Your account", "signed in automatically");
        StaffTools.signInRows(s, b);
        b.add(new Widgets.Heading("What you can use", null));
        b.add(new Widgets.Note(() -> StaffTools.permSummary()));
        b.end();

        b.card("Staff commands", "only staff can use or see these");
        b.add(new Widgets.Note(() -> "/vantage modmode, vanish, sc <message>, msg <player> <message>, board, signin, "
                + "report, bug, feedback, sharereplay, note, tag, show, forget, nick, link, replay, coach, update, hud. "
                + "Players do all of this from the menu instead."));
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Content > Menu & HUD (client.json)

    private void menuAndHud(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Edit the menu", "client.json");
        a.add(new Widgets.ActionRow("Menu edit mode", "Rename any text in this menu, drag sidebar pages, cards and HUD tiles to new places, "
                + "and hide them. Save for everyone sends it to every Vantage player.",
                vantage.ui.MenuEdits.editing() ? "Editing" : "Edit menu", true, () -> {
            if (!Prefs.Updates.MOD_MODE.on()) ModMode.set(true); // edit mode lives in Mod Mode
            vantage.ui.MenuEdits.start();
            s.toast("Editing the menu. Right-click any text to rename it, drag pages, cards and HUD tiles to move them.");
        }));
        a.add(new Widgets.Note(() -> "Live now: " + vantage.ui.MenuEdits.summaryLive() + ". Turns Mod Mode on for you; needs your GitHub token to save. "
                + "HUD words: Edit layout, then Edit text."));
        a.end();

        b.card("Your HUD elements", "new for every player");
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
        b.add(new Widgets.Note(() -> "Each element is a new HUD element for every player, on by default, with its own size, colour, background "
                + "and place they can change (and you can set those for everyone from its settings page). | starts a new line. Values: {"
                + String.join("} {", vantage.hud.CustomText.VALUES) + "}. Typing starts editing; Save for everyone at the top sends it."));
        b.end();
        l.join(a, b);
    }

    private static void setCustom(MenuScreen s, int slot, int field, String v) {
        if (!Prefs.Updates.MOD_MODE.on()) ModMode.set(true);
        if (!vantage.ui.MenuEdits.setCustom(slot, field, v)) s.toast("Only the owner can add HUD elements.");
    }

    /** The Mod Mode tag each staff member shows (roles.json "modmode"). Needs roles loaded. */
    private static void modModeTags(MenuScreen s, Layout b) {
        b.card("Mod Mode tags", "roles.json");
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
        b.add(new Widgets.Note(() -> "Press Save to GitHub above to send tag changes."));
        if (roles.get("modmode") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                String text = e.getValue() instanceof JsonObject o && o.has("text") ? o.get("text").getAsString() : "MOD MODE";
                b.add(new Widgets.ActionRow(name, text, "Edit", false, () -> {
                    tagName = name;
                    tagText = text;
                    s.requestRebuild();
                }));
            }
        }
        b.end();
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
        l.add(new Widgets.Note(() -> "Press Load from GitHub above to start. Changes reach every Vantage player within about 10 minutes, no new jar needed."));
        l.end();
        return true;
    }

    // ------------------------------------------------------------------ Players

    /** Vantage players you can see right now: you, plus everyone the check-in server says runs Vantage. */
    private void players(MenuScreen s, Layout l) {
        l.card("Vantage players here", "you and everyone checked in around you");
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
        if (rows.isEmpty()) l.add(new Widgets.Note(() -> "Join a server to see the Vantage players around you."));
        String[] choices = new String[ROLE_NAMES.length + 1];
        System.arraycopy(ROLE_NAMES, 0, choices, 0, ROLE_NAMES.length);
        choices[ROLE_NAMES.length] = "None";
        for (String[] r : rows) {
            String name = r[0];
            UUID id = UUID.fromString(r[1]);
            Roles.Role role = listedRole(name);
            boolean mod = Presence.isMod(id) || (mc.player != null && mc.player.getUUID().equals(id) && ModMode.active());
            l.add(new Widgets.InfoRow(name, (role != null ? ROLE_NAMES[role.ordinal()] : "Vantage player") + (mod ? ", Mod Mode on" : ""),
                    () -> role != null ? ROLE_NAMES[role.ordinal()] : "No role", () -> role == null ? Theme.DIM : 0xFF000000 | role.color));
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
        l.card("Roles & badges", "roles.json");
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
        Layout[] c = l.columns();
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

        l.card("Find a setting", "then lock it or change its default");
        l.add(new Widgets.TextBox("staff.lockQuery", "Search settings", () -> lockQuery, v -> { lockQuery = v; s.requestRebuild(); }, 32, Theme.Icon.SEARCH));
        for (Option<?> o : matches()) {
            boolean has = locks.has(o.id);
            l.add(new Widgets.ActionRow(o.label, has ? summary(Remote.Lock.parse(locks.get(o.id))) : "Yours: " + Widgets.shown(o),
                    has ? "Edit" : "Lock", !has, () -> { edit(o, locks.get(o.id)); s.requestRebuild(); }));
        }
        if (lockQuery.isBlank()) l.add(new Widgets.Note(() -> "Type part of a setting's name, like watermark or crosshair."));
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

    private void lockEditor(MenuScreen s, Layout l, JsonObject locks) {
        Option<?> o = editing;
        l.card("Lock: " + o.label, o.id);
        l.add(new Widgets.Note(() -> o.description));
        l.add(new Widgets.Heading("Value", "what everyone gets"));
        valueEditor(s, l, o);
        l.add(new Widgets.Heading("How", null));
        l.add(new Widgets.Chips(new String[]{"Lock it", "Only change the default"}, () -> draftMode, i -> { draftMode = i; s.requestRebuild(); }));
        l.add(new Widgets.Note(() -> draftMode == 0 ? "Players can't change it until you unlock it."
                : "Players who never changed this setting get your value; anyone who picked their own keeps it."));
        l.add(new Widgets.Heading("Who", null));
        l.add(new Widgets.Chips(new String[]{"Everyone", "Players, not staff"}, () -> draftWho, i -> { draftWho = i; s.requestRebuild(); }));
        l.add(new Widgets.Chips(MC, () -> draftMc, i -> { draftMc = i; s.requestRebuild(); }));
        l.add(new Widgets.TextBox("staff.below", "Only Vantage versions below... (empty: every version)", () -> draftBelow, v -> draftBelow = v.trim(), 20, Theme.Icon.PAGE));
        l.add(new Widgets.Heading("Ends", draftExpires < 0 ? "now ends in " + duration(Math.max(0, draftKeepUntil - System.currentTimeMillis())) : null));
        l.add(new Widgets.Chips(EXPIRES, () -> draftExpires, i -> { draftExpires = i; s.requestRebuild(); }));
        l.add(new Widgets.TextBox("staff.note", "Note players see on the locked setting (optional)", () -> draftNote, v -> draftNote = v, 80, Theme.Icon.PAGE));
        l.add(new Widgets.Heading("Whitelist", "players who keep their own value"));
        l.add(new Widgets.TextBox("staff.allow", "Names, separated by commas (empty: nobody)", () -> draftAllow, v -> draftAllow = v, 400, Theme.Icon.PEOPLE));
        l.row(new Widgets.Button(() -> locks.has(o.id) ? "Update lock" : "Lock for everyone", Theme.Icon.SHIELD, true, () -> draftValue != null, () -> {
                    long until = draftExpires < 0 ? draftKeepUntil : draftExpires == 0 ? 0 : System.currentTimeMillis() + EXPIRES_MS[draftExpires];
                    String below = draftBelow.isBlank() ? null : draftBelow.trim();
                    if (below != null && !Updater.newer(below, "0.0.1")) { s.toast("That isn't a version number, like 1.3.7."); return; }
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
                String v = draftValue.isJsonPrimitive() ? draftValue.getAsString() : "";
                for (int i = 0; i < ch.names.length; i++) if (ch.names[i].equalsIgnoreCase(v)) return i;
                return 0;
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
            l.add(new Widgets.TextBox("staff.lockColor", "#RRGGBB" + (co.allowAccent ? " or accent" : ""),
                    () -> draftValue.isJsonPrimitive() ? draftValue.getAsString() : "", v -> draftValue = new JsonPrimitive(v.trim()), 8, Theme.Icon.BRUSH));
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
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Announcement", "client.json");
        String now = client.get("announcement") instanceof JsonObject an && an.has("text") ? an.get("text").getAsString() : null;
        a.add(new Widgets.Note(() -> now == null ? "No announcement right now." : "Now: " + now));
        a.add(new Widgets.TextBox("staff.announce", "Type a message, or paste one", () -> announce, v -> announce = v, 240, Theme.Icon.PAGE));
        a.add(new Widgets.Chips(new String[]{"Chat", "Chat + on screen"}, () -> newsStyle, i -> { newsStyle = i; s.requestRebuild(); }));
        a.add(new Widgets.Chips(MC, () -> newsMc, i -> { newsMc = i; s.requestRebuild(); }));
        a.add(new Widgets.Heading("Stops showing after", "for players who haven't seen it yet"));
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

        b.card("Ask old versions to update", "client.json");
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
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Name tag badges", "a short tag next to the Vantage logo");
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

        b.card("Profile flair", "animated logo, name colour and banner");
        if (flairName.isEmpty()) flairName = Minecraft.getInstance().getUser().getName();
        b.add(new Widgets.TextBox("staff.flairName", "Player name", () -> flairName, v -> flairName = v.trim(), 16, Theme.Icon.PEOPLE));
        b.add(new Widgets.Chips(new String[]{"Animated logo", "Still logo"}, () -> flairAnim ? 0 : 1, i -> { flairAnim = i == 0; s.requestRebuild(); }));
        b.add(new Widgets.Chips(NAME_COLORS, () -> flairColor, i -> { flairColor = i; s.requestRebuild(); }));
        b.add(new Widgets.TextBox("staff.flairBanner", "Banner, like Founder of Vantage (shown on their name card)", () -> flairBanner, v -> flairBanner = v, 48, Theme.Icon.PAGE));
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
        b.add(new Widgets.Note(() -> "Rainbow cycles the name colour. Everyone with Vantage sees the logo and name colour on nametags and the tab list."));
        if (roles.get("flair") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                b.add(new Widgets.ActionRow(name, e.getValue().toString(), "Remove", false, () -> { removeKey(m, name); rolesChanged = true; s.requestRebuild(); }));
            }
        }
        b.end();
        l.join(a, b);
    }

    // ------------------------------------------------------------------ Cosmetics (client.json)

    private static String cosName = "";
    private static int cosItem, cosGiveaway = 2;
    private static final String[] GIVEAWAY = {"1 hour", "1 day", "7 days", "Forever"};
    private static final long[] GIVEAWAY_MS = {3_600_000L, 86_400_000L, 7 * 86_400_000L, 0};

    private void cosmetics(MenuScreen s, Layout l) {
        if (needLoad(l, "Cosmetics")) return;
        String[] items = vantage.ui.Cosmetics.ITEMS;
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Give a cosmetic", "exclusive menu themes and crosshair colours");
        String[] names = new String[items.length];
        for (int i = 0; i < items.length; i++) names[i] = cosmeticName(items[i]);
        if (cosItem >= items.length) cosItem = 0;
        a.add(new Widgets.Chips(names, () -> cosItem, i -> { cosItem = i; s.requestRebuild(); }));
        a.add(new Widgets.TextBox("staff.cosName", "Player name", () -> cosName, v -> cosName = v.trim(), 16, Theme.Icon.PEOPLE));
        a.row(new Widgets.Button(() -> "Give", Theme.Icon.SHIELD, true, () -> !cosName.isEmpty(), () -> {
                    JsonObject m = client.get("cosmetics") instanceof JsonObject x ? x : new JsonObject();
                    JsonArray have = new JsonArray();
                    for (String k : new ArrayList<>(m.keySet())) if (k.equalsIgnoreCase(cosName) && m.get(k) instanceof JsonArray h) { have = h; m.remove(k); }
                    boolean already = false;
                    for (JsonElement e : have) if (e.getAsString().equalsIgnoreCase(items[cosItem])) already = true;
                    if (!already) have.add(items[cosItem]);
                    m.add(cosName, have);
                    client.add("cosmetics", m);
                    clientChanged = true;
                    s.toast(cosName + " gets " + cosmeticName(items[cosItem]) + " (not saved yet).");
                    s.requestRebuild();
                }));
        a.add(new Widgets.Note(() -> "They pick it on the Appearance page (themes) or the Crosshair page (colours). You always have every cosmetic."));
        if (client.get("cosmetics") instanceof JsonObject m) {
            for (var e : m.entrySet()) {
                String name = e.getKey();
                a.add(new Widgets.ActionRow(name, cosmeticNames(e.getValue()), "Take all", false, () -> { m.remove(name); clientChanged = true; s.requestRebuild(); }));
            }
        }
        a.end();

        b.card("Giveaway", "unlock a cosmetic for everyone");
        JsonObject g = client.get("giveaway") instanceof JsonObject x ? x : null;
        b.add(new Widgets.Note(() -> g == null ? "No giveaway running." : "Now: " + cosmeticNames(g.get("items")) + (g.has("until") ? ", ends in "
                + duration(Math.max(0, g.get("until").getAsLong() - System.currentTimeMillis())) : ", no end")));
        b.add(new Widgets.Note(() -> "Pick the cosmetic on the left, then how long everyone gets it: " + cosmeticName(items[cosItem]) + "."));
        b.add(new Widgets.Chips(GIVEAWAY, () -> cosGiveaway, i -> { cosGiveaway = i; s.requestRebuild(); }));
        b.row(new Widgets.Button(() -> "Unlock for everyone", Theme.Icon.PLAY, true, () -> true, () -> {
                    JsonObject ng = g != null ? g : new JsonObject();
                    JsonArray it = ng.get("items") instanceof JsonArray x ? x : new JsonArray();
                    boolean has = false;
                    for (JsonElement e : it) if (e.getAsString().equals(items[cosItem])) has = true;
                    if (!has) it.add(items[cosItem]);
                    ng.add("items", it);
                    if (GIVEAWAY_MS[cosGiveaway] > 0) ng.addProperty("until", System.currentTimeMillis() + GIVEAWAY_MS[cosGiveaway]); else ng.remove("until");
                    client.add("giveaway", ng);
                    clientChanged = true;
                    s.requestRebuild();
                }),
                new Widgets.Button(() -> "End giveaway", Theme.Icon.TRASH, false, () -> g != null, () -> { client.remove("giveaway"); clientChanged = true; s.requestRebuild(); }));
        b.end();
        l.join(a, b);
    }

    /** "theme:rainbow" as "Rainbow theme", for any kind of cosmetic (themes, crosshairs and wearables to come). */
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
        l.card("Server partners", "players see a partner tag in the server list and a note when they join");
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
        l.add(new Widgets.Note(() -> "Subdomains count too: example.net covers play.example.net."));
        l.end();
    }

    // ------------------------------------------------------------------ Betas, whitelist and maintenance (client.json)

    private static String betaName = "", maintText = "";
    private static int maintFor = 1;

    private void betas(MenuScreen s, Layout l) {
        if (needLoad(l, "Betas & maintenance")) return;
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Beta testers", "who can turn on Beta updates");
        a.add(new Widgets.Note(() -> "The owner, managers, devs and Testers (roles) always can. Add anyone else here. Publish a beta as a pre-release on GitHub: "
                + "only players with Beta updates on get it. Your own Beta updates switch is on the General page."));
        a.add(new Widgets.TextBox("staff.betaName", "Player name", () -> betaName, v -> betaName = v.trim(), 16, Theme.Icon.PEOPLE));
        a.add(new Widgets.Button(() -> "Let them in", Theme.Icon.SHIELD, true, () -> !betaName.isEmpty(), () -> {
            JsonArray arr = client.get("betas") instanceof JsonArray x ? x : new JsonArray();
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
        a.add(new Widgets.Note(() -> "To keep one feature to some players only, lock it on Locks and list them under Whitelist."));
        a.end();

        b.card("Maintenance mode", "pauses online features for players");
        String now = client.get("maintenance") instanceof JsonObject m ? (m.has("text") ? m.get("text").getAsString() : "on") : null;
        b.add(new Widgets.Note(() -> now == null ? "Off." : "On: " + now + ". Players' check-in, leaderboard and reports pause; staff keep everything."));
        b.add(new Widgets.TextBox("staff.maint", "Notice, like Back in 30 minutes!", () -> maintText, v -> maintText = v, 160, Theme.Icon.PAGE));
        b.add(new Widgets.Chips(EXPIRES, () -> maintFor, i -> { maintFor = i; s.requestRebuild(); }));
        b.row(new Widgets.Button(() -> "Start maintenance", Theme.Icon.SHIELD, true, () -> true, () -> {
                    JsonObject m = new JsonObject();
                    m.addProperty("id", String.valueOf(System.currentTimeMillis()));
                    m.addProperty("text", maintText.isBlank() ? "Vantage's online features are paused for maintenance." : maintText.trim());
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
    private static String histStatus = "", histConfirm;

    private static void history(MenuScreen s, Layout l) {
        if (!GitHubFiles.hasToken()) return;
        l.card("GitHub history", "roles.json and client.json");
        if (hist == null) {
            l.add(new Widgets.Note(() -> "Every change saved from this page (roles, tags, locks, news, cosmetics...) is a commit on GitHub. Load them to undo one."));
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
        l.add(new Widgets.Note(() -> "Undo puts the whole file back to how it was just before that change, so later changes to the same file go too."));
        l.end();
    }

    // ------------------------------------------------------------------ Updates

    private void updates(MenuScreen s, Layout l) {
        githubBar(s, l);
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Updates", "every player");
        a.add(new Widgets.InfoRow("This client", "Players on auto-update get each release you publish when they next restart.",
                () -> vantage.Vantage.VERSION));
        a.add(new Widgets.ActionRow("Latest release", Updater.status(), "Check", false, () -> {
            Updater.checkNow();
            s.toast("Checking GitHub for the latest release...");
        }));
        a.add(new Widgets.InfoRow("Live config", "client.json, fetched every 5 minutes by every Vantage client",
                () -> Remote.fetchedAt() == 0 ? "not fetched yet" : ((System.currentTimeMillis() - Remote.fetchedAt()) / 60000) + " min ago"));
        a.add(new Widgets.ActionRow("Fetch live config now", "See saved changes on this client straight away", "Fetch", false, () -> {
            Remote.refresh();
            s.toast("Fetching client.json...");
        }));
        a.end();
        release(s, b);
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
        l.card("Release", "publishes to every player");
        if (relMain == null) {
            l.add(new Widgets.Note(() -> "Publish what's on main as a GitHub release, built for every Minecraft version. Players on auto-update get it when they restart."));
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
        l.add(new Widgets.InfoRow("On main now", "The code that gets released: everything merged so far", () -> relMain));
        l.add(new Widgets.TextBox("staff.relVersion", "Version to release, like 1.3.7", () -> relVersion, v -> { relVersion = v.trim(); relConfirm = false; }, 24, Theme.Icon.PAGE));
        String latest = Updater.latest();
        if (latest != null && latest.replaceFirst("\\+.*$", "").equals(relVersion))
            l.add(new Widgets.Note(() -> relVersion + " is already released: releasing again only replaces its jars."));
        if (relVersion.contains("-")) l.add(new Widgets.Note(() -> "This is a beta version number. Players on auto-update will still get it."));
        l.add(new Widgets.Heading("Release notes", "one change per line, no names or PR numbers"));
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
        l.add(new Widgets.Button(() -> working ? "Working..." : relConfirm ? "Sure? Release " + relVersion + " to every player" : "Release " + relVersion,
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
                GitHubFiles.saveText("gradle.properties", text, props.sha(), "Vantage " + version + ": version");
            }
            // 2. the release notes (plain lines, no names or PR numbers)
            String path = ".github/release-notes/v" + version + ".md";
            GitHubFiles.Text old = GitHubFiles.loadText(path);
            if (!lines.isEmpty()) {
                StringBuilder md = new StringBuilder("Vantage " + version + " for Minecraft 26.3, 26.2 and 1.21.11.\n\n");
                for (String line : lines) md.append("- ").append(line).append('\n');
                GitHubFiles.saveText(path, md.toString(), old.sha(), "Vantage " + version + ": release notes");
            } else if (old.text() == null) {
                throw new IllegalStateException("add at least one release notes line first");
            }
            // 3. build every Minecraft version and publish
            GitHubFiles.startRelease();
            Minecraft.getInstance().execute(() -> {
                relMain = version;
                relNotes.clear();
                relStatus = "Release started. Vantage " + version + " is on GitHub in about 3 minutes, and players get it when they restart.";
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
            String nr = r != null ? GitHubFiles.save("roles.json", r, rs, "Update roles from the Staff page") : rs;
            String nc = c != null ? GitHubFiles.save("client.json", c, cs, "Update client config from the Staff page") : cs;
            Minecraft.getInstance().execute(() -> {
                rolesSha = nr;
                clientSha = nc;
                if (r != null) { rolesChanged = false; Roles.useNow(r); }
                if (c != null) { clientChanged = false; Remote.use(c); }
                status = "Saved. Every Vantage player gets it within about 10 minutes.";
            });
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
