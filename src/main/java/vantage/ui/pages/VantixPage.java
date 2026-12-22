package vantage.ui.pages;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import vantage.compat.Mc;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;

import java.util.function.UnaryOperator;

/** The way to Vantix, a mod of its own with the FPS boosts and video settings, from Vantage's menu. */
public final class VantixPage extends Page {
    static boolean there() { return screen() != null; }

    @SuppressWarnings("unchecked")
    private static UnaryOperator<Screen> screen() {
        return FabricLoader.getInstance().getObjectShare().get("vantix:screen") instanceof UnaryOperator<?> o ? (UnaryOperator<Screen>) o : null;
    }

    @Override public String title() { return "Vantix"; }

    @Override public Theme.Icon icon() { return Theme.Icon.BOLT; }

    @Override public boolean opens(MenuScreen from) {
        UnaryOperator<Screen> open = screen();
        if (open == null) return false;
        Mc.setScreen(open.apply(from));
        return true;
    }

    /** Only built to be searched: opening the page shows Vantix's own screen. */
    @Override public void build(MenuScreen s, Layout l) {
        l.card("Vantix");
        l.add(new Widgets.ActionRow("FPS boosts and video settings", "", "Open", true, () -> opens(s)));
        l.end();
    }
}
