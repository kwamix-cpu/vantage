package vantage.ui.pages;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;
import vantage.config.BoolOption;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.hud.Hud;
import vantage.remote.Community;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.remote.Locks;
import vantage.remote.ModMode;
import vantage.hud.HudEditorScreen;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The command bar: type to open a page, flip a setting or act on a player ("duel Alex", and for staff
 * "block Alex 7d spam"). As quick actions, a short list picked with the number keys (1.3.15-beta.4).
 */
public final class CommandBar extends VScreen {
    private record Row(String name, String hint, Runnable run) {}

    private static final int W = 300, ROW = 16, MAX = 9;

    private final boolean quick;
    private final String target;
    private String typed = "";
    private List<Row> rows;
    private int at;
    /** Where the mouse was: only moving it picks a row, so a mouse resting on the list doesn't undo the arrow keys. */
    private int mouseX = -1, mouseY = -1;
    /** The key that opened this also arrives as a letter: skip what's typed in the first moments. */
    private final long opened = System.currentTimeMillis();

    public CommandBar(boolean quick) {
        super(Component.literal(quick ? "Quick actions" : "Command bar"));
        this.quick = quick;
        Minecraft mc = Minecraft.getInstance();
        target = mc.hitResult instanceof EntityHitResult h && h.getEntity() instanceof Player p ? p.getName().getString() : null;
        rows = find();
    }

    @Override public boolean isPauseScreen() { return false; }

    private int left() { return (width - W) / 2; }

    private int top() { return Math.max(20, height / 5); }

    @Override protected void drawBackground(Gfx g, int mx, int my, float delta) {}

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        int x = left(), y = top();
        Theme.card(g, x - 6, y - 6, W + 12, 22 + 10 + Math.max(1, rows.size()) * ROW, 0xF00B1019, true);
        Theme.icon(g, quick ? Theme.Icon.BOLT : Theme.Icon.SEARCH, x + 2, y + 5, Theme.accent());
        String t = quick ? target == null ? "Quick actions: press a number" : "Quick actions for " + target : typed.isEmpty() ? hint() : typed;
        Theme.text(g, font, Theme.fit(font, t, W - 24), x + 16, y + 5, quick || typed.isEmpty() ? Theme.DIM : Theme.TEXT);
        if (!quick && System.currentTimeMillis() / 500 % 2 == 0) g.fill(x + 16 + (typed.isEmpty() ? 0 : Theme.width(font, Theme.fit(font, typed, W - 24))), y + 3, x + 17 + (typed.isEmpty() ? 0 : Theme.width(font, Theme.fit(font, typed, W - 24))), y + 14, Theme.accent());
        y += 22;
        boolean moved = mouseX >= 0 && (mx != mouseX || my != mouseY);
        mouseX = mx;
        mouseY = my;
        if (rows.isEmpty()) Theme.text(g, font, "Nothing found.", x + 6, y + 4, Theme.DIM);
        for (int i = 0; i < rows.size(); i++, y += ROW) {
            Row r = rows.get(i);
            if (moved && Theme.inside(mx, my, x, y, W, ROW)) at = i;
            if (i == at) Theme.box(g, x, y, W, ROW - 1, Theme.mix(Theme.accent(), 0xFF0F1620, 0.6f));
            Theme.text(g, font, Theme.fit(font, (quick ? (i + 1) + "  " : "") + r.name, W - 110), x + 6, y + 4, Theme.TEXT);
            Theme.right(g, font, Theme.fit(font, r.hint, 100), x + W - 6, y + 4, Theme.DIM);
        }
    }

    private static String hint() { return Hub.isStaff() ? "Type a page, a setting, or: block Alex 7d reason" : "Type a page, a setting, or: duel Alex"; }

    @Override protected boolean onClick(double x, double y, int button, boolean doubled) {
        int i = (int) Math.floor((y - top() - 22) / ROW);
        if (button != 0 || x < left() || x >= left() + W || i < 0 || i >= rows.size()) { Mc.setScreen(null); return true; }
        run(i);
        return true;
    }

    @Override protected boolean onKey(int key) {
        if (key == 256) { Mc.setScreen(null); return true; }
        if (key == 265 || key == 264) { if (!rows.isEmpty()) at = Math.floorMod(at + (key == 264 ? 1 : -1), rows.size()); return true; }
        if (key == 257 || key == 335) { run(at); return true; }
        if (quick) {
            int n = key >= 49 && key <= 57 ? key - 49 : key >= 321 && key <= 329 ? key - 321 : -1;
            if (n >= 0 && n < rows.size()) run(n);
            return true;
        }
        if (key == 259) {
            if (!typed.isEmpty()) typed = typed.substring(0, typed.offsetByCodePoints(typed.length(), -1));
            changed();
        }
        return true;
    }

    @Override protected boolean typesText() { return !quick; }

    @Override protected boolean onChar(int c) {
        if (quick || System.currentTimeMillis() - opened < 60 || c < 32 || c == 0xA7 || typed.length() > 200) return true;
        typed += new String(Character.toChars(c));
        changed();
        return true;
    }

    private void changed() { rows = find(); at = 0; }

    private void run(int i) {
        if (i < 0 || i >= rows.size()) return;
        Widget.clickSound();
        Mc.setScreen(null);
        rows.get(i).run.run();
    }

    // ------------------------------------------------------------------ what can be done

    private List<Row> find() {
        List<Row> out = quick ? quick() : bar(typed.trim());
        return out.size() > MAX ? List.copyOf(out.subList(0, MAX)) : List.copyOf(out);
    }

    private static Runnable page(Page p) { return () -> Mc.setScreen(new MenuScreen(p)); }

    private static Runnable tab(Page p, int i) { return () -> { p.selectTab(i); Mc.setScreen(new MenuScreen(p)); }; }

    private static Runnable flip(BoolOption o) {
        return () -> {
            o.toggle();
            Settings.save();
            say(Live.nameOf(o.id) + (o.on() ? " is on." : " is off."));
        };
    }

    private static void say(String t) { Live.say("\u00a7f" + t); }

    private static void did(JsonObject r, String ok) { say(r.has("error") ? "Couldn't: " + r.get("error").getAsString() + "." : ok); }

    private static Runnable staff(String action, JsonObject a, String ok) {
        return () -> Hub.staff(action, a, r -> did(r, r.has("pending") ? "Sent to the owner to approve." : ok));
    }

    private static Runnable player(String action, String name, String ok) { return () -> Live.act(action, Hub.args("player", name), r -> { did(r, ok); if (action.equals("party_invite") && !r.has("error")) Community.joined(); }); }

    static Runnable look(String name) {
        return () -> { StaffTools.selected = name; StaffTools.stale("lookup"); StaffPage.show(StaffPage.PLAYERS, "Find a player"); Mc.setScreen(new MenuScreen(Pages.STAFF)); };
    }

    private List<Row> quick() {
        List<Row> out = new ArrayList<>();
        boolean staff = Hub.isStaff();
        if (target != null) {
            if (staff && Hub.can("players")) out.add(new Row("Look up " + target, "Staff", look(target)));
            if (staff && Hub.can("spectate")) out.add(new Row("Ask to view " + target + " live", "Staff", staff("spectate", Hub.args("player", target), "Asked " + target + ".")));
            out.add(new Row("Duel " + target, "", player("duel", target, "Challenged " + target + ".")));
            out.add(new Row("Invite " + target + " to your party", "", player("party_invite", target, "Invited " + target + ".")));
            out.add(new Row("Add " + target + " as a friend", "", player("friend_add", target, "Sent.")));
        }
        if (staff) {
            out.add(new Row(Prefs.Updates.MOD_MODE.on() ? "Mod Mode off" : "Mod Mode on", "Staff", () -> ModMode.set(!Prefs.Updates.MOD_MODE.on())));
            if (Hub.can("vanish")) out.add(new Row(Prefs.Updates.VANISH.on() ? "Reappear" : "Vanish", "Staff", () -> { flip(Prefs.Updates.VANISH).run(); vantage.badge.Presence.soon(); }));
            if (Hub.can("reports")) out.add(new Row("Open reports", "Staff", () -> { StaffPage.show(StaffPage.REPORTS_AREA, "Reports"); Mc.setScreen(new MenuScreen(Pages.STAFF)); }));
        }
        out.add(new Row(Hud.hidden ? "Show the Overglow HUD" : "Hide the Overglow HUD", "", () -> Hud.hidden = !Hud.hidden));
        out.add(new Row("Edit HUD layout", "", () -> Mc.setScreen(new HudEditorScreen(null))));
        out.add(new Row("Community", "", page(Pages.COMMUNITY)));
        out.add(new Row("Settings", "", page(Pages.SETTINGS)));
        return out;
    }

    private static List<Row> bar(String t) {
        List<Row> out = new ArrayList<>();
        String low = t.toLowerCase(Locale.ROOT);
        String[] w = t.split("\\s+", 3);
        String verb = w[0].toLowerCase(Locale.ROOT), who = w.length > 1 && w[1].matches("\\w{1,16}") ? w[1] : null, rest = w.length > 2 ? w[2].trim() : "";
        if (who != null) act(out, verb, who, rest);
        if (verb.equals("announce") && w.length > 1 && Hub.can("announce")) {
            String text = t.substring(w[0].length()).trim();
            out.add(new Row("Popup to everyone: " + text, "Staff", staff("announce", Hub.args("text", text, "style", "chat", "hours", 1), "Sent.")));
        }
        for (Page p : Pages.findable()) {
            List<String> tabs = p.tabs();
            if (fits(low, p.title())) out.add(new Row(p.title(), "Page", page(p)));
            if (tabs != null && !low.isEmpty()) for (int i = 0; i < tabs.size(); i++) if (fits(low, p.title() + " " + tabs.get(i)) && !fits(low, p.title())) out.add(new Row(p.title() + ": " + tabs.get(i), "Page", tab(p, i)));
        }
        if (low.length() < 2) return out;
        for (var e : Pages.cardPages()) if (fits(low, e.getKey())) out.add(new Row(e.getKey(), "Mod settings", () -> Mc.setScreen(new MenuScreen(e.getValue().get()))));
        for (Option<?> o : Settings.all()) {
            if (!(o instanceof BoolOption b) || o.id.startsWith("staff.") || o.label.isEmpty() || Locks.gone(b)) continue;
            String n = Live.nameOf(o.id);
            if (fits(low, n)) out.add(new Row((b.on() ? "Turn off: " : "Turn on: ") + n, "Setting", flip(b)));
        }
        return out;
    }

    private static boolean fits(String low, String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String x : low.split("\\s+")) if (!n.contains(x)) return false;
        return true;
    }

    /** A verb, a player, and the rest ("block Alex 7d spam"). */
    private static void act(List<Row> out, String verb, String who, String rest) {
        switch (verb) {
            case "duel" -> out.add(new Row("Challenge " + who + " to a duel", "", player("duel", who, "Challenged " + who + ".")));
            case "party", "invite" -> out.add(new Row("Invite " + who + " to your party", "", player("party_invite", who, "Invited " + who + ".")));
            case "friend", "add" -> out.add(new Row("Add " + who + " as a friend", "", player("friend_add", who, "Sent.")));
            default -> {}
        }
        if (!Hub.isStaff()) return;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,4})([hdw])\\b\\s*(.*)$").matcher(rest);
        int hours = 0;
        String why = rest;
        if (m.matches()) { hours = Integer.parseInt(m.group(1)) * (m.group(2).equals("h") ? 1 : m.group(2).equals("d") ? 24 : 168); why = m.group(3); }
        String time = hours == 0 ? "forever" : "for " + m.group(1) + m.group(2);
        Consumer<Row> add = out::add;
        if (Hub.can("moderate")) switch (verb) {
            case "block" -> add.accept(new Row("Block " + who + " " + time + (why.isEmpty() ? "" : ": " + why), "Staff", staff("block", Hub.args("player", who, "scope", "online", "hours", hours, "reason", why), who + " is blocked " + time + ".")));
            case "unblock" -> add.accept(new Row("Unblock " + who, "Staff", staff("unblock", Hub.args("player", who), who + " is unblocked.")));
            case "mute" -> add.accept(new Row("Mute " + who + " " + time + (why.isEmpty() ? "" : ": " + why), "Staff", staff("mute", Hub.args("player", who, "hours", hours, "reason", why), who + " is muted.")));
            case "unmute" -> add.accept(new Row("Unmute " + who, "Staff", staff("mute", Hub.args("player", who, "off", true), who + " can talk again.")));
            case "warn" -> { if (!rest.isEmpty()) add.accept(new Row("Warn " + who + ": " + rest, "Staff", staff("warn", Hub.args("player", who, "text", rest), "Warned " + who + "."))); }
            case "note" -> { if (!rest.isEmpty()) add.accept(new Row("Note about " + who + ": " + rest, "Staff", staff("note_add", Hub.args("player", who, "text", rest), "Saved."))); }
            default -> {}
        }
        if (Hub.can("dm") && verb.equals("msg") && !rest.isEmpty()) out.add(new Row("Message " + who + ": " + rest, "Staff", staff("dm", Hub.args("player", who, "text", rest), "Sent to " + who + ".")));
        if (Hub.can("players") && (verb.equals("look") || verb.equals("find"))) out.add(new Row("Look up " + who, "Staff", look(who)));
    }
}
