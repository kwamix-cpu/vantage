package vantage.ui.pages;

import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import vantage.compat.Bundled;
import vantage.compat.Mc;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

import java.util.ArrayList;
import java.util.List;

/** The mods inside Vantage, which Mod Menu doesn't list: their settings, and who made each one. */
final class BundledPage extends Page {
    private static final String[] PARTS = {"Settings", "Credits"};
    private static int part;

    @Override public String title() { return "Mods inside Vantage"; }

    @Override public Theme.Icon icon() { return Theme.Icon.LIST; }

    @Override public void build(MenuScreen s, Layout l) {
        l.add(new Widgets.Chips(PARTS, () -> part, i -> { part = i; s.requestRebuild(); }));
        l.gap(2);
        List<ModContainer> mods = new ArrayList<>(Bundled.all());
        if (part == 0) mods.removeIf(m -> !Bundled.hasSettings(m));
        Layout[] c = l.columns();
        int half = (mods.size() + 1) / 2;
        for (int i = 0; i < 2; i++) {
            c[i].card(i == 0 ? PARTS[part] : "");
            for (ModContainer m : mods.subList(i * half, i == 0 ? half : mods.size())) c[i].add(part == 0 ? settings(s, m) : credit(s, m));
            c[i].end();
        }
        l.join(c);
    }

    private static Widgets.ActionRow settings(MenuScreen s, ModContainer m) {
        return new Widgets.ActionRow(m.getMetadata().getName(), "", "Open", false, () -> {
            var screen = Bundled.settings(m, s);
            if (screen == null) s.toast("Couldn't open these settings.");
            else Mc.setScreen(screen);
        });
    }

    private static vantage.ui.Widget credit(MenuScreen s, ModContainer m) {
        String link = Bundled.link(m), name = m.getMetadata().getName(), credit = Bundled.credit(m);
        if (link == null) return new Widgets.InfoRow(name, credit, () -> "");
        return new Widgets.ActionRow(name, credit, "Source", false, () -> ConfirmLinkScreen.confirmLinkNow(s, java.net.URI.create(link), true));
    }
}
