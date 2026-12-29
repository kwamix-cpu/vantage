package vantage.ui.pages;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import vantage.badge.Roles;
import vantage.config.Prefs;
import vantage.remote.Hub;
import vantage.remote.ModMode;
import vantage.remote.SoundPacks;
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
import static vantage.ui.pages.StaffTools.str;

/**
 * The designer (1.3.15-beta.9): capes, wings, themes, seasonal looks, sound packs and, for the owner, roles. For the owner, and since 1.3.17 for staff whose role
 * may design (managers, unless the owner takes it away). It only works in Mod Mode, for the owner too. The list on the left has the kinds, or the
 * parts of the one that's open; the right always shows how it looks, with Save under it.
 */
final class StudioPage extends Page {
    private static final String[] KINDS = {"capes", "wings", "themes", "looks", "sounds", "roles"}, ONE = {"cape", "wings", "theme", "look", "sound pack", "role"};
    private static final Theme.Icon[] ICONS = {Theme.Icon.SHIRT, Theme.Icon.WINGS, Theme.Icon.BRUSH, Theme.Icon.SUN, Theme.Icon.NOTE, Theme.Icon.SHIELD};
    private static int kind;

    static boolean makes(String id) { return List.of(KINDS).contains(id); }

    /** The list with this name, or null when it isn't made here. */
    static String kindNamed(String name) {
        for (String k : KINDS) if (StaffCreate.name(k).equals(name)) return k;
        return null;
    }

    /** This page on one of the kinds. */
    StudioPage on(String id) {
        StaffCreate.close();
        kind = Math.max(0, List.of(KINDS).indexOf(id));
        return this;
    }

    @Override public String title() { return "Designer"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BRUSH; }

    @Override public boolean gone() { return !Hub.can("design") && (Roles.mine() != Roles.Role.OWNER || Hub.asPlayer); }

    private static boolean open() { return StaffCreate.isOpen(); }

    /** Designing only works in Mod Mode. What was open stays, for when it's back on. */
    static boolean modMode() { return Prefs.Updates.MOD_MODE.on(); }

    @Override public List<String> path() {
        if (!open()) return List.of();
        String n = str(StaffCreate.draft(), "name");
        return List.of(n.isEmpty() ? "New " + ONE[kind] : n);
    }

    @Override public void up(int keep) { if (keep == 0) StaffCreate.close(); }

    @Override public List<Nav> nav(MenuScreen s) {
        List<Nav> out = new ArrayList<>();
        if (!modMode()) return out;
        if (open()) {
            String[] steps = StaffCreate.steps(KINDS[kind]);
            for (int i = 0; i < steps.length; i++) {
                int at = i;
                out.add(new Nav(steps[i], null, null, StaffCreate.step() == i, () -> { StaffCreate.step(at); s.fresh(); }));
            }
        } else for (int i = 0; i < KINDS.length; i++) {
            int at = i;
            if (KINDS[i].equals("roles") && !Hub.owner()) continue;   // only the owner hands out roles
            out.add(new Nav(StaffCreate.name(KINDS[i]), null, ICONS[i], kind == i, () -> { kind = at; s.fresh(); }));
        }
        return out;
    }

    @Override public Tool navButton() {
        if (!modMode()) return null;
        return open() ? new Tool(Theme.Icon.BACK, "All " + (KINDS[kind].equals("roles") ? "roles" : StaffCreate.name(KINDS[kind]).toLowerCase(java.util.Locale.ROOT)), false, () -> { StaffCreate.close(); fresh(); })
                : new Tool(Theme.Icon.PLUS, "New " + ONE[kind], false, StudioPage::create);
    }

    private static void create() {
        StaffCreate.create(KINDS[kind]);
        MoreWidgets.Player.face(true);
        fresh();
    }

    private static void fresh() { if (vantage.compat.Mc.screen() instanceof MenuScreen s) s.fresh(); }

    @Override public void build(MenuScreen s, Layout l) {
        if (closed(s, l)) return;
        String id = KINDS[kind];
        if (open()) { StaffCreate.part(s, l, id); return; }
        rows(s, l, id);
    }

    /** One kind on the Staff page: what's there and a button for a new one. Making or changing one opens the designer. */
    void list(MenuScreen s, Layout l, String id) {
        if (closed(s, l)) return;
        int at = List.of(KINDS).indexOf(id);
        l.row(new Widgets.Button(() -> "New " + ONE[at], Theme.Icon.PLUS, true, () -> true, () -> { on(id); create(); s.open(this); }), new Layout.Spacer(0));
        rows(s, l, id);
    }

    /** Not signed in, or not in Mod Mode: says so. */
    private static boolean closed(MenuScreen s, Layout l) {
        l.tight();
        if (StaffTools.needSignIn(s, l)) return true;
        if (!modMode()) {
            l.add(new MoreWidgets.Empty(Theme.Icon.SHIELD, "Turn on Mod Mode to design", "Capes, wings, themes, looks, sounds and roles can only be made in Mod Mode."));
            l.add(new Widgets.Button(() -> "Turn on Mod Mode", Theme.Icon.SHIELD, true, () -> true, () -> {
                ModMode.set(true);
                s.toast("Mod Mode on.");
                s.fresh();
            }));
            return true;
        }
        return false;
    }

    private void rows(MenuScreen s, Layout l, String id) {
        int at = List.of(KINDS).indexOf(id);
        JsonObject r = StaffTools.get("col", args("c", id), 60_000);
        l.add(new Widgets.Note(() -> StaffCreate.what(id) + ". Click one to change it."));
        if (StaffTools.err(l, r)) return;
        List<Widget> cards = new ArrayList<>();
        for (JsonElement e : StaffTools.rows(r)) {
            JsonObject o = e.getAsJsonObject();
            String line = StaffCreate.line(id, o);
            cards.add(new MoreWidgets.LookCard(id.equals("looks") && str(o, "text").isEmpty() ? named(o, str(o, "kind")) : id.equals("looks") ? named(o, str(o, "text")) : o, id, false, true, line.isEmpty() ? "Click to change it" : line,
                    () -> { kind = at; StaffCreate.edit(id, o); if (s.current() == this) s.fresh(); else s.open(this); }));
        }
        if (cards.isEmpty()) l.add(new MoreWidgets.Empty(ICONS[at], "None made yet", "Press New " + ONE[at] + " to make your first."));
        else l.grid(4, cards);
    }

    /** A picture dropped on the designer goes on the cape or wings that are open, or on new ones. */
    @Override public boolean dropped(MenuScreen s, List<java.nio.file.Path> files) {
        if (!KINDS[kind].equals("capes") && !KINDS[kind].equals("wings") || !Hub.can("design")) return false;
        if (!modMode()) { s.toast("Turn on Mod Mode first."); return true; }
        if (!open()) create();
        if (KINDS[kind].equals("wings")) WingsDesigner.take(s, files.get(0)); else CapeDesigner.take(s, files.get(0));
        return true;
    }

    private static JsonObject named(JsonObject o, String name) {
        JsonObject c = o.deepCopy();
        c.addProperty("name", name);
        return c;
    }

    @Override public int sideWidth() { return open() && modMode() ? 160 : 0; }

    @Override public void buildSide(MenuScreen s, Layout l) {
        JsonObject o = StaffCreate.draft();
        if (o == null || !modMode()) return;
        l.tight();
        l.add(new Widgets.Heading("How it looks", null));
        switch (KINDS[kind]) {
            case "capes" -> CapeDesigner.side(s, l);
            case "wings" -> WingsDesigner.side(l);
            case "themes" -> l.add(new MoreWidgets.ThemeView(o));
            case "looks" -> l.add(new MoreWidgets.LookView(o));
            case "roles" -> RoleDesigner.side(l);
            default -> {
                for (String[] x : new String[][]{{"hit", "Play a hit"}, {"crit", "Play a critical hit"}, {"kill", "Play a kill"}})
                    l.add(new Widgets.Button(() -> x[1], Theme.Icon.PLAY, false, () -> !str(o, x[0]).isEmpty(), () -> SoundPacks.play(o, str(o, x[0]))));
            }
        }
        l.gap(4);
        for (Widgets.Button b : StaffCreate.buttons(s, KINDS[kind])) l.add(b);
    }
}
