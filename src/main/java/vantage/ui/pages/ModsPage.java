package vantage.ui.pages;

import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.Extras;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.hud.Hud;
import vantage.hud.HudModule;
import vantage.remote.Locks;
import vantage.tweaks.OldAnimations;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The HUD page (1.3.4-beta.12): every HUD element as a card, the same ones Edit layout moves. Click a
 * card to turn it on or off; its gear, or a right-click, opens its settings.
 */
public final class ModsPage extends Page {
    /** One mod on the page: a HUD element or a feature with its own on/off option. */
    public static final class Mod {
        final String name, desc, cat;
        final Theme.Icon icon;
        final BoolOption on;                    // null for Old Animations
        final HudModule module;                 // null for a feature
        final Supplier<Page> page;              // its full settings
        final List<Option<?>> options;          // what the config panel shows

        /** On or off. Old Animations keeps its own switch, in the mod that does it. */
        boolean isOn() { return on != null ? on.on() : OldAnimations.on(); }

        void flip() { if (on != null) on.toggle(); else OldAnimations.set(!OldAnimations.on()); }

        /** The owner's name for a custom element, else the built-in one. */
        String shownName() { return module != null ? module.displayName() : name; }

        String shownDesc() { return module != null ? module.displayDescription() : desc; }

        Mod(String name, String desc, String cat, Theme.Icon icon, BoolOption on, HudModule module, Supplier<Page> page,
            List<Option<?>> options) {
            this.name = name;
            this.desc = desc;
            this.cat = cat;
            this.icon = icon;
            this.on = on;
            this.module = module;
            this.page = page;
            this.options = options;
        }
    }

    static final String COMBAT = "Combat", COACHING = "Coaching", INFO = "Info", GAME = "Game";
    static final String[] CATS = {COMBAT, COACHING, INFO, GAME};

    private static List<Mod> mods;

    /** Every HUD element: the same list Edit layout moves around. */
    static List<Mod> mods() {
        if (mods != null) return mods;
        List<HudModule> combat = List.of(Hud.PANEL, Hud.SUMMARY, Hud.DIRECTION, Hud.COMBO, Hud.HIT, Hud.HITREG, Hud.CPS, Hud.PITCH);
        List<HudModule> coaching = List.of(Hud.COACH, Hud.HITMAP, Hud.PROFILE);
        List<Mod> m = new ArrayList<>();
        for (HudModule h : Hud.MODULES) m.add(hud(h, combat.contains(h) ? COMBAT : coaching.contains(h) ? COACHING : INFO));
        // 1.3.4-beta.13: what changes how the game looks, each with its own card (the Tweaks page before)
        m.add(game("Crosshair", "Your own crosshair, coloured by what you aim at", Theme.Icon.CROSSHAIR, Prefs.Crosshair.ENABLED, () -> Pages.CROSSHAIR));
        m.add(game("Nametags", "Size, background, health and ping, badges, tiers, nick hider", Theme.Icon.PEOPLE, Prefs.Tweaks.TAGS,
                NametagsPage::new));
        m.add(game("Old Animations", "1.7 and 1.8 animations, view and hand shake", Theme.Icon.RESET, null, OldAnimationsPage::new));
        m.add(game("Time & Weather", "The time and weather only you see", Theme.Icon.SUN, Prefs.Tweaks.TIME,
                () -> new OptionsPage("Time & Weather", Theme.Icon.SUN, null, Prefs.Tweaks.TIME, Prefs.Tweaks.TIME_OF_DAY,
                        Prefs.Tweaks.REAL_TIME, Prefs.Tweaks.TIME_SPEED, Prefs.Tweaks.WEATHER, Prefs.Tweaks.WEATHER_STRENGTH)));
        m.add(game("Hitboxes", "Your own hitboxes, with or without F3 + B", Theme.Icon.HUD, Prefs.Tweaks.HITBOX, ExtrasPage::hitboxes));
        // 1.3.14-beta.11
        m.add(game("Zoom", "Look closer with a key, scroll to go closer still", Theme.Icon.SEARCH, Extras.Zoom.ENABLED, ExtrasPage::zoom));
        m.add(game("World map", "Everywhere you've been, on the M key", Theme.Icon.LAND, Extras.Maps.ENABLED,
                () -> new OptionsPage("World map", Theme.Icon.LAND, null, Extras.Maps.ENABLED)));
        m.add(game("Waypoints", "Places you save, shown on your screen", Theme.Icon.MAP, Extras.Points.ENABLED, () -> Pages.WAYPOINTS));
        m.add(game("Motion blur", "Frame blending that's light on FPS, and four more kinds", Theme.Icon.FILM, Extras.Blur.ENABLED, ExtrasPage::blur));
        m.add(game("Chat", "Stack repeats, timestamps, hide words", Theme.Icon.CHAT, Extras.Chat.ENABLED, ExtrasPage::chat));
        // 1.3.14-beta.7: the small mods Vantage has its own version of
        m.add(game("Light", "Fullbright and steady night vision", Theme.Icon.BULB, Extras.Light.FULLBRIGHT, ExtrasPage::light));
        m.add(game("Held items", "Move, turn and resize what you hold, swing time", Theme.Icon.SWORD, Extras.Hand.ENABLED, ExtrasPage::hand));
        m.add(game("Screen overlays", "Fire, pumpkin, frost, portal, totem and vignette", Theme.Icon.EYE, Extras.Overlays.ENABLED, ExtrasPage::overlays));
        m.add(game("World", "Grass, lightning, fishing line and world border", Theme.Icon.GLOBE, Extras.World.ENABLED, ExtrasPage::world));
        m.add(game("Slot locks", "Lock inventory slots so nothing leaves them", Theme.Icon.SHIELD, Extras.Slots.ENABLED, ExtrasPage::slots));
        m.add(game("Kill sounds", "A sound when you win or lose a fight", Theme.Icon.NOTE, Extras.Cues.ENABLED, ExtrasPage::cues));
        m.add(game("Stream mode", "Hides names, addresses and coordinates", Theme.Icon.FILM, Extras.Stream.ENABLED, ExtrasPage::stream));
        m.add(game("Screenshots", "Copy, open or delete them from chat", Theme.Icon.PAGE, Extras.Shots.BUTTONS, ExtrasPage::shots));
        // 1.3.13: Instant sounds left the HUD page; it's under Settings > Sounds
        m.add(game("Damage tint", "The flash when something takes damage", Theme.Icon.POTION, Prefs.Tweaks.TINT, ExtrasPage::tint));
        mods = m;
        return m;
    }

    private static Mod hud(HudModule h, String cat) {
        List<Option<?>> o = new ArrayList<>(List.of(h.scale, h.color, h.labelColor, h.background, h.bgColor, h.opacity, h.border));
        if (h.oneColour != null) o.addAll(List.of(h.oneColour, h.bracketed, h.brackets));
        if (h.textAlign != null) o.add(h.textAlign);
        o.addAll(h.ownOptions());
        return new Mod(h.name, h.description, cat, h.icon(), h.enabled, h, () -> new ModulePage(h), o);
    }

    private static Mod game(String name, String desc, Theme.Icon icon, BoolOption on, Supplier<Page> page) {
        return new Mod(name, desc, GAME, icon, on, null, page, List.of());
    }

    public static int enabledCount() {
        int n = 0;
        for (Mod m : mods()) if (m.isOn() && listed(m)) n++;
        return n;
    }

    /** Custom text slots the owner hasn't written, and mods locked off for you, aren't counted or shown. */
    static boolean listed(Mod m) {
        if (Locks.gone(Locks.MOD + m.name) || vantage.ui.MenuEdits.gone("hud:" + m.name)) return false;
        return m.module != null ? m.module.listed() : !Locks.gone(m.on);
    }

    /** Locked off for players; you see it because you're staff. */
    static boolean marked(Mod m) { return m.on != null && Locks.marked(m.on.id) || Locks.marked(Locks.MOD + m.name); }

    public static int total() {
        int n = 0;
        for (Mod m : mods()) if (listed(m)) n++;
        return n;
    }

    // ------------------------------------------------------------------ page

    private static int tab;
    private static Mod selected;

    @Override public String title() { return "HUD"; }

    @Override public Theme.Icon icon() { return Theme.Icon.HUD; }

    @Override public List<String> tabs() {
        List<String> t = new ArrayList<>();
        t.add(tiles() ? "All" : "All [" + total() + "]");
        t.add("Enabled [" + enabledCount() + "]");
        for (String c : CATS) {
            int n = 0;
            for (Mod m : mods()) if (m.cat.equals(c) && listed(m)) n++;
            t.add(tiles() ? c : c + " [" + n + "]");
        }
        return t;
    }

    @Override public int selectedTab() { return tab; }

    @Override public void selectTab(int i) { tab = i; onFirst = null; }

    static final int DEFAULT = 0, A_TO_Z = 1, Z_TO_A = 2, ON_FIRST = 3;

    /** The mods that go first with "Enabled first", taken when the page opens so a card doesn't jump away as you switch it. */
    private static Set<Mod> onFirst;
    private static MenuScreen sortedFor;

    @Override public String sortName() { return Prefs.Appearance.HUD_SORT.text(); }

    @Override public void nextSort(boolean back) {
        if (back) Prefs.Appearance.HUD_SORT.previous(); else Prefs.Appearance.HUD_SORT.next();
        onFirst = null;
    }

    private static boolean tiles() { return Prefs.Appearance.HUD_VIEW.i() == 1; }

    @Override public List<Tool> tools(MenuScreen s) {
        if (vantage.ui.MenuEdits.editing()) return List.of();
        return List.of(new Tool(tiles() ? Theme.Icon.LIST : Theme.Icon.HUD, tiles() ? "Show small rows" : "Show big tiles", false, () -> {
            Prefs.Appearance.HUD_VIEW.next();
            vantage.config.Settings.save();
            s.fresh();
        }));
    }

    /** These in the order picked with the Sort button; ones that tie keep their default order. */
    static <T> List<T> sorted(List<T> items, int how, Function<T, String> name, Predicate<T> first) {
        Comparator<T> byName = Comparator.comparing(name, String.CASE_INSENSITIVE_ORDER);
        List<T> out = new ArrayList<>(items);
        if (how == A_TO_Z) out.sort(byName);
        else if (how == Z_TO_A) out.sort(byName.reversed());
        else if (how == ON_FIRST) out.sort(Comparator.comparing(x -> !first.test(x)));
        return out;
    }

    private static boolean shows(Mod m) {
        if (tab == 0) return true;
        if (tab == 1) return m.isOn();
        return m.cat.equals(CATS[Math.min(CATS.length - 1, tab - 2)]);
    }

    @Override public void build(MenuScreen s, Layout l) {
        if (onFirst == null || sortedFor != s) {
            onFirst = new HashSet<>();
            for (Mod m : mods()) if (m.isOn()) onFirst.add(m);
            sortedFor = s;
        }
        int how = vantage.ui.MenuEdits.editing() ? DEFAULT : Prefs.Appearance.HUD_SORT.i();
        List<Widget> cards = new ArrayList<>();
        for (Mod m : sorted(vantage.ui.MenuEdits.sort("hud", mods(), x -> x.name), how, x -> vantage.ui.MenuEdits.t(x.shownName()), onFirst::contains))
            if (shows(m) && listed(m)) cards.add(new Card(m, s));
        if (selected == null || !listed(selected)) selected = mods().stream().filter(ModsPage::listed).sorted(Comparator.comparing(m -> !m.isOn() || m.module == null)).findFirst().orElse(null);
        if (cards.isEmpty()) {
            l.add(new Widgets.Note(() -> tab == 1 ? "Nothing is on yet." : "Nothing here."));
            return;
        }
        l.grid(tiles() ? Math.max(2, Math.min(5, (l.width() + 6) / 96)) : l.width() >= 380 ? 3 : 2, cards);
    }

    /** 2.0.0: beside the big tiles, the settings of the one you clicked. */
    @Override public int sideWidth() { return tiles() && selected != null && listed(selected) && !vantage.ui.MenuEdits.editing() ? 184 : 0; }

    @Override public int leastWidth() { return 190; }

    @Override public boolean sideBelow() { return false; }

    /** Which rows the panel has: a switch in it can bring up more. */
    @Override public int shape() {
        if (sideWidth() == 0) return 0;
        if (selected.module == null) return whole(selected) ? selected.name.hashCode() * 31 + pageOf(selected).shape() : 0;
        int h = selected.name.hashCode();
        for (Option<?> o : selected.module.ownOptions()) h = h * 31 + (selected.module.matters(o) ? 1 : 0);
        for (Option<?> o : selected.module.lookOptions()) h = h * 31 + (selected.module.matters(o) ? 1 : 0);
        return h;
    }

    @Override public void buildSide(MenuScreen s, Layout l) {
        Mod m = selected;
        if (m == null) return;
        l.tight();
        l.add(new Widgets.Heading(m.shownName(), null));
        l.add(new Preview(m));
        if (m.on != null && !whole(m)) l.add(Widgets.option(m.on, s::requestRebuild));
        if (m.module != null) {
            HudModule h = m.module;
            l.add(Widgets.option(h.scale));
            for (HudModule.Group g : h.groups()) for (Option<?> o : g.options()) if (h.matters(o)) l.add(Widgets.option(o));
            for (Option<?> o : h.lookOptions()) if (h.matters(o) && o != h.scale) l.add(Widgets.option(o));
        } else {
            if (m.name.equals("Crosshair")) for (Option<?> o : CROSSHAIR) l.add(Widgets.option(o));
            else if (m.name.equals("Waypoints")) for (Option<?> o : WAYPOINTS) l.add(Widgets.option(o));
            else if (whole(m)) pageOf(m).build(s, l);
            else l.add(new Widgets.Note(m::shownDesc));
            l.end();
        }
        l.gap(4);
        if (m.module != null) l.row(new Widgets.Button("Move", Theme.Icon.MOVE, false, () -> {
            m.module.enabled.set(true);
            vantage.compat.Mc.setScreen(new vantage.hud.HudEditorScreen(s).select(m.module));
        }), new Widgets.Button("More", Theme.Icon.GEAR, false, () -> s.open(m.page.get())));
        else if (!whole(m)) l.add(new Widgets.Button("All settings", Theme.Icon.GEAR, false, () -> s.open(m.page.get())));
    }

    private static final List<Option<?>> CROSSHAIR = List.of(Prefs.Crosshair.SHAPE, Prefs.Crosshair.SIZE, Prefs.Crosshair.GAP, Prefs.Crosshair.THICKNESS, Prefs.Crosshair.CENTER_DOT,
            Prefs.Crosshair.DEFAULT_COLOR, Prefs.Crosshair.ON_PLAYER_COLOR, Prefs.Crosshair.CRIT_COLOR, Prefs.Crosshair.HIT_FLASH, Prefs.Crosshair.OUTLINE);
    private static final List<Option<?>> WAYPOINTS = List.of(Extras.Points.DEATH, Extras.Points.EDGE, Extras.Points.FIGHTS, Extras.Points.DISTANCE, Extras.Points.BEAM,
            Extras.Points.NAMES, Extras.Points.SIZE);

    /** The selected mod's own page, made once. */
    private static Page beside;
    private static Mod besideOf;

    private static Page pageOf(Mod m) {
        if (besideOf != m) { beside = m.page.get(); besideOf = m; }
        return beside;
    }

    /** Its page is only settings, so all of it fits in the panel. */
    private static boolean whole(Mod m) { return m.module == null && (pageOf(m) instanceof ExtrasPage || pageOf(m) instanceof OptionsPage || pageOf(m) instanceof NametagsPage); }

    // ------------------------------------------------------------------ the config panel's preview

    /** What the selected mod looks like: a HUD element's own drawing, or the feature's icon and what it does. */
    static final class Preview extends Widget {
        final Mod m;

        Preview(Mod m) {
            super(64);
            this.m = m;
        }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, 0x50000000, Theme.BORDER);
            if (m.module != null) {
                Tile.preview(c, m.module, x, y, w, h);
                return;
            }
            if (m.name.equals("Crosshair")) {
                c.g.push();
                c.g.translate(x + w / 2, y + h / 2);
                c.g.scale(2, 2);
                vantage.crosshair.Crosshair.paint(c.g, vantage.crosshair.Crosshair.spans(1, Prefs.Crosshair.GAP.i(), 0, 0),
                        vantage.crosshair.Crosshair.withOpacity(vantage.crosshair.Crosshair.colour(vantage.crosshair.Crosshair.State.DEFAULT)));
                c.g.pop();
                return;
            }
            c.g.push();
            c.g.translate(x + w / 2 - 9, y + 13);
            c.g.scale(2.2f, 2.2f);
            Theme.icon(c.g, m.icon, 0, 0, m.isOn() ? Theme.accent() : Theme.DIM);
            c.g.pop();
            List<String> lines = Theme.wrap(c.font, m.shownDesc(), w - 12);
            for (int i = 0; i < Math.min(2, lines.size()); i++) Theme.smallCentered(c.g, c.font, lines.get(i), x + w / 2, y + 40 + i * 9, Theme.LABEL);
        }
    }

    /** Draws a HUD module scaled to fit a box. Never lets a drawing error break the menu. */
    static final class Tile {
        static void preview(Widget.Ctx c, HudModule m, int px, int py, int pw, int ph) {
            Font f = c.font;
            int mw, mh;
            try {
                mw = Math.max(1, m.outerWidth(f));
                mh = Math.max(1, m.outerHeight(f));
            } catch (RuntimeException e) {
                return;
            }
            float sc = Math.min(1.5f, Math.min((pw - 12) / (float) mw, (ph - 12) / (float) mh));
            float dx = px + (pw - mw * sc) / 2f, dy = py + (ph - mh * sc) / 2f;
            c.g.push();
            c.g.translate(Math.round(dx), Math.round(dy));
            c.g.scale(sc, sc);
            vantage.ui.MenuEdits.hud(true);
            try {
                m.paint(c.g, f, true);
            } catch (RuntimeException e) {
                // a module that needs the game world for its preview: just leave it empty
            } finally {
                vantage.ui.MenuEdits.hud(false);
                c.g.pop();
            }
        }
    }

    // ------------------------------------------------------------------ a mod card

    static final class Card extends Widget implements vantage.ui.Movable {
        static final java.util.Map<Mod, Float> ANIM = new java.util.HashMap<>();
        final Mod m;
        final MenuScreen s;
        float anim;

        Card(Mod m, MenuScreen s) {
            super(24);
            this.m = m;
            this.s = s;
            this.anim = ANIM.getOrDefault(m, m.isOn() ? 1f : 0f);
        }

        /** A tile has its picture and its switch on top and its name at the bottom; its settings show beside the page. */
        private final boolean tile = tiles();

        private static final int TILE_H = 58, SWITCH_W = 24;

        @Override public void measure(Font f) { h = tile ? TILE_H : 24; }

        @Override public String moveGroup() { return "hud"; }

        @Override public String moveKey() { return m.name; }

        static final int GEAR_W = 24;

        int gearX() { return x + w - GEAR_W; }

        boolean overGear(Ctx c) { return !tile && Theme.inside(c.mx, c.my, gearX(), y, GEAR_W, h); }

        private boolean overSwitch(Ctx c) { return Theme.inside(c.mx, c.my, x + w - SWITCH_W - 12, y, SWITCH_W + 12, 26); }

        /** Its settings are the ones showing beside the page. */
        private boolean open() { return m == selected && s.hasSide(); }

        @Override public void render(Ctx c) {
            boolean on = m.isOn(), hot = over(c);
            anim += ((on ? 1 : 0) - anim) * Math.min(1, c.dt * 14);
            ANIM.put(m, anim);
            boolean gear = hot && overGear(c);
            if (tile) {
                tile(c, on, hot);
                return;
            }
            // off: a quiet grey card; on: an edge and tint in the theme's colour, and a bright name
            int accent = Theme.accent();
            Theme.frame(c.g, x, y, w, h, Theme.mix(hot ? Theme.ROW_HOVER : Theme.ROW, Theme.alpha(accent, hot ? 0x4C : 0x36), anim),
                    Theme.mix(hot ? Theme.BORDER_HOT : Theme.BORDER, accent, anim));
            int mid = y + (h - 8) / 2;
            Theme.icon(c.g, m.icon, x + 9, mid, Theme.mix(hot ? Theme.LABEL : Theme.DIM, Theme.accentSoft(), anim));
            boolean locked = marked(m);
            int end = gearX() - 5;
            if (locked) {
                int lw = Math.round(Theme.width(c.font, "LOCKED") * Theme.smallScale(c.g));
                Theme.small(c.g, c.font, "LOCKED", end - lw, mid + 1, Theme.WARN);
                end -= lw + 4;
            }
            int kw = badge(c, end, mid - 3);
            if (kw > 0) end -= kw + 4;
            vantage.ui.MenuEdits.key("hud:" + m.name);
            Theme.text(c.g, c.font, Theme.fit(c.font, m.shownName(), end - (x + 23)), x + 23, mid, Theme.mix(hot ? Theme.TEXT : Theme.LABEL, 0xFFFFFFFF, anim));
            vantage.ui.MenuEdits.key(null);
            // the gear, behind a thin line: the mod's settings
            c.g.fill(gearX(), y + 6, gearX() + 1, y + h - 6, Theme.mix(Theme.BORDER_HOT, Theme.alpha(accent, 0x70), anim));
            Theme.icon(c.g, Theme.Icon.GEAR, gearX() + 8, mid, gear ? 0xFFFFFFFF : Theme.LABEL);
            if (vantage.ui.MenuEdits.hidden("hud:" + m.name)) {
                Theme.box(c.g, x, y, w, h, 0xA0000000);
                Theme.small(c.g, c.font, "HIDDEN", x + w - 34, y + (h - 6) / 2, Theme.WARN);
            }
        }

        /** The key that turns it on and off, in a small box that ends at right; how wide it is, 0 without one. */
        private int badge(Ctx c, int right, int top) {
            String k = ModKeys.name(m);
            if (k == null) return 0;
            k = Theme.fit(c.font, k, Math.max(20, w / 2 - 14));
            int bw = Math.max(15, Theme.width(c.font, k) + 8);
            Theme.frame(c.g, right - bw, top, bw, 15, 0xB00A111C, Theme.alpha(Theme.accent(), 0xA0));
            Theme.centered(c.g, c.font, k, right - bw / 2, top + 4, Theme.TEXT);
            return bw;
        }

        private void tile(Ctx c, boolean on, boolean hot) {
            boolean open = open(), locked = marked(m), hidden = vantage.ui.MenuEdits.hidden("hud:" + m.name);
            Theme.frame(c.g, x, y, w, h, open ? Theme.CONTROL : hot ? Theme.ROW_HOVER : Theme.ROW, open ? Theme.accent() : hot ? Theme.BORDER_HOT : Theme.BORDER);
            c.g.push();
            c.g.translate(x + 10, y + 9);
            c.g.scale(1.8f, 1.8f);
            Theme.icon(c.g, m.icon, 0, 0, Theme.mix(Theme.DIM, Theme.accent(), anim));
            c.g.pop();
            if (locked || hidden) {
                String t = locked ? "Locked" : "Hidden";
                Theme.small(c.g, c.font, t, x + w - 8 - Math.round(Theme.width(c.font, t) * Theme.smallScale(c.g)), y + 11, Theme.WARN);
            } else Widgets.switchKnob(c.g, x + w - SWITCH_W - 8, y + 8, anim, true);
            vantage.ui.MenuEdits.key("hud:" + m.name);
            int kw = badge(c, x + w - 6, y + h - 20);
            Theme.text(c.g, c.font, Theme.fit(c.font, m.shownName(), w - 16 - (kw > 0 ? kw + 1 : 0)), x + 9, y + h - 16, Theme.mix(Theme.LABEL, Theme.TEXT, Math.max(anim, hot ? 1 : 0)));
            vantage.ui.MenuEdits.key(null);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0 && b != 1) return false;
            clickSound();
            if (b == 0 && (tile ? overSwitch(c) : !overGear(c))) { m.flip(); s.requestRebuild(); return true; }
            if (b == 0 && tile && s.hasSide()) {
                selected = m;
                s.freshSide();
                return true;
            }
            onFirst = null;   // it may be switched on or off in there
            s.open(m.page.get());
            return true;
        }

        @Override public String tooltip(Ctx c) { return overGear(c) ? "Settings" : null; }
    }
}
