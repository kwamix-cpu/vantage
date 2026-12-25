package vantage.ui.pages;

import com.google.gson.JsonObject;
import vantage.config.ChoiceOption;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.config.TextOption;
import vantage.remote.Live;
import vantage.ui.Cosmetics;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

import static vantage.ui.pages.StaffTools.args;
import static vantage.ui.pages.StaffTools.bool;
import static vantage.ui.pages.StaffTools.str;

/** Everything you can wear (1.3.15-beta.9): the kinds on the left, the cards in the middle, and you with it all on at the right. */
public final class LockerPage extends Page {
    private static final String[] KINDS = {"capes", "themes", "crosshair", "sounds"}, NAMES = {"Capes", "Themes", "Crosshairs", "Hit sounds"};
    private static final Theme.Icon[] ICONS = {Theme.Icon.SHIRT, Theme.Icon.BRUSH, Theme.Icon.CROSSHAIR, Theme.Icon.NOTE};
    /** The two colours each of Vantage's own themes and crosshair colours moves between, as their cards show them. */
    private static final String[][] THEME_COLORS = {{}, {"#FF6666", "#66B3FF"}, {"#E8BA3A", "#FFE08A"}, {"#7B5CFF", "#22C3E6"}, {"#FF5A1F", "#FFB020"}},
            CROSSHAIR_COLORS = {{}, {"#FF33AA", "#33CCFF"}, {"#E8BA3A", "#FFF2B0"}, {"#9BE7FF", "#FFFFFF"}};
    private static int kind;

    @Override public String title() { return "Locker"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIRT; }

    @Override public String subtitle() { return "Your capes, themes, crosshair colours and sounds"; }

    @Override public boolean searchable() { return true; }

    /** One thing in the locker, and what putting it on or taking it off does. */
    private record Thing(JsonObject look, boolean owned, boolean on, Runnable flip) {}

    private static List<Thing> things(int k) {
        List<Thing> out = new ArrayList<>();
        switch (k) {
            case 0 -> made(out, "capes", Prefs.Community.CAPE, null);
            case 1 -> {
                builtIn(out, Cosmetics.THEME_NAMES, THEME_COLORS, "theme:", Prefs.Appearance.EXCLUSIVE_THEME, Prefs.Community.THEME);
                made(out, "themes", Prefs.Community.THEME, Prefs.Appearance.EXCLUSIVE_THEME);
            }
            case 2 -> builtIn(out, Cosmetics.CROSSHAIR_NAMES, CROSSHAIR_COLORS, "crosshair:", Prefs.Crosshair.EXCLUSIVE_COLOR, null);
            default -> made(out, "sounds", Prefs.Community.SOUND_PACK, null);
        }
        out.sort(java.util.Comparator.comparing(t -> !t.owned));   // yours first
        return out;
    }

    /** What the owner made. other: the setting for Vantage's own ones, which this replaces. */
    private static void made(List<Thing> out, String list, TextOption o, ChoiceOption other) {
        for (JsonObject c : Live.all(list)) {
            // sound packs are for everyone who sees them
            boolean on = str(c, "id").equals(o.get()), own = list.equals("sounds") || bool(c, "own");
            out.add(new Thing(c, own, on, () -> {
                o.set(on ? "" : str(c, "id"));
                if (other != null) other.set(0);
            }));
        }
    }

    private static void builtIn(List<Thing> out, String[] names, String[][] colors, String item, ChoiceOption o, TextOption other) {
        for (int i = 1; i < names.length; i++) {
            int at = i;
            boolean on = o.i() == i && (other == null || other.get().isEmpty());
            out.add(new Thing(args("name", names[i], "a", colors[i][0], "b", colors[i][1]), Cosmetics.owns(item + names[i].toLowerCase(java.util.Locale.ROOT)), on, () -> {
                o.set(on ? 0 : at);
                if (other != null) other.set("");
            }));
        }
    }

    @Override public List<Nav> nav(MenuScreen s) {
        List<Nav> out = new ArrayList<>();
        for (int i = 0; i < KINDS.length; i++) {
            int at = i, n = things(i).size();
            out.add(new Nav(NAMES[i], n == 0 ? null : String.valueOf(n), ICONS[i], kind == i, () -> {
                kind = at;
                MoreWidgets.Player.face(at == 0);
                s.fresh();
            }));
        }
        return out;
    }

    @Override public Tool navButton() {
        if (Pages.STUDIO.gone()) return null;
        return new Tool(Theme.Icon.BRUSH, kind == 0 ? "Make a cape" : "Designer", false, () -> {
            if (vantage.compat.Mc.screen() instanceof MenuScreen s) s.open(Pages.STUDIO.on(KINDS[kind].equals("crosshair") ? "capes" : KINDS[kind]));
        });
    }

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        List<Widget> cards = new ArrayList<>();
        for (Thing t : things(kind)) cards.add(new MoreWidgets.LookCard(t.look, KINDS[kind], t.on, t.owned, null, () -> {
            if (!t.owned) { s.toast("You don't have " + str(t.look, "name") + " yet. The Vantage team gives them out in events and rewards."); return; }
            t.flip.run();
            Settings.save();
            if (kind == 0) vantage.badge.Presence.soon();
            if (kind == 3 && !t.on) vantage.remote.SoundPacks.hit(true);
            s.requestRebuild();
        }));
        if (cards.isEmpty()) l.add(new MoreWidgets.Empty(ICONS[kind], "Nothing here yet", kind == 0 ? "Capes from the Vantage team show up here." : "New ones from the Vantage team show up here."));
        else l.grid(sideWidth() > 0 && l.width() < 380 ? 3 : 4, cards);
        l.gap(6);
        if (kind == 0) l.add(Widgets.option(Prefs.Community.CAPES));
        if (kind == 1) l.add(Widgets.option(Prefs.Community.LOOKS));
        if (kind == 3 && !Prefs.Community.SOUND_PACK.get().isEmpty()) l.add(new Widgets.Button("Play the hit sound", Theme.Icon.NOTE, false, () -> vantage.remote.SoundPacks.hit(true)));
    }

    @Override public int sideWidth() { return 150; }

    @Override public void buildSide(MenuScreen s, Layout l) {
        l.tight();
        l.add(new Widgets.Heading("Your loadout", null));
        l.add(new MoreWidgets.Player(170, () -> Prefs.Community.CAPES.on() ? Live.byId("capes", Prefs.Community.CAPE.get()) : null));
        for (int i = 0; i < KINDS.length; i++) {
            String on = "None";
            for (Thing t : things(i)) if (t.on && t.owned) on = str(t.look, "name");
            String name = on;
            l.add(new Widgets.InfoRow(new String[]{"Cape", "Theme", "Crosshair", "Sounds"}[i], "", () -> name));
        }
    }
}
