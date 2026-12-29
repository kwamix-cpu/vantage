package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static vantage.ui.pages.StaffTools.act;
import static vantage.ui.pages.StaffTools.ago;
import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.err;
import static vantage.ui.pages.StaffTools.get;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.rows;
import static vantage.ui.pages.StaffTools.stale;
import static vantage.ui.pages.StaffTools.str;
import static vantage.ui.pages.StaffTools.until;

/** The staff tools of 1.3.15-beta.4: tickets and tasks, safety, backups, growth, planned popups, player extras, the board and updates. */
final class StaffMore {
    private StaffMore() {}

    private static void none(Layout l, String t) { l.add(new Widgets.Note(() -> t)); }

    private static Widgets.TextBox box(String id, String hint, Supplier<String> get, Consumer<String> set, int max, Theme.Icon icon) { return new Widgets.TextBox("more." + id, hint, get, set, max, icon); }

    private static Widgets.Button button(String t, Theme.Icon i, boolean primary, Runnable run) { return new Widgets.Button(() -> t, i, primary, () -> true, run); }

    private static JsonArray arr(JsonObject o, String k) { return o != null && o.get(k) instanceof JsonArray a ? a : new JsonArray(); }

    static String sureOf = "";

    /** True on the second press; the first one makes the button say Sure? */
    private static boolean confirm(MenuScreen s, String what) {
        boolean yes = what.equals(sureOf);
        sureOf = yes ? "" : what;
        s.requestRebuild();
        return yes;
    }

    private static Widgets.Button careful(MenuScreen s, String key, String t, Theme.Icon i, Runnable run) {
        return new Widgets.Button(() -> key.equals(sureOf) ? "Sure? " + t : t, i, false, () -> true, () -> { if (confirm(s, key)) run.run(); });
    }

    /** null when it isn't a number typed right; tells you so. */
    private static Long time(MenuScreen s, String t) {
        long at = StaffCreate.time(t);
        if (at < 0) s.toast("I can't read that time. Type it like 2h, 3d or 2026-12-31 18:00.");
        return at < 0 ? null : at;
    }

    // ------------------------------------------------------------------ on top of every staff tab

    private static String pin = "";

    /** The PIN box, only while something waits for it, and why staff tools are off when they are. */
    static void top(MenuScreen s, Layout l) {
        Hub.PinAsk ask = Hub.pinAsk;
        if (ask != null) {
            l.card("Your PIN", null);
            none(l, "This needs your PIN" + (ask.why() == null || ask.why().startsWith("type") ? "" : ": " + ask.why()) + ". It counts for 10 minutes.");
            l.row(box("pin", "PIN", () -> pin, v -> pin = v.replaceAll("\\D", ""), 8, Theme.Icon.SHIELD).secret(),
                    new Widgets.Button(() -> "Continue", Theme.Icon.PLAY, true, () -> pin.length() >= 4, () -> { String p = pin; pin = ""; ask.with().accept(p); s.requestRebuild(); }),
                    button("Cancel", Theme.Icon.BACK, false, () -> { Hub.pinAsk = null; pin = ""; StaffTools.forgetBusy(); s.requestRebuild(); }));
            l.end();
        }
        String off = Hub.staffOff();
        if (off != null) {
            l.card("Staff tools are off", null);
            none(l, "Reason: " + off + ".");
            l.end();
        }
    }

    // ------------------------------------------------------------------ Reports > Tickets and tasks

    private static String openTicket = "", reply = "", task = "", taskTo = "";

    static void support(MenuScreen s, Layout l) {
        if (StaffTools.needSignIn(s, l)) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        if (Hub.can("reports")) {
            JsonObject r = get("tickets", null, 30_000);
            a.card("Tickets", null);
            if (!err(a, r)) {
                if (rows(r).isEmpty()) none(a, "No tickets.");
                for (JsonElement e : rows(r)) {
                    JsonObject o = e.getAsJsonObject();
                    String id = str(o, "id"), kind = str(o, "kind");
                    boolean open = bool(o, "open"), shown = id.equals(openTicket);
                    a.add(new Widgets.ActionRow((kind.equals("appeal") ? "Appeal: " : kind.equals("apply") ? "Applies for staff: " : "") + str(o, "by"),
                            str(o, "text") + " | " + ago(num(o, "at")) + (str(o, "to").isEmpty() ? "" : " | for " + str(o, "to")) + (open ? "" : " | closed by " + str(o, "closedBy")), shown ? "Close" : "Open", open,
                            () -> { openTicket = shown ? "" : id; reply = ""; s.requestRebuild(); }));
                    if (!shown) continue;
                    none(a, str(o, "text"));
                    for (JsonElement m : arr(o, "msgs")) { JsonObject x = m.getAsJsonObject(); none(a, str(x, "n") + (bool(x, "staff") ? " (staff)" : "") + ": " + str(x, "text")); }
                    if (!open) continue;
                    a.add(box("reply", "Answer " + str(o, "by"), () -> reply, v -> reply = v, 500, Theme.Icon.CHAT));
                    saved(s, a, v -> reply = v);
                    List<Widget> row = new ArrayList<>();
                    row.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !reply.isBlank(), () -> { act(s, "ticket", args("id", id, "text", reply.trim()), "Sent.", "tickets"); reply = ""; }));
                    if (kind.equals("help")) row.add(button("Close it", Theme.Icon.SHIELD, false, () -> act(s, "ticket", args("id", id, "close", true), "Closed.", "tickets")));
                    else {
                        row.add(button(kind.equals("appeal") ? "Unblock" : "Accept", Theme.Icon.SHIELD, false, () -> act(s, "ticket", args("id", id, "close", true, "yes", true), "Accepted; they're told.", "tickets", "blocks")));
                        row.add(button("Deny", Theme.Icon.TRASH, false, () -> act(s, "ticket", args("id", id, "close", true, "yes", false), "Denied; they're told.", "tickets")));
                    }
                    row.add(button(isMe(str(o, "to")) ? "Not mine" : "I'll take it", Theme.Icon.PEOPLE, false, () -> act(s, "ticket", args("id", id, "to", isMe(str(o, "to")) ? "" : me()), "Done.", "tickets")));
                    a.row(row.toArray(new Widget[0]));
                }
            }
            a.end();
        }
        if (Hub.can("chat")) {
            JsonObject t = get("col", args("c", "tasks"), 30_000);
            b.card("Staff to-do list", null);
            b.row(box("task", "What needs doing", () -> task, v -> task = v, 200, Theme.Icon.PAGE), box("taskTo", "Who (optional)", () -> taskTo, v -> taskTo = v.trim(), 16, Theme.Icon.PEOPLE));
            b.add(new Widgets.Button(() -> "Add", Theme.Icon.PAGE, true, () -> !task.isBlank(), () -> {
                act(s, "col_set", args("c", "tasks", "item", args("text", task.trim(), "to", taskTo)), "Added.", "col");
                task = taskTo = "";
            }));
            if (!err(b, t)) {
                for (int pass = 0; pass < 2; pass++) for (JsonElement e : rows(t)) {
                    JsonObject o = e.getAsJsonObject();
                    boolean done = bool(o, "done");
                    if (done != (pass == 1)) continue;
                    JsonObject next = o.deepCopy();
                    next.addProperty("done", !done);
                    b.add(new Widgets.ActionRow((done ? "\u2714 " : "") + str(o, "text"), (str(o, "to").isEmpty() ? "" : "For " + str(o, "to") + ", ") + "by " + str(o, "by"), done ? "Remove" : "Done", !done,
                            () -> act(s, "col_set", done ? args("c", "tasks", "id", str(o, "id"), "remove", true) : args("c", "tasks", "id", str(o, "id"), "item", next), done ? "Removed." : "Done!", "col")));
                }
                if (rows(t).isEmpty()) none(b, "Nothing to do.");
            }
            b.end();
        }
        l.join(a, b);
    }

    /** Your saved replies, one press to use. */
    static void saved(MenuScreen s, Layout l, Consumer<String> use) {
        if (!Hub.can("chat")) return;
        JsonArray r = rows(get("col", args("c", "replies"), 120_000));
        if (r.isEmpty()) return;
        String[] names = new String[Math.min(6, r.size())];
        for (int i = 0; i < names.length; i++) { String t = str(r.get(i).getAsJsonObject(), "text"); names[i] = t.length() > 24 ? t.substring(0, 23) + "\u2026" : t; }
        l.add(new Widgets.Chips(names, () -> -1, i -> { use.accept(str(r.get(i).getAsJsonObject(), "text")); s.requestRebuild(); }));
    }

    static String me() { return Minecraft.getInstance().getUser().getName(); }

    static boolean isMe(String n) { return me().equalsIgnoreCase(n); }

    // ------------------------------------------------------------------ Dashboard: health, the week, growth, staff

    static void growth(MenuScreen s, Layout l) {
        if (StaffTools.needSignIn(s, l)) return;
        if (!Hub.owner()) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        JsonObject g = get("growth", null, 120_000), w = get("weekly", null, 120_000), h = get("health", null, 60_000);
        a.card("Players per day", "last 30 days");
        if (!err(a, g)) {
            JsonArray d = arr(g, "days");
            String[] names = new String[d.size()];
            long[] uniq = new long[d.size()], fresh = new long[d.size()];
            for (int i = 0; i < d.size(); i++) { JsonObject o = d.get(i).getAsJsonObject(); names[i] = str(o, "d"); uniq[i] = num(o, "uniq"); fresh[i] = num(o, "fresh"); }
            a.add(new MoreWidgets.Bars(names, uniq));
            a.add(new Widgets.Heading("New players per day", null));
            a.add(new MoreWidgets.Bars(names, fresh));
        }
        a.end();
        a.card("Last 7 days", null);
        if (!err(a, w)) a.add(new Widgets.StatGrid("Weekly report", () -> new String[]{"Players (added up per day)", String.valueOf(num(w, "players")), "Busiest moment", num(w, "peak") + " online", "New", String.valueOf(num(w, "fresh")),
                "Reports", String.valueOf(num(w, "reports")), "Still open", String.valueOf(num(w, "openReports")), "Tickets", String.valueOf(num(w, "tickets")), "Different crashes", String.valueOf(num(w, "crashes"))}));
        a.end();
        b.card("Server", null);
        if (!err(b, h)) b.add(new Widgets.StatGrid("Health", () -> new String[]{"Running for", num(h, "up") / 3_600_000 + "h", "Requests today", num(h, "today") + " of " + num(h, "limit"), "Errors today", String.valueOf(num(h, "errors")),
                "Saved data", String.format(Locale.ENGLISH, "%.1f MB", num(h, "size") / 1048576.0), "Signed in", String.valueOf(num(h, "signed")), "Online", String.valueOf(num(h, "online"))}));
        b.end();
        b.card("What staff did", "this week");
        JsonObject st = w != null && w.get("staff") instanceof JsonObject o ? o : new JsonObject();
        if (st.isEmpty()) none(b, "Nothing yet this week.");
        for (var e : st.entrySet()) {
            long n = 0;
            List<String> parts = new ArrayList<>();
            for (var x : e.getValue().getAsJsonObject().entrySet()) { n += x.getValue().getAsLong(); parts.add(x.getKey().replace('_', ' ') + " " + x.getValue().getAsLong()); }
            long all = n;
            b.add(new Widgets.InfoRow(e.getKey(), String.join(", ", parts), () -> all + " actions"));
        }
        b.end();
        JsonObject use = g != null && g.get("use") instanceof JsonObject o ? o : null;
        b.card("What players use", use == null ? null : Theme.count(num(use, "n"), "player") + " counted");
        if (use == null || num(use, "n") == 0) none(b, "Nothing counted yet. Players on this beta are counted once a week, without names.");
        else {
            most(b, "Most used mods", use, "mods", num(use, "n"));
            most(b, "Settings changed most", use, "set", num(use, "n"));
        }
        b.end();
        l.join(a, b);
    }

    private static void most(Layout l, String title, JsonObject use, String k, long of) {
        if (!(use.get(k) instanceof JsonObject o)) return;
        l.add(new Widgets.Heading(title, null));
        o.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue().getAsLong(), x.getValue().getAsLong())).limit(10)
                .forEach(e -> l.add(new Widgets.InfoRow(Live.nameOf(e.getKey()), "", () -> e.getValue().getAsLong() * 100 / Math.max(1, of) + "%")));
    }

    // ------------------------------------------------------------------ Dashboard: planned popups

    private static String popupAt = "";
    private static int popupWho;

    /** Start time and who, for a popup. */
    static void popupMore(MenuScreen s, Layout l) {
        List<String> who = whos();
        String[] names = new String[who.size()];
        for (int i = 0; i < names.length; i++) names[i] = StaffCreate.whoName(who.get(i));
        l.add(new Widgets.Chips(names, () -> popupWho, i -> { popupWho = i; s.requestRebuild(); }));
        l.add(box("popupAt", "Send later (optional): 2h, 3d or 2026-12-31 18:00", () -> popupAt, v -> popupAt = v, 20, Theme.Icon.BULB));
    }

    private static List<String> whos() {
        List<String> who = new ArrayList<>(List.of("", "players", "staff", "testers", "mc:26.3", "mc:26.2", "mc:1.21.11"));
        who.addAll(StaffCreate.groups());
        return who;
    }

    /** Adds start time and who to a popup; false when the time can't be read. */
    static boolean popupArgs(MenuScreen s, JsonObject a) {
        Long at = time(s, popupAt);
        if (at == null) return false;
        if (at > 0) a.addProperty("from", at);
        List<String> who = whos();
        if (popupWho > 0 && popupWho < who.size()) a.addProperty("who", who.get(popupWho));
        popupAt = "";
        return true;
    }

    static void popups(MenuScreen s, Layout l) {
        JsonObject r = get("popups", null, 60_000);
        for (JsonElement e : rows(r)) {
            JsonObject o = e.getAsJsonObject();
            boolean later = num(o, "from") > System.currentTimeMillis();
            l.add(new Widgets.ActionRow(str(o, "text"), (later ? "Starts " + CommunityPage.when(num(o, "from")) : "Showing now") + ", " + StaffCreate.whoName(str(o, "who")), "Remove", false,
                    () -> act(s, "popup_del", args("id", str(o, "id")), "Removed.", "popups")));
        }
    }

    // ------------------------------------------------------------------ Players: timeline, notes, mute, gifts, many at once

    private static String note = "", muteWhy = "", giveTag = "", giveColor = "", giveDays = "", many = "", manyText = "", manyDays = "";
    private static int muteFor, giveItem, manyWhat, manyItem;
    private static final String[] MUTE = {"1 hour", "1 day", "7 days", "Forever"};
    private static final int[] MUTE_H = {1, 24, 168, 0};

    static void player(MenuScreen s, Layout l, String name) {
        JsonObject t = get("timeline", args("player", name), 30_000);
        JsonObject mute = t != null && t.get("mute") instanceof JsonObject m && (num(m, "until") == 0 || num(m, "until") > System.currentTimeMillis()) ? m : null;
        if (Hub.can("moderate")) {
            l.add(new Widgets.Heading("Notes and warnings", null));
            l.add(box("note", "What happened", () -> note, v -> note = v, 240, Theme.Icon.PAGE));
            l.row(new Widgets.Button(() -> "Add a note (staff only)", Theme.Icon.PAGE, false, () -> !note.isBlank(), () -> { act(s, "note_add", args("player", name, "text", note.trim()), "Saved.", "timeline"); note = ""; }),
                    new Widgets.Button(() -> "Warn them (they see it)", Theme.Icon.SHIELD, true, () -> !note.isBlank(), () -> { act(s, "warn", args("player", name, "text", note.trim()), "Warned " + name + ".", "timeline"); note = ""; }));
            l.add(new Widgets.Heading("Overglow chat", mute == null ? null : num(mute, "slow") > 0 ? "one message every " + num(mute, "slow") + "s" : "muted " + until(num(mute, "until"))));
            l.add(new Widgets.Chips(MUTE, () -> muteFor, i -> { muteFor = i; s.requestRebuild(); }));
            l.add(box("muteWhy", "Reason (they see it)", () -> muteWhy, v -> muteWhy = v, 120, Theme.Icon.PAGE));
            l.row(button("Mute", Theme.Icon.SHIELD, true, () -> act(s, "mute", args("player", name, "hours", MUTE_H[muteFor], "reason", muteWhy.trim()), name + " is muted.", "timeline")),
                    button("Slow down", Theme.Icon.BULB, false, () -> act(s, "mute", args("player", name, "hours", MUTE_H[muteFor], "slow", 30), name + " can send one message every 30 seconds.", "timeline")),
                    new Widgets.Button(() -> "Unmute", Theme.Icon.RESET, false, () -> mute != null, () -> act(s, "mute", args("player", name, "off", true), "Unmuted.", "timeline")));
        }
        if (Hub.owner()) {
            l.add(new Widgets.Heading("Give", null));
            List<String> items = StaffCreate.items();
            l.add(new Widgets.CycleRow("Cosmetic", "", () -> giveItem == 0 ? "None" : CommunityPage.pretty(items.get(Math.min(giveItem, items.size() - 1))), d -> giveItem = Math.floorMod(giveItem + d, items.size())));
            l.row(box("giveTag", "Or a tag, like CHAMPION", () -> giveTag, v -> { giveTag = v; s.requestRebuild(); }, 12, Theme.Icon.STAR),                     box("giveDays", "Days (empty: forever)", () -> giveDays, v -> giveDays = v.replaceAll("\\D", ""), 4, Theme.Icon.BULB));
            if (!giveTag.isBlank()) l.add(new vantage.ui.MoreWidgets.ColorPick("Tag colour", () -> giveColor, v -> giveColor = v, false));
            l.add(new Widgets.Button(() -> "Give", Theme.Icon.STAR, true, () -> giveItem > 0 || !giveTag.isBlank(), () -> {
                act(s, "cos_give", args("player", name, "days", giveDays.isEmpty() ? 0 : Integer.parseInt(giveDays), "tag", giveTag.isBlank() ? null : giveTag.trim(), "color", giveColor.isEmpty() ? null : giveColor,
                        "item", giveTag.isBlank() ? items.get(Math.min(giveItem, items.size() - 1)) : null), name + " got it.", "timeline");
                Live.soon();
            }));
        }
        l.add(new Widgets.Heading("What happened", null));
        if (err(l, t)) return;
        if (arr(t, "names").size() > 1) {
            List<String> past = new ArrayList<>();
            for (JsonElement e : arr(t, "names")) past.add(e.getAsString());
            none(l, "Names: " + String.join(", ", past));
        }
        int n = 0;
        for (JsonElement e : rows(t)) {
            if (++n > 25) break;
            JsonObject o = e.getAsJsonObject();
            if (o.has("id")) l.add(new Widgets.ActionRow(str(o, "text"), ago(num(o, "at")), "Remove", false, () -> act(s, "note_del", args("player", name, "id", str(o, "id")), "Removed.", "timeline")));
            else l.add(new Widgets.InfoRow(str(o, "text"), "", () -> ago(num(o, "at"))));
        }
        if (n == 0) none(l, "Nothing yet.");
    }

    private static final String[] MANY = {"Message", "Give a cosmetic", "Warn", "Staff note"};
    private static final String[] MANY_ACT = {"dm", "cos_give", "warn", "note_add"};

    static void bulk(MenuScreen s, Layout l) {
        if (StaffTools.needSignIn(s, l) || !Hub.owner()) return;
        l.card("Many players at once", null);
        l.add(box("many", "Names, with commas", () -> many, v -> many = v, 900, Theme.Icon.PEOPLE));
        l.add(new Widgets.Chips(MANY, () -> manyWhat, i -> { manyWhat = i; s.requestRebuild(); }));
        List<String> items = StaffCreate.items();
        if (manyWhat == 1) l.row(new Widgets.CycleRow("Cosmetic", "", () -> manyItem == 0 ? "None" : CommunityPage.pretty(items.get(Math.min(manyItem, items.size() - 1))), d -> manyItem = Math.floorMod(manyItem + d, items.size())),
                box("manyDays", "Days (empty: forever)", () -> manyDays, v -> manyDays = v.replaceAll("\\D", ""), 4, Theme.Icon.BULB));
        else l.add(box("manyText", "Text", () -> manyText, v -> manyText = v, 240, Theme.Icon.PAGE));
        l.add(new Widgets.Button(() -> "many".equals(sureOf) ? "Sure? All of them" : "Do it", Theme.Icon.PLAY, true, () -> !many.isBlank() && (manyWhat == 1 ? manyItem > 0 : !manyText.isBlank()), () -> {
            if (!confirm(s, "many")) return;
            JsonArray who = new JsonArray();
            for (String n : many.split("[,\\s]+")) if (!n.isBlank()) who.add(n.trim());
            JsonObject a = manyWhat == 1 ? args("item", items.get(Math.min(manyItem, items.size() - 1)), "days", manyDays.isEmpty() ? 0 : Integer.parseInt(manyDays)) : args("text", manyText.trim());
            Hub.staff("bulk", args("players", who, "act", MANY_ACT[manyWhat], "args", a), r -> {
                List<String> missed = new ArrayList<>();
                for (JsonElement e : arr(r, "missed")) missed.add(e.getAsString());
                s.toast(r.has("error") ? "Couldn't: " + str(r, "error") : "Done for " + num(r, "done") + (missed.isEmpty() ? "." : ". Not for " + String.join(", ", missed) + "."));
            });
        }));
        l.end();
    }

    // ------------------------------------------------------------------ Safety: pause, PIN, alerts, backups, Discord, phone

    private static String newPin = "", idle = "", inviteNeed = "", ownerText = "", backupName = "", phone = "", out = "";
    private static int inviteItem = -1;
    private static final String[][] ALERTS = {{"report", "Reports"}, {"ticket", "Tickets and appeals"}, {"crash", "Many crashes"}, {"block", "Blocks"}, {"signin", "New sign-ins"}, {"staff", "Staff problems"}, {"busy", "Server busy"}, {"stats", "Strange stats"}};
    private static final String[][] HOOKS = {{"announce", "Popups"}, {"news", "News"}, {"release", "Releases"}, {"reports", "Reports and tickets"}, {"weekly", "Weekly report"}};

    static void ownerChat(MenuScreen s, Layout b) {
        JsonObject ch = get("owner_chat", null, 20_000);
        b.card("Owner chat", null);
        if (!err(b, ch)) for (JsonElement e : arr(ch, "lines")) { JsonObject o = e.getAsJsonObject(); b.add(new MoreWidgets.Said(o)); }
        b.row(box("ownerText", "Only owners see this", () -> ownerText, v -> ownerText = v, 256, Theme.Icon.CHAT),
                new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !ownerText.isBlank(), () -> { act(s, "owner_say", args("text", ownerText.trim()), "Sent.", "owner_chat"); ownerText = ""; }));
        b.end();
    }

    static void safety(MenuScreen s, Layout l) {
        if (StaffTools.needSignIn(s, l) || !Hub.owner()) return;
        Layout[] c = l.tight().columns();
        Layout a = c[0], b = c[1];
        JsonObject r = get("safety", null, 30_000);
        a.card("Staff tools", null);
        if (err(a, r)) { a.end(); l.join(a, b); return; }
        boolean freeze = bool(r, "freeze");
        a.add(freeze ? button("Turn staff tools back on", Theme.Icon.PLAY, true, () -> act(s, "safety_set", args("freeze", false), "Staff tools are back on.", "safety"))
                : careful(s, "freeze", "Pause every staff member", Theme.Icon.POWER, () -> act(s, "safety_set", args("freeze", true), "Paused. Only owners can use staff tools.", "safety")));
        a.row(box("out", "Staff member", () -> out, v -> out = v.trim(), 16, Theme.Icon.PEOPLE),
                new Widgets.Button(() -> "Sign them out", Theme.Icon.BACK, false, () -> !out.isEmpty(), () -> act(s, "staff_out", args("player", out), out + " is signed out.", "safety")));
        if (r.get("out") instanceof JsonObject o) for (var e : o.entrySet()) {
            JsonObject x = e.getValue().getAsJsonObject();
            a.add(new Widgets.ActionRow(str(x, "n"), str(x, "why") + ", " + ago(num(x, "at")), "Let back in", true, () -> act(s, "staff_out", args("player", e.getKey(), "back", true), "Let back in.", "safety")));
        }
        a.row(box("idle", num(r, "idle") > 0 ? "Off after " + Theme.count(num(r, "idle"), "day") + " away" : "Never off when away", () -> idle, v -> idle = v.replaceAll("\\D", ""), 3, Theme.Icon.BULB),
                new Widgets.Button(() -> "Set days (0: never)", Theme.Icon.PAGE, false, () -> !idle.isEmpty(), () -> { act(s, "safety_set", args("idle", Integer.parseInt(idle)), "Set.", "safety"); idle = ""; }));
        a.add(new Widgets.Heading("Staff who signed in", null));
        for (JsonElement e : arr(r, "staff")) {
            JsonObject o = e.getAsJsonObject();
            a.add(new Widgets.InfoRow(str(o, "n"), str(o, "role") + ", " + num(o, "pcs") + (num(o, "pcs") == 1 ? " PC" : " PCs"), () -> ago(num(o, "at"))));
        }
        if (arr(r, "staff").isEmpty()) none(a, "Nobody yet.");
        a.end();

        a.card("Your PIN", bool(r, "pin") ? "on" : "off");
        none(a, "Asked before big steps like backups, roles and going back a version. 4 to 8 numbers.");
        a.row(box("newPin", bool(r, "pin") ? "New PIN" : "Choose a PIN", () -> newPin, v -> newPin = v.replaceAll("\\D", ""), 8, Theme.Icon.SHIELD).secret(),
                new Widgets.Button(() -> "Save PIN", Theme.Icon.SHIELD, true, () -> newPin.length() >= 4, () -> { act(s, "pin_set", args("next", newPin), "Your PIN is set.", "safety"); newPin = ""; }),
                new Widgets.Button(() -> "Turn off", Theme.Icon.TRASH, false, () -> bool(r, "pin"), () -> act(s, "pin_set", args("next", ""), "PIN off.", "safety")));
        a.end();

        a.card("Try it as a player", null);
        none(a, "Hides your owner tools and shows Overglow like a player sees it. A button to come back is at the top of Settings > General.");
        a.add(button("Start", Theme.Icon.EYE, false, () -> { Hub.asPlayer = true; s.toast("You see Overglow as a player now. Go back in Settings > General."); s.open(Pages.SETTINGS); s.requestRebuild(); }));
        a.end();

        a.card("Players", null);
        a.add(new Widgets.SwitchRow("Staff applications", "Players can apply on Community > Help", () -> bool(r, "apply"), () -> act(s, "safety_set", args("apply", !bool(r, "apply")), "Done.", "safety")));
        List<String> items = StaffCreate.items();
        JsonObject inv = r.get("invite") instanceof JsonObject o ? o : null;
        if (inviteItem < 0) inviteItem = Math.max(0, items.indexOf(str(inv, "item")));
        a.add(new Widgets.CycleRow("Prize for inviting players", "", () -> inviteItem == 0 ? "None" : CommunityPage.pretty(items.get(Math.min(inviteItem, items.size() - 1))), d -> inviteItem = Math.floorMod(inviteItem + d, items.size())));
        a.row(box("inviteNeed", "Invites needed" + (inv == null ? "" : " (now " + num(inv, "need") + ")"), () -> inviteNeed, v -> inviteNeed = v.replaceAll("\\D", ""), 3, Theme.Icon.PEOPLE),
                button("Save", Theme.Icon.PAGE, false, () -> act(s, "safety_set", args("invite", args("item", inviteItem == 0 ? "" : items.get(Math.min(inviteItem, items.size() - 1)), "need", inviteNeed.isEmpty() ? Math.max(1, num(inv, "need")) : Integer.parseInt(inviteNeed))), "Saved.", "safety")));
        a.end();

        b.card("Alerts", null);
        JsonArray al = arr(r, "alerts");
        if (al.isEmpty()) none(b, "Nothing happened.");
        for (int i = 0; i < Math.min(12, al.size()); i++) { JsonObject o = al.get(i).getAsJsonObject(); b.add(new Widgets.InfoRow(str(o, "text"), "", () -> ago(num(o, "at")))); }
        if (!al.isEmpty()) b.add(button("Clear", Theme.Icon.TRASH, false, () -> act(s, "alerts_clear", null, "Cleared.", "safety")));
        b.add(new Widgets.Heading("Tell me in the game about", null));
        List<String> off = new ArrayList<>();
        for (JsonElement e : arr(r, "alertOff")) off.add(e.getAsString());
        b.grid(2, switches(ALERTS, k -> !off.contains(k), k -> { if (!off.remove(k)) off.add(k); act(s, "safety_set", args("alertOff", list(off)), "Done.", "safety"); }));
        b.end();

        JsonObject bk = get("backups", null, 60_000);
        b.card("Backups", "one is made every day");
        b.row(box("backup", "Name", () -> backupName, v -> backupName = v, 40, Theme.Icon.PAGE), button("Back up now", Theme.Icon.PAGE, true, () -> { act(s, "backup_make", args("name", backupName.trim()), "Backed up.", "backups"); backupName = ""; }));
        if (!err(b, bk)) for (JsonElement e : rows(bk)) {
            JsonObject o = e.getAsJsonObject();
            String key = "bk:" + str(o, "id");
            b.add(new Widgets.ActionRow(str(o, "name"), ago(num(o, "at")), key.equals(sureOf) ? "Sure?" : "Go back", false, () -> { if (confirm(s, key)) act(s, "backup_use", args("id", str(o, "id")), "Everything is back to " + str(o, "name") + ".", "backups", "col", "safety"); }));
        }
        b.end();

        JsonObject hk = get("hook", null, 60_000);
        b.card("Discord posts", hk != null && bool(hk, "set") ? "connected" : null);
        if (!err(b, hk)) {
            if (!bool(hk, "set")) {
                none(b, "In Discord: channel settings > Integrations > Webhooks > New > Copy URL. Then press Connect.");
                b.add(button("Connect the copied address", Theme.Icon.GLOBE, true, () -> {
                    String u = Minecraft.getInstance().keyboardHandler.getClipboard().trim();
                    act(s, "hook", args("url", u, "test", true), "Connected. A test message is in the channel.", "hook");
                }));
            } else {
                List<String> on = new ArrayList<>();
                for (JsonElement e : arr(hk, "on")) on.add(e.getAsString());
                b.grid(2, switches(HOOKS, on::contains, k -> { if (!on.remove(k)) on.add(k); act(s, "hook", args("on", list(on)), "Done.", "hook"); }));
                b.add(careful(s, "hook", "Disconnect", Theme.Icon.TRASH, () -> act(s, "hook", args("url", ""), "Disconnected.", "hook")));
            }
        }
        b.end();

        b.card("Phone page", null);
        none(b, phone.isEmpty() ? "Look after Overglow from your phone: get a code, then type it on the page. A code works once, for 10 minutes." : "Your code: " + phone);
        b.row(button("Get a code", Theme.Icon.KEYS, true, () -> Hub.staff("web_code", null, x -> { if (x.has("error")) s.toast("Couldn't: " + str(x, "error")); else phone = str(x, "code"); s.requestRebuild(); })),
                button("Copy the address", Theme.Icon.PAGE, false, () -> { Minecraft.getInstance().keyboardHandler.setClipboard(Hub.address() + "/owner"); s.toast("Copied. Open it on your phone."); }),
                button("Sign out phones", Theme.Icon.BACK, false, () -> act(s, "web_out", null, "Every phone is signed out.")));
        b.end();
        l.join(a, b);
    }

    private static JsonArray list(List<String> l) { JsonArray a = new JsonArray(); l.forEach(a::add); return a; }

    private static List<Widget> switches(String[][] all, java.util.function.Predicate<String> on, Consumer<String> flip) {
        List<Widget> out = new ArrayList<>();
        for (String[] x : all) out.add(new Widgets.SwitchRow(x[1], "", () -> on.test(x[0]), () -> flip.accept(x[0])));
        return out;
    }

    // ------------------------------------------------------------------ Board: review, corrections, points, queue, tournaments

    private static String fixName = "", fixW = "", fixL = "", fixP = "", clanTag = "";
    private static final String[] PT = {"win", "loss", "streak", "every"};
    private static final String[] PT_NAME = {"Points for a win", "Points lost for a loss", "Extra points for a streak", "Wins in a row for that"};
    private static final String[] pts = new String[4];

    static void board(MenuScreen s, Layout l) {
        if (Hub.can("board")) {
            JsonObject r = get("review", null, 60_000);
            l.card("Stats to check", null);
            if (!err(l, r)) {
                if (rows(r).isEmpty()) none(l, "Nothing strange. Players with stats that look impossible wait here and aren't on the leaderboard.");
                for (JsonElement e : rows(r)) {
                    JsonObject o = e.getAsJsonObject();
                    l.add(new Widgets.InfoRow(str(o, "n"), Theme.count(num(o, "w"), "win") + ", " + num(o, "l") + (num(o, "l") == 1 ? " loss" : " losses"), () -> num(o, "pts") + " pts"));
                    l.row(button("They're real", Theme.Icon.SHIELD, true, () -> act(s, "review", args("u", str(o, "u"), "yes", true), "Back on the leaderboard.", "review")),
                            button("Remove them", Theme.Icon.TRASH, false, () -> act(s, "review", args("u", str(o, "u"), "yes", false), "Removed.", "review")));
                }
            }
            l.end();
            l.card("Fix a player's stats", null);
            l.add(box("fixName", "Player", () -> fixName, v -> fixName = v.trim(), 16, Theme.Icon.PEOPLE));
            l.row(box("fixW", "Wins, like +3 or -1", () -> fixW, v -> fixW = signed(v), 6, Theme.Icon.SWORD), box("fixL", "Losses", () -> fixL, v -> fixL = signed(v), 6, Theme.Icon.SWORD), box("fixP", "Points", () -> fixP, v -> fixP = signed(v), 7, Theme.Icon.STAR));
            l.add(new Widgets.Button(() -> "Change", Theme.Icon.PAGE, true, () -> !fixName.isEmpty() && !(fixW + fixL + fixP).isEmpty(), () -> {
                act(s, "stat_fix", args("player", fixName, "w", whole(fixW), "l", whole(fixL), "pts", whole(fixP)), "Changed. It can be undone in the audit log.");
                fixW = fixL = fixP = "";
            }));
            l.end();
            JsonObject p = Live.top().get("points") instanceof JsonObject o ? o : null;
            l.card("Points rules", null);
            List<Widget> cells = new ArrayList<>();
            for (int i = 0; i < 4; i++) { int k = i; cells.add(box("pt" + i, PT_NAME[i] + " (now " + num(p, PT[i]) + ")", () -> pts[k] == null ? "" : pts[k], v -> pts[k] = v.replaceAll("\\D", ""), 3, Theme.Icon.STAR)); }
            l.grid(2, cells);
            l.add(button("Save the rules", Theme.Icon.PAGE, true, () -> {
                JsonObject a = new JsonObject();
                for (int i = 0; i < 4; i++) a.addProperty(PT[i], pts[i] == null || pts[i].isEmpty() ? num(p, PT[i]) : Long.parseLong(pts[i]));
                act(s, "points_set", a, "New fights count like this.");
                Live.soon();
            }));
            l.end();
        }
        if (Hub.can("tiers")) {
            JsonObject q = get("queue", null, 20_000);
            l.card("Tier test queue", q == null ? null : rows(q).size() + " waiting");
            if (!err(l, q)) {
                l.add(new Widgets.Button(() -> "Call the next player", Theme.Icon.PLAY, true, () -> !rows(q).isEmpty(), () -> act(s, "queue", args("next", true), "They're told it's their turn.", "queue")));
                for (JsonElement e : rows(q)) { JsonObject o = e.getAsJsonObject(); l.add(new Widgets.ActionRow(str(o, "n"), str(o, "kit") + " " + ago(num(o, "at")), "Remove", false, () -> act(s, "queue", args("remove", str(o, "u")), "Removed.", "queue"))); }
            }
            l.end();
        }
        if (Hub.can("events")) for (JsonObject t : Live.all("tours")) {
            JsonObject st = t.get("state") instanceof JsonObject o ? o : new JsonObject();
            String id = str(t, "id");
            l.card(str(t, "name"), arr(st, "players").size() + " signed up");
            if (arr(st, "rounds").isEmpty()) l.add(button("Start the tournament", Theme.Icon.PLAY, true, () -> tour(s, args("id", id, "start", true), "Started. Everyone knows who they play.")));
            else {
                CommunityPage.bracket(s, l, st, (m, w) -> tour(s, args("id", id, "win", w, "m", m), "Saved."), id);
                l.add(careful(s, "tour:" + id, "Start over", Theme.Icon.RESET, () -> tour(s, args("id", id, "reset", true), "Back to sign-ups.")));
            }
            l.end();
        }
        if (Hub.can("moderate")) {
            l.card("Clans", null);
            l.row(box("clanTag", "Clan tag", () -> clanTag, v -> clanTag = v.trim().toUpperCase(Locale.ROOT), 5, Theme.Icon.SHIELD),
                    new Widgets.Button(() -> "clan".equals(sureOf) ? "Sure?" : "Remove the clan", Theme.Icon.TRASH, false, () -> clanTag.length() >= 2, () -> { if (confirm(s, "clan")) act(s, "clan_del", args("tag", clanTag), "Removed."); }));
            l.end();
        }
    }

    private static void tour(MenuScreen s, JsonObject a, String ok) {
        Hub.staff("tour", a, r -> { s.toast(r.has("error") ? "Couldn't: " + str(r, "error") : ok); Live.soon(); s.requestRebuild(); });
    }

    private static String signed(String v) { return v.replaceAll("(?!^-)[^0-9]", "").replaceAll("^\\+", ""); }

    private static int whole(String v) { try { return Integer.parseInt(v); } catch (NumberFormatException e) { return 0; } }

    // ------------------------------------------------------------------ Updates: betas, go back, slow rollout, planned

    private static String backTo = "", backBad = "", pctV = "", pctN = "", holdV = "", holdAt = "";

    static void updates(MenuScreen s, Layout a, Layout b) {
        if (!Hub.owner()) return;
        JsonObject r = get("beta_info", null, 30_000);
        a.card("Betas", null);
        if (!err(a, r)) {
            String v = str(r, "v");
            a.add(new Widgets.InfoRow("Testers get", str(r, "prev").isEmpty() ? "" : "Before it: " + str(r, "prev"), () -> v.isEmpty() ? "no beta" : v));
            JsonArray pulled = arr(r, "pulled");
            if (!pulled.isEmpty()) { List<String> p = new ArrayList<>(); for (JsonElement e : pulled) p.add(e.getAsString()); none(a, "Pulled back: " + String.join(", ", p)); }
            if (!v.isEmpty()) a.add(careful(s, "pull", "Pull " + v + " back", Theme.Icon.RESET, () -> act(s, "beta_pull", args("v", v), "Pulled. Testers go back to the version before it.", "beta_info")));
            a.add(new Widgets.Heading("Which version testers have", null));
            if (arr(r, "testers").isEmpty()) none(a, "Nobody on a beta yet.");
            for (JsonElement e : arr(r, "testers")) { JsonObject o = e.getAsJsonObject(); a.add(new Widgets.InfoRow(str(o, "n"), str(o, "mc") + " " + ago(num(o, "at")), () -> str(o, "v"), () -> str(o, "v").startsWith(v) && !v.isEmpty() ? Theme.GOOD : Theme.LABEL)); }
        }
        a.end();
        JsonObject u = r != null && r.get("upd") instanceof JsonObject o ? o : new JsonObject();
        JsonObject back = u.get("back") instanceof JsonObject o ? o : null, pct = u.get("pct") instanceof JsonObject o ? o : null, hold = u.get("hold") instanceof JsonObject o ? o : null;
        b.card("Go back a version", null);
        if (back != null) b.add(new Widgets.ActionRow("Players on " + str(back, "bad") + " go back to " + str(back, "to"), "", "Stop", false, () -> set(s, args("back", null), "back")));
        else {
            b.row(box("backBad", "Broken version", () -> backBad, v -> backBad = v.trim(), 12, Theme.Icon.TRASH), box("backTo", "Go back to", () -> backTo, v -> backTo = v.trim(), 12, Theme.Icon.RESET));
            b.add(new Widgets.Button(() -> "back".equals(sureOf) ? "Sure? Everyone goes back" : "Go back", Theme.Icon.RESET, true, () -> !backTo.isEmpty() && !backBad.isEmpty(), () -> {
                if (confirm(s, "back")) set(s, args("back", args("to", backTo, "bad", backBad)), null);
            }));
        }
        b.end();
        b.card("Slow rollout", null);
        if (pct != null) {
            b.add(new Widgets.InfoRow("Overglow " + str(pct, "v"), "", () -> num(pct, "n") + "% of players"));
            b.row(button("25%", Theme.Icon.SORT, false, () -> set(s, args("pct", args("v", str(pct, "v"), "n", 25)), null)), button("50%", Theme.Icon.SORT, false, () -> set(s, args("pct", args("v", str(pct, "v"), "n", 50)), null)),
                    button("Everyone", Theme.Icon.PEOPLE, true, () -> set(s, args("pct", null), "pct")));
        } else {
            none(b, "Set this before a release: only part of the players get it at first.");
            b.row(box("pctV", "Version, like 1.3.15", () -> pctV, v -> pctV = v.trim(), 12, Theme.Icon.PAGE), box("pctN", "Percent of players", () -> pctN, v -> pctN = v.replaceAll("\\D", ""), 3, Theme.Icon.SORT));
            b.add(new Widgets.Button(() -> "Set", Theme.Icon.PAGE, true, () -> !pctV.isEmpty() && !pctN.isEmpty(), () -> set(s, args("pct", args("v", pctV, "n", Integer.parseInt(pctN))), null)));
        }
        b.end();
        b.card("Planned release", null);
        if (hold != null) b.add(new Widgets.ActionRow("Overglow " + str(hold, "v"), "Players get it " + CommunityPage.when(num(hold, "at")), "Give it now", true, () -> set(s, args("hold", null), "hold")));
        else {
            none(b, "Release it any time; players only get it from the time you set here.");
            b.row(box("holdV", "Version, like 1.3.15", () -> holdV, v -> holdV = v.trim(), 12, Theme.Icon.PAGE), box("holdAt", "2h, 3d or 2026-12-31 18:00", () -> holdAt, v -> holdAt = v, 20, Theme.Icon.BULB));
            b.add(new Widgets.Button(() -> "Set", Theme.Icon.PAGE, true, () -> !holdV.isEmpty() && !holdAt.isEmpty(), () -> { Long at = time(s, holdAt); if (at != null) set(s, args("hold", args("v", holdV, "at", at)), null); }));
        }
        b.end();
    }

    /** clear: this one is sent as null, which turns it off. */
    private static void set(MenuScreen s, JsonObject a, String clear) {
        if (clear != null) a.add(clear, com.google.gson.JsonNull.INSTANCE);
        act(s, "upd_set", a, "Done.", "beta_info");
        Live.soon();
    }
}
