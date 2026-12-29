package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import vantage.remote.Hub;
import vantage.ui.Cards;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Vantage leaderboard: points for wins this season (3 a win, more during events), from every signed-in Vantage
 * player. Kept on the check-in server; the owner runs seasons and events from the Staff page.
 */
public final class LeaderboardPage extends Page {
    private static String event;

    @Override public String title() { return "Leaderboard"; }

    @Override public Theme.Icon icon() { return Theme.Icon.LIST; }

    @Override public String subtitle() { return "Overglow players this season"; }

    @Override public void build(MenuScreen s, Layout l) {
        if (vantage.remote.Remote.paused()) {
            l.card("Leaderboard");
            l.add(new Widgets.Note(() -> "Paused for maintenance: " + vantage.remote.Remote.maintenance()));
            l.end();
            return;
        }
        JsonObject bd = StaffTools.board(null);
        Layout[] c = l.wide() ? l.split(0.66f) : new Layout[]{l, l};
        Layout a = c[0], b = c[1];
        if (event != null) {
            JsonObject ev = eventBoard(event);
            table(s, a, ev, null, null);
        } else {
            table(s, a, bd, null, null);
        }
        b.card("Events", null);
        boolean any = false;
        if (bd != null && bd.get("events") instanceof JsonArray evs) {
            long now = System.currentTimeMillis();
            for (JsonElement e : evs) {
                JsonObject o = e.getAsJsonObject();
                boolean live = now >= StaffTools.num(o, "start") && now < StaffTools.num(o, "end");
                boolean tour = "tournament".equals(StaffTools.str(o, "kind"));
                any = true;
                String when = live ? "on now, " + StaffTools.until(StaffTools.num(o, "end")).replace("for ", "") + " left"
                        : now < StaffTools.num(o, "start") ? "coming up" : "ended";
                if (tour) b.add(new Widgets.ActionRow(StaffTools.str(o, "name"), "Tournament, " + when, event != null && event.equals(StaffTools.str(o, "id")) ? "Season" : "Board",
                        false, () -> { event = event != null && event.equals(StaffTools.str(o, "id")) ? null : StaffTools.str(o, "id"); evAt = 0; s.requestRebuild(); }));
                else b.add(new Widgets.InfoRow(StaffTools.str(o, "name"), "Wins count double, " + when, () -> live ? "x2" : ""));
            }
        }
        if (!any) b.add(new Widgets.Note(() -> "No events right now."));
        b.end();
        b.card("Fair play");
        b.add(new Widgets.Note(() -> "The 3D replays of leaderboard wins of the top 50 players are kept for 30 days, so Overglow staff can check that they're real."));
        b.end();
        b.card("Status");
        b.add(new Widgets.InfoRow("Your account", "", Hub::status));
        b.add(new Widgets.Button(() -> "Refresh", Theme.Icon.RESET, false, () -> true, () -> { StaffTools.stale("board"); evAt = 0; s.requestRebuild(); }));
        b.end();
        l.join(a, b);
    }

    private static JsonObject ev;
    private static long evAt;
    private static String evId;

    private static JsonObject eventBoard(String id) {
        long now = System.currentTimeMillis();
        if (now - evAt > 30_000 || !id.equals(evId)) {
            evAt = now;
            evId = id;
            JsonObject a = new JsonObject();
            a.addProperty("event", id);
            Hub.call("/board", null, a, r -> { ev = r; StaffTools.rebuild(); });
        }
        return ev;
    }

    /** Someone may be looking at this tournament's leaderboard: true when it was for here. */
    static boolean said(JsonObject b) {
        if (!(b.get("event") instanceof JsonObject e)) return false;
        if (StaffTools.str(e, "id").equals(evId)) { ev = b; evAt = System.currentTimeMillis(); }
        return true;
    }

    /** Draws nothing: while it's on screen, the server sends this leaderboard whenever it changes. */
    private static final class Watch extends Widget {
        private final String season, of;

        Watch(String season, String of) { super(0); this.season = season; this.of = of; }

        @Override public void render(Ctx c) {
            vantage.remote.Boards.look(of == null ? season : null, of);
            if (!vantage.remote.Boards.live() && StaffTools.boardOld()) c.screen.requestRebuild();   // without the open line it's asked for again
        }
    }

    /** The table, for this page and the Staff page. pin: staff pinning a name (null for players). */
    static void table(MenuScreen s, Layout l, JsonObject bd, Consumer<String> pin, Consumer<String> fights) {
        String title = bd == null ? "Leaderboard" : bd.get("event") instanceof JsonObject e ? StaffTools.str(e, "name")
                : bd.get("season") instanceof JsonObject so ? StaffTools.str(so, "name") : "Leaderboard";
        String right = null;
        if (bd != null && bd.get("season") instanceof JsonObject so && StaffTools.num(so, "end") > 0)
            right = StaffTools.num(so, "end") > System.currentTimeMillis() ? "ends " + StaffTools.until(StaffTools.num(so, "end")).replace("for ", "in ") : "ended";
        l.card(title, right);
        l.add(new Watch(StaffTools.season(), bd != null && bd.get("event") instanceof JsonObject e ? StaffTools.str(e, "id") : null));
        if (bd == null) { l.add(new Widgets.Note(() -> "Loading...")); l.end(); return; }
        if (bd.has("error")) { String e = bd.get("error").getAsString(); l.add(new Widgets.Note(() -> "Couldn't load: " + e)); l.end(); return; }
        if (bd.has("hidden") && bd.get("hidden").getAsBoolean() && !bd.has("rows")) { l.add(new Widgets.Note(() -> "The leaderboard is hidden right now.")); l.end(); return; }
        if (bd.has("hidden") && bd.get("hidden").getAsBoolean()) l.add(new Widgets.Note(() -> "Hidden from players right now."));
        JsonArray rows = bd.get("rows") instanceof JsonArray r ? r : new JsonArray();
        if (rows.isEmpty()) l.add(new Widgets.Note(() -> "Nobody has points yet. Win a fight while signed in to get on it."));
        List<Cards.Ranked> all = new ArrayList<>();
        int i = 0;
        for (JsonElement e : rows) {
            JsonObject o = e.getAsJsonObject();
            int place = ++i;
            String n = StaffTools.str(o, "n");
            boolean pinned = o.has("pin") && o.get("pin").getAsBoolean();
            String line = StaffTools.num(o, "w") + " W / " + StaffTools.num(o, "l") + " L" + (StaffTools.str(o, "tier").isEmpty() ? "" : ", " + StaffTools.str(o, "tier"))
                    + (pinned ? ", pinned" : "");
            String label = (pinned ? "\u2605 " : "#" + place + "  ") + n;
            if (fights != null) {
                Cards.Act watch = new Cards.Act("Their fights in 3D", Theme.Icon.FILM, false, true, () -> fights.accept(n));
                String sub = "#" + place + ", " + line + ", " + StaffTools.num(o, "pts") + " pts";
                l.add(pin == null ? new Cards.Person(n, sub, Theme.LABEL, null, watch) : new Cards.Person(n, sub, Theme.LABEL, null, watch, new Cards.Act(pinned ? "Unpin" : "Pin", pinned ? Theme.Icon.CLOSE : Theme.Icon.STAR, false, true, () -> pin.accept(n))));
            } else if (pin != null) l.add(new Widgets.ActionRow(label, line + ", " + StaffTools.num(o, "pts") + " pts", pinned ? "Unpin" : "Pin", false, () -> pin.accept(n)));
            else all.add(new Cards.Ranked(place, n, StaffTools.num(o, "w") + "W " + StaffTools.num(o, "l") + "L", StaffTools.str(o, "tier"), StaffTools.num(o, "pts"), pinned));
        }
        // the first three on the podium, everyone else under it (three or fewer only make a podium)
        if (all.size() >= 3) l.add(new Cards.Podium(all));
        for (Cards.Ranked r : all.subList(all.size() >= 3 ? 3 : 0, all.size())) l.add(new Cards.Rank(r, all.get(0).points()));
        l.end();
    }
}
