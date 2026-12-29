package vantage.ui.pages;

import vantage.ui.Layout;
import vantage.ui.MenuEdits;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/** A side menu page made of a few pages (Stats, Settings), with a tab for each. */
class Tabbed extends Page {
    record Part(String name, Page page) {
        String key() { return "page:" + page.key(); }

        /** Locked for you, or hidden by the owner. */
        boolean gone() { return page.gone() || MenuEdits.gone(key()); }
    }

    private final String title;
    private final Theme.Icon icon;
    private final List<Part> parts;
    /** The part you picked; {@link #at} is the one that's open. */
    private int tab;

    Tabbed(String title, Theme.Icon icon, Part... parts) {
        this.title = title;
        this.icon = icon;
        this.parts = List.of(parts);
    }

    @Override public String title() { return title; }

    @Override public Theme.Icon icon() { return icon; }

    @Override public List<String> tabs() { return parts.stream().map(Part::name).toList(); }

    @Override public int selectedTab() { return at(); }

    @Override public void selectTab(int i) { tab = Math.max(0, Math.min(parts.size() - 1, i)); }

    @Override public List<Page> tabPages() { return parts.stream().map(Part::page).toList(); }

    @Override public List<Section> sections() {
        List<Section> out = new ArrayList<>();
        int at = at();
        for (int i = 0; i < parts.size(); i++) {
            int to = i;
            if (!parts.get(i).gone()) out.add(new Section(parts.get(i).name, parts.get(i).page.icon(), parts.get(i).key(), i == at, () -> tab = to));
        }
        return out;
    }

    @Override public List<String> path() { return at() < 0 ? List.of() : List.of(parts.get(at()).name); }

    @Override public int levels() { return 1; }

    /** Which one to open: the one you picked, or the first you have when it was taken away. -1 when there's none. */
    static int shown(int want, boolean[] gone) {
        if (want >= 0 && want < gone.length && !gone[want]) return want;
        for (int i = 0; i < gone.length; i++) if (!gone[i]) return i;
        return -1;
    }

    private int at() {
        boolean[] gone = new boolean[parts.size()];
        for (int i = 0; i < gone.length; i++) gone[i] = parts.get(i).gone();
        return shown(tab, gone);
    }

    private Page open() { return at() < 0 ? null : parts.get(at()).page; }

    @Override public boolean showsFights() { return open() != null && open().showsFights(); }

    @Override public int shape() { return open() == null ? 0 : open().shape(); }

    @Override public void build(MenuScreen s, Layout l) { if (open() != null) open().build(s, l); }

    /** Goes to one of the parts by its page. False when it isn't one of them. */
    boolean show(Page p) {
        for (int i = 0; i < parts.size(); i++) if (parts.get(i).page == p) { tab = i; return true; }
        return false;
    }
}
