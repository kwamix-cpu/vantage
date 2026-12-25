package vantage.ui.pages;

import vantage.ui.Layout;
import vantage.ui.MenuEdits;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;

import java.util.ArrayList;
import java.util.List;

/** A side menu page made of a few pages (Stats, Settings): it opens on a tile for each, and a tile opens its page (1.3.15-beta.7). */
class Tabbed extends Page {
    /** One tile. A tile with a group starts a new heading. */
    record Part(String group, String name, String what, Theme.Icon icon, Page page) {}

    private final String title;
    private final Theme.Icon icon;
    private final List<Part> parts;
    /** The part that's open, -1 for the tiles. */
    private int tab = -1;

    Tabbed(String title, Theme.Icon icon, Part... parts) {
        this.title = title;
        this.icon = icon;
        this.parts = List.of(parts);
    }

    @Override public String title() { return title; }

    @Override public Theme.Icon icon() { return icon; }

    @Override public List<String> tabs() { return parts.stream().map(Part::name).toList(); }

    @Override public int selectedTab() { return tab; }

    @Override public void selectTab(int i) { tab = Math.max(-1, Math.min(parts.size() - 1, i)); }

    @Override public List<Page> tabPages() { return parts.stream().map(Part::page).toList(); }

    @Override public List<String> path() { return open() == null ? List.of() : List.of(parts.get(tab).name); }

    @Override public void up(int keep) { if (keep == 0) tab = -1; }

    private Page open() { return tab < 0 || parts.get(tab).page.gone() ? null : parts.get(tab).page; }

    @Override public boolean showsFights() { return open() != null && open().showsFights(); }

    @Override public int shape() { return open() == null ? 0 : open().shape(); }

    @Override public void build(MenuScreen s, Layout l) {
        if (open() != null) { open().build(s, l); return; }
        String group = "";
        List<Widget> tiles = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (p.group != null) {
                MoreWidgets.tiles(l, group, tiles);
                tiles = new ArrayList<>();
                group = p.group;
            }
            String key = "page:" + p.page.title();
            if (p.page.gone() || MenuEdits.gone(key)) continue;
            int at = i;
            tiles.add(new MoreWidgets.Tile(p.name, p.what, p.icon, key, () -> { selectTab(at); s.fresh(); }));
        }
        MoreWidgets.tiles(l, group, tiles);
    }

    /** Goes to one of the parts by its page. False when it isn't one of them. */
    boolean show(Page p) {
        for (int i = 0; i < parts.size(); i++) if (parts.get(i).page == p) { tab = i; return true; }
        return false;
    }
}
