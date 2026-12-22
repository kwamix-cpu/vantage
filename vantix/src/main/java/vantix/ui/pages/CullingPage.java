package vantix.ui.pages;

import vantix.config.Prefs;
import vantix.ui.Layout;
import vantix.ui.MenuScreen;
import vantix.ui.Page;
import vantix.ui.Theme;

/** How far away each kind of thing is still drawn. */
final class CullingPage extends Page {
    @Override public String title() { return "Distances"; }

    @Override public Theme.Icon icon() { return Theme.Icon.EYE; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Mobs and objects");
        Rows.with(s, a, searching, Prefs.Performance.ENTITY_CULL, Prefs.Performance.ENTITY_DISTANCE);
        Rows.with(s, a, searching, Prefs.Performance.ITEM_CULL, Prefs.Performance.ITEM_DISTANCE);
        Rows.with(s, a, searching, Prefs.Performance.FRAME_CULL, Prefs.Performance.FRAME_DISTANCE);
        Rows.with(s, a, searching, Prefs.Performance.NAMETAG_CULL, Prefs.Performance.NAMETAG_DISTANCE);
        Rows.options(a, Prefs.Performance.KEEP_STANDS);
        a.end();
        b.card("Blocks");
        Rows.with(s, b, searching, Prefs.Performance.BLOCK_ENTITY_CULL, Prefs.Performance.BLOCK_ENTITY_DISTANCE);
        Rows.with(s, b, searching, Prefs.Performance.SIGN_TEXT_CULL, Prefs.Performance.SIGN_TEXT_DISTANCE);
        Rows.options(b, Prefs.Performance.LEAF_CULL);
        b.end();
        b.card("Particles");
        Rows.with(s, b, searching, Prefs.Performance.PARTICLE_CULL, Prefs.Performance.PARTICLE_DISTANCE);
        Rows.options(b, Prefs.Performance.PARTICLE_LIMIT);
        b.end();
        l.join(c);
    }
}
