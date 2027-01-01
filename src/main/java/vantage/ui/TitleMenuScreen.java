package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelSummary;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.Settings;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Overglow's main menu (2.0.0, laid out anew in 2.0.1): the logo and the buttons on the left over a background, and you on the right in what
 * you're wearing, with your other accounts behind you. It replaces the title screen while Overglow main menu is on. Make it
 * yours changes how it looks while you watch.
 */
public final class TitleMenuScreen extends Stage {
    /** Whether a title screen that is about to open should become this one instead. */
    public static boolean replaces(Object screen) { return screen instanceof TitleScreen && Prefs.Appearance.TITLE_MENU.on(); }

    private Button chip, before, after;
    private long openedAt;
    /** How far you've been turned, and the drag that is turning you. */
    private static float turn = FRONT;
    private double grabbed = Double.NaN;
    private float turnFrom;

    /** The world you played last, once it's been looked up. */
    private CompletableFuture<LevelSummary> world;
    private boolean worldShown;

    private List<Accounts.Who> people = List.of();

    /** Your favorite servers under Options, while this screen is open. */
    private Favorites.Shown favorites;
    /** Side by side with only their names, when the window is too low for a row each. */
    private boolean favoritesNarrow;

    /** One favorite server: a click joins it. */
    private static final class Favorite extends Button {
        final Favorites.Server server;

        Favorite(Favorites.Server server, Runnable join, int x, int y, int w, int h) {
            super("", null, 0, join, x, y, w, h);
            this.server = server;
        }
    }

    public TitleMenuScreen() { super(Brand.NAME); }

    // ------------------------------------------------------------------ layout

    @Override protected void init() {
        if (openedAt == 0) {
            openedAt = System.currentTimeMillis();
            world = lastWorld();
        }
        if (favorites == null && Prefs.Appearance.SHOW_FAVORITES.on()) favorites = new Favorites.Shown();
        layout();
    }

    /** The bottom of the room the menu has: all of the window, or what's above the strip. */
    private int room() { return making ? stripTop() : height; }

    private void layout() {
        measure();
        buttons.clear();
        people = Accounts.all();
        float v = making ? Math.min(u, (stripTop() - 12) / 303f) : u;
        int x = left(), w = Math.max(174, Math.round(260 * u)), gap = Math.max(3, Math.round(6 * v)), half = (w - gap) / 2;
        int big = Math.max(making ? 24 : 30, Math.round(54 * v)), low = Math.max(18, Math.round(34 * v));
        if (gameButtons()) { big = Math.max(20, Math.round(30 * v)); low = big; }
        logoH = Math.round((making ? 60 : 75) * v);
        int stack = logoH + Math.round(17 * v) + 2 * (big + gap) + low + gap + low;
        // your favorites get a row each, or share one when the window is low; a place that's left asks you to pick one
        int stars = making || favorites == null ? 0 : favorites.servers.size(), rows = making || favorites == null ? 0 : Math.min(Favorites.MAX, stars + 1);
        int row = Math.max(17, Math.round(26 * v)), rowGap = Math.max(2, Math.round(4 * v)), apart = gap + Math.max(2, Math.round(5 * v));
        favoritesNarrow = stars > 0 && stack + apart + rows * (row + rowGap) > height - 44;
        if (rows > 0) stack += favoritesNarrow || stars == 0 ? apart + row : apart + rows * (row + rowGap) - rowGap;
        logoY = making ? Math.max(6, Math.min(Math.round(32 * v), (stripTop() - stack) / 2)) : Math.max(10, Math.min(Math.min(down(98), height - 32 - stack), (height - 30 - stack) / 2 + down(6)));
        int y = logoY + logoH + Math.round(17 * v);

        LevelSummary last = world != null && world.isDone() ? world.getNow(null) : null;
        worldShown = world != null && world.isDone();
        Button one = new Button("Singleplayer", Theme.Icon.HOME, 1, () -> Mc.setScreen(new SelectWorldScreen(this)), x, y, w, big);
        one.line = last != null ? "Continue " + last.getLevelName() : "Your worlds";
        if (last != null) one.straight = () -> Minecraft.getInstance().createWorldOpenFlows().openWorld(last.getLevelId(), () -> Mc.setScreen(this));
        buttons.add(one);
        y += big + gap;
        Button many = new Button("Multiplayer", Theme.Icon.PEOPLE, 0, () -> Mc.setScreen(new JoinMultiplayerScreen(this)), x, y, w, big);
        String server = Prefs.Appearance.LAST_SERVER.get();
        many.line = server.isEmpty() ? "Your servers" : "Join your last server";
        if (!server.isEmpty()) many.straight = () -> join(this, server);
        buttons.add(many);
        y += big + gap;
        buttons.add(new Button("Mods", Theme.Icon.PUZZLE, 0, () -> Mc.setScreen(new MenuScreen(this)), x, y, half, low));
        buttons.add(new Button("Cosmetics", Theme.Icon.SHIRT, 0, () -> Mc.setScreen(MenuScreen.cosmetics(this)), x + w - half, y, half, low));
        y += low + gap;
        buttons.add(new Button(gameButtons() ? "Options..." : "Options", Theme.Icon.GEAR, 0, () -> Mc.setScreen(Mc.optionsScreen(this)), x, y, w, low));
        y += low + apart;
        int part = favoritesNarrow ? (w - (rows - 1) * rowGap) / rows : w;
        for (int i = 0; i < rows; i++) {
            int fx = favoritesNarrow ? x + i * (part + rowGap) : x, fy = favoritesNarrow ? y : y + i * (row + rowGap);
            if (i < stars) {
                Favorites.Server s = favorites.servers.get(i);
                buttons.add(new Favorite(s, () -> join(this, s.data.ip), fx, fy, part, row));
            } else buttons.add(new Button(stars == 0 ? "Pick favorite servers" : favoritesNarrow ? "Add" : "Add a favorite server", Theme.Icon.STAR, 2,
                    () -> Mc.setScreen(new JoinMultiplayerScreen(this)), fx, fy, part, row));
        }

        Font f = font();
        int mw = Theme.width(f, "Make it yours") + 30;
        buttons.add(new Button("", Theme.Icon.POWER, 3, () -> Minecraft.getInstance().stop(), width - 36, 14, 22, 22));
        buttons.add(new Button("Make it yours", Theme.Icon.BRUSH, 3, () -> { if (making) undo(); else make(); }, width - 42 - mw, 14, mw, 22).centred());
        chip = before = after = null;
        if (making) return;
        String hide = width >= 640 ? "Hide menu" : "";
        int hw = hide.isEmpty() ? 22 : Theme.width(f, hide) + 30;
        buttons.add(new Button(hide, Theme.Icon.EYE_OFF, 3, () -> hide(true), width - 48 - mw - hw, 14, hw, 22).centred());
        int sw = Theme.width(f, "Show menu") + 30;
        show = new Button("Show menu", Theme.Icon.EYE, 3, () -> hide(false), width - 14 - sw, 14, sw, 22).centred();
        int vw = Theme.width(f, "Vanilla menu") + 14;
        buttons.add(new Button("Vanilla menu", null, 2, () -> {
            // what you picked stays, also after a restart: Overglow menu on that screen brings this one back
            Prefs.Appearance.TITLE_MENU.set(false);
            Settings.save();
            Mc.setScreen(new TitleScreen());
        }, width - 14 - vw, height - 32, vw, 20));

        int cw = Math.min(across(200), Math.max(px(162), Theme.width(f, You.name()) + 52 + Math.min(5, people.size()) * 7)), cx = across(641), cy = Math.min(height - 30, down(492));
        chip = new Button("", null, 3, () -> Mc.setScreen(new AccountsScreen(this)), cx - cw / 2, cy, cw, 26);
        buttons.add(chip);
        if (people.size() > 1 && Accounts.canSwitch()) {
            before = new Button("", Theme.Icon.LEFTA, 3, () -> Accounts.play(people.get(people.size() - 1), this), cx - cw / 2 - 30, cy, 26, 26);
            after = new Button("", Theme.Icon.GO, 3, () -> Accounts.play(people.get(1), this), cx + cw / 2 + 4, cy, 26, 26);
            buttons.add(before);
            buttons.add(after);
        }
    }

    private int logoY, logoH;

    // ------------------------------------------------------------------ only the background

    /** Everything is hidden but the background. Not kept: the menu is there again the next time it opens. */
    private boolean hidden;
    private Button show;
    private int mouseX, mouseY;
    private long mouseAt;

    private void hide(boolean on) {
        hidden = on;
        mouseAt = System.currentTimeMillis();
    }

    /** The way back, while the mouse moves and a moment longer. */
    private void wayBack(Gfx g, Font font, int mx, int my) {
        if (mx != mouseX || my != mouseY) mouseAt = System.currentTimeMillis();
        mouseX = mx;
        mouseY = my;
        if (show != null && System.currentTimeMillis() - mouseAt < 2500) draw(g, font, show, mx, my);
    }

    @Override boolean panelFits() { return !hidden; }

    // ------------------------------------------------------------------ straight in

    /** The world you played last that can be opened as it is. */
    private static CompletableFuture<LevelSummary> lastWorld() {
        try {
            var source = Minecraft.getInstance().getLevelSource();
            return source.loadLevelSummaries(source.findLevelCandidates()).handle((all, e) -> {
                if (all == null) return null;
                return all.stream().filter(s -> !s.isDisabled() && !s.isLocked() && !s.requiresManualConversion() && s.isCompatible())
                        .max(java.util.Comparator.comparingLong(LevelSummary::getLastPlayed)).orElse(null);
            });
        } catch (Exception e) {
            return CompletableFuture.completedFuture(null);
        }
    }

    /** Joins this address. */
    public static void join(net.minecraft.client.gui.screens.Screen from, String address) {
        Minecraft mc = Minecraft.getInstance();
        ServerData s = null;
        try {
            var list = new net.minecraft.client.multiplayer.ServerList(mc);
            list.load();
            s = list.get(address);   // with its name and what you said about its resource pack
        } catch (RuntimeException e) {
            Vantage.LOG.debug("The server list couldn't be read", e);
        }
        if (s == null) s = new ServerData(address, address, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(from, mc, ServerAddress.parseString(address), s, false, null);
    }

    /** You're on this server now. */
    public static void joined() {
        Minecraft mc = Minecraft.getInstance();
        ServerData s = mc.getCurrentServer();
        boolean own = mc.hasSingleplayerServer();
        if (!own && s != null && !s.isLan() && !s.isRealm()) Prefs.Appearance.LAST_SERVER.set(s.ip);
        Accounts.playing(own && mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : s != null ? s.name : "A server");
    }

    // ------------------------------------------------------------------ drawing

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        colours();
        Accounts.starting(this);
        if (!worldShown && world != null && world.isDone()) layout();
        Font font = font();
        if (hidden) { wayBack(g, font, mx, my); return; }
        float t = moves() ? Math.min(1f, (System.currentTimeMillis() - openedAt) / 350f) : 1f;
        t = 1f - (1f - t) * (1f - t) * (1f - t); // ease out
        shade(g);
        if (making) g.fillGradient(0, stripTop() - down(60), width, stripTop(), 0x000A111C, 0xD80A111C);
        if (making) g.fillGradient(0, stripTop(), width, height, 0xD80A111C, 0xF40A111C);
        Logo.draw(g, left(), logoY - Math.round((1f - t) * 14f), logoH, t);
        you(g, font, mx, my);
        for (Button b : buttons) if (b != chip) {
            draw(g, font, b, mx, my);
            if (b instanceof Favorite f) {
                if (gameButtons()) Face.with(0, () -> f.server.draw(g, font, f.x, f.y, f.w, f.h, f.over(mx, my), favoritesNarrow, 0xFFFFFFFF, 0xFFFFFFFF));
                else f.server.draw(g, font, f.x, f.y, f.w, f.h, f.over(mx, my), favoritesNarrow, Theme.TEXT, Theme.LABEL);
            }
        }
        if (making) strip(g, font, mx, my);
        else version(g, font);
    }

    private boolean roomForYou() { return width - left() - Math.max(174, 260 * u) > 190; }

    private boolean others() { return people.size() > 1 && roomForYou() && width >= 560; }

    private int at(int side) { return across(side == 0 ? 641 : side < 0 ? 445 : 810); }

    /** Which of the others the mouse is on: -1 left, 1 right, 0 neither. */
    private int pointed(double mx, double my) {
        if (making || !others() || !Accounts.canSwitch()) return 0;
        for (int s : new int[]{1, -1}) {
            if (s < 0 && (people.size() < 3 || !leftFits())) continue;
            if (Math.abs(mx - at(s)) < px(40) && my > down(430) - px(205) && my < down(430) + 24) return s;
        }
        return 0;
    }

    /** The one on the left would stand behind the buttons on a narrow screen. */
    private boolean leftFits() { return at(-1) - px(50) > left() + Math.max(174, 260 * u); }

    /** You, in your skin, cape and wings, with your other accounts further back: drag to turn, click one to switch. */
    private void you(Gfx g, Font font, int mx, int my) {
        if (roomForYou()) {
            int feet = making ? Math.round(stripTop() * 0.94f) : Math.min(down(463), height - 44), tall = making ? Math.round(stripTop() * 0.78f) : Math.min(px(290), feet - 50);
            if (!making && others()) {
                int on = pointed(mx, my);
                for (int s : new int[]{-1, 1}) {
                    if (s < 0 && (people.size() < 3 || !leftFits())) continue;
                    Accounts.Who w = s > 0 ? people.get(1) : people.get(people.size() - 1);
                    if (on == s) SceneArt.glow(g, at(s), down(430), px(190), px(46), Theme.tint(Theme.accent(), 0x90));
                    person(g, w, s < 0 ? -FRONT : FRONT, at(s), down(430), px(200), on == s ? 13 : 5);
                    Theme.centered(g, font, w.name(), at(s), down(430) + 12, on == s ? Theme.TEXT : Theme.LABEL);
                }
            }
            SceneArt.glow(g, at(0), feet, making ? px(225) : px(260), making ? px(56) : px(68), Theme.tint(Theme.accent(), 0xE0));
            person(g, people.isEmpty() ? Accounts.current() : people.get(0), turn + sway(), at(0), feet, tall, 15);
        }
        if (chip == null) return;
        draw(g, font, chip, mx, my);
        int x = chip.x + 5, y = chip.y + 5, dots = people.size() > 1 ? Math.min(5, people.size()) : 0;
        You.face(g, font, x, y, 16);
        Logo.draw(g, x + 23, chip.y + 8, 10, 1);
        Theme.text(g, font, Theme.fit(font, You.name(), chip.w - 52 - dots * 7), x + 37, chip.y + 9, Theme.TEXT);
        for (int i = 0; i < dots; i++) g.fill(chip.x + chip.w - 8 - (dots - i) * 7 + 3, chip.y + 11, chip.x + chip.w - 8 - (dots - i) * 7 + 7, chip.y + 15, i == 0 ? Theme.accent() : 0x40FFFFFF);
    }

    // ------------------------------------------------------------------ Make it yours

    private static final Option<?>[] LOOK = {Prefs.Appearance.SCENE, Prefs.Appearance.SCENE_COLOUR, Prefs.Appearance.SCENE_DAILY, Prefs.Appearance.TITLE_BUTTONS};

    private boolean making;
    /** How it was before you tried something, for closing without Keep it. */
    private Object[] was;
    private String problem;
    private long problemAt;
    private boolean problemBad;

    private void make() {
        making = true;
        was = new Object[LOOK.length];
        for (int i = 0; i < LOOK.length; i++) was[i] = LOOK[i].get();
        layout();
    }

    @SuppressWarnings("unchecked") private void undo() {
        for (int i = 0; i < LOOK.length; i++) ((Option<Object>) LOOK[i]).set(was[i]);
        making = false;
        layout();
    }

    private void keep() {
        making = false;
        Settings.save();
        layout();
    }

    private int thumbW() { return (width - 2 * left() - 4 * thumbGap()) / 5; }

    private int thumbGap() { return Math.max(4, px(9)); }

    private int thumbH() { return Math.min(Math.round(thumbW() * 0.418f), Math.max(26, (height / 2 - 40) / 2)); }

    private int stripTop() { return height - 2 * thumbH() - thumbGap() - 30 - (tools2() ? 22 : 0) - Math.max(8, px(22)); }

    /** The settings above the pictures need two rows on a narrow screen. */
    private boolean tools2() { return width - 2 * left() < 700; }

    private int thumbX(int i) { return left() + i % 5 * (thumbW() + thumbGap()); }

    private int thumbY(int i) { return stripTop() + 30 + (tools2() ? 22 : 0) + i / 5 * (thumbH() + thumbGap()); }

    /** The controls over the pictures, laid out from left to right: x, y, width of each. 0-1 button looks, 2-3 switches, 4 reset, 5 keep. */
    private int[][] tools(Font f) {
        int[][] r = new int[6][];
        int y = stripTop(), right = width - left(), kw = Theme.width(f, "Keep it") + 30, rw = Theme.width(f, "Reset") + 30;
        r[5] = new int[]{right - kw, y - 1, kw};
        r[4] = new int[]{right - kw - 6 - rw, y - 1, rw};
        int x = tools2() ? left() : left() + Math.round(Theme.width(f, "Make it yours") * 1.5f) + 26, y2 = tools2() ? y + 22 : y;
        x += Theme.width(f, "Buttons") + 8;
        for (int i = 0; i < 2; i++) {
            int w = Theme.width(f, Prefs.Appearance.TITLE_BUTTONS.names[i]) + 14;
            r[i] = new int[]{x, y2 - 1, w};
            x += w + 3;
        }
        x += 10;
        for (int i = 0; i < 2; i++) {
            int w = 30 + Theme.width(f, SWITCHES[i]);
            r[2 + i] = new int[]{x, y2 - 1, w};
            x += w + 14;
        }
        return r;
    }

    private static final String[] SWITCHES = {"Colours match the place", "New place every day"};
    private final float[] knobs = {-1, -1};

    private void strip(Gfx g, Font f, int mx, int my) {
        int y = stripTop();
        words(g, f, "Make it yours", left(), y + 3, 1.5f, Theme.TEXT);
        int[][] r = tools(f);
        Theme.text(g, f, "Buttons", r[0][0] - 8 - Theme.width(f, "Buttons"), r[0][1] + 7, Theme.LABEL);
        for (int i = 0; i < 2; i++) {
            boolean on = Prefs.Appearance.TITLE_BUTTONS.i() == i, hot = Theme.inside(mx, my, r[i][0], r[i][1], r[i][2], 21);
            Theme.frame(g, r[i][0], r[i][1], r[i][2], 21, on ? Theme.tint(Theme.accent(), 0x50) : hot ? 0xF026344C : 0xD9111C2D, on ? Theme.accent() : 0x20FFFFFF);
            Theme.centered(g, f, Prefs.Appearance.TITLE_BUTTONS.names[i], r[i][0] + r[i][2] / 2, r[i][1] + 7, on || hot ? Theme.TEXT : Theme.LABEL);
        }
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 0 ? Prefs.Appearance.SCENE_COLOUR : Prefs.Appearance.SCENE_DAILY).on();
            knobs[i] = knobs[i] < 0 || !moves() ? on ? 1 : 0 : knobs[i] + ((on ? 1 : 0) - knobs[i]) * 0.3f;
            Widgets.switchKnob(g, r[2 + i][0], r[2 + i][1] + 4, knobs[i], true);
            Theme.text(g, f, SWITCHES[i], r[2 + i][0] + 30, r[2 + i][1] + 7, on ? Theme.TEXT : Theme.LABEL);
        }
        for (int i = 4; i < 6; i++) {
            boolean hot = Theme.inside(mx, my, r[i][0], r[i][1], r[i][2], 21);
            if (i == 5) Theme.box(g, r[i][0], r[i][1], r[i][2], 21, hot ? Theme.lighten(Theme.accent()) : Theme.accent());
            else Theme.frame(g, r[i][0], r[i][1], r[i][2], 21, hot ? 0xF026344C : 0xD9111C2D, hot ? Theme.accent() : 0x1CFFFFFF);
            Theme.icon(g, i == 4 ? Theme.Icon.RESET : Theme.Icon.CHECK, r[i][0] + 9, r[i][1] + 7, i == 5 ? Theme.onAccent() : Theme.TEXT);
            Theme.textFlat(g, f, i == 4 ? "Reset" : "Keep it", r[i][0] + 21, r[i][1] + 7, i == 5 ? Theme.onAccent() : Theme.TEXT);
        }
        int w = thumbW(), h = thumbH(), now = Scenes.now(), before = was[2] == Boolean.TRUE ? -1 : (Integer) was[0];
        for (int i = 0; i < Scenes.NAMES.length; i++) {
            int x = thumbX(i), ty = thumbY(i);
            boolean on = now == i, hot = Theme.inside(mx, my, x, ty, w, h);
            var pic = SceneArt.small(i);
            if (pic != null) pic.cover(g, x, ty, w, h, 0xFFFFFFFF);
            else g.fill(x, ty, x + w, ty + h, 0xD0111C2D);
            if (hot && !on) g.fill(x, ty, x + w, ty + h, 0x20FFFFFF);
            boolean add = i == Scenes.OWN && pic == null;
            if (add) {
                boolean wide = w >= 118;
                icon(g, Theme.Icon.PLUS, x + (wide ? 22 : w / 2f), ty + h / 2f - (wide ? 0 : 6), wide ? 2 : 1, Theme.TEXT);
                if (wide) {
                    Theme.text(g, f, Theme.fit(f, "Your own", w - 44), x + 40, ty + h / 2 - 10, Theme.TEXT);
                    Theme.small(g, f, "picture, GIF or MP4", x + 40, ty + h / 2 + 3, Theme.LABEL);
                } else Theme.smallCentered(g, f, Theme.fit(f, "Your own", Math.round((w - 4) / 0.75f)), x + w / 2, ty + h / 2 + 4, Theme.TEXT);
            } else {
                int bar = h >= 50 ? 20 : 12;
                boolean small = bar < 20;
                g.fillGradient(x, ty + h - bar, x + w, ty + h, 0x90070C15, 0xF0070C15);
                g.fill(x + 6, ty + h - bar / 2 - 3, x + 12, ty + h - bar / 2 + 3, Scenes.COLORS[i]);
                String state = on && i != before ? "Trying it" : "";
                int rest = on || i == before ? state.isEmpty() ? 12 : Theme.width(f, state) + 4 : 0;
                if (w < 130 && !state.isEmpty()) { state = ""; rest = 0; }
                String name = i == Scenes.OWN && hot ? "Pick another one" : i == Scenes.OWN ? "Your own" : Scenes.NAMES[i];
                if (small) Theme.small(g, f, Theme.fit(f, name, Math.round((w - 20 - rest) / 0.75f)), x + 16, ty + h - 9, Theme.TEXT);
                else Theme.text(g, f, Theme.fit(f, name, w - 24 - rest), x + 18, ty + h - 14, Theme.TEXT);
                if (!state.isEmpty()) Theme.right(g, f, state, x + w - 6, ty + h - 14, 0xFFFFFFFF);
                else if (i == before) Theme.icon(g, Theme.Icon.CHECK, x + w - 14, ty + h - bar / 2 - 4, 0xFFFFFFFF);
            }
            int edge = on ? Theme.accent() : hot ? 0x90FFFFFF : 0x30FFFFFF;
            g.outline(x, ty, w, h, edge);
            if (on) g.outline(x + 1, ty + 1, w - 2, h - 2, edge);
        }
        if (problem != null && System.currentTimeMillis() - problemAt < 6000) {
            int tw = Theme.width(f, problem) + 20;
            Theme.frame(g, (width - tw) / 2, y - 30, tw, 22, problemBad ? 0xF03A1620 : 0xF0111C2D, problemBad ? Theme.BAD : Theme.accent());
            Theme.centered(g, f, problem, width / 2, y - 23, Theme.TEXT);
        }
    }

    private void ownPicture(Path file) {
        Minecraft mc = Minecraft.getInstance();
        say("Opening it...", false);
        CompletableFuture.supplyAsync(() -> SceneArt.take(file)).whenComplete((t, e) -> mc.execute(() -> {
            if (e != null) {
                Throwable why = e.getCause() == null ? e : e.getCause();
                say(why instanceof IllegalArgumentException ? why.getMessage() : "That file couldn't be opened.", true);
                return;
            }
            SceneArt.taken(t);
            Prefs.Appearance.SCENE_DAILY.set(false);
            Prefs.Appearance.SCENE.set(Scenes.OWN);
            int sw = mc.getWindow().getWidth(), sh = mc.getWindow().getHeight();
            if (t.w() > 0 && Math.max(sw / (float) t.w(), sh / (float) t.h()) > 1.3f)
                say("That picture is " + t.w() + " x " + t.h() + " and your screen " + sw + " x " + sh + ". A bigger one looks sharper.", false);
            else problem = null;
        }));
    }

    /** Words over the strip for a moment: bad when something went wrong. */
    private void say(String what, boolean bad) {
        problem = what;
        problemBad = bad;
        problemAt = System.currentTimeMillis();
    }

    /** A click while the strip is open. True when it was on the strip. */
    private boolean stripClick(double mx, double my) {
        if (my < stripTop() - 4) return false;
        int[][] r = tools(font());
        for (int i = 0; i < 6; i++) {
            if (!Theme.inside(mx, my, r[i][0], r[i][1], r[i][2], 21)) continue;
            Widget.clickSound();
            switch (i) {
                case 0, 1 -> { Prefs.Appearance.TITLE_BUTTONS.set(i); layout(); }
                case 2 -> Prefs.Appearance.SCENE_COLOUR.toggle();
                case 3 -> Prefs.Appearance.SCENE_DAILY.toggle();
                case 4 -> { for (Option<?> o : LOOK) o.reset(); layout(); }
                default -> keep();
            }
            return true;
        }
        for (int i = 0; i < Scenes.NAMES.length; i++) {
            if (!Theme.inside(mx, my, thumbX(i), thumbY(i), thumbW(), thumbH())) continue;
            Widget.clickSound();
            if (i == Scenes.OWN && (!SceneArt.hasOwn() || Scenes.now() == Scenes.OWN)) {
                Minecraft mc = Minecraft.getInstance();
                vantage.compat.PickFile.background("Pick a picture, GIF or MP4 for your main menu", p -> mc.execute(() -> ownPicture(p)), why -> mc.execute(() -> say(why, true)));
                return true;
            }
            Prefs.Appearance.SCENE_DAILY.set(false);
            Prefs.Appearance.SCENE.set(i);
            return true;
        }
        return true;
    }

    @Override public void onFilesDrop(List<Path> files) {
        if (files.isEmpty()) return;
        hidden = false;
        if (!making) make();
        ownPicture(files.get(0));
    }

    // ------------------------------------------------------------------ input

    @Override protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (hidden) {   // a click anywhere brings it back, so nobody gets stuck
            if (button == 0) { Widget.clickSound(); hide(false); }
            return true;
        }
        if (making && button == 0 && stripClick(mx, my)) return true;
        if (super.onClick(mx, my, button, doubled)) return true;
        if (button != 0) return false;
        int side = pointed(mx, my);
        if (side != 0 && Math.abs(mx - at(0)) > px(50)) {
            Widget.clickSound();
            Accounts.play(side > 0 ? people.get(1) : people.get(people.size() - 1), this);
            return true;
        }
        if (roomForYou() && Math.abs(mx - at(0)) < px(90) && my > 40) { grabbed = mx; turnFrom = turn; return true; }
        return false;
    }

    @Override protected boolean onDrag(double mx, double my, int button, double dx, double dy) {
        if (Double.isNaN(grabbed)) return false;
        turn = turnFrom + (float) (mx - grabbed);
        return true;
    }

    @Override protected boolean onRelease(double mx, double my, int button) {
        grabbed = Double.NaN;
        return false;
    }

    @Override protected boolean onKey(int key) {
        if (key == 256 && hidden) { hide(false); return true; }
        if (key == 256 && making) { undo(); return true; }
        return false;
    }

    /** Leaving with the strip open, for one of the menu's buttons, keeps nothing you only tried. */
    @Override public void removed() {
        if (making) undo();
        if (favorites != null) favorites.close();
        favorites = null;
    }

    @Override public void tick() { if (favorites != null) favorites.tick(); }

    @Override public boolean shouldCloseOnEsc() { return false; }
}
