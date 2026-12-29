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
import vantage.ui.SkinWidgets;
import vantage.ui.Skins;
import vantage.ui.You;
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
    private static final String[] KINDS = {"capes", "wings", "skins", "themes", "sounds"}, NAMES = {"Capes", "Wings", "Skins", "Themes", "Hit sounds"};
    private static final Theme.Icon[] ICONS = {Theme.Icon.SHIRT, Theme.Icon.WINGS, Theme.Icon.USER, Theme.Icon.BRUSH, Theme.Icon.NOTE};
    private static final int CAPES = 0, WINGS = 1, SKINS = 2, THEMES = 3, SOUNDS = 4;
    /** The two colours each of Vantage's own themes moves between, as their cards show them. */
    static final String[][] THEME_COLORS = {{}, {"#FF6666", "#66B3FF"}, {"#E8BA3A", "#FFE08A"}, {"#7B5CFF", "#22C3E6"}, {"#FF5A1F", "#FFB020"}};
    private static int kind;

    @Override public String title() { return "Cosmetics"; }

    /** Its name before 1.3.17: older versions and what's saved still use it. */
    @Override public String key() { return "Locker"; }

    @Override public Theme.Icon icon() { return Theme.Icon.SHIRT; }

    @Override public String subtitle() { return "Your capes, wings, skins, themes and sounds"; }

    @Override public boolean searchable() { return true; }

    @Override public String part() { return NAMES[kind]; }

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
            int at = i, n = i == SKINS ? Skins.all().size() + 1 : things(i).size();
            out.add(new Nav(NAMES[i], n == 0 ? null : String.valueOf(n), ICONS[i], kind == i, () -> {
                kind = at;
                MoreWidgets.Player.face(at <= WINGS);
                if (at != SKINS) Skins.pick(null);
                s.fresh();
            }));
        }
        return out;
    }

    @Override public Tool navButton() {
        if (Pages.STUDIO.gone() || kind == SKINS) return null;
        return new Tool(Theme.Icon.BRUSH, kind == CAPES ? "Make a cape" : kind == WINGS ? "Make wings" : "Designer", false, () -> {
            if (vantage.compat.Mc.screen() instanceof MenuScreen s) s.open(Pages.STUDIO.on(KINDS[kind]));
        });
    }

    /** Its switches are up beside the search box (2.0.1; under the last card before). */
    @Override public List<Flip> flips(MenuScreen s) {
        List<Flip> out = new ArrayList<>();
        switch (kind) {
            case CAPES -> {
                out.add(flip(Prefs.Community.CAPES));
                if (Live.verified(net.minecraft.client.Minecraft.getInstance().getUser().getName())) out.add(flip(Prefs.Community.WAVE));
            }
            case WINGS -> out.add(flip(Prefs.Community.SHOW_WINGS));
            case THEMES -> out.add(flip(Prefs.Community.LOOKS));
            default -> { }
        }
        return out;
    }

    private static Flip flip(vantage.config.BoolOption o) {
        return new Flip(o.label, o.description, o::on, () -> {
            o.toggle();
            Settings.save();
            vantage.badge.Presence.soon();   // the others see it right away
        });
    }

    @Override public List<Tool> tools(MenuScreen s) {
        return kind == SOUNDS && !Prefs.Community.SOUND_PACK.get().isEmpty() ? List.of(new Tool(Theme.Icon.NOTE, "Play the hit sound", false, () -> vantage.remote.SoundPacks.hit(true))) : List.of();
    }

    @Override public void build(MenuScreen s, Layout l) {
        l.tight();
        if (kind == SKINS && !searching) { skins(s, l); return; }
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
        else l.grid(l.width() < 380 ? 3 : 4, cards);
        if (searching) {   // so Search finds the switches
            for (var o : List.of(Prefs.Community.CAPES, Prefs.Community.SHOW_WINGS, Prefs.Community.LOOKS)) l.add(Widgets.option(o));
            l.add(new Widgets.ActionRow("Skins", "Change your Minecraft skin", "Open", false, () -> { kind = SKINS; s.open(this); }));
        }
    }

    // ------------------------------------------------------------------ skins

    private void skins(MenuScreen s, Layout l) {
        List<Widget> cards = new ArrayList<>();
        Skins.Skin on = Skins.trying();
        cards.add(new SkinWidgets.Card("Current skin", "Wearing it", You::skin, on == null, true, () -> { Skins.pick(null); s.freshSide(); }, null));
        cards.add(new SkinWidgets.Add(() -> vantage.compat.PickFile.picture("Pick a skin file", f -> later(s, () -> add(s, f)), why -> later(s, () -> s.toast(why)))));
        for (Skins.Skin k : Skins.all()) {
            boolean picked = on != null && on.id().equals(k.id());
            cards.add(new SkinWidgets.Card(k.name(), picked ? "Trying it on" : k.slim() ? "Slim arms" : "Regular arms", () -> Skins.look(k, k.slim()), picked, false,
                    () -> { Skins.pick(k.id()); s.freshSide(); }, k.file() == null ? null : () -> { Skins.remove(k); s.freshSide(); }));
        }
        l.grid(l.width() < 380 ? 3 : 4, cards);
    }

    private static void later(MenuScreen s, Runnable r) { net.minecraft.client.Minecraft.getInstance().execute(r); }

    private static void add(MenuScreen s, java.nio.file.Path f) {
        String wrong = Skins.add(f);
        if (wrong != null) s.toast(wrong);
        else MoreWidgets.Player.face(false);
        s.freshSide();
    }

    @Override public boolean dropped(MenuScreen s, List<java.nio.file.Path> files) {
        if (kind != SKINS) return false;
        for (java.nio.file.Path f : files) add(s, f);
        return true;
    }

    /** The picture and the words on the right change with these. */
    @Override public int shape() { return kind != SKINS ? 0 : (Skins.busy() ? 1 : 0) + 2 * Skins.said().hashCode(); }

    private void skinSide(MenuScreen s, Layout l) {
        Skins.Skin on = Skins.trying();
        l.add(new Widgets.Heading("Try it on", null));
        l.add(new MoreWidgets.Player(219, () -> null).skin(Skins::shown));
        l.gap(4);
        l.add(new Widgets.Note(() -> "Arms"));
        l.add(new SkinWidgets.Arms(() -> { if (on != null) s.requestRebuild(); }));
        l.gap(6);
        l.add(new Widgets.Button(() -> Skins.busy() ? "Applying..." : Skins.wait0() > 0 && on != null ? "Wait " + Skins.wait0() + " s" : "Apply skin", Theme.Icon.CHECK, true,
                () -> on != null && !Skins.busy() && Skins.wait0() == 0 && Skins.signedIn(), Skins::apply)).h = 28;
        l.gap(12);
        if (!Skins.said().isEmpty()) l.add(new SkinWidgets.Said(Skins.said(), Skins.failed()));
        else l.add(new Widgets.Note(() -> !Skins.signedIn() ? "This account isn't signed in to Minecraft, so it has no skin to change." : on == null ? "Pick a skin to try it on." : "Changes your real Minecraft skin, so everyone sees it."));
    }

    /** The cape or the wings you have on, or null. */
    public static JsonObject wearing(boolean wings) {
        if (wings) return Prefs.Community.SHOW_WINGS.on() ? Live.byId("wings", Prefs.Community.WINGS.get()) : null;
        return Prefs.Community.CAPES.on() ? Live.byId("capes", Prefs.Community.CAPE.get()) : null;
    }

    @Override public int sideWidth() { return 186; }

    @Override public void buildSide(MenuScreen s, Layout l) {
        l.tight();
        if (kind == SKINS) { skinSide(s, l); return; }
        l.add(new Widgets.Heading("Your loadout", null));
        l.add(new MoreWidgets.Player(219, () -> wearing(false)).back(() -> {
            JsonObject on = wearing(true);
            return on == null ? null : vantage.badge.Wings.of(on);
        }));
        l.add(new Widgets.InfoRow("Skin", "", () -> "Your skin"));
        for (int i = 0; i < KINDS.length; i++) {
            if (i == SKINS) continue;
            String on = "None";
            for (Thing t : things(i)) if (t.on && t.owned) on = str(t.look, "name");
            String name = on;
            l.add(new Widgets.InfoRow(new String[]{"Cape", "Wings", "", "Theme", "Sounds"}[i], "", () -> name));
        }
    }
}
