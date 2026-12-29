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
    private static final String[] KINDS = {"capes", "wings", "themes", "sounds"}, NAMES = {"Capes", "Wings", "Themes", "Hit sounds"};
    private static final Theme.Icon[] ICONS = {Theme.Icon.SHIRT, Theme.Icon.WINGS, Theme.Icon.BRUSH, Theme.Icon.NOTE};
    private static final int CAPES = 0, WINGS = 1, THEMES = 2, SOUNDS = 3;
    /** The two colours each of Vantage's own themes moves between, as their cards show them. */
    static final String[][] THEME_COLORS = {{}, {"#FF6666", "#66B3FF"}, {"#E8BA3A", "#FFE08A"}, {"#7B5CFF", "#22C3E6"}, {"#FF5A1F", "#FFB020"}};
    private static int kind;

    @Override public String title() { return "Cosmetics"; }

    /** Its name before 1.3.17: older versions and what's saved still use it. */
    @Override public String key() { return "Locker"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIRT; }

    @Override public String subtitle() { return "Your capes, wings, themes and sounds"; }

    @Override public boolean searchable() { return true; }

    /** One thing in the locker, and what putting it on or taking it off does. */
    private record Thing(JsonObject look, boolean owned, boolean on, Runnable flip) {}

    private static List<Thing> things(int k) {
        List<Thing> out = new ArrayList<>();
        switch (k) {
            case CAPES -> made(out, "capes", Prefs.Community.CAPE, null);
            case WINGS -> made(out, "wings", Prefs.Community.WINGS, null);
            case THEMES -> {
                builtIn(out, Cosmetics.THEME_NAMES, THEME_COLORS, "theme:", Prefs.Appearance.EXCLUSIVE_THEME, Prefs.Community.THEME);
                made(out, "themes", Prefs.Community.THEME, Prefs.Appearance.EXCLUSIVE_THEME);
            }
            default -> made(out, "sounds", Prefs.Community.SOUND_PACK, null);
        }
        out.sort(java.util.Comparator.comparing(t -> !t.owned));   // yours first
        return out;
    }

    /** What the owner made. other: the setting for Vantage's own ones, which this replaces. */
    private static void made(List<Thing> out, String list, TextOption o, ChoiceOption other) {
        for (JsonObject c : Live.all(list)) {
            if (vantage.remote.Hub.asPlayer && bool(c, "hid")) continue;   // players don't get unreleased ones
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
            boolean on = o.i() == i && other.get().isEmpty();
            out.add(new Thing(args("name", names[i], "a", colors[i][0], "b", colors[i][1]), Cosmetics.owns(item + names[i].toLowerCase(java.util.Locale.ROOT)), on, () -> {
                o.set(on ? 0 : at);
                other.set("");
            }));
        }
    }

    @Override public List<Nav> nav(MenuScreen s) {
        List<Nav> out = new ArrayList<>();
        for (int i = 0; i < KINDS.length; i++) {
            int at = i, n = things(i).size();
            out.add(new Nav(NAMES[i], n == 0 ? null : String.valueOf(n), ICONS[i], kind == i, () -> {
                kind = at;
                MoreWidgets.Player.face(at <= WINGS);
                s.fresh();
            }));
        }
        return out;
    }

    @Override public Tool navButton() {
        if (Pages.STUDIO.gone()) return null;
        return new Tool(Theme.Icon.BRUSH, kind == CAPES ? "Make a cape" : kind == WINGS ? "Make wings" : "Designer", false, () -> {
            if (vantage.compat.Mc.screen() instanceof MenuScreen s) s.open(Pages.STUDIO.on(KINDS[kind]));
        });
    }

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        List<Widget> cards = new ArrayList<>();
        for (Thing t : things(kind)) cards.add(new MoreWidgets.LookCard(t.look, KINDS[kind], t.on, t.owned, null, () -> {
            if (!t.owned) { s.toast("You don't have " + str(t.look, "name") + " yet. The Overglow team gives them out in events and rewards."); return; }
            t.flip.run();
            Settings.save();
            if (kind <= WINGS) vantage.badge.Presence.soon();
            if (kind == SOUNDS && !t.on) vantage.remote.SoundPacks.hit(true);
            s.requestRebuild();
        }));
        if (cards.isEmpty()) l.add(new MoreWidgets.Empty(ICONS[kind], "Nothing here yet", kind <= WINGS ? NAMES[kind] + " from the Overglow team show up here." : "New ones from the Overglow team show up here."));
        else l.grid(sideWidth() > 0 && l.width() < 380 ? 3 : 4, cards);
        l.gap(6);
        if (kind == CAPES) {
            l.add(Widgets.option(Prefs.Community.CAPES));
            if (Live.verified(net.minecraft.client.Minecraft.getInstance().getUser().getName())) l.add(new Widgets.SwitchRow(Prefs.Community.WAVE.label, Prefs.Community.WAVE.description, Prefs.Community.WAVE::on, () -> {
                Prefs.Community.WAVE.toggle();
                Settings.save();
                vantage.badge.Presence.soon();   // the others see it right away
            }));
        }
        if (kind == WINGS) l.add(Widgets.option(Prefs.Community.SHOW_WINGS));
        if (kind == THEMES) l.add(Widgets.option(Prefs.Community.LOOKS));
        if (kind == SOUNDS && !Prefs.Community.SOUND_PACK.get().isEmpty()) l.add(new Widgets.Button("Play the hit sound", Theme.Icon.NOTE, false, () -> vantage.remote.SoundPacks.hit(true)));
    }

    /** The cape or the wings you have on, or null. */
    public static JsonObject wearing(boolean wings) {
        if (wings) return Prefs.Community.SHOW_WINGS.on() ? Live.byId("wings", Prefs.Community.WINGS.get()) : null;
        return Prefs.Community.CAPES.on() ? Live.byId("capes", Prefs.Community.CAPE.get()) : null;
    }

    @Override public int sideWidth() { return 150; }

    @Override public void buildSide(MenuScreen s, Layout l) {
        l.tight();
        l.add(new Widgets.Heading("Your loadout", null));
        l.add(new MoreWidgets.Player(170, () -> wearing(false)).back(() -> {
            JsonObject on = wearing(true);
            return on == null ? null : vantage.badge.Wings.of(on);
        }));
        for (int i = 0; i < KINDS.length; i++) {
            String on = "None";
            for (Thing t : things(i)) if (t.on && t.owned) on = str(t.look, "name");
            String name = on;
            l.add(new Widgets.InfoRow(new String[]{"Cape", "Wings", "Theme", "Sounds"}[i], "", () -> name));
        }
    }
}
