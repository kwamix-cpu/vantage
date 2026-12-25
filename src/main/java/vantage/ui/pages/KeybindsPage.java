package vantage.ui.pages;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.Binds;
import vantage.Vantage;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.config.TextOption;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Every keybind, Vantage's, the game's and other mods' (1.3.14-beta.7; only Vantage's since 1.3.13): search by name or
 * key, keys used twice, favourites, groups you can fold and reset. The ideas are Controlling's (MIT, Jaredlll08); none of
 * its code is used. Click a key and press the new one; Esc clears it, mouse buttons work too.
 */
public final class KeybindsPage extends Page {
    private static final String[] SHOW = {"All", "Used twice", "Favourites", "Changed", "Not set"};
    private static final String[] SORT = {"By group", "A to Z", "By key"};
    private static final String VANTAGE = "Vantage", STARRED = "Favourites";

    private static String query = "";
    private static int show, sort;
    /** What a second click on "Reset all" or a group's reset will do; one click only asks. */
    private static String sure = "";

    @Override public String title() { return "Keybinds"; }

    @Override public Theme.Icon icon() { return Theme.Icon.KEYS; }

    @Override public String subtitle() { return "Click a key, then press the new one. Esc clears it"; }

    /** Every keybind with its name, Vantage's first, then the game's order. */
    private static List<Binds.Bind> every() {
        List<Binds.Bind> out = new ArrayList<>();
        Set<KeyMapping> ours = new java.util.HashSet<>();
        for (Binds.Bind b : Binds.all()) {
            ours.add(b.key());
            if (!b.gone()) out.add(b);
        }
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings)
            if (!ours.contains(k)) out.add(new Binds.Bind(k, Component.translatable(k.getName()).getString(), ""));
        return out;
    }

    private static String group(Binds.Bind b) {
        for (Binds.Bind v : Binds.all()) if (v.key() == b.key()) return VANTAGE;
        return b.key().getCategory().label().getString();
    }

    private static String keyText(Binds.Bind b) {
        String k = Vantage.keyName(b.key());
        return k == null ? "" : k;
    }

    private static boolean shown(Binds.Bind b) {
        boolean in = switch (show) {
            case 1 -> !Binds.clashes(b.key()).isEmpty();
            case 2 -> has(Prefs.Appearance.KEY_STARS, b.key().getName());
            case 3 -> !b.key().isDefault();
            case 4 -> b.key().isUnbound();
            default -> true;
        };
        if (!in || query.isBlank()) return in;
        String q = query.toLowerCase(Locale.ROOT).trim();
        // one letter is a key you're looking for, not every name with that letter in it
        if (keyText(b).equalsIgnoreCase(q)) return true;
        return q.length() > 1 && (b.name().toLowerCase(Locale.ROOT).contains(q) || keyText(b).toLowerCase(Locale.ROOT).contains(q)
                || group(b).toLowerCase(Locale.ROOT).contains(q));
    }

    @Override public void build(MenuScreen s, Layout l) {
        List<Binds.Bind> all = every();
        l.row(new Widgets.TextBox("keys.search", "Search by name or key, like Sneak or R", () -> query, q -> { query = q; s.requestRebuild(); }, 32, Theme.Icon.SEARCH),
                new Widgets.Chips(SORT, () -> sort, i -> { sort = i; s.requestRebuild(); }));
        long twice = all.stream().filter(b -> !Binds.clashes(b.key()).isEmpty()).count();
        String[] names = SHOW.clone();
        if (twice > 0) names[1] += " (" + twice + ")";
        l.row(new Widgets.Chips(names, () -> show, i -> { show = i; s.requestRebuild(); }), new Layout.Spacer(1));

        List<Binds.Bind> list = new ArrayList<>(all.stream().filter(KeybindsPage::shown).toList());
        Map<String, List<Binds.Bind>> groups = new LinkedHashMap<>();
        if (sort == 0) {
            if (show != 2) for (Binds.Bind b : list)
                if (has(Prefs.Appearance.KEY_STARS, b.key().getName())) groups.computeIfAbsent(STARRED, k -> new ArrayList<>()).add(b);
            for (Binds.Bind b : list) groups.computeIfAbsent(group(b), k -> new ArrayList<>()).add(b);
        } else {
            list.sort(sort == 1 ? Comparator.comparing(b -> b.name().toLowerCase(Locale.ROOT))
                    : Comparator.comparing((Binds.Bind b) -> b.key().isUnbound()).thenComparing(b -> keyText(b).toLowerCase(Locale.ROOT)));
            int half = (list.size() + 1) / 2;
            if (!list.isEmpty()) groups.put("Keybinds", list.subList(0, half));
            if (list.size() > half) groups.put("", list.subList(half, list.size()));
        }
        if (groups.isEmpty()) {
            l.card("Nothing here");
            l.add(new Widgets.Note(() -> show == 1 ? "No key is used twice." : show == 2 ? "Click the star next to a keybind to keep it here." : "No keybind matches."));
            l.end();
        }
        Layout[] c = l.tight().columns();
        for (var g : groups.entrySet()) {
            // each group goes under the shorter column, so both stay about as long
            Layout at = sort != 0 ? (g.getKey().isEmpty() ? c[1] : c[0]) : c[0].y() <= c[1].y() ? c[0] : c[1];
            String name = g.getKey();
            boolean folds = sort == 0 && query.isBlank();
            boolean folded = folds && has(Prefs.Appearance.KEY_FOLDED, name);
            at.card(null);
            if (sort == 0) at.add(new GroupHead(s, name, g.getValue(), folds, folded));
            else at.add(new Widgets.Heading(name.isEmpty() ? " " : name, name.isEmpty() ? null : list.size() + " keybinds"));
            if (!folded) for (Binds.Bind b : g.getValue()) at.add(new KeyRow(s, b));
            at.end();
        }
        l.join(c);

        l.card("All keybinds");
        l.row(confirm(s, "all", "Reset all", "Every keybind is back to its default.", () -> all.forEach(b -> Hooks.resetBind(b.key()))),
                confirm(s, "vantage", "Clear Vantage's", "Every Vantage keybind is cleared.", () -> Binds.all().forEach(b -> Hooks.rebind(b.key(), -1, -1))),
                new Widgets.Button("Minecraft's own list", Theme.Icon.KEYS, false, () -> openGameList(s)));
        l.end();
    }

    /** A button that asks once before it does something you can't take back. */
    private static Widgets.Button confirm(MenuScreen s, String id, String text, String done, Runnable action) {
        return new Widgets.Button(sure.equals(id) ? "Sure? Click again" : text, Theme.Icon.RESET, sure.equals(id), () -> {
            if (sure.equals(id)) {
                sure = "";
                action.run();
                s.toast(done);
            } else sure = id;
            s.requestRebuild();
        });
    }

    // ------------------------------------------------------------------ the game's Key Binds button

    /** True while the game's own list was asked for, so it isn't swapped for this page. */
    private static boolean gameList;

    private static void openGameList(MenuScreen s) {
        gameList = true;
        try {
            Mc.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(s, Minecraft.getInstance().options));
        } finally {
            gameList = false;
        }
    }

    /** The screen to open instead of the game's Key Binds, or null to leave it. */
    public static MenuScreen instead(net.minecraft.client.gui.screens.Screen opening) {
        if (gameList || !Prefs.Appearance.KEY_MENU.on() || opening == null
                || opening.getClass() != net.minecraft.client.gui.screens.options.controls.KeyBindsScreen.class) return null;
        var from = Mc.screen();
        if (from instanceof MenuScreen) return null;
        query = "";
        sure = "";
        return new MenuScreen(new KeybindsPage()).from(from);
    }

    // ------------------------------------------------------------------ remembered names

    private static Set<String> names(TextOption o) {
        Set<String> out = new LinkedHashSet<>(List.of(o.get().split("\\|")));
        out.remove("");
        return out;
    }

    private static boolean has(TextOption o, String name) { return ("|" + o.get() + "|").contains("|" + name + "|"); }

    private static void flip(TextOption o, String name) {
        Set<String> n = names(o);
        if (!n.remove(name)) n.add(name);
        o.set(String.join("|", n));
        Settings.save();
    }

    // ------------------------------------------------------------------ rows

    /** A group's name: click to fold it, with a reset for all of its keys. */
    static final class GroupHead extends Widget {
        final MenuScreen s;
        final String name;
        final List<Binds.Bind> binds;
        final boolean folds, folded;

        GroupHead(MenuScreen s, String name, List<Binds.Bind> binds, boolean folds, boolean folded) {
            super(14);
            this.s = s;
            this.name = name;
            this.binds = binds;
            this.folds = folds;
            this.folded = folded;
        }

        private boolean changed() { return binds.stream().anyMatch(b -> !b.key().isDefault()); }

        private String reset() { return sure.equals("group:" + name) ? "Sure?" : "Reset"; }

        private boolean overReset(Ctx c) {
            int rw = Theme.width(c.font, reset()) + 8;
            return changed() && Theme.inside(c.mx, c.my, x + w - rw, y - 2, rw, h);
        }

        @Override public void render(Ctx c) {
            if (folds) for (int i = 0; i < 4; i++)
                if (folded) c.g.fill(x + 2 + i, y + 1 + i, x + 3 + i, y + 8 - i, Theme.LABEL);
                else c.g.fill(x + 1 + i, y + 2 + i, x + 8 - i, y + 3 + i, Theme.LABEL);
            int tx = x + (folds ? 13 : 0);
            Theme.text(c.g, c.font, name, tx, y, Theme.accentSoft());
            Theme.text(c.g, c.font, String.valueOf(binds.size()), tx + Theme.width(c.font, name) + 6, y, Theme.DIM);
            if (changed()) Theme.right(c.g, c.font, reset(), x + w - 4, y, sure.equals("group:" + name) ? Theme.WARN : overReset(c) ? Theme.TEXT : Theme.LABEL);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            if (overReset(c)) {
                if (sure.equals("group:" + name)) {
                    sure = "";
                    for (Binds.Bind b : binds) Hooks.resetBind(b.key());
                    s.toast(name + " is back to its defaults.");
                } else sure = "group:" + name;
            } else if (folds) flip(Prefs.Appearance.KEY_FOLDED, name);
            else return false;
            clickSound();
            s.requestRebuild();
            return true;
        }
    }

    /** One keybind: a star, its name, and a box with its key that listens for a new one when clicked. */
    static final class KeyRow extends Widget {
        /** The keybind waiting for a key, if any. Only one listens at a time. */
        static KeyMapping listening;
        final MenuScreen s;
        final Binds.Bind bind;

        KeyRow(MenuScreen s, Binds.Bind bind) {
            super(Widgets.COMPACT);
            this.s = s;
            this.bind = bind;
        }

        KeyMapping k() { return bind.key(); }

        static final int BOX = 96;

        int boxX() { return x + w - Widgets.PAD - BOX; }

        int resetX() { return boxX() - 16; }

        boolean overReset(Ctx c) { return !k().isDefault() && Theme.inside(c.mx, c.my, resetX(), y + (h - 12) / 2, 12, 12); }

        boolean overStar(Ctx c) { return Theme.inside(c.mx, c.my, x + 4, y + (h - 14) / 2, 14, 14); }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f);
            boolean star = has(Prefs.Appearance.KEY_STARS, k().getName());
            if (star || hover > 0.05f) Theme.icon(c.g, Theme.Icon.STAR, x + 7, y + (h - 8) / 2, star ? Theme.WARN : overStar(c) ? Theme.TEXT : Theme.OFF);
            List<String> clash = Binds.clashes(k());
            int tx = x + 20, maxW = resetX() - 4 - tx;
            Theme.text(c.g, c.font, Theme.fit(c.font, bind.name(), maxW), tx, y + (h - 8) / 2, Theme.TEXT);
            if (!k().isDefault())
                Theme.icon(c.g, Theme.Icon.RESET, resetX() + 2, y + (h - 8) / 2, overReset(c) ? Theme.TEXT : Theme.DIM);
            boolean on = listening == k();
            boolean hot = Theme.inside(c.mx, c.my, boxX(), y + 3, BOX, h - 6);
            int border = on ? Theme.accent() : !clash.isEmpty() ? Theme.WARN : hot ? Theme.BORDER_HOT : Theme.BORDER;
            Theme.frame(c.g, boxX(), y + 3, BOX, h - 6, on ? Theme.alpha(Theme.accent(), 0x30) : Theme.CONTROL, border);
            String key = Vantage.keyName(k());
            String keyText = on ? "> press a key <" : key == null ? "Not set" : key;
            int col = on ? Theme.TEXT : key == null ? Theme.DIM : !clash.isEmpty() ? Theme.WARN : Theme.TEXT;
            keyText = Theme.fit(c.font, keyText, BOX - 8);
            Theme.text(c.g, c.font, keyText, boxX() + (BOX - Theme.width(c.font, keyText)) / 2, y + (h - 8) / 2, col);
        }

        private void done() {
            listening = null;
            clickSound();
            s.requestRebuild();
        }

        @Override public boolean click(Ctx c, int button) {
            if (listening == k()) {
                Hooks.rebind(k(), -1, button);
                done();
                return true;
            }
            if (button != 0) return false;
            clickSound();
            if (overStar(c)) {
                flip(Prefs.Appearance.KEY_STARS, k().getName());
                s.requestRebuild();
            } else if (overReset(c)) {
                Hooks.resetBind(k());
                s.requestRebuild();
            } else listening = k();
            return true;
        }

        @Override public boolean key(Ctx c, int key) {
            if (listening != k()) return false;
            if (key == 256) Hooks.rebind(k(), -1, -1); // Esc clears it, like the game's controls
            else Hooks.rebind(k(), key, -1);
            done();
            return true;
        }

        @Override public String tooltip(Ctx c) {
            if (overReset(c)) return "Back to the default key";
            if (overStar(c)) return has(Prefs.Appearance.KEY_STARS, k().getName()) ? "Take out of favourites" : "Add to favourites";
            List<String> clash = Binds.clashes(k());
            return clash.isEmpty() ? null : "Also used by: " + String.join(", ", clash);
        }
    }
}
