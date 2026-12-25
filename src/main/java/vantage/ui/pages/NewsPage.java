package vantage.ui.pages;

import com.google.gson.JsonObject;
import vantage.remote.Live;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.MoreWidgets;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

/** One page of text the owner wrote: a welcome, what's new, a guide or a menu section. */
public final class NewsPage extends Page {
    private final JsonObject item;
    private final Theme.Icon icon;
    private final boolean once;

    NewsPage(JsonObject item, Theme.Icon icon, boolean once) {
        this.item = item;
        this.icon = icon;
        this.once = once;
    }

    /** What to show before the menu, or null. It counts as read once it's been shown. */
    public static Page unread() {
        JsonObject o = Live.unread();
        return o == null ? null : new NewsPage(o, Theme.Icon.STAR, true);
    }

    @Override public String title() {
        String t = Live.str(item, "title");
        return !t.isEmpty() ? t : Live.str(item, "name").isEmpty() ? "What's new" : Live.str(item, "name");
    }

    @Override public Theme.Icon icon() { return icon; }

    @Override public String subtitle() { return ""; }

    @Override public boolean equals(Object o) { return o instanceof NewsPage p && !once && !p.once && Live.str(item, "id").equals(Live.str(p.item, "id")); }

    @Override public int hashCode() { return Live.str(item, "id").hashCode(); }

    @Override public void build(MenuScreen s, Layout l) {
        if (once) Live.read(item);
        l.card(null);
        if (!Live.str(item, "pic").isEmpty()) l.add(new MoreWidgets.Picture(Live.str(item, "pic"), 150));
        text(l, Live.str(item, "text"));
        String link = Live.str(item, "link");
        if (link.startsWith("https://")) l.add(new Widgets.Button(() -> Live.str(item, "button").isEmpty() ? "Open" : Live.str(item, "button"), Theme.Icon.GLOBE, true, () -> true,
                () -> s.openLink(link)));
        if (once) l.add(new Widgets.Button("Continue", Theme.Icon.PLAY, true, () -> {
            s.back();
            Page next = unread();
            if (next != null) s.open(next);
        }));
        l.end();
    }

    /** Paragraphs; a line starting with # is a heading. */
    static void text(Layout l, String text) {
        for (String line : text.split("\\\\n|\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("#")) l.add(new Widgets.Heading(t.replaceFirst("^#+ *", ""), null));
            else l.add(new Widgets.Note(() -> t));
        }
    }
}
