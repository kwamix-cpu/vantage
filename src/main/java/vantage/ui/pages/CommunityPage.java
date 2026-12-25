package vantage.ui.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.config.TextOption;
import vantage.remote.Community;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Page;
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

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.num;
import static vantage.ui.pages.StaffTools.str;

/** Everything players share: news, friends, parties, duels, clans, events, rewards, looks, servers and help (1.3.15-beta.4). */
final class CommunityPage extends Page {
    private static final String[] TABS = {"Home", "Friends", "Clan", "Events", "Rewards", "Looks", "Servers", "Help"};
    private int tab;

    @Override public String title() { return "Community"; }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override public String subtitle() { return "Friends, clans, events and rewards"; }

    @Override public List<String> tabs() { return List.of(TABS); }

    @Override public int selectedTab() { return tab; }

    @Override public void selectTab(int i) { tab = Math.max(0, Math.min(TABS.length - 1, i)); }

    private static final String[] WHAT = {"", "Friends, your party and duels", "Your clan, or join one", "Tournaments and giveaways", "Challenges and codes", "Capes and themes", "Servers that work with Vantage", "Guides, and asking the team"};
    private static final Theme.Icon[] ICONS = {Theme.Icon.HOME, Theme.Icon.PEOPLE, Theme.Icon.SHIELD, Theme.Icon.SWORD, Theme.Icon.STAR, Theme.Icon.BRUSH, Theme.Icon.GLOBE, Theme.Icon.BULB};

    @Override public List<String> path() { return tab == 0 ? List.of() : List.of(TABS[tab]); }

    @Override public void up(int keep) { if (keep == 0) tab = 0; }

    @Override public void build(MenuScreen s, Layout l) {
        if (tab == 0) {
            List<Widget> tiles = new ArrayList<>();
            for (int i = 1; i < TABS.length; i++) {
                int at = i;
                tiles.add(new MoreWidgets.Tile(TABS[i], WHAT[i], ICONS[i], null, () -> { tab = at; s.fresh(); }));
            }
            for (JsonObject o : Live.all("sections")) {   // the owner's own pages
                NewsPage p = new NewsPage(o, Theme.Icon.PAGE, false);
                tiles.add(new MoreWidgets.Tile(p.title(), "From the Vantage team", Theme.Icon.PAGE, "page:" + p.title(), () -> s.open(p)));
            }
            tiles.removeIf(t -> t instanceof MoreWidgets.Tile x && vantage.ui.MenuEdits.gone(x.key()));
            MoreWidgets.tiles(l, "", tiles);
        }
        Layout[] c = l.tight().columns();
        switch (tab) {
            case 1 -> friends(s, l, c[0], c[1]);
            case 2 -> clan(s, l, c[0], c[1]);
            case 3 -> events(s, c[0], c[1]);
            case 4 -> rewards(s, l, c[0], c[1]);
            case 5 -> looks(s, l, c[0], c[1]);
            case 6 -> servers(s, c[0], c[1]);
            case 7 -> help(s, c[0], c[1]);
            default -> home(s, c[0], c[1]);
        }
        l.join(c[0], c[1]);
    }

    // ------------------------------------------------------------------ answers from the server

    private static final Map<String, JsonObject> got = new HashMap<>();
    private static final Map<String, Long> gotAt = new HashMap<>();
    private static final Set<String> busy = new HashSet<>();
    private static int cachedFor = -1;

    /** The last answer (null until there is one), asked for again when it's older than maxAge. */
    private static JsonObject ask(String what, JsonObject a, long maxAge) {
        if (cachedFor != Hub.signIns()) {
            cachedFor = Hub.signIns();
            got.clear();
            gotAt.clear();
        }
        String key = what + (a == null ? "" : a.toString());
        long now = System.currentTimeMillis();
        Long at = gotAt.get(key);
        if (!busy.contains(key) && (at == null || now - at > maxAge)) {
            busy.add(key);
            gotAt.put(key, now);
            Live.act(what, a, r -> { busy.remove(key); got.put(key, r); StaffTools.rebuild(); });
        }
        return got.get(key);
    }

    private static void stale(String... whats) { for (String w : whats) gotAt.keySet().removeIf(k -> k.startsWith(w)); }

    /** Does something, says how it went, and asks for the given answers again. */
    private static void act(MenuScreen s, String what, JsonObject a, String ok, String... again) {
        Community.run(s, what, a, ok, r -> { stale(again); Live.soon(); });
    }

    private static boolean wait(Layout l, JsonObject r) { return StaffTools.err(l, r); }

    private static JsonArray arr(JsonObject o, String k) { return o != null && o.get(k) instanceof JsonArray a ? a : new JsonArray(); }

    private static void none(Layout l, String text) { l.add(new Widgets.Note(() -> text)); }

    private static Widgets.TextBox box(String id, String hint, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set, int max, Theme.Icon icon) {
        return new Widgets.TextBox("community." + id, hint, get, set, max, icon);
    }

    private static Widgets.Button button(String text, Theme.Icon icon, boolean primary, Runnable run) { return new Widgets.Button(() -> text, icon, primary, () -> true, run); }

    static String when(long at) {
        long m = (at - System.currentTimeMillis()) / 60_000;
        if (m <= 0) return "now";
        String clock = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH).format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()));
        return m < 60 ? "in " + m + " min" : m < 24 * 60 ? "in " + m / 60 + "h (" + clock + ")" : clock;
    }

    private static boolean signIn(MenuScreen s, Layout l) { return StaffTools.needSignIn(s, l); }

    // ------------------------------------------------------------------ Home

    private static void home(MenuScreen s, Layout a, Layout b) {
        boolean any = false;
        List<JsonObject> week = Live.all("week"), fight = Live.all("fight"), polls = Live.all("polls"), news = Live.all("news");
        if (!week.isEmpty()) {
            any = true;
            JsonObject w = week.get(week.size() - 1);
            a.card("Player of the week", null);
            a.add(new Widgets.InfoRow(str(w, "name"), str(w, "text"), () -> "\u2605", () -> Theme.WARN));
            a.end();
        }
        if (!fight.isEmpty()) {
            any = true;
            JsonObject f = fight.get(fight.size() - 1);
            a.card("Fight of the week", null);
            if (!str(f, "text").isEmpty()) none(a, str(f, "text"));
            a.add(button("Watch the replay", Theme.Icon.PLAY, true, () -> {
                s.toast("Downloading the replay...");
                vantage.remote.SharedReplays.openFeatured(str(f, "id"), e -> { if (e != null) s.toast(e); });
            }));
            a.end();
        }
        String tip = Live.tip("menu");
        if (tip != null) {
            any = true;
            a.card("Tip", null);
            none(a, tip);
            a.end();
        }
        for (JsonObject p : polls) {
            any = true;
            b.card(str(p, "kind").equals("update") ? "Vote: what should we make next?" : "Vote", num(p, "until") > 0 ? "ends " + when(num(p, "until")) : null);
            none(b, str(p, "text"));
            List<String> opts = new ArrayList<>();
            for (String o : str(p, "opts").split("\\|")) if (!o.isBlank()) opts.add(o.trim());
            boolean voted = p.has("mine");
            JsonArray t = arr(p, "tally");
            long total = 0;
            for (JsonElement e : t) if (!e.isJsonNull()) total += e.getAsLong();
            for (int i = 0; i < opts.size(); i++) {
                int at = i;
                if (voted) {
                    long n = i < t.size() && !t.get(i).isJsonNull() ? t.get(i).getAsLong() : 0, all = Math.max(1, total);
                    boolean mine = num(p, "mine") == i;
                    b.add(new Widgets.InfoRow(opts.get(i), mine ? "Your vote" : "", () -> n * 100 / all + "% (" + n + ")", () -> mine ? Theme.accentSoft() : Theme.TEXT));
                } else b.add(new Widgets.ActionRow(opts.get(i), "", "Vote", false, () -> act(s, "vote", args("id", str(p, "id"), "i", at), "Thanks for voting!")));
            }
            b.end();
        }
        if (!news.isEmpty()) {
            any = true;
            b.card("What's new", null);
            for (int i = news.size() - 1; i >= Math.max(0, news.size() - 8); i--) {
                JsonObject n = news.get(i);
                b.add(new Widgets.ActionRow(str(n, "title").isEmpty() ? "Vantage " + str(n, "v") : str(n, "title"), str(n, "v"), "Read", false, () -> s.open(new NewsPage(n, Theme.Icon.STAR, false))));
            }
            b.end();
        }
        if (!any) {
            a.card("Community", null);
            none(a, "Nothing new right now. News, votes and the fight of the week show up here.");
            a.end();
        }
    }

    // ------------------------------------------------------------------ Friends: friends, party, duels, head to head

    private static String friendName = "", partyName = "", duelName = "", vsA = "", vsB = "", said = "";
    private static JsonObject versus;

    private static void friends(MenuScreen s, Layout l, Layout a, Layout b) {
        if (signIn(s, l)) return;
        JsonObject f = ask("friends", null, 20_000);
        a.card("Friends", null);
        a.row(box("friend", "Player name", () -> friendName, v -> friendName = v.trim(), 16, Theme.Icon.PEOPLE),
                new Widgets.Button(() -> "Add friend", Theme.Icon.PEOPLE, true, () -> !friendName.isEmpty(), () -> {
                    act(s, "friend_add", args("player", friendName), "Sent.", "friends");
                    friendName = "";
                }));
        if (!wait(a, f)) {
            for (JsonElement e : arr(f, "asks")) {
                JsonObject o = e.getAsJsonObject();
                a.add(new Widgets.InfoRow(str(o, "n"), "Wants to be your friend", () -> ""));
                a.row(button("Accept", Theme.Icon.PEOPLE, true, () -> act(s, "friend_add", args("player", str(o, "n")), "You're friends now.", "friends")),
                        button("No", Theme.Icon.TRASH, false, () -> act(s, "friend_remove", args("u", str(o, "u")), "Removed.", "friends")));
            }
            if (StaffTools.rows(f).isEmpty()) none(a, "No friends yet. Add someone who uses Vantage.");
            for (JsonElement e : StaffTools.rows(f)) {
                JsonObject o = e.getAsJsonObject();
                boolean on = bool(o, "on");
                String n = str(o, "n");
                a.add(new Widgets.InfoRow(n, on ? str(o, "srv").isEmpty() ? "" : "On " + str(o, "srv") : "", () -> on ? "Online" : "Offline", () -> on ? Theme.GOOD : Theme.DIM));
                List<Widget> row = new ArrayList<>();
                if (on) {
                    row.add(button("Party", Theme.Icon.PEOPLE, false, () -> invite(s, n)));
                    row.add(button("Duel", Theme.Icon.SWORD, false, () -> duel(s, n)));
                    if (!str(o, "srv").isEmpty()) row.add(button("Join", Theme.Icon.GLOBE, false, () -> Community.join(str(o, "srv"))));
                }
                row.add(button("Remove", Theme.Icon.TRASH, false, () -> act(s, "friend_remove", args("u", str(o, "u")), n + " removed.", "friends")));
                a.row(row.toArray(new Widget[0]));
            }
        }
        a.add(Widgets.option(Prefs.Community.SHOW));
        a.end();

        JsonObject p = ask("party", args("since", 0), 10_000);
        b.card("Party", null);
        if (!wait(b, p)) {
            for (JsonElement e : arr(p, "asks")) {
                JsonObject o = e.getAsJsonObject();
                b.add(new Widgets.InfoRow(str(o, "n"), "Invites you to their party", () -> ""));
                b.row(button("Join", Theme.Icon.PEOPLE, true, () -> Community.run(s, "party_join", args("id", str(o, "id")), "You're in the party.", r -> { stale("party"); Community.joined(); })),
                        button("No", Theme.Icon.TRASH, false, () -> act(s, "party_join", args("id", str(o, "id"), "no", true), "Said no.", "party")));
            }
            b.row(box("party", "Player to invite", () -> partyName, v -> partyName = v.trim(), 16, Theme.Icon.PEOPLE),
                    new Widgets.Button(() -> "Invite", Theme.Icon.PEOPLE, true, () -> !partyName.isEmpty(), () -> { invite(s, partyName); partyName = ""; }));
            if (p.get("party") instanceof JsonObject pt) {
                boolean lead = isMe(str(pt, "lead"));
                for (JsonElement e : arr(pt, "m")) {
                    JsonObject o = e.getAsJsonObject();
                    String who = str(o, "n"), tag = str(o, "u").equals(str(pt, "lead")) ? "Leader" : "";
                    if (lead && !isMe(str(o, "u"))) b.add(new Widgets.ActionRow(who, tag, "Remove", false, () -> act(s, "party_leave", args("u", str(o, "u")), who + " removed.", "party")));
                    else b.add(new Widgets.InfoRow(who, tag, () -> bool(o, "on") ? "Online" : "Offline", () -> bool(o, "on") ? Theme.GOOD : Theme.DIM));
                }
                chat(s, b, arr(p, "chat"), "party_say", "party");
                b.add(button("Leave the party", Theme.Icon.BACK, false, () -> { act(s, "party_leave", null, "You left.", "party"); Community.left(); }));
                none(b, "In the game: /vantage p <message>. Members' health is on the Party HUD element.");
            }
        }
        b.end();

        JsonObject d = ask("duels", null, 20_000);
        b.card("Duels", null);
        b.row(box("duel", "Player to challenge", () -> duelName, v -> duelName = v.trim(), 16, Theme.Icon.SWORD),
                new Widgets.Button(() -> "Challenge", Theme.Icon.SWORD, true, () -> !duelName.isEmpty(), () -> { duel(s, duelName); duelName = ""; }));
        if (!wait(b, d)) for (JsonElement e : StaffTools.rows(d)) {
            JsonObject o = e.getAsJsonObject();
            String n = str(o, "opp"), res = str(o, "res");
            if (!bool(o, "on") && !bool(o, "mine")) {
                b.add(new Widgets.InfoRow(n, "Challenges you", () -> StaffTools.ago(num(o, "at"))));
                b.row(button("Accept", Theme.Icon.SWORD, true, () -> { act(s, "duel_answer", args("id", str(o, "id")), "Accepted. Fight when you're both ready.", "duels"); Live.dueling(n); }),
                        button("No", Theme.Icon.TRASH, false, () -> act(s, "duel_answer", args("id", str(o, "id"), "no", true), "Said no.", "duels")));
            } else b.add(new Widgets.InfoRow(n, StaffTools.ago(num(o, "at")), () -> !res.isEmpty() ? res.equals("won") ? "Won" : "Lost" : bool(o, "on") ? "Accepted" : "Waiting",
                    () -> res.equals("won") ? Theme.GOOD : res.equals("lost") ? Theme.BAD : Theme.LABEL));
        }
        b.end();

        a.card("Head to head", null);
        a.row(box("vsa", "You", () -> vsA, v -> vsA = v.trim(), 16, Theme.Icon.PEOPLE), box("vsb", "Other player", () -> vsB, v -> vsB = v.trim(), 16, Theme.Icon.PEOPLE));
        a.add(new Widgets.Button(() -> "Compare", Theme.Icon.SWAP, true, () -> !vsB.isEmpty(), () -> Live.act("versus", args("a", vsA.isEmpty() ? null : vsA, "b", vsB), r -> { versus = r; s.requestRebuild(); })));
        if (versus != null && !wait(a, versus) && versus.get("a") instanceof JsonObject x && versus.get("b") instanceof JsonObject y) {
            JsonObject xs = x.get("st") instanceof JsonObject o ? o : null, ys = y.get("st") instanceof JsonObject o ? o : null;
            a.add(new Widgets.Heading(str(x, "n") + " / " + str(y, "n"), null));
            pair(a, "Tier", str(x, "tier").isEmpty() ? "-" : str(x, "tier"), str(y, "tier").isEmpty() ? "-" : str(y, "tier"));
            pair(a, "Season points", num(x, "pts"), num(y, "pts"));
            pair(a, "Season wins", num(x, "w"), num(y, "w"));
            pair(a, "Season losses", num(x, "l"), num(y, "l"));
            if (xs != null || ys != null) { pair(a, "All wins", num(xs, "w"), num(ys, "w")); pair(a, "All fights", num(xs, "f"), num(ys, "f")); }
            pair(a, "Clan", str(x, "clan").isEmpty() ? "-" : str(x, "clan"), str(y, "clan").isEmpty() ? "-" : str(y, "clan"));
            pair(a, "Achievements", num(x, "ach"), num(y, "ach"));
            var o = vantage.data.Store.byName(str(y, "n"));
            if (o != null && isMine(str(x, "n"))) {
                int[] wl = vantage.data.Store.recordAgainst(o);
                pair(a, "Between you two", wl[0], wl[1]);
            }
        }
        a.end();
    }

    private static void pair(Layout l, String what, Object x, Object y) { l.add(new Widgets.InfoRow(what, "", () -> x + " / " + y)); }

    private static boolean isMine(String name) { return Minecraft.getInstance().getUser().getName().equalsIgnoreCase(name); }

    private static boolean isMe(String u) {
        var id = Minecraft.getInstance().getUser().getProfileId();
        return id != null && u.replace("-", "").equalsIgnoreCase(id.toString().replace("-", ""));
    }

    static void invite(MenuScreen s, String n) { Community.run(s, "party_invite", args("player", n), "Invited " + n + ".", r -> { stale("party"); Community.joined(); }); }

    static void duel(MenuScreen s, String n) { act(s, "duel", args("player", n), "Challenged " + n + ".", "duels"); }

    private static void chat(MenuScreen s, Layout l, JsonArray lines, String how, String again) {
        if (again.equals("party")) l.add(new Widgets.Heading("Chat", null));
        for (int i = Math.max(0, lines.size() - 10); i < lines.size(); i++) {
            JsonObject o = lines.get(i).getAsJsonObject();
            none(l, str(o, "n") + ": " + str(o, "text"));
        }
        l.row(box("say", "Message", () -> said, v -> said = v, 256, Theme.Icon.CHAT), new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !said.isBlank(), () -> {
            act(s, how, args("text", said.trim()), "Sent.", again);
            said = "";
        }));
    }

    // ------------------------------------------------------------------ Clan

    private static String clanName = "", clanTag = "", clanInvite = "";

    private static void clan(MenuScreen s, Layout l, Layout a, Layout b) {
        if (signIn(s, l)) return;
        JsonObject r = ask("clan", args("since", 0), 15_000);
        JsonObject c = r != null && r.get("clan") instanceof JsonObject o ? o : null;
        a.card(c == null ? "Your clan" : str(c, "name"), c == null ? null : str(c, "tag"));
        if (!wait(a, r)) {
            for (JsonElement e : arr(r, "asks")) {
                JsonObject o = e.getAsJsonObject();
                a.add(new Widgets.InfoRow(str(o, "name"), str(o, "n") + " invites you", () -> ""));
                a.row(button("Join", Theme.Icon.SHIELD, true, () -> act(s, "clan_join", args("id", str(o, "id")), "Welcome to " + str(o, "name") + "!", "clan")),
                        button("No", Theme.Icon.TRASH, false, () -> act(s, "clan_join", args("id", str(o, "id"), "no", true), "Said no.", "clan")));
            }
            if (c == null) {
                none(a, "Make a clan and invite people. Wins of everyone in it count for the clan.");
                a.row(box("clanName", "Clan name", () -> clanName, v -> clanName = v, 24, Theme.Icon.SHIELD),
                        box("clanTag", "Tag, 2 to 5 letters", () -> clanTag, v -> clanTag = v.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", ""), 5, Theme.Icon.STAR));
                a.add(new Widgets.Button(() -> "Make the clan", Theme.Icon.SHIELD, true, () -> clanName.trim().length() >= 3 && clanTag.length() >= 2,
                        () -> act(s, "clan_new", args("name", clanName.trim(), "tag", clanTag), "Your clan is ready.", "clan")));
            } else {
                boolean lead = isMe(str(c, "lead"));
                a.add(new Widgets.StatGrid("This season", () -> new String[]{"Points", String.valueOf(num(c, "pts")), "Wins", String.valueOf(num(c, "w")), "Losses", String.valueOf(num(c, "l"))}));
                if (lead) a.row(box("clanInvite", "Player to invite", () -> clanInvite, v -> clanInvite = v.trim(), 16, Theme.Icon.PEOPLE),
                        new Widgets.Button(() -> "Invite", Theme.Icon.PEOPLE, true, () -> !clanInvite.isEmpty(), () -> { act(s, "clan_invite", args("player", clanInvite), "Invited " + clanInvite + ".", "clan"); clanInvite = ""; }));
                for (JsonElement e : arr(c, "m")) {
                    JsonObject o = e.getAsJsonObject();
                    String who = str(o, "n"), tag = str(o, "u").equals(str(c, "lead")) ? "Leader" : "";
                    if (lead && !isMe(str(o, "u"))) a.add(new Widgets.ActionRow(who, bool(o, "on") ? "Online" : "Offline", "Remove", false, () -> act(s, "clan_leave", args("u", str(o, "u")), who + " removed.", "clan")));
                    else a.add(new Widgets.InfoRow(who, tag, () -> bool(o, "on") ? "Online" : "Offline", () -> bool(o, "on") ? Theme.GOOD : Theme.DIM));
                }
                a.add(button(sure("leave") ? "Sure? Leave " + str(c, "name") : "Leave the clan", Theme.Icon.BACK, false, () -> { if (confirm(s, "leave")) act(s, "clan_leave", null, "You left.", "clan"); }));
            }
        }
        a.end();
        if (c != null) {
            b.card("Clan chat", null);
            chat(s, b, arr(r, "chat"), "clan_say", "clan");
            none(b, "In the game: /vantage c <message>.");
            b.end();
        }
        b.card("Clan leaderboard", null);
        int i = 0;
        for (JsonElement e : arr(r, "top")) {
            JsonObject o = e.getAsJsonObject();
            int place = ++i;
            b.add(new Widgets.InfoRow(place + ". " + str(o, "name") + " [" + str(o, "tag") + "]", num(o, "n") + (num(o, "n") == 1 ? " player, " : " players, ") + num(o, "w") + " wins", () -> num(o, "pts") + " pts"));
        }
        if (i == 0) none(b, "No clans yet.");
        b.add(Widgets.option(Prefs.Community.CLAN_TAGS));
        b.end();
    }

    private static String sureOf = "";

    private static boolean sure(String what) { return what.equals(sureOf); }

    private static boolean confirm(MenuScreen s, String what) {
        boolean yes = sure(what);
        sureOf = yes ? "" : what;
        s.requestRebuild();
        return yes;
    }

    // ------------------------------------------------------------------ Events: calendar, tournaments, tier test queue

    private static String queueKit = "";

    private static void events(MenuScreen s, Layout a, Layout b) {
        record When(long start, long end, String name, String kind) {}
        List<When> all = new ArrayList<>();
        JsonObject bd = StaffTools.board(null);
        for (JsonElement e : arr(bd, "events")) {
            JsonObject o = e.getAsJsonObject();
            all.add(new When(num(o, "start"), num(o, "end"), str(o, "name"), str(o, "kind").equals("double") ? "Double points" : "Tournament"));
        }
        for (JsonObject t : Live.all("tours")) if (num(t, "start") > 0) all.add(new When(num(t, "start"), 0, str(t, "name"), "Tournament"));
        for (JsonObject g : Live.all("giveaways")) if (num(g, "draw") > System.currentTimeMillis()) all.add(new When(num(g, "draw"), 0, str(g, "name"), "Giveaway draw"));
        all.removeIf(e -> e.end > 0 && e.end < System.currentTimeMillis() || e.end == 0 && e.start < System.currentTimeMillis() - 86_400_000L);
        all.sort(java.util.Comparator.comparingLong(When::start));
        a.card("Calendar", null);
        if (all.isEmpty()) none(a, "Nothing planned right now.");
        for (When e : all) {
            boolean now = e.start <= System.currentTimeMillis();
            a.add(new Widgets.InfoRow(e.name, e.kind, () -> now ? e.end > 0 ? "Now, until " + when(e.end) : "Now" : when(e.start), () -> now ? Theme.GOOD : Theme.TEXT));
        }
        a.end();

        a.card("Tier test queue", null);
        if (!Hub.signedIn()) StaffTools.signInRows(s, a);
        else {
            JsonObject q = ask("queue", null, 20_000);
            if (!wait(a, q)) {
                long place = num(q, "place");
                none(a, place > 0 ? "You're number " + place + " of " + num(q, "size") + ". A tester messages you when it's your turn." : num(q, "size") + " waiting. Join to get tested by a Vantage tester.");
                if (place > 0) a.add(button("Leave the queue", Theme.Icon.BACK, false, () -> act(s, "queue", args("leave", true), "You left the queue.", "queue")));
                else a.row(box("queueKit", "Kit, like Sword", () -> queueKit, v -> queueKit = v, 24, Theme.Icon.SWORD),
                        button("Join", Theme.Icon.PLAY, true, () -> act(s, "queue", args("join", true, "kit", queueKit.trim()), "You're in the queue.", "queue")));
            }
        }
        a.end();

        List<JsonObject> tours = Live.all("tours");
        if (tours.isEmpty()) {
            b.card("Tournaments", null);
            none(b, "No tournaments right now.");
            b.end();
        }
        for (JsonObject t : tours) {
            JsonObject st = t.get("state") instanceof JsonObject o ? o : new JsonObject();
            JsonArray players = arr(st, "players"), rounds = arr(st, "rounds");
            b.card(str(t, "name"), num(t, "start") > 0 ? when(num(t, "start")) : null);
            if (!str(t, "text").isEmpty()) none(b, str(t, "text"));
            boolean in = false;
            for (JsonElement e : players) in |= isMe(str(e.getAsJsonObject(), "u"));
            boolean mine = in;
            if (rounds.isEmpty()) {
                b.add(new Widgets.InfoRow("Players", "", () -> players.size() + " / " + (num(t, "size") > 0 ? num(t, "size") : 16)));
                b.add(button(mine ? "Leave" : "Sign up", Theme.Icon.SWORD, !mine, () -> act(s, "tour_join", args("id", str(t, "id")), mine ? "You're out." : "You're in!")));
            } else bracket(s, b, st, null, str(t, "id"));
            b.end();
        }
    }

    /** The bracket. For staff (pick != null) each open match gets buttons for who won; a player can say they lost theirs. */
    static void bracket(MenuScreen s, Layout l, JsonObject st, java.util.function.BiConsumer<Integer, Integer> pick, String id) {
        JsonArray rounds = arr(st, "rounds");
        if (st.get("winner") instanceof JsonObject w) l.add(new Widgets.InfoRow("Winner", "", () -> str(w, "n"), () -> Theme.GOOD));
        for (int r = rounds.size() - 1; r >= 0; r--) {
            JsonArray ms = rounds.get(r).getAsJsonArray();
            boolean last = r == rounds.size() - 1;
            l.add(new Widgets.Heading(ms.size() == 1 && last ? "Final" : "Round " + (r + 1), null));
            for (int i = 0; i < ms.size(); i++) {
                JsonObject m = ms.get(i).getAsJsonObject();
                JsonObject x = m.get("a") instanceof JsonObject o ? o : null, y = m.get("b") instanceof JsonObject o ? o : null;
                int at = i, won = m.has("w") && !m.get("w").isJsonNull() ? (int) num(m, "w") : -1;
                l.add(new MoreWidgets.Match(x == null ? "-" : str(x, "n"), y == null ? "free pass" : str(y, "n"), won));
                if (!last || won >= 0 || x == null || y == null) continue;
                if (pick != null) l.row(button(str(x, "n") + " won", Theme.Icon.SWORD, false, () -> pick.accept(at, 0)), button(str(y, "n") + " won", Theme.Icon.SWORD, false, () -> pick.accept(at, 1)));
                else if (isMe(str(x, "u")) || isMe(str(y, "u"))) {
                    String key = "lost:" + id;
                    l.add(button(sure(key) ? "Sure? You lost this match" : "I lost this match", Theme.Icon.BACK, false, () -> { if (confirm(s, key)) act(s, "tour_lost", args("id", id), "Good game."); }));
                }
            }
        }
    }

    // ------------------------------------------------------------------ Rewards: challenges, achievements, codes, giveaways, invites

    private static String code = "", inviteCode = "";

    private static void rewards(MenuScreen s, Layout l, Layout a, Layout b) {
        if (signIn(s, l)) return;
        Live.checkChallenges();
        a.card("Today's challenges", "new ones every day");
        List<JsonObject> ch = Live.all("challenges");
        if (ch.isEmpty()) none(a, "No challenges today.");
        for (JsonObject c : ch) {
            boolean done = Live.done(str(c, "id"));
            long need = Math.max(1, num(c, "amount")), have = Math.min(need, Live.today(str(c, "stat")));
            a.add(new Widgets.InfoRow(str(c, "name"), prize(str(c, "item")), () -> done ? "Done" : have + " / " + need, () -> done ? Theme.GOOD : Theme.TEXT));
        }
        a.end();
        JsonObject ach = Live.top().get("ach") instanceof JsonObject o ? o : null;
        a.card("Achievements", null);
        List<JsonObject> as = Live.all("achievements");
        if (as.isEmpty()) none(a, "None yet.");
        Set<String> have = new HashSet<>();
        for (JsonElement e : arr(ach, "got")) have.add(e.getAsString());
        JsonObject val = ach != null && ach.get("val") instanceof JsonObject o ? o : null;
        for (JsonObject c : as) {
            boolean done = have.contains(str(c, "id"));
            long need = Math.max(1, num(c, "amount")), n = Math.min(need, num(val, str(c, "stat")));
            String d = str(c, "text") + (str(c, "item").isEmpty() ? "" : (str(c, "text").isEmpty() ? "" : ". ") + prize(str(c, "item")));
            a.add(new Widgets.InfoRow(str(c, "name"), d, () -> done ? "Done" : n + " / " + need, () -> done ? Theme.GOOD : Theme.TEXT));
        }
        a.end();

        b.card("Reward code", null);
        b.row(box("code", "Type a code", () -> code, v -> code = v.trim(), 24, Theme.Icon.STAR), new Widgets.Button(() -> "Use", Theme.Icon.PLAY, true, () -> !code.isEmpty(), () -> {
            Community.run(s, "code", args("code", code), "It worked! Look on the Looks tab.", r -> Live.soon());
            code = "";
        }));
        b.end();
        List<JsonObject> gs = Live.all("giveaways");
        if (!gs.isEmpty()) {
            b.card("Giveaways", null);
            for (JsonObject g : gs) {
                String won = str(g, "drawn");
                if (!won.isEmpty()) b.add(new Widgets.InfoRow(str(g, "name"), "Won by", () -> won, () -> Theme.GOOD));
                else if (bool(g, "joined")) b.add(new Widgets.InfoRow(str(g, "name"), prize(str(g, "item")), () -> "You're in, draw " + when(num(g, "draw"))));
                else b.add(new Widgets.ActionRow(str(g, "name"), "Draw " + when(num(g, "draw")), "Join", true, () -> act(s, "giveaway", args("id", str(g, "id")), "You're in. Good luck!")));
            }
            b.end();
        }
        JsonObject inv = ask("invite", null, 60_000);
        b.card("Invite players", null);
        if (!wait(b, inv)) {
            JsonObject r = Live.top().get("invite") instanceof JsonObject o ? o : null;
            if (r != null) none(b, "Invite " + Math.max(1, num(r, "need")) + " new players to get " + pretty(str(r, "item")) + ".");
            b.add(new Widgets.ActionRow("Your code: " + str(inv, "code"), num(inv, "n") + " joined with it", "Copy", true, () -> {
                Minecraft.getInstance().keyboardHandler.setClipboard(str(inv, "code"));
                s.toast("Copied. New players type it here in their first week.");
            }));
            if (str(inv, "by").isEmpty()) b.row(box("invite", "Someone invited you? Their code", () -> inviteCode, v -> inviteCode = v.trim(), 8, Theme.Icon.PEOPLE),
                    new Widgets.Button(() -> "Use", Theme.Icon.PLAY, false, () -> inviteCode.length() == 8, () -> act(s, "invite", args("code", inviteCode), "Thanks! They'll see it.", "invite")));
            else b.add(new Widgets.InfoRow("Invited by", "", () -> str(inv, "by")));
        }
        b.end();
        JsonArray cos = arr(Live.top(), "cos");
        if (!cos.isEmpty()) {
            b.card("What you've got", null);
            for (JsonElement e : cos) {
                JsonObject o = e.getAsJsonObject();
                b.add(new Widgets.InfoRow(pretty(str(o, "item")), "", () -> num(o, "until") > 0 ? StaffTools.until(num(o, "until")).replace("for ", "") + " left" : "Yours to keep"));
            }
            b.end();
        }
    }

    private static String prize(String item) { return item.isEmpty() ? "" : "You get " + pretty(item); }

    /** "theme:blue-fire" as "the Blue Fire theme". */
    static String pretty(String item) {
        int i = item.indexOf(':');
        if (i < 0) return item;
        StringBuilder n = new StringBuilder();
        for (String w : item.substring(i + 1).split("-")) if (!w.isEmpty()) n.append(n.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        String kind = item.substring(0, i);
        return "the " + n + (kind.equals("crosshair") ? " crosshair colour" : " " + kind);
    }

    // ------------------------------------------------------------------ Looks: capes, themes, sounds, languages, profile library

    private static void looks(MenuScreen s, Layout l, Layout a, Layout b) {
        List<Widget> capes = new ArrayList<>(), themes = new ArrayList<>();
        for (JsonObject c : Live.all("capes")) capes.add(look(s, c, true, Prefs.Community.CAPE));
        for (JsonObject c : Live.all("themes")) themes.add(look(s, c, false, Prefs.Community.THEME));
        a.card("Capes", null);
        if (capes.isEmpty()) none(a, "No Vantage capes yet.");
        else a.grid(3, capes);
        a.add(Widgets.option(Prefs.Community.CAPES));
        a.end();
        a.card("Themes", null);
        if (themes.isEmpty()) none(a, "No extra themes yet. Your own colours are in Settings > Appearance.");
        else a.grid(2, themes);
        a.add(Widgets.option(Prefs.Community.LOOKS));
        a.end();

        List<JsonObject> sounds = Live.all("sounds"), langs = Live.all("langs");
        b.card("Hit sounds", null);
        pick(s, b, sounds, Prefs.Community.SOUND_PACK, "Vantage's own", () -> {});
        if (sounds.isEmpty()) none(b, "No sound packs yet.");
        else b.add(new Widgets.Button(() -> "Play it", Theme.Icon.NOTE, false, () -> !Prefs.Community.SOUND_PACK.get().isEmpty(), () -> vantage.remote.SoundPacks.hit(true)));
        b.end();
        b.card("Menu language", null);
        pick(s, b, langs, Prefs.Community.LANGUAGE, "English", Live::language);
        if (langs.isEmpty()) none(b, "Only English for now.");
        b.end();
        b.card("Ready-made settings", null);
        List<JsonObject> lib = Live.all("library");
        if (lib.isEmpty()) none(b, "Nothing here yet.");
        for (JsonObject p : lib) b.add(new Widgets.ActionRow(str(p, "name"), str(p, "text"), sure("lib:" + str(p, "id")) ? "Sure?" : "Use", false, () -> {
            if (!(p.get("set") instanceof JsonObject set) || !confirm(s, "lib:" + str(p, "id"))) return;
            String had = Settings.backup();
            int n = Hub.applySettings(set);
            s.toast(n + " settings changed." + (had == null ? "" : " What you had is in Settings > General > Backup."));
        }));
        b.end();
    }

    private static Widget look(MenuScreen s, JsonObject c, boolean cape, TextOption o) {
        boolean own = bool(c, "own"), on = str(c, "id").equals(o.get());
        return new MoreWidgets.LookCard(c, cape, on, own, () -> {
            if (!own) { s.toast("You don't have " + str(c, "name") + " yet."); return; }
            o.set(on ? "" : str(c, "id"));
            Settings.save();
            if (cape) vantage.badge.Presence.soon();
            s.requestRebuild();
        });
    }

    private static void pick(MenuScreen s, Layout l, List<JsonObject> items, TextOption o, String none, Runnable then) {
        if (items.isEmpty()) return;
        String[] names = new String[items.size() + 1];
        names[0] = none;
        for (int i = 0; i < items.size(); i++) names[i + 1] = str(items.get(i), "name");
        l.add(new Widgets.Chips(names, () -> {
            for (int i = 0; i < items.size(); i++) if (str(items.get(i), "id").equals(o.get())) return i + 1;
            return 0;
        }, i -> {
            o.set(i == 0 ? "" : str(items.get(i - 1), "id"));
            Settings.save();
            then.run();
            s.requestRebuild();
        }));
    }

    // ------------------------------------------------------------------ Servers

    private static void servers(MenuScreen s, Layout a, Layout b) {
        List<JsonObject> all = Live.all("servers");
        if (all.isEmpty()) {
            a.card("Servers", null);
            none(a, "No servers here yet.");
            a.end();
        }
        int i = 0;
        for (JsonObject v : all) {
            Layout l = i++ % 2 == 0 ? a : b;
            String host = str(v, "host");
            l.card(str(v, "name"), null);
            if (!str(v, "pic").isEmpty()) l.add(new MoreWidgets.Picture(str(v, "pic"), 90));
            if (!str(v, "text").isEmpty()) NewsPage.text(l, str(v, "text"));
            l.add(new Widgets.InfoRow(host, "", () -> Community.players(host)));
            l.row(button("Join", Theme.Icon.PLAY, true, () -> { if (Minecraft.getInstance().level == null || confirm(s, "join:" + host)) Community.join(host); else s.toast("Press Join again to leave this world and join " + host + "."); }),
                    button("Copy address", Theme.Icon.PAGE, false, () -> { Minecraft.getInstance().keyboardHandler.setClipboard(host); s.toast("Copied."); }));
            l.end();
        }
    }

    // ------------------------------------------------------------------ Help: guides, tickets, appeals, applications

    private static String ticket = "", answer = "", openTicket = "";
    private static int ticketKind;

    private static void help(MenuScreen s, Layout a, Layout b) {
        a.card("Guides", null);
        List<JsonObject> guides = Live.all("guides"), training = Live.all("training");
        if (guides.isEmpty()) none(a, "No guides yet.");
        for (JsonObject g : guides) a.add(new Widgets.ActionRow(str(g, "title"), "", "Read", false, () -> s.open(new NewsPage(g, Theme.Icon.BULB, false))));
        a.end();
        if (!training.isEmpty()) {
            a.card("Staff training", null);
            for (JsonObject g : training) a.add(new Widgets.ActionRow(str(g, "title"), "", "Read", false, () -> s.open(new NewsPage(g, Theme.Icon.SHIELD, false))));
            a.end();
        }

        if (!Hub.signedIn()) { b.card("Get help", null); StaffTools.signInRows(s, b); b.end(); return; }
        JsonObject r = ask("tickets", null, 20_000);
        boolean blocked = r != null && r.get("ban") instanceof JsonObject;
        List<String> names = new ArrayList<>(List.of("Get help")), kinds = new ArrayList<>(List.of("help"));
        if (blocked) { names.add(0, "Appeal your block"); kinds.add(0, "appeal"); }
        if (Live.applyOpen()) { names.add("Apply for staff"); kinds.add("apply"); }
        if (ticketKind >= names.size()) ticketKind = 0;
        String kind = kinds.get(ticketKind);
        b.card("Ask the Vantage team", null);
        if (blocked) none(b, "You're blocked: " + (str(r.getAsJsonObject("ban"), "reason").isEmpty() ? "no reason given" : str(r.getAsJsonObject("ban"), "reason")) + " (" + StaffTools.until(num(r.getAsJsonObject("ban"), "until")) + ").");
        if (names.size() > 1) b.add(new Widgets.Chips(names.toArray(new String[0]), () -> ticketKind, i -> { ticketKind = i; s.requestRebuild(); }));
        b.add(box("ticket", switch (kind) {
            case "appeal" -> "Why should we unblock you?";
            case "apply" -> "Your age, time zone, and why you'd be good staff";
            default -> "What do you need help with?";
        }, () -> ticket, v -> ticket = v, 800, Theme.Icon.PAGE));
        b.add(new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !ticket.isBlank(), () -> {
            act(s, "ticket", args("kind", kind, "text", ticket.trim()), "Sent. The answer shows here and in chat.", "tickets");
            ticket = "";
        }));
        b.end();
        b.card("Your tickets", null);
        if (!wait(b, r)) {
            if (StaffTools.rows(r).isEmpty()) none(b, "None yet.");
            for (JsonElement e : StaffTools.rows(r)) {
                JsonObject o = e.getAsJsonObject();
                boolean open = bool(o, "open"), shown = str(o, "id").equals(openTicket);
                b.add(new Widgets.ActionRow(str(o, "text"), StaffTools.ago(num(o, "at")) + (open ? ", open" : str(o, "kind").equals("help") ? ", closed" : bool(o, "yes") ? ", accepted" : ", denied"), shown ? "Close" : "Open", false,
                        () -> { openTicket = shown ? "" : str(o, "id"); s.requestRebuild(); }));
                if (!shown) continue;
                for (JsonElement m : arr(o, "msgs")) { JsonObject x = m.getAsJsonObject(); none(b, str(x, "n") + (bool(x, "staff") ? " (staff)" : "") + ": " + str(x, "text")); }
                if (open) b.row(box("answer", "Answer", () -> answer, v -> answer = v, 500, Theme.Icon.CHAT), new Widgets.Button(() -> "Send", Theme.Icon.PLAY, true, () -> !answer.isBlank(), () -> {
                    act(s, "ticket_say", args("id", str(o, "id"), "text", answer.trim()), "Sent.", "tickets");
                    answer = "";
                }));
            }
        }
        b.end();
    }
}
