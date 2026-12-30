package vantage.ui;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.PickFile;
import vantage.compat.VScreen;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.remote.Chats;
import vantage.remote.Community;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.tweaks.Screenshots;
import vantage.tweaks.Waypoints;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Friends, chats, party and duels at the right edge of the screen, over the game (2.0.1). Shift + Tab opens it, always at once, also
 * while you sneak; Shift + Tab again, the X or Esc closes it. Tab alone is still Minecraft's list of players.
 *
 * Everything is drawn anew each frame, and what can be clicked is written down while drawing: the last one drawn is on top.
 */
public final class FriendsPanel extends VScreen {
    private static final int WIDE = 315, FOOT = 27, TOP = 86;
    private static final String[] TABS = {"Friends", "Chats", "Party", "Duels"};
    private static final int FRIENDS = 0, CHATS = 1, PARTY = 2, DUELS = 3;

    /** Solid ones: the menu's own are see-through over its glass. */
    private static final int ROW = 0xFF1A2535, HOVER = 0xFF2A3A50, CONTROL = 0xFF34445A;

    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}

    private record Item(Theme.Icon icon, String label, String right, int color, Runnable run) {}

    /** right and bottom of a menu with these lines. */
    private record Menu(int right, int bottom, int w, List<Item> items) {}

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Widgets.TextBox> boxes = new HashMap<>();
    private final Map<String, Runnable> enter = new HashMap<>();
    private final Widget.Ctx ctx = new Widget.Ctx();
    private Gfx g;
    private int mx, my, L, W;
    /** What's drawn now is only seen and clicked inside this. */
    private int clipTop, clipBottom;
    private String tip;
    private Menu menu;
    private boolean emojis;
    private long openedAt = System.currentTimeMillis();
    private ChatFiles.Pic viewing;

    // kept while the game runs, so the panel opens where you left it
    private static int tab;
    private static String shown, writeTo;                       // the chat that's open, or the friend it will be with
    private static String search = "", invite = "", challenge = "", partySay = "", say = "", vsA = "", vsB = "", expanded = "";
    private static JsonObject versus;
    private static String versusError;
    private static final double[] scroll = new double[TABS.length];
    private static final int[] tall = new int[TABS.length];
    private static double chatScroll, groupScroll;
    private static int tileOff;
    private static boolean blockedShown;
    // the page for a new group, or for changing one
    private static boolean grouping;
    private static String groupOf, groupName = "", groupFind = "";
    private static final Set<String> picked = new LinkedHashSet<>();
    private static String note;
    private static long noteAt;
    /** Cards that were used already: "Added", or your own crosshair to go back to. */
    private static final Map<String, String> used = new HashMap<>();
    private static final Set<String> sending = new HashSet<>();
    private static String sure = "";

    private FriendsPanel(Screen parent) {
        super(Component.literal("Friends"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ opening and closing

    private static boolean held;

    private static boolean keys() { return Mc.keyDown(258) && (Mc.keyDown(340) || Mc.keyDown(344)); }

    /** Every tick, and every frame of the game itself and of the panel, so that a quick tap counts too. */
    public static void tick(Minecraft mc) {
        PartyGo.tick();
        poll(mc);
    }

    /** Shift + Tab, in the game or over a menu that has no use for it itself: opens the panel, and closes it. Once for each press, however long. */
    static void poll(Minecraft mc) {
        boolean now = keys(), pressed = now && !held;
        held = now;
        if (!pressed) return;
        Screen s = Mc.screen();
        if (s instanceof FriendsPanel p) { mc.execute(p::onClose); return; }
        boolean fits = s == null ? mc.level != null : s instanceof MenuScreen m && Widgets.TextBox.focused == null || s instanceof Stage st && st.panelFits() || s instanceof PauseScreen || s instanceof TitleScreen;
        if (fits) mc.execute(() -> { if (Mc.screen() == s) open(s); });
    }

    public static void open(Screen parent) {
        if (Hub.blockedAll()) return;
        Widgets.TextBox.focused = null;
        Chats.friendsSoon();
        Chats.soon();
        Community.soon();
        Mc.setScreen(new FriendsPanel(parent instanceof FriendsPanel p ? p.parent : parent));
    }

    /** From a menu, with a tab: 0 friends, 1 chats, 2 party, 3 duels. */
    public static void open(Screen parent, int at) {
        tab = at;
        open(parent);
    }

    @Override public void onClose() {
        held = true;   // the keys may still be down
        Widgets.TextBox.focused = null;
        Mc.setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return parent != null && parent.isPauseScreen(); }

    // ------------------------------------------------------------------ small pieces

    private static void note(String s) {
        note = s;
        noteAt = System.currentTimeMillis();
    }

    private static Consumer<String> said(String ok) { return e -> note(e == null ? ok : e); }

    private boolean over(int x, int y, int w, int h) { return menu == null && !emojis && viewing == null && inClip(x, y, w, h); }

    private boolean inClip(int x, int y, int w, int h) { return Theme.inside(mx, my, x, y, w, h) && my >= clipTop && my < clipBottom; }

    private void hit(int x, int y, int w, int h, Runnable left) { hit(x, y, w, h, left, null); }

    private void hit(int x, int y, int w, int h, Runnable left, Runnable right) {
        int y1 = Math.max(y, clipTop), y2 = Math.min(y + h, clipBottom);
        if (y2 > y1) hits.add(new Hit(x, y1, w, y2 - y1, left, right));
    }

    private void clip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
        g.enableScissor(L - 2, top, L + W + 6, bottom);
    }

    private void unclip() {
        clipTop = 0;
        clipBottom = height;
        g.disableScissor();
    }

    private void text(String s, int x, int y, int color) { Theme.text(g, font, s, x, y, color); }

    private int width(String s) { return Theme.width(font, s); }

    private int button(int x, int y, int w, int h, Theme.Icon icon, String s, boolean primary, boolean can, Runnable run) {
        boolean hot = can && over(x, y, w, h);
        int fill = primary && can ? hot ? Theme.lighten(Theme.accent()) : Theme.accent() : hot ? HOVER : Theme.alpha(ROW, 0xC0);
        Theme.frame(g, x, y, w, h, fill, hot ? Theme.BORDER_HOT : Theme.BORDER);
        int c = !can ? Theme.DIM : primary ? Theme.onAccent() : Theme.TEXT;
        String t = s == null ? "" : Theme.fit(font, s, w - (icon == null ? 8 : 20));
        int in = (icon == null ? 0 : 8) + (icon == null || t.isEmpty() ? 0 : 6) + width(t), at = x + (w - in) / 2;
        if (icon != null) { Theme.icon(g, icon, at, y + (h - 8) / 2, c); at += 14; }
        if (!t.isEmpty()) if (primary && can) Theme.textFlat(g, font, t, at, y + (h - 8) / 2, c); else text(t, at, y + (h - 8) / 2, c);
        if (can) hit(x, y, w, h, run);
        return x + w;
    }

    /** A square with only an icon, 19 wide. */
    private void small(int x, int y, Theme.Icon icon, String what, int color, Runnable run) {
        boolean hot = over(x, y, 19, 19);
        Theme.frame(g, x, y, 19, 19, hot ? HOVER : 0xFF111C2D, hot ? Theme.accent() : Theme.BORDER);
        Theme.icon(g, icon, x + 6, y + 6, color);
        if (hot) tip = what;
        hit(x, y, 19, 19, run);
    }

    private void pill(int right, int y, String s, Runnable run) {
        int w = width(s) + 14;
        button(right - w, y, w, 19, null, s, true, true, run);
    }

    private void head(int y, String s, String n) {
        text(s, L, y, Theme.TEXT);
        if (n != null) text(n, L + width(s) + 7, y, Theme.DIM);
    }

    private void field(String id, String hint, Theme.Icon icon, int max, int x, int y, int w, int h, Supplier<String> get, Consumer<String> set, Runnable onEnter) {
        var b = boxes.computeIfAbsent(id, k -> new Widgets.TextBox("panel." + id, hint, get, set, max, icon));
        enter.put("panel." + id, onEnter);
        b.x = x;
        b.y = y;
        b.w = w;
        b.h = h;
        boolean on = b.on(), hot = over(x, y, w, h);
        Theme.frame(g, x, y, w, h, Theme.alpha(on || hot ? HOVER : ROW, 0xC0), on ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
        int tx = x + 7, ty = y + (h - 8) / 2;
        if (icon != null) { Theme.icon(g, icon, tx, ty, on ? Theme.accentSoft() : Theme.DIM); tx += 14; }
        typed(get.get(), hint, tx, ty, x + w - (id.equals("say") ? 74 : 8) - tx, on);
        hit(x, y, w, h, () -> Widgets.TextBox.focused = "panel." + id);
    }

    private void typed(String t, String hint, int x, int y, int w, boolean on) {
        if (t.isEmpty() && !on) { text(Theme.fit(font, hint, w), x, y, Theme.DIM); return; }
        // the end of what's typed, with the emojis as they'll look
        List<Emoji.Bit> bits = Emoji.split(t);
        int all = Emoji.width(font, bits), at = x - Math.max(0, all - w);
        g.enableScissor(x, y - 2, x + w + 2, y + 10);
        Emoji.line(g, font, bits, at, y, Theme.TEXT, false);
        g.disableScissor();
        if (on && System.currentTimeMillis() / 500 % 2 == 0) g.fill(Math.min(at + all, x + w) + 1, y - 1, Math.min(at + all, x + w) + 2, y + 9, Theme.TEXT);
    }

    private static UUID uuid(String u) { return vantage.badge.Presence.id(u); }

    private void face(String u, String n, int x, int y, int size, boolean on) {
        UUID id = u.isEmpty() ? null : uuid(u);
        if (id == null || u.equals(Chats.me())) You.face(g, font, n, x, y, size);
        else g.face(You.skin(id, n), x, y, size);
        if (!on) g.fill(x, y, x + size, y + size, 0x80101826);
    }

    private static boolean here(String u) {
        var net = Minecraft.getInstance().getConnection();
        UUID id = net == null ? null : uuid(u);
        return id != null && net.getPlayerInfo(id) != null;
    }

    private static String seen(long at) {
        long m = Math.max(1, (System.currentTimeMillis() - at) / 60_000);
        return m < 60 ? Theme.count(m, "minute") + " ago" : m < 48 * 60 && m < 24 * 60 ? Theme.count(m / 60, "hour") + " ago" : Theme.count(m / 1440, "day") + " ago";
    }

    private static String is(Chats.Person p) {
        return !p.on() ? p.seen() > 0 ? "Last seen " + seen(p.seen()) : "Offline" : here(p.u()) ? "On your server" : p.srv().isEmpty() ? "Online" : "On " + p.srv();
    }

    private void menu(int right, int bottom, int w, Item... items) {
        menu = new Menu(right, Math.min(bottom, height - 4), w, List.of(items));
        emojis = false;
    }

    // ------------------------------------------------------------------ drawing

    @Override protected void drawBackground(Gfx g, int mx, int my, float delta) {
        if (Minecraft.getInstance().level == null) drawPanorama(g, delta);
    }

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        poll(Minecraft.getInstance());
        this.g = g;
        this.mx = mx;
        this.my = my;
        hits.clear();
        enter.clear();
        tip = null;
        clipTop = 0;
        clipBottom = height;
        int w0 = Math.min(WIDE, width), slide = 0;
        if (Prefs.Appearance.ANIMATIONS.on()) {
            float t = Math.min(1, (System.currentTimeMillis() - openedAt) / 140f);
            slide = Math.round((1 - t) * (1 - t) * w0);
        }
        int x0 = width - w0 + slide;
        L = x0 + 14;
        W = w0 - 28;
        Chats.look(tab == CHATS && !grouping ? shown : null);
        hit(0, 0, x0, height, this::onClose);   // the game itself
        hit(x0, 0, w0, height, () -> {});
        g.fill(x0, 0, width, height, Theme.alpha(Prefs.Appearance.GLASS.get(), 0xF2));
        g.fillGradient(x0 - 1, 0, x0, height / 2, 0xFF22C3E6, 0xFF62EFC1);
        g.fillGradient(x0 - 1, height / 2, x0, height, 0xFF62EFC1, Theme.accent());
        header();
        if (!Hub.signedIn()) signIn();
        else switch (tab) {
            case FRIENDS -> friends();
            case CHATS -> { if (grouping) group(); else chats(); }
            case PARTY -> party();
            default -> duels();
        }
        footer(x0);
        if (emojis) emojiMenu();
        if (menu != null) drawMenu();
        if (viewing != null) view();
        if (tip != null && menu == null) {
            int tw = width(tip) + 10, tx = Math.max(2, Math.min(width - tw - 2, mx - tw / 2)), ty = my + 14 > height - 18 ? my - 18 : my + 14;
            Theme.frame(g, tx, ty, tw, 15, Theme.POPUP, Theme.BORDER_HOT);
            text(tip, tx + 5, ty + 4, Theme.TEXT);
        }
    }

    private void header() {
        You.face(g, font, L, 13, 30);
        Stage.words(g, font, Theme.fit(font, You.name(), (W - 70) * 2 / 3), L + 38, 14, 1.5f, Theme.TEXT);
        int x = L + 38, y = 33;
        text("Friends can see:", x, y, Theme.DIM);
        x += width("Friends can see:") + 5;
        var o = Prefs.Community.SHOW;
        arrow(x, y, Theme.Icon.LEFT, o, -1);
        String v = o.text();
        text(v, x + 13, y, o.i() == 0 ? Theme.LABEL : Theme.GOOD);
        arrow(x + 18 + width(v), y, Theme.Icon.RIGHT, o, 1);
        button(L + W - 22, 12, 22, 22, Theme.Icon.CLOSE, null, false, true, this::onClose);
        int online = (int) Chats.friends().stream().filter(Chats.Person::on).count(), party = Community.party().size(), asked = (int) Chats.duels().stream().filter(Chats.Duel::asks).count();
        int[] n = {Chats.asks().isEmpty() ? online : Chats.asks().size(), Chats.unread(), Community.asks().isEmpty() ? party : Community.asks().size(), asked};
        boolean[] waits = {!Chats.asks().isEmpty(), n[1] > 0, !Community.asks().isEmpty(), asked > 0};
        int step = (W + 1) / 4;
        for (int i = 0; i < 4; i++) {
            int tx = L + i * step, to = i;
            boolean on = i == tab, hot = over(tx, 54, step - 1, 23);
            if (on || hot) g.fill(tx, 54, tx + step - 1, 77, on ? 0xE02A3A50 : 0x18FFFFFF);
            if (on) g.fill(tx, 75, tx + step - 1, 77, Theme.accent());
            String c = n[i] > 0 ? n[i] > 99 ? "99" : String.valueOf(n[i]) : "";
            int tw = width(TABS[i]), all = tw + (c.isEmpty() ? 0 : 12 + width(c)), at = tx + (step - 1 - all) / 2;
            text(TABS[i], at, 61, on ? 0xFFFFFFFF : Theme.DIM);
            if (!c.isEmpty()) {
                g.fill(at + tw + 5, 59, at + tw + 12 + width(c), 71, waits[i] ? Theme.accent() : 0x1CFFFFFF);
                if (waits[i]) Theme.textFlat(g, font, c, at + tw + 9, 61, Theme.onAccent()); else text(c, at + tw + 9, 61, Theme.TEXT);
            }
            hit(tx, 54, step - 1, 23, () -> { tab = to; Widgets.TextBox.focused = null; sure = ""; });
        }
    }

    private void arrow(int x, int y, Theme.Icon icon, vantage.config.ChoiceOption o, int by) {
        boolean hot = over(x - 3, y - 4, 14, 16);
        Theme.icon(g, icon, x, y, hot ? 0xFFFFFFFF : Theme.accentSoft());
        hit(x - 3, y - 4, 14, 16, () -> {
            o.set(Math.floorMod(o.i() + by, o.names.length));
            Settings.save();
            vantage.badge.Presence.soon();
        });
    }

    private void footer(int x0) {
        int y = height - FOOT;
        if (note != null && System.currentTimeMillis() - noteAt < 5_000) {
            List<String> l = Theme.wrap(font, note, W - 16);
            int h = l.size() * 10 + 8, ny = y - h - 4 - (tab == CHATS && !grouping ? 36 : 0);
            Theme.frame(g, L, ny, W, h, 0xF80B1320, Theme.accent());
            for (int i = 0; i < l.size(); i++) text(l.get(i), L + 8, ny + 5 + i * 10, Theme.TEXT);
            hit(L, ny, W, h, () -> note = null);
        }
        g.fill(x0, y, width, height, 0xA0070C15);
        g.fill(x0, y, width, y + 1, 0x1CFFFFFF);
        String s = "opens and closes this";
        int all = 13 + width("Shift") + 13 + width("Tab") + 18 + width(s), x = x0 + (width - x0 - all) / 2;
        x = key(x, y + 7, "Shift");
        text("+", x + 4, y + 10, Theme.DIM);
        x = key(x + 14, y + 7, "Tab");
        text(s, x + 6, y + 10, Theme.DIM);
    }

    private int key(int x, int y, String s) {
        int w = width(s) + 8;
        Theme.frame(g, x, y, w, 14, 0, 0x50FFFFFF);
        text(s, x + 4, y + 3, Theme.TEXT);
        return x + w;
    }

    private int bottom() { return height - FOOT - 6; }

    private void signIn() {
        List<String> l = Theme.wrap(font, "Not signed in yet: " + Hub.status() + ".", W);
        for (int i = 0; i < l.size(); i++) text(l.get(i), L, TOP + 4 + i * 11, Theme.LABEL);
        button(L, TOP + 12 + l.size() * 11, 110, 23, Theme.Icon.RESET, "Try again", true, true, Hub::signIn);
    }

    private int words(String s, int x, int y, int w, int color) {
        for (String l : Theme.wrap(font, s, w)) { text(l, x, y, color); y += 11; }
        return y;
    }

    /** The bar at the right edge when there's more than fits. */
    private void bar(int top, int bottom, int content, double at) {
        int see = bottom - top;
        if (content <= see) return;
        int h = Math.max(16, see * see / content), y = top + (int) ((see - h) * at / (content - see));
        g.fill(L + W + 3, top, L + W + 5, bottom, 0x18FFFFFF);
        g.fill(L + W + 3, y, L + W + 5, y + h, Theme.accent());
    }

    // ------------------------------------------------------------------ Friends

    private void friends() {
        Runnable add = () -> {
            if (search.isBlank()) return;
            String n = search.strip();
            search = "";
            Chats.run("friend_add", Hub.args("player", n), said("Sent to " + n + "."));
        };
        field("search", "Search or add a player", Theme.Icon.SEARCH, 16, L, TOP, W - 75, 23, () -> search, v -> search = v.strip(), add);
        button(L + W - 71, TOP, 71, 23, Theme.Icon.PLUS, "Add", false, !search.isEmpty(), add);
        int top = TOP + 31, end = bottom(), y = top - (int) scroll[FRIENDS];
        clip(top, end);
        if (Chats.friendsError() != null) y = words("Couldn't load your friends: " + Chats.friendsError() + ".", L, y, W, Theme.WARN) + 6;
        String find = search.toLowerCase(Locale.ROOT);
        for (Chats.Person p : Chats.asks()) {
            request(y, p.u(), p.n(), "Wants to be your friend", () -> Chats.run("friend_add", Hub.args("player", p.n()), said("You and " + p.n() + " are friends now.")),
                    () -> Chats.run("friend_remove", Hub.args("u", p.u()), said("Said no.")));
            y += 41;
        }
        List<Chats.Person> all = Chats.friends().stream().filter(p -> p.n().toLowerCase(Locale.ROOT).contains(find)).toList();
        long on = all.stream().filter(Chats.Person::on).count();
        if (all.isEmpty()) {
            y = words(!Chats.friendsKnown() ? "Loading..." : Chats.friends().isEmpty() ? "No friends yet. Type the name of someone who uses Overglow and press Add." : "No friend with that name. Add sends them a friend request.", L, y + 4, W, Theme.LABEL) + 4;
        }
        if (on > 0) { head(y, "Online", String.valueOf(on)); y += 14; }
        for (Chats.Person p : all) if (p.on()) y = online(p, y);
        if (all.size() > on) { head(y + 5, "Offline", String.valueOf(all.size() - on)); y += 18; }
        for (Chats.Person p : all) if (!p.on()) y = offline(p, y);
        if (!Chats.blocked().isEmpty() && find.isEmpty()) {
            int hy = y + 8;
            head(hy, "Blocked", String.valueOf(Chats.blocked().size()));
            Theme.icon(g, blockedShown ? Theme.Icon.UP : Theme.Icon.DOWN, L + W - 14, hy, Theme.DIM);
            hit(L, hy - 4, W, 16, () -> blockedShown = !blockedShown);
            y = hy + 14;
            if (blockedShown) for (Chats.Person p : Chats.blocked()) {
                face(p.u(), p.n(), L + 6, y + 5, 17, false);
                text(p.n(), L + 30, y + 10, Theme.LABEL);
                int w = width("Unblock") + 14;
                button(L + W - w - 6, y + 4, w, 19, null, "Unblock", false, true, () -> Chats.run("unblock", Hub.args("u", p.u()), said(p.n() + " can reach you again.")));
                y += 29;
            }
        }
        unclip();
        end(FRIENDS, top, end, y + (int) scroll[FRIENDS] - top);
    }

    private void end(int tab, int top, int bottom, int content) {
        tall[tab] = Math.max(0, content - (bottom - top));
        scroll[tab] = Math.max(0, Math.min(scroll[tab], tall[tab]));
        bar(top, bottom, content, scroll[tab]);
    }

    private void request(int y, String u, String n, String what, Runnable yes, Runnable no) {
        Theme.frame(g, L, y, W, 31, Theme.alpha(Theme.accent(), 0x24), Theme.alpha(Theme.accent(), 0x90));
        face(u, n, L + 6, y + 6, 19, true);
        text(Theme.fit(font, n, 120), L + 32, y + 6, Theme.TEXT);
        text(Theme.fit(font, what, W - 130), L + 32, y + 18, Theme.accentSoft());
        small(L + W - 25, y + 6, Theme.Icon.CLOSE, "No", Theme.TEXT, no);
        pill(L + W - 29, y + 6, "Accept", yes);
    }

    private void chatWith(Chats.Person p) {
        Chats.Room r = Chats.with(p.u());
        shown = r == null ? null : r.id();
        writeTo = p.u();
        tab = CHATS;
        grouping = false;
        chatScroll = 0;
        Widgets.TextBox.focused = "panel.say";
    }

    private int online(Chats.Person p, int y) {
        boolean open = expanded.equals(p.u()), hot = over(L, y, W, 36);
        Theme.frame(g, L, y, W, 36, Theme.alpha(hot ? HOVER : ROW, 0x90), open ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
        hit(L, y, W, 36, () -> expanded = open ? "" : p.u(), () -> expanded = open ? "" : p.u());
        face(p.u(), p.n(), L + 6, y + 8, 20, true);
        int x = L + W - 26;
        small(x, y + 8, open ? Theme.Icon.UP : Theme.Icon.DOWN, open ? "Less" : "More", Theme.TEXT, () -> expanded = open ? "" : p.u());
        small(x -= 23, y + 8, Theme.Icon.SWORDS, "Challenge to a duel", Theme.TEXT, () -> duel(p.n()));
        small(x -= 23, y + 8, Theme.Icon.PEOPLE, "Invite to your party", Theme.TEXT, () -> invite(p.n()));
        small(x -= 23, y + 8, Theme.Icon.CHAT, "Chat", Theme.TEXT, () -> chatWith(p));
        if (!p.srv().isEmpty() && !here(p.u())) { pill(x - 4, y + 8, "Join", () -> Community.join(p.srv())); x -= width("Join") + 18; }
        text(Theme.fit(font, p.n(), x - L - 40), L + 33, y + 8, Theme.TEXT);
        text(Theme.fit(font, is(p), x - L - 40), L + 33, y + 20, Theme.GOOD);
        y += 36;
        if (open) y = more(p, y);
        return y + 4;
    }

    private int offline(Chats.Person p, int y) {
        boolean open = expanded.equals(p.u()), hot = over(L, y, W, 27);
        if (hot) g.fill(L, y, L + W, y + 27, 0x10FFFFFF);
        g.fill(L, y + 26, L + W, y + 27, 0x10FFFFFF);
        hit(L, y, W, 27, () -> expanded = open ? "" : p.u(), () -> expanded = open ? "" : p.u());
        face(p.u(), p.n(), L + 6, y + 5, 17, false);
        Theme.icon(g, open ? Theme.Icon.UP : Theme.Icon.DOWN, L + W - 14, y + 10, Theme.DIM);
        String s = p.seen() > 0 ? "Last seen " + seen(p.seen()) : "";
        Theme.right(g, font, s, L + W - 21, y + 10, Theme.DIM);
        text(Theme.fit(font, p.n(), W - 60 - width(s)), L + 30, y + 10, Theme.LABEL);
        return open ? more(p, y + 27) + 2 : y + 29;
    }

    /** Under a friend you clicked: your fights against them, their tier, and what else you can do. */
    private int more(Chats.Person p, int y) {
        boolean chat = !p.on();
        int h = chat ? 74 : 52;
        Theme.frame(g, L, y, W, h, Theme.alpha(Theme.accent(), 0x1C), Theme.accent());
        var o = Store.byName(p.n());
        int[] wl = o == null ? new int[]{0, 0} : Store.recordAgainst(o);
        text("Your fights", L + 9, y + 14, Theme.DIM);
        text(wl[0] + wl[1] == 0 ? "None yet" : wl[0] + " won, " + wl[1] + " lost", L + 9, y + 29, Theme.TEXT);
        text("Tier", L + 105, y + 14, Theme.DIM);
        text(p.tier().isEmpty() ? "None yet" : p.tier(), L + 105, y + 29, Theme.TEXT);
        int bw = Math.max(width("Remove"), width("Compare")) + 28, x = L + W - bw - 8, by = y + 6;
        if (chat) { button(x, by, bw, 18, Theme.Icon.CHAT, "Chat", false, true, () -> chatWith(p)); by += 22; }
        button(x, by, bw, 18, Theme.Icon.SWAP, "Compare", false, true, () -> { tab = DUELS; vsA = ""; vsB = p.n(); compare(); });
        String k = "remove:" + p.u();
        button(x, by + 22, bw, 18, Theme.Icon.TRASH, sure.equals(k) ? "Sure?" : "Remove", false, true, () -> {
            if (!sure.equals(k)) { sure = k; return; }
            sure = "";
            Chats.run("friend_remove", Hub.args("u", p.u()), said(p.n() + " isn't your friend any more."));
        });
        return y + h;
    }

    private static void invite(String n) {
        Live.act("party_invite", Hub.args("player", n), r -> {
            note(r.has("error") ? "Couldn't invite " + n + ": " + r.get("error").getAsString() + "." : "Invited " + n + " to your party.");
            if (!r.has("error")) Community.joined();
        });
    }

    private static void duel(String n) { Chats.run("duel", Hub.args("player", n), said("Challenged " + n + " to a duel.")); }

    // ------------------------------------------------------------------ Chats

    /** One message as it's drawn: how high it is, and drawing it at a y. */
    private record Block(int h, java.util.function.IntConsumer draw) {}

    private void chats() {
        List<Chats.Room> rooms = Chats.rooms();
        if (writeTo != null && shown == null) { Chats.Room r = Chats.with(writeTo); if (r != null) shown = r.id(); }
        if (shown != null && Chats.room(shown) == null && Chats.works() && !rooms.isEmpty() && !sending.contains(shown)) shown = null;
        if (shown == null && writeTo == null && !rooms.isEmpty()) shown = rooms.get(0).id();
        tiles(rooms);
        Chats.Room r = shown == null ? null : Chats.room(shown);
        Chats.Person to = r != null ? r.group() ? null : friendly(r.other()) : writeTo == null ? null : Chats.friend(writeTo);
        int y = TOP + 52;
        if (Chats.roomsError() != null) { words(Chats.tooOld() ? "Chats aren't on yet. " + Chats.roomsError() : "Couldn't load your chats: " + Chats.roomsError() + ".", L, y + 4, W, Theme.LABEL); return; }
        if (r == null && to == null) {
            words(!Chats.works() ? "Loading..." : "No chats yet. Pick a friend to write to, or press New to make a group.", L, y + 4, W, Theme.LABEL);
            return;
        }
        draft(r != null && r.group() ? r.id() : to.u());
        String name = r != null ? r.title() : to.n();
        // who it's with
        if (r != null && r.group()) four(r, L + 6, y + 6, 20); else face(to.u(), to.n(), L + 6, y + 6, 20, to.on());
        text(Theme.fit(font, name, W - 110), L + 33, y + 6, Theme.TEXT);
        text(Theme.fit(font, r != null && r.group() ? r.m().size() + " players, " + r.m().stream().filter(Chats.Person::on).count() + " online" : is(to), W - 110), L + 33, y + 18, r != null && r.group() || !to.on() ? Theme.DIM : Theme.GOOD);
        int x = L + W - 25;
        small(x, y + 7, Theme.Icon.DOWN, "More", Theme.TEXT, () -> chatMenu(r, to, y + 28));
        if (r == null || !r.group()) {
            small(x - 23, y + 7, Theme.Icon.SWORDS, "Challenge to a duel", Theme.TEXT, () -> duel(to.n()));
            small(x - 46, y + 7, Theme.Icon.PEOPLE, "Invite to your party", Theme.TEXT, () -> invite(to.n()));
        } else small(x - 23, y + 7, Theme.Icon.PEOPLE, "Players and name", Theme.TEXT, () -> edit(r));
        g.fill(L, y + 33, L + W, y + 34, 0x1CFFFFFF);
        int bar = height - FOOT - 35, top = y + 35, end = bar - 5;
        messages(r, to, top, end);
        // the message bar
        Runnable send = () -> send(r, to);
        int bw = W - 31;
        field("say", "Message " + name, null, 256, L, bar, bw, 25, () -> say, v -> say = v, send);
        barButton(L + bw - 63, bar + 4, menu != null && menu.w == 153, Theme.Icon.ATTACH, "Share something", () -> shareMenu(r, to, bar - 3));
        barButton(L + bw - 42, bar + 4, menu != null && menu.w == 152, Theme.Icon.PICTURE, "Send a picture", () -> pictureMenu(r, to, bar - 3));
        barButton(L + bw - 21, bar + 4, emojis, null, "Emojis", () -> { emojis = !emojis; menu = null; });
        boolean can = !say.isBlank(), hot = can && over(L + W - 27, bar, 27, 25);
        Theme.frame(g, L + W - 27, bar, 27, 25, hot ? Theme.lighten(Theme.accent()) : Theme.accent(), Theme.BORDER);
        Theme.icon(g, Theme.Icon.GO, L + W - 17, bar + 8, Theme.onAccent());
        hit(L + W - 27, bar, 27, 25, send);
    }

    private void barButton(int x, int y, boolean on, Theme.Icon icon, String what, Runnable run) {
        boolean hot = over(x, y, 18, 18);
        g.fill(x, y, x + 18, y + 18, on ? Theme.alpha(Theme.accent(), 0x50) : hot ? 0x28FFFFFF : 0x10FFFFFF);
        if (icon == null) Emoji.draw(g, 0, x + 3, y + 3, 12); else Theme.icon(g, icon, x + 5, y + 5, on ? 0xFFFFFFFF : Theme.accentSoft());
        if (hot) tip = what;
        hit(x, y, 18, 18, run);
    }

    /** The friends list knows more about them (their server, last seen) than the chat does. */
    private static Chats.Person friendly(Chats.Person p) {
        Chats.Person f = Chats.friend(p.u());
        return f == null ? p : f;
    }

    private void four(Chats.Room r, int x, int y, int size) {
        int s = size / 2 - 1, i = 0;
        for (Chats.Person p : r.m()) {
            if (i == 4) break;
            face(p.u(), p.n(), x + i % 2 * (s + 1), y + i / 2 * (s + 1), s, true);
            i++;
        }
    }

    private void tiles(List<Chats.Room> rooms) {
        int fit = 5;
        List<Object> l = new ArrayList<>(rooms);
        if (shown == null && writeTo != null) { Chats.Person p = Chats.friend(writeTo); if (p != null) l.add(0, p); }
        tileOff = Math.max(0, Math.min(tileOff, l.size() - fit));
        for (int i = 0; i < Math.min(fit, l.size() - tileOff); i++) {
            Object o = l.get(i + tileOff);
            Chats.Room r = o instanceof Chats.Room x ? x : null;
            Chats.Person p = r == null ? (Chats.Person) o : r.group() ? null : friendly(r.other());
            int x = L + i * 48;
            boolean on = r == null || r.id().equals(shown), hot = over(x, TOP, 44, 46);
            Theme.frame(g, x, TOP, 44, 46, on ? Theme.alpha(Theme.accent(), 0x38) : hot ? 0xB0213047 : 0x901A2535, on ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
            if (p == null) four(r, x + 11, TOP + 6, 22); else face(p.u(), p.n(), x + 11, TOP + 5, 21, p.on());
            Theme.centered(g, font, Theme.fit(font, r == null ? p.n() : r.title(), 41), x + 22, TOP + 33, on ? 0xFFFFFFFF : Theme.DIM);
            if (r != null && r.unread() > 0) {
                String n = String.valueOf(r.unread());
                int w = width(n) + 8;
                g.fill(x + 46 - w, TOP - 3, x + 46, TOP + 9, r.mute() ? CONTROL : Theme.accent());
                Theme.textFlat(g, font, n, x + 50 - w, TOP - 1, r.mute() ? Theme.LABEL : Theme.onAccent());
            }
            if (hot) tip = r == null ? p.n() : r.title();
            hit(x, TOP, 44, 46, () -> { shown = r == null ? null : r.id(); writeTo = r == null ? p.u() : null; chatScroll = 0; });
        }
        int x = L + 240, w = W - 240;
        boolean hot = over(x, TOP, w, 46);
        dashed(x, TOP, w, 46, Theme.alpha(Theme.accent(), hot ? 0xFF : 0x90));
        Stage.icon(g, Theme.Icon.PLUS, x + w / 2f, TOP + 15, 2, Theme.accentSoft());
        Theme.centered(g, font, "New", x + w / 2, TOP + 31, Theme.accentSoft());
        hit(x, TOP, w, 46, () -> { grouping = true; groupOf = null; groupName = ""; groupFind = ""; picked.clear(); groupScroll = 0; });
    }

    private void dashed(int x, int y, int w, int h, int c) {
        for (int i = 0; i < w; i += 6) { g.fill(x + i, y, Math.min(x + w, x + i + 4), y + 1, c); g.fill(x + i, y + h - 1, Math.min(x + w, x + i + 4), y + h, c); }
        for (int i = 0; i < h; i += 6) { g.fill(x, y + i, x + 1, Math.min(y + h, y + i + 4), c); g.fill(x + w - 1, y + i, x + w, Math.min(y + h, y + i + 4), c); }
    }

    private static String day(long at) {
        ZonedDateTime t = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault());
        LocalDate d = t.toLocalDate(), now = LocalDate.now();
        String clock = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).format(t);
        return (d.equals(now) ? "Today" : d.equals(now.minusDays(1)) ? "Yesterday" : DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH).format(t)) + ", " + clock;
    }

    private void messages(Chats.Room r, Chats.Person to, int top, int end) {
        List<Block> blocks = new ArrayList<>();
        List<Chats.Line> lines = r == null ? List.of() : Chats.lines(r.id());
        Chats.Line before = null;
        String me = Chats.me();
        for (Chats.Line l : lines) {
            if (before == null || l.at() - before.at() > 20 * 60_000L) {
                String d = day(l.at());
                blocks.add(new Block(13, y -> text(d, L + 22, y + 1, Theme.DIM)));
            }
            boolean mine = l.u().equals(me);
            if (l.is("sys")) {
                List<String> s = Theme.wrap(font, l.t(), W - 20);
                blocks.add(new Block(s.size() * 11 + 4, y -> { for (int i = 0; i < s.size(); i++) Theme.centered(g, font, s.get(i), L + W / 2, y + 2 + i * 11, Theme.DIM); }));
            } else {
                if (r.group() && !mine && (before == null || !before.u().equals(l.u()) || before.is("sys"))) blocks.add(new Block(11, y -> text(l.n(), L + 22, y + 1, Theme.accentSoft())));
                blocks.add(block(r, l, mine));
            }
            before = l;
        }
        if (to != null) for (Chats.Duel d : Chats.duels()) if (d.asks() && d.opp().equalsIgnoreCase(to.n())) blocks.add(new Block(56, y -> {
            face(to.u(), to.n(), L, y + 3, 16, true);
            card(L + 22, y, 185, 52);
            text(Theme.fit(font, d.opp() + " invites you to a duel", 170), L + 31, y + 9, Theme.TEXT);
            button(L + 31, y + 24, 60, 20, null, "Accept", true, true, () -> answer(d, true));
            button(L + 96, y + 24, 45, 20, null, "No", false, true, () -> answer(d, false));
        }));
        clip(top, end);
        if (blocks.isEmpty()) {
            if (r == null) words("Say hi to " + to.n() + ". Messages stay for 30 days, also while they're offline.", L, top + 6, W, Theme.LABEL);
            else if (!Chats.loaded(r.id())) text("Loading...", L, top + 6, Theme.LABEL);
        }
        int all = 4;
        for (Block b : blocks) all += b.h;
        int see = end - top, most = Math.max(0, all - see);
        chatScroll = Math.max(0, Math.min(chatScroll, most));
        int y = all < see ? top + 4 : end - all + 4 + (int) chatScroll;
        for (Block b : blocks) {
            if (y + b.h > top && y < end) b.draw.accept(y);
            y += b.h;
        }
        unclip();
        bar(top, end, all, most - chatScroll);
    }

    private void card(int x, int y, int w, int h) {
        Theme.gradientBox(g, x, y, w, h, Theme.alpha(Theme.accent(), 0x50), 0x3062EFC1);
        Theme.frame(g, x, y, w, h, 0, Theme.accent());
    }

    private Block block(Chats.Room r, Chats.Line l, boolean mine) {
        Runnable more = mine ? () -> menu(L + W, my + 26, 100, copy(l)) : () -> menu(Math.min(L + W, L + 172), my + 46, 100, copy(l), report(r, l));
        if (l.is("pic")) return picture(r, l, mine);
        if (!l.k().isEmpty()) return shared(r, l, mine, more);
        List<Integer> big = Emoji.only(l.t());
        if (big != null) {
            int w = big.size() * 23 + 11;
            return new Block(29, y -> {
                int x = bubble(l, mine, y, w, 25, more);
                for (int i = 0; i < big.size(); i++) Emoji.draw(g, big.get(i), x + 9 + i * 23, y + 5, 16);
            });
        }
        var t = Emoji.wrap(font, l.t(), W - 22 - 44);
        int tw = 0;
        for (var line : t) tw = Math.max(tw, Emoji.width(font, line));
        int w = tw + 15, h = t.size() * 10 + 12;
        return new Block(h + 4, y -> {
            int x = bubble(l, mine, y, w, h, more);
            for (int i = 0; i < t.size(); i++) Emoji.line(g, font, t.get(i), x + 7, y + 7 + i * 10, mine ? Theme.onAccent() : Theme.TEXT, mine);
        });
    }

    /** The box of a message; gives its left. */
    private int bubble(Chats.Line l, boolean mine, int y, int w, int h, Runnable more) {
        int x = mine ? L + W - w : L + 22;
        if (!mine) face(l.u(), l.n(), L, y + 3, 16, true);
        boolean hot = over(x, y, w, h);
        Theme.frame(g, x, y, w, h, mine ? Theme.accent() : hot ? 0xA02A3A50 : 0x80223047, mine ? Theme.mix(Theme.accent(), 0xFFFFFFFF, 0.45f) : Theme.BORDER);
        if (hot) tip = day(l.at());
        hit(x, y, w, h, more, more);
        return x;
    }

    private Item copy(Chats.Line l) {
        return new Item(Theme.Icon.COPY, "Copy", null, Theme.TEXT, () -> Minecraft.getInstance().keyboardHandler.setClipboard(l.t().isEmpty() ? Chats.what(l.k(), "") : l.t()));
    }

    private Item report(Chats.Room r, Chats.Line l) {
        return new Item(Theme.Icon.FLAG, "Report", null, Theme.BAD, () -> Chats.run("chat_report", Hub.args("id", r.id(), "line", l.id()), e -> {
            if (e == null) Chats.hide(r.id(), l.id());
            note(e == null ? "Reported to the Overglow team, and hidden for you." : e);
        }));
    }

    private Block picture(Chats.Room r, Chats.Line l, boolean mine) {
        double pw = Math.max(1, Live.num(l.d(), "w")), ph = Math.max(1, Live.num(l.d(), "h")), k = Math.min(180 / pw, 130 / ph);
        int w = Math.max(24, (int) Math.round(pw * k)), h = Math.max(16, (int) Math.round(ph * k));
        return new Block(h + 5, y -> {
            int x = mine ? L + W - w : L + 22;
            if (!mine) face(l.u(), l.n(), L, y + 3, 16, true);
            ChatFiles.Pic p = ChatFiles.pic(l);
            boolean hot = over(x, y, w, h);
            Theme.frame(g, x, y, w, h, 0xFF111C2D, hot ? Theme.accent() : 0x30FFFFFF);
            if (p.id != null) g.blit(p.id, x + 1, y + 1, w - 2, h - 2, 0, 0, p.w, p.h, p.w, p.h, 0xFFFFFFFF);
            else {
                String s = p.error == null ? "Loading..." : p.error;
                int ty = y + h / 2 - 4;
                for (String line : Theme.wrap(font, s, w - 8)) { Theme.centered(g, font, line, x + w / 2, ty, Theme.DIM); ty += 10; }
            }
            List<Item> can = new ArrayList<>();
            if (p.id != null) {
                can.add(new Item(Theme.Icon.EYE, "Open", null, Theme.TEXT, () -> viewing = p));
                can.add(new Item(Theme.Icon.SAVE, "Save", null, Theme.TEXT, () -> note(ChatFiles.save(p))));
            }
            if (!mine) can.add(report(r, l));
            if (!can.isEmpty()) {
                Runnable open = () -> menu(mine ? x - 4 : Math.min(L + W, x + w + 85), y + 8 + 21 * can.size(), 80, can.toArray(new Item[0]));
                hit(x, y, w, h, open, open);
            }
        });
    }

    /** A HUD profile, crosshair, replay or place. */
    private Block shared(Chats.Room r, Chats.Line l, boolean mine, Runnable more) {
        String key = r.id() + ":" + l.id(), is = used.get(key), name, sub, act;
        Theme.Icon icon;
        Runnable run;
        switch (l.k()) {
            case "hud" -> {
                icon = Theme.Icon.HUD;
                name = Live.str(l.d(), "name");
                sub = "HUD profile, " + Theme.count(Live.num(l.d(), "mods"), "mod");
                act = is != null ? null : "Add";
                run = () -> Chats.fetch(l, d -> { note(ChatFiles.addHud(name, d)); used.put(key, "Added"); }, e -> note("Couldn't get it: " + e + "."));
            }
            case "cross" -> {
                icon = Theme.Icon.CROSSHAIR;
                name = (mine ? "Your" : l.n() + "'s") + " crosshair";
                sub = is == null ? "Use it, and go back if you don't like it" : "You're using it";
                act = is == null ? "Use" : "Undo";
                run = () -> {
                    String had = ChatFiles.useCrosshair(is == null ? Live.str(l.d(), "code") : is);
                    if (had == null) note("That crosshair can't be read.");
                    else if (is == null) used.put(key, had); else used.remove(key);
                };
            }
            case "replay" -> {
                icon = Theme.Icon.REC;
                String res = Live.str(l.d(), "res");
                name = "Fight against " + Live.str(l.d(), "name");
                sub = "3D replay" + (res.equals("WIN") ? ", " + (mine ? "you" : l.n()) + " won" : res.equals("LOSS") ? ", " + (mine ? "you" : l.n()) + " lost" : "");
                act = Minecraft.getInstance().level == null ? null : "Watch";
                run = () -> { note("Loading the replay..."); Chats.fetch(l, d -> vantage.remote.SharedReplays.show(Live.str(l.d(), "f"), Hub.args("data", d), e -> note(e)), e -> note("Couldn't get it: " + e + ".")); };
            }
            case "where" -> {
                icon = Theme.Icon.MAP;
                String srv = Live.str(l.d(), "srv"), dim = Live.str(l.d(), "dim");
                name = Live.num(l.d(), "x") + ", " + Live.num(l.d(), "y") + ", " + Live.num(l.d(), "z");
                sub = Waypoints.dimensionName(dim) + (srv.isEmpty() ? "" : " on " + srv);
                act = is != null || Waypoints.where() == null ? null : "Waypoint";
                run = () -> {
                    var p = new Waypoints.Point();
                    p.name = l.n();
                    p.x = (int) Live.num(l.d(), "x");
                    p.y = (int) Live.num(l.d(), "y");
                    p.z = (int) Live.num(l.d(), "z");
                    p.dimension = dim;
                    note(Waypoints.add(p) == null ? "Join a world first." : "Added to your waypoints here.");
                    used.put(key, "Added");
                };
            }
            default -> { icon = Theme.Icon.PAGE; name = l.n(); sub = "This needs a newer Overglow"; act = null; run = () -> {}; }
        }
        int w = 200;
        return new Block(38, y -> {
            int x = mine ? L + W - w : L + 22;
            if (!mine) face(l.u(), l.n(), L, y + 3, 16, true);
            card(x, y, w, 34);
            hit(x, y, w, 34, more, more);
            Stage.icon(g, icon, x + 15, y + 17, 2, Theme.accentSoft());
            String right = mine ? "Sent" : act != null ? act : is != null ? is : "";
            int rw = right.isEmpty() ? 0 : width(right) + 14;
            text(Theme.fit(font, name, w - 38 - rw), x + 30, y + 8, Theme.TEXT);
            text(Theme.fit(font, sub, w - 38 - rw), x + 30, y + 20, Theme.DIM);
            if (!mine && act != null) button(x + w - rw - 5, y + 8, rw, 18, null, act, true, true, run);
            else if (!right.isEmpty()) Theme.right(g, font, right, x + w - 8, y + 13, Theme.DIM);
        });
    }

    /** What you began to write stays with the chat you wrote it in. */
    private static final Map<String, String> drafts = new HashMap<>();
    private static String sayTo = "";

    private static void draft(String to) {
        if (to.equals(sayTo)) return;
        drafts.put(sayTo, say);
        say = Objects.requireNonNullElse(drafts.remove(to), "");
        sayTo = to;
    }

    private void send(Chats.Room r, Chats.Person to) {
        String t = say.strip();
        if (t.isEmpty()) return;
        say = "";
        chatScroll = 0;
        Chats.say(r, to == null ? null : to.u(), Hub.args("text", t), (e, id) -> {
            if (e == null) { sent(id); return; }
            note(e);
            if (say.isEmpty()) say = t;   // nothing you wrote is lost
        });
    }

    private void sent(String id) {
        if (shown == null && id != null) { shown = id; sending.add(id); }
        chatScroll = 0;
    }

    private void file(Chats.Room r, Chats.Person to, JsonObject what) {
        if (what == null) { note("There's nothing to send."); return; }
        note("Sending...");
        Chats.file(r, to == null ? null : to.u(), what, (e, id) -> { note(e == null ? null : e); if (e == null) sent(id); });
    }

    private void picture(Chats.Room r, Chats.Person to, Path from) {
        note("Sending the picture...");
        ChatFiles.picture(from, o -> file(r, to, o), FriendsPanel::note);
    }

    private void chatMenu(Chats.Room r, Chats.Person to, int y) {
        List<Item> l = new ArrayList<>();
        if (r != null) {
            l.add(new Item(Theme.Icon.MUTE, r.mute() ? "Unmute this chat" : "Mute this chat", null, Theme.TEXT, () -> Chats.run("chat_set", Hub.args("id", r.id(), "mute", !r.mute()), said(r.mute() ? "You hear from this chat again." : "This chat is quiet now."))));
            if (r.group()) l.add(new Item(Theme.Icon.PEOPLE, "Players and name", null, Theme.TEXT, () -> edit(r)));
            l.add(new Item(Theme.Icon.FLAG, "Report to staff", null, Theme.TEXT, () -> Chats.run("chat_report", Hub.args("id", r.id()), said("Reported to the Overglow team. They see the last messages."))));
        }
        if (r != null && r.group()) l.add(new Item(Theme.Icon.LEAVE, "Leave the group", null, Theme.BAD, () -> Chats.run("chat_set", Hub.args("id", r.id(), "leave", true), e -> {
            note(e == null ? "You left " + r.name() + "." : e);
            if (e == null) { Chats.forget(r.id()); shown = null; }
        })));
        else l.add(new Item(Theme.Icon.BLOCK, "Block " + to.n(), null, Theme.BAD, () -> Chats.run("block", Hub.args("u", to.u(), "n", to.n()), e -> {
            note(e == null ? to.n() + " can't write to you, invite you or add you any more. Unblock them at the end of the friends list." : e);
            if (e == null) { shown = writeTo = null; if (r != null) Chats.forget(r.id()); }
        })));
        menu(L + W, y + 8 + 21 * l.size(), 124, l.toArray(new Item[0]));
    }

    private void shareMenu(Chats.Room r, Chats.Person to, int y) {
        String u = to == null ? null : to.u();
        menu(L + W - 31, y, 153, new Item(Theme.Icon.HUD, "This HUD profile", Theme.fit(font, vantage.config.Profiles.active(), 45), Theme.TEXT, () -> file(r, to, ChatFiles.hud())),
                new Item(Theme.Icon.CROSSHAIR, "Your crosshair", null, Theme.TEXT, () -> Chats.say(r, u, Hub.args("k", "cross", "code", ChatFiles.crosshair()), (e, id) -> { if (e != null) note(e); else sent(id); })),
                new Item(Theme.Icon.REC, "A replay", null, Theme.TEXT, () -> replayMenu(r, to, y)),
                new Item(Theme.Icon.MAP, "Where you are", null, Theme.TEXT, () -> {
                    JsonObject w = ChatFiles.where();
                    if (w == null) note("You're not in a world."); else Chats.say(r, u, w, (e, id) -> { if (e != null) note(e); else sent(id); });
                }));
    }

    private void replayMenu(Chats.Room r, Chats.Person to, int y) {
        List<Item> l = new ArrayList<>();
        for (FightRecord f : Store.fights().stream().filter(FightRecord::has3d).sorted((a, b) -> Long.compare(b.start, a.start)).limit(8).toList())
            l.add(new Item(Theme.Icon.REC, Theme.fit(font, f.opponent, 90), (f.result == FightRecord.WIN ? "Won " : f.result == FightRecord.LOSS ? "Lost " : "") + Theme.ago(f.start), Theme.TEXT, () -> {
                note("Packing the replay...");
                ChatFiles.replay(f, o -> file(r, to, o), FriendsPanel::note);
            }));
        if (l.isEmpty()) note("You have no fights with a 3D replay yet."); else menu(L + W - 31, y, 200, l.toArray(new Item[0]));
    }

    private void pictureMenu(Chats.Room r, Chats.Person to, int y) {
        List<Item> l = new ArrayList<>();
        List<String> last = Screenshots.newest(1);
        if (!last.isEmpty()) {
            Path f = Screenshots.folder().resolve(last.get(0));
            l.add(new Item(Theme.Icon.PICTURE, "Newest screenshot", Theme.ago(f.toFile().lastModified()).replace(" ago", ""), Theme.TEXT, () -> picture(r, to, f)));
        }
        l.add(new Item(Theme.Icon.UPLOAD, "Pick a picture", null, Theme.TEXT, () -> PickFile.picture("Pick a picture to send", p -> Minecraft.getInstance().execute(() -> picture(r, to, p)), s -> Minecraft.getInstance().execute(() -> note(s)))));
        menu(L + W - 31, y, 152, l.toArray(new Item[0]));
    }

    @Override public void onFilesDrop(List<Path> files) {
        if (tab != CHATS || grouping || files.isEmpty()) return;
        Chats.Room r = shown == null ? null : Chats.room(shown);
        Chats.Person to = r != null ? r.group() ? null : r.other() : writeTo == null ? null : Chats.friend(writeTo);
        if (r != null || to != null) picture(r, to, files.get(0));
    }

    private void drawMenu() {
        Menu m = menu;
        int h = 8 + 21 * m.items.size(), x = Math.max(4, m.right - m.w), y = Math.max(4, m.bottom - h);
        hit(0, 0, width, height, () -> menu = null, () -> menu = null);
        Theme.frame(g, x, y, m.w, h, 0xF80B1320, Theme.accent());
        for (int i = 0; i < m.items.size(); i++) {
            Item it = m.items.get(i);
            int iy = y + 4 + i * 21;
            boolean hot = Theme.inside(mx, my, x + 1, iy, m.w - 2, 21);
            if (hot) g.fill(x + 1, iy, x + m.w - 1, iy + 21, 0x18FFFFFF);
            Theme.icon(g, it.icon, x + 8, iy + 7, it.color == Theme.TEXT ? Theme.accentSoft() : it.color);
            text(it.label, x + 22, iy + 7, it.color);
            if (it.right != null) Theme.right(g, font, it.right, x + m.w - 8, iy + 7, Theme.DIM);
            hit(x, iy, m.w, 21, () -> { if (menu == m) menu = null; it.run.run(); });
        }
    }

    private void emojiMenu() {
        int w = 168, h = 81, x = L + W - w, y = height - FOOT - 35 - 4 - h;
        hit(0, 0, width, height, () -> emojis = false);
        Theme.frame(g, x, y, w, h, 0xF80B1320, Theme.accent());
        hit(x, y, w, h, () -> {});
        for (int i = 0; i < Emoji.COUNT; i++) {
            int ex = x + 12 + i % 5 * 31, ey = y + 9 + i / 5 * 23, at = i;
            if (Theme.inside(mx, my, ex - 4, ey - 3, 24, 22)) g.fill(ex - 4, ey - 3, ex + 20, ey + 19, 0x28FFFFFF);
            Emoji.draw(g, i, ex, ey, 16);
            hit(ex - 4, ey - 3, 24, 22, () -> {   // stays open, for a second one
                if (say.length() + Emoji.code(at).length() <= 256) say += Emoji.code(at);
                Widgets.TextBox.focused = "panel.say";
            });
        }
        // the message bar stays usable
        int bar = height - FOOT - 35;
        hit(L, bar, W - 31 - 66, 25, () -> Widgets.TextBox.focused = "panel.say");
        Chats.Room r = shown == null ? null : Chats.room(shown);
        Chats.Person to = r != null ? r.group() ? null : r.other() : writeTo == null ? null : Chats.friend(writeTo);
        hit(L + W - 27, bar, 27, 25, () -> { send(r, to); emojis = false; });
    }

    /** A picture as big as fits. */
    private void view() {
        hit(0, 0, width, height, () -> viewing = null, () -> viewing = null);
        g.fill(0, 0, width, height, 0xE0060A12);
        double k = Math.min((width - 40) / (double) viewing.w, (height - 50) / (double) viewing.h);
        int w = (int) (viewing.w * k), h = (int) (viewing.h * k), x = (width - w) / 2, y = (height - 14 - h) / 2;
        g.blit(viewing.id, x, y, w, h, 0, 0, viewing.w, viewing.h, viewing.w, viewing.h, 0xFFFFFFFF);
        Theme.centered(g, font, "Click or press Esc to close", width / 2, y + h + 9, Theme.LABEL);
    }

    // ------------------------------------------------------------------ a group

    private void edit(Chats.Room r) {
        grouping = true;
        groupOf = r.id();
        groupName = r.name();
        groupFind = "";
        groupScroll = 0;
        picked.clear();
    }

    private void group() {
        Chats.Room r = groupOf == null ? null : Chats.room(groupOf);
        if (groupOf != null && r == null) { grouping = false; return; }
        boolean lead = r == null || r.lead().equals(Chats.me());
        small(L, TOP + 2, Theme.Icon.LEFT, "Back", Theme.TEXT, () -> grouping = false);
        Stage.words(g, font, r == null ? "New group chat" : Theme.fit(font, r.name(), 160), L + 30, TOP + 6, 1.5f, Theme.TEXT);
        Runnable rename = () -> { if (r != null && !groupName.strip().equals(r.name())) Chats.run("chat_set", Hub.args("id", r.id(), "name", groupName.strip()), said("Renamed.")); };
        int y = TOP + 31;
        boolean renames = r != null && lead && !groupName.strip().equals(r.name());
        field("group", "Group name", null, 24, L, y, renames ? W - 60 : W, 23, () -> groupName, v -> { if (lead) groupName = v; }, rename);
        if (renames) button(L + W - 56, y, 56, 23, null, "Save", true, true, rename);
        else if (!groupName.isEmpty()) Theme.right(g, font, "Group name", L + W - 8, y + 8, Theme.DIM);
        List<Chats.Person> in = new ArrayList<>();
        if (r != null) in.addAll(r.m());
        else {
            in.add(new Chats.Person(Chats.me(), You.name(), true, "", "", 0));
            for (String u : picked) { Chats.Person p = Chats.friend(u); if (p != null) in.add(p); }
        }
        y += 33;
        head(y, "Who's in", in.size() + " of 10");
        y += 14;
        for (int i = 0; i < 10; i++) {
            int x = L + i * 29;
            if (i < in.size()) {
                Chats.Person p = in.get(i);
                boolean me = p.u().equals(Chats.me()), can = !me && lead, hot = over(x, y, 26, 26);
                Theme.frame(g, x, y, 26, 26, Theme.alpha(Theme.accent(), 0x30), Theme.accent());
                face(p.u(), p.n(), x + 3, y + 3, 20, true);
                if (hot && can) { g.fill(x + 3, y + 3, x + 23, y + 23, 0xA00B1320); Theme.icon(g, Theme.Icon.CLOSE, x + 9, y + 9, Theme.BAD); }
                if (hot) tip = me ? "You" : can ? "Take " + p.n() + " out" : p.n();
                if (can) hit(x, y, 26, 26, () -> { if (r == null) picked.remove(p.u()); else Chats.run("chat_set", Hub.args("id", r.id(), "out", p.u()), said(p.n() + " is out.")); });
            } else {
                dashed(x, y, 26, 26, 0x30FFFFFF);
                Theme.icon(g, Theme.Icon.PLUS, x + 9, y + 9, 0x40FFFFFF);
            }
        }
        y += 35;
        field("groupFind", "Search your friends", Theme.Icon.SEARCH, 16, L, y, W, 23, () -> groupFind, v -> groupFind = v, () -> {});
        y += 31;
        int low = height - FOOT - 38, end = r == null ? low - 5 : bottom();
        clip(y, end);
        String find = groupFind.toLowerCase(Locale.ROOT);
        List<Chats.Person> all = Chats.friends().stream().filter(p -> p.n().toLowerCase(Locale.ROOT).contains(find)).toList();
        if (all.isEmpty()) words(Chats.friends().isEmpty() ? "Add friends first, then you can chat with them." : "No friend with that name.", L, y + 4, W, Theme.LABEL);
        int cw = (W - 6) / 3, top = y;
        for (int i = 0; i < all.size(); i++) {
            Chats.Person p = all.get(i);
            int x = L + i % 3 * (cw + 3), cy = y + i / 3 * 79 - (int) groupScroll;
            boolean on = in.stream().anyMatch(q -> q.u().equals(p.u())), hot = over(x, cy, cw, 75);
            Theme.frame(g, x, cy, cw, 75, on ? Theme.alpha(Theme.accent(), 0x38) : hot ? 0xB0213047 : 0x901A2535, on ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
            face(p.u(), p.n(), x + cw / 2 - 15, cy + 8, 31, p.on());
            Theme.centered(g, font, Theme.fit(font, p.n(), cw - 6), x + cw / 2, cy + 45, on ? 0xFFFFFFFF : Theme.LABEL);
            Theme.centered(g, font, Theme.fit(font, p.on() ? "Online" : p.seen() > 0 ? seen(p.seen()) : "Offline", cw - 6), x + cw / 2, cy + 58, p.on() ? Theme.GOOD : Theme.DIM);
            if (on) { g.fill(x + cw - 17, cy + 4, x + cw - 4, cy + 17, Theme.accent()); Theme.icon(g, Theme.Icon.CHECK, x + cw - 14, cy + 7, Theme.onAccent()); }
            hit(x, cy, cw, 75, () -> {
                if (r != null) { if (!on) Chats.run("chat_set", Hub.args("id", r.id(), "add", p.u()), said(p.n() + " is in.")); }
                else if (!picked.remove(p.u())) { if (picked.size() < 9) picked.add(p.u()); else note("A group has 10 players at most."); }
            });
        }
        unclip();
        int content = (all.size() + 2) / 3 * 79;
        groupScroll = Math.max(0, Math.min(groupScroll, content - (end - top)));
        bar(top, end, content, groupScroll);
        if (r != null) return;
        Chats.Person one = picked.size() == 1 && groupName.isBlank() ? Chats.friend(picked.iterator().next()) : null;
        boolean can = one != null || !picked.isEmpty() && !groupName.isBlank();
        String s = one != null ? "Chat with " + one.n() : picked.isEmpty() ? "Pick friends for the chat" : groupName.isBlank() ? "Give the group a name" : "Start the chat with " + Theme.count(picked.size(), "friend");
        button(L, low, W, 28, Theme.Icon.CHAT, s, true, can, () -> {
            if (one != null) { chatWith(one); return; }
            Chats.group(groupName.strip(), List.copyOf(picked), (e, id) -> {
                if (e != null) { note(e); return; }
                grouping = false;
                shown = id;
                sending.add(id);
                writeTo = null;
            });
        });
    }

    // ------------------------------------------------------------------ Party

    private void party() {
        Runnable ask = () -> { if (!invite.isBlank()) { invite(invite.strip()); invite = ""; } };
        field("invite", "Player to invite", Theme.Icon.SEARCH, 16, L, TOP, W - 75, 23, () -> invite, v -> invite = v.strip(), ask);
        button(L + W - 71, TOP, 71, 23, Theme.Icon.PLUS, "Invite", false, !invite.isEmpty(), ask);
        int y = TOP + 31;
        if (Community.error() != null) y = words("Couldn't load your party: " + Community.error() + ".", L, y, W, Theme.WARN) + 4;
        for (Community.Ask a : Community.asks()) {
            request(y, "", a.name(), "Invites you to their party", () -> Live.act("party_join", Hub.args("id", a.id()), r -> {
                note(r.has("error") ? "Couldn't join: " + r.get("error").getAsString() + "." : "You're in " + a.name() + "'s party.");
                Community.joined();
            }), () -> Live.act("party_join", Hub.args("id", a.id(), "no", true), r -> Community.soon()));
            y += 37;
        }
        List<Community.Member> m = Community.party();
        if (m.isEmpty()) {
            words("You're not in a party. Invite someone to make one: you see each other's health, chat together, and when you join a server the others can come along.", L, y + 4, W, Theme.LABEL);
            return;
        }
        boolean lead = Community.leading();
        int low = height - FOOT - 30, rest = low - 29 - y - 14 - 12;
        boolean tight = rest < 95;   // a small window: faces instead of players, and no room for "Leave" below
        if (tight) { low += 29; rest += 29 + 6; }
        int box = tight ? 24 : Math.max(60, Math.min(180, rest * 59 / 100)), chatH = Math.max(14, rest - box);
        g.fillGradient(L, y, L + W, y + box, Theme.alpha(Theme.accent(), 0x18), Theme.alpha(Theme.accent(), 0x40));
        Theme.frame(g, L, y, W, box, 0, Theme.BORDER);
        int rows = tight ? 1 : m.size() > 5 || m.size() > 4 && W < 280 ? 2 : 1, per = (m.size() + rows - 1) / rows, rh = box / rows;
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < m.size(); i++) {
            Community.Member p = m.get(i);
            int cw = W / per, inRow = i / per == rows - 1 ? m.size() - per * (rows - 1) : per, cx = L + (W - inRow * cw) / 2 + i % per * cw + cw / 2, top = y + i / per * rh;
            if (tight) {
                boolean names = cw > 50;
                face(p.id().toString().replace("-", ""), p.name(), names ? cx - cw / 2 + 5 : cx - 7, y + 5, 14, p.online());
                if (names) text(Theme.fit(font, p.name(), cw - 26), cx - cw / 2 + 23, y + 8, p.leader() ? Theme.accentSoft() : p.online() ? Theme.TEXT : Theme.DIM);
                if (over(cx - cw / 2, y, cw, box)) tip = p.name() + (p.leader() ? ", leader" : p.online() ? ", online" : ", offline");
                continue;
            }
            int tall = Math.min(rh - 40, 130);
            if (tall > 12) {
                g.fillGradient(cx - Math.min(cw / 2 - 3, 32), top + rh - 36, cx + Math.min(cw / 2 - 3, 32), top + rh - 30, Theme.alpha(Theme.accent(), 0x60), 0);
                person(p, cx, top + rh - 33, tall, m.size() == 1 ? 0 : 18 - 36f * (i % per) / Math.max(1, per - 1));
            }
            Theme.centered(g, font, Theme.fit(font, p.name(), cw - 4), cx, top + rh - 26, Theme.TEXT);
            var e = mc.level == null ? null : mc.level.getPlayerByUUID(p.id());
            String s = e != null ? (int) Math.ceil(e.getHealth()) + " health" : p.leader() ? "Leader" : p.online() ? "Online" : "Offline";
            if (p.leader() && e != null) s = "Leader";
            Theme.centered(g, font, Theme.fit(font, s, cw - 4), cx, top + rh - 14, p.leader() ? Theme.accentSoft() : e != null ? e.getHealth() < e.getMaxHealth() / 2 ? Theme.BAD : Theme.GOOD : p.online() ? Theme.GOOD : Theme.DIM);
            if (lead && !p.leader() && over(cx - cw / 2, top, cw, rh)) small(cx + Math.min(cw / 2 - 21, 30), top + 4, Theme.Icon.CLOSE, "Take " + p.name() + " out", Theme.BAD,
                    () -> Live.act("party_leave", Hub.args("u", p.id().toString().replace("-", "")), r -> { note(r.has("error") ? "Couldn't: " + r.get("error").getAsString() + "." : p.name() + " is out."); Community.soon(); }));
        }
        y += box + (tight ? 5 : 8);
        head(y, "Party chat", null);
        // going along with the leader, right where it's needed
        var o = lead ? Prefs.Community.BRING : Prefs.Community.FOLLOW;
        String s = lead ? "Bring them along" : "Follow the leader";
        int sw = 22, sx = L + W - sw;
        Theme.right(g, font, s, sx - 6, y, Theme.LABEL);
        g.fill(sx, y - 1, sx + sw, y + 9, o.on() ? Theme.accent() : Theme.OFF);
        g.fill(o.on() ? sx + sw - 9 : sx + 1, y, o.on() ? sx + sw - 1 : sx + 9, y + 8, 0xFFFFFFFF);
        if (over(sx - width(s) - 6, y - 3, width(s) + 6 + sw, 14)) tip = lead ? "They join the servers you join, after a countdown" : "You join the servers your leader joins";
        hit(sx - width(s) - 6, y - 3, width(s) + 6 + sw, 14, () -> { o.set(!o.on()); Settings.save(); });
        y += tight ? 11 : 14;
        Theme.frame(g, L, y, W, chatH, 0x70070C15, Theme.BORDER);
        clip(y + 2, y + chatH - 2);
        int ly = y + chatH - 6;
        List<Community.Said> chat = Community.chat();
        if (chat.isEmpty()) text("Nothing said yet.", L + 9, y + 9, Theme.DIM);
        for (int i = chat.size() - 1; i >= 0 && ly > y; i--) {
            Community.Said c = chat.get(i);
            String u = "";
            for (Community.Member p : m) if (p.name().equals(c.name())) u = p.id().toString().replace("-", "");
            int nw = width(c.name()) + 7;
            var t = Emoji.wrap(font, c.text(), Math.max(60, W - 40 - nw));
            ly -= t.size() * 10 + 5;
            if (!u.isEmpty()) face(u, c.name(), L + 9, ly - 1, 12, true);
            text(c.name(), L + 28, ly + 1, Theme.accentSoft());
            for (int j = 0; j < t.size(); j++) Emoji.line(g, font, t.get(j), L + 28 + nw, ly + 1 + j * 10, Theme.TEXT, false);
        }
        unclip();
        Runnable send = () -> {
            String t = partySay.strip();
            if (t.isEmpty()) return;
            partySay = "";
            Live.act("party_say", Hub.args("text", t), r -> { if (r.has("error")) { note("Couldn't send: " + r.get("error").getAsString() + "."); partySay = t; } Community.soon(); });
        };
        field("partySay", "Message your party", Theme.Icon.CHAT, 256, L, low - 29, W - 75, 23, () -> partySay, v -> partySay = v, send);
        button(L + W - 71, low - 29, 71, 23, Theme.Icon.GO, "Send", false, !partySay.isBlank(), send);
        Runnable leave = () -> Live.act("party_leave", null, r -> {
            note(r.has("error") ? "Couldn't leave: " + r.get("error").getAsString() + "." : "You left the party.");
            if (!r.has("error")) Community.left();
        });
        if (tight) small(L + W - 94, TOP + 2, Theme.Icon.LEAVE, "Leave the party", Theme.TEXT, leave); else button(L, low, W, 23, Theme.Icon.LEAVE, "Leave the party", false, true, leave);
    }

    private static boolean noPlayer;

    private void person(Community.Member p, int cx, int feet, int tall, float turn) {
        if (noPlayer) return;
        int h = Math.round(tall * 1.2f), w = Math.round(h * 0.95f);
        try {
            boolean you = p.id().equals(Minecraft.getInstance().getUser().getProfileId());
            g.player(you ? You.skin() : You.skin(p.id(), p.name()), turn, false, null, cx - w / 2, feet - Math.round(h * 0.922f), w, h, p.online() ? 15 : 5, false);
        } catch (RuntimeException | LinkageError e) {
            Vantage.LOG.warn("Couldn't draw the party", e);
            noPlayer = true;
        }
    }

    // ------------------------------------------------------------------ Duels

    private static void answer(Chats.Duel d, boolean yes) {
        Chats.run("duel_answer", yes ? Hub.args("id", d.id()) : Hub.args("id", d.id(), "no", true), said(yes ? "Accepted. Fight when you're both ready." : "Said no."));
        if (yes) Live.dueling(d.opp());
    }

    private static void compare() {
        if (vsB.isBlank()) return;
        versusError = "Loading...";
        versus = null;
        Live.act("versus", Hub.args("a", vsA.isBlank() ? null : vsA.strip(), "b", vsB.strip()), r -> {
            versusError = r.has("error") ? "Couldn't compare: " + r.get("error").getAsString() + "." : null;
            versus = r.has("error") ? null : r;
        });
    }

    private static String faceOf(String n) {
        for (Chats.Person p : Chats.friends()) if (p.n().equalsIgnoreCase(n)) return p.u();
        return "";
    }

    private void duels() {
        Runnable ask = () -> { if (!challenge.isBlank()) { duel(challenge.strip()); challenge = ""; } };
        field("challenge", "Player to challenge", Theme.Icon.SEARCH, 16, L, TOP, W - 88, 23, () -> challenge, v -> challenge = v.strip(), ask);
        button(L + W - 84, TOP, 84, 23, Theme.Icon.SWORD, "Challenge", false, !challenge.isEmpty(), ask);
        int top = TOP + 31, end = bottom(), y = top - (int) scroll[DUELS];
        clip(top, end);
        for (Chats.Duel d : Chats.duels()) if (d.asks()) {
            request(y, faceOf(d.opp()), d.opp(), "Challenges you, " + Theme.ago(d.at()), () -> answer(d, true), () -> answer(d, false));
            y += 41;
        }
        List<Chats.Duel> l = Chats.duels().stream().filter(d -> !d.asks()).limit(8).toList();
        head(y, "Your duels", null);
        y += 14;
        if (l.isEmpty()) { text("None yet. Challenge a player above.", L, y, Theme.DIM); y += 16; }
        for (Chats.Duel d : l) {
            boolean won = d.res().equals("won"), lost = d.res().equals("lost");
            Theme.frame(g, L, y, W, 31, Theme.alpha(ROW, 0x90), Theme.BORDER);
            face(faceOf(d.opp()), d.opp(), L + 6, y + 6, 19, true);
            text(d.opp(), L + 32, y + 6, Theme.TEXT);
            text((won ? "Won, " : lost ? "Lost, " : d.on() ? "Accepted, " : "Waiting, ") + Theme.ago(d.at()), L + 32, y + 18, won ? Theme.GOOD : lost ? Theme.BAD : Theme.DIM);
            if (won || lost) small(L + W - 25, y + 6, Theme.Icon.SWORDS, "Challenge again", Theme.TEXT, () -> duel(d.opp()));
            y += 35;
        }
        y += 10;
        head(y, "Head to head", null);
        y += 14;
        Theme.gradientBox(g, L, y, W, 204, Theme.alpha(Theme.accent(), 0x30), 0x2462EFC1);
        Theme.frame(g, L, y, W, 204, 0x500B1220, Theme.BORDER);
        field("vsa", "You", null, 16, L + 9, y + 8, 95, 22, () -> vsA, v -> vsA = v.strip(), FriendsPanel::compare);
        field("vsb", "Other player", null, 16, L + W - 104, y + 8, 95, 22, () -> vsB, v -> vsB = v.strip(), FriendsPanel::compare);
        button(L + W / 2 - 34, y + 8, 68, 22, Theme.Icon.SWAP, "vs", true, !vsB.isEmpty(), FriendsPanel::compare);
        if (versus != null && versus.get("a") instanceof JsonObject a && versus.get("b") instanceof JsonObject b) {
            String an = Live.str(a, "n"), bn = Live.str(b, "n");
            face(faceOf(an), an, L + 15, y + 48, 60, true);
            face(faceOf(bn), bn, L + W - 75, y + 48, 60, true);
            Theme.centered(g, font, Theme.fit(font, an, 80), L + 45, y + 114, Theme.TEXT);
            Theme.centered(g, font, Theme.fit(font, bn, 80), L + W - 45, y + 114, Theme.TEXT);
            List<String[]> rows = new ArrayList<>();
            var o = Store.byName(bn);
            if (o != null && an.equalsIgnoreCase(You.name())) { int[] wl = Store.recordAgainst(o); rows.add(new String[]{"Between you", "" + wl[0], "" + wl[1]}); }
            rows.add(new String[]{"Tier", or(Live.str(a, "tier")), or(Live.str(b, "tier"))});
            rows.add(new String[]{"Points", "" + Live.num(a, "pts"), "" + Live.num(b, "pts")});
            rows.add(new String[]{"Wins", "" + Live.num(a, "w"), "" + Live.num(b, "w")});
            rows.add(new String[]{"Losses", "" + Live.num(a, "l"), "" + Live.num(b, "l")});
            rows.add(new String[]{"Badges", "" + Live.num(a, "ach"), "" + Live.num(b, "ach")});
            rows.add(new String[]{"Clan", or(Live.str(a, "clan")), or(Live.str(b, "clan"))});
            int x = L + 84, w = W - 168, ry = y + 38;
            for (String[] r : rows) {
                text(Theme.fit(font, r[1], 40), x, ry + 6, Theme.accentSoft());
                Theme.centered(g, font, r[0], x + w / 2, ry + 6, Theme.DIM);
                Theme.right(g, font, Theme.fit(font, r[2], 40), x + w, ry + 6, Theme.GOOD);
                g.fill(x, ry + 19, x + w, ry + 20, 0x14FFFFFF);
                ry += 23;
            }
        } else Theme.centered(g, font, versusError == null ? "Type a name to compare" : Theme.fit(font, versusError, W - 20), L + W / 2, y + 110, Theme.LABEL);
        y += 208;
        unclip();
        end(DUELS, top, end, y + (int) scroll[DUELS] - top);
    }

    private static String or(String s) { return s.isEmpty() ? "-" : s; }

    // ------------------------------------------------------------------ mouse and keys

    @Override protected boolean onClick(double x, double y, int button, boolean doubled) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!Theme.inside(x, y, h.x, h.y, h.w, h.h)) continue;
            Runnable run = button == 1 ? h.right : button == 0 ? h.left : null;
            if (run == null) return true;
            String was = Widgets.TextBox.focused;
            Widgets.TextBox.focused = null;
            if (i > 1 && button == 0) Widget.clickSound();
            run.run();
            // a menu, an emoji or a scroll doesn't take you out of what you're typing
            if (Widgets.TextBox.focused == null && (menu != null || emojis) && "panel.say".equals(was)) Widgets.TextBox.focused = was;
            return true;
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double sx, double by) {
        if (menu != null || viewing != null) return true;
        if (tab == CHATS && !grouping) {
            if (y < TOP + 50) tileOff -= (int) Math.signum(by); else chatScroll += by * 20;
        } else if (tab == CHATS) groupScroll = Math.max(0, groupScroll - by * 24);
        else scroll[tab] = Math.max(0, Math.min(tall[tab], scroll[tab] - by * 20));
        return true;
    }

    private Widgets.TextBox typing() {
        String f = Widgets.TextBox.focused;
        return f == null || !f.startsWith("panel.") || !enter.containsKey(f) ? null : boxes.get(f.substring(6));
    }

    @Override protected boolean onKey(int key) {
        if (key == 258) return true;   // Shift + Tab is poll's; Tab alone does nothing here
        if (key == 256) {
            if (viewing != null) viewing = null;
            else if (menu != null) menu = null;
            else if (emojis) emojis = false;
            else onClose();
            return true;
        }
        var b = typing();
        if (b == null) {
            if (tab == CHATS && !grouping && key == 257 && enter.containsKey("panel.say")) { Widgets.TextBox.focused = "panel.say"; return true; }
            return false;
        }
        if (key == 257 || key == 335) {
            Runnable r = enter.get(Widgets.TextBox.focused);
            if (r != null) r.run();
            return true;
        }
        return b.key(ctx, key);
    }

    @Override protected boolean onChar(int cp) {
        var b = typing();
        return b != null && b.typed(ctx, cp);
    }
}
