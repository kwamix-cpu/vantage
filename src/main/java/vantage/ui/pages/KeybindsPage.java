package vantage.ui.pages;

import net.minecraft.client.KeyMapping;
import vantage.Binds;
import vantage.compat.Hooks;
import vantage.compat.Mc;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;

import java.util.List;

/**
 * Vantage's own keybinds menu (1.3.14), from the Keybinds button in the top bar: every Vantage keybind in one
 * list. Click a key and press the new one; Esc clears it, mouse side buttons work too.
 */
public final class KeybindsPage extends Page {
    @Override public String title() { return "Keybinds"; }

    @Override public Theme.Icon icon() { return Theme.Icon.KEYS; }

    @Override public String subtitle() { return "Every Vantage keybind. Click one, then press a key"; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Vantage keybinds", Binds.all().size() + " binds");
        for (Binds.Bind bind : Binds.all()) a.add(new KeyRow(bind));
        a.end();

        b.card("How it works");
        b.add(new Widgets.Note(() -> "Click a key box, then press the key you want. Esc clears the bind. Mouse buttons 3 to 8 "
                + "(middle and side buttons) work too: click the box, then press one on it. A clash with another bind shows in yellow."));
        b.row(new Widgets.Button("Reset all", Theme.Icon.RESET, false, () -> {
                    for (Binds.Bind bind : Binds.all()) Hooks.resetBind(bind.key());
                    s.toast("Every Vantage keybind is back to its default.");
                }),
                new Widgets.Button("Clear all", Theme.Icon.RESET, false, () -> {
                    for (Binds.Bind bind : Binds.all()) Hooks.rebind(bind.key(), -1, -1);
                    s.toast("Every Vantage keybind is cleared.");
                }));
        b.add(new Widgets.Button("Minecraft's controls", Theme.Icon.KEYS, false,
                () -> Mc.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(s, net.minecraft.client.Minecraft.getInstance().options))));
        b.end();
        l.join(a, b);
    }

    /** One keybind: its name, and a box with its key that listens for a new one when clicked. */
    static final class KeyRow extends Widget {
        /** The row waiting for a key, if any. Only one listens at a time. */
        static KeyRow listening;
        final Binds.Bind bind;

        KeyRow(Binds.Bind bind) {
            super(Widgets.COMPACT);
            this.bind = bind;
        }

        KeyMapping k() { return bind.key(); }

        static final int BOX = 86;

        int boxX() { return x + w - Widgets.PAD - BOX; }

        int resetX() { return boxX() - 16; }

        boolean overReset(Ctx c) { return !k().isDefault() && Theme.inside(c.mx, c.my, resetX(), y + (h - 12) / 2, 12, 12); }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f);
            List<String> clash = Binds.clashes(k());
            int tx = x + Widgets.PAD, maxW = resetX() - 4 - tx;
            Theme.text(c.g, c.font, Theme.fit(c.font, bind.name(), maxW), tx, y + (h - 8) / 2, Theme.TEXT);
            if (!k().isDefault())
                Theme.icon(c.g, Theme.Icon.RESET, resetX() + 2, y + (h - 8) / 2, overReset(c) ? Theme.TEXT : Theme.DIM);
            boolean on = listening == this;
            boolean hot = Theme.inside(c.mx, c.my, boxX(), y + 3, BOX, h - 6);
            int border = on ? Theme.accent() : !clash.isEmpty() ? Theme.WARN : hot ? Theme.BORDER_HOT : Theme.BORDER;
            Theme.frame(c.g, boxX(), y + 3, BOX, h - 6, on ? Theme.alpha(Theme.accent(), 0x30) : Theme.CONTROL, border);
            String keyText = on ? "> press a key <" : vantage.Vantage.keyName(k());
            if (keyText == null) keyText = "Not bound";
            int col = on ? Theme.TEXT : vantage.Vantage.keyName(k()) == null ? Theme.DIM : !clash.isEmpty() ? Theme.WARN : Theme.TEXT;
            keyText = Theme.fit(c.font, keyText, BOX - 8);
            Theme.text(c.g, c.font, keyText, boxX() + (BOX - Theme.width(c.font, keyText)) / 2, y + (h - 8) / 2, col);
        }

        @Override public boolean click(Ctx c, int button) {
            if (listening == this) {
                if (button >= 2) {
                    Hooks.rebind(k(), -1, button);
                    clickSound();
                }
                listening = null;
                return true;
            }
            if (button != 0) return false;
            clickSound();
            if (overReset(c)) {
                Hooks.resetBind(k());
                return true;
            }
            listening = this;
            return true;
        }

        @Override public boolean key(Ctx c, int key) {
            if (listening != this) return false;
            listening = null;
            if (key == 256) Hooks.rebind(k(), -1, -1); // Esc clears it, like the game's controls
            else Hooks.rebind(k(), key, -1);
            clickSound();
            return true;
        }

        @Override public String tooltip(Ctx c) {
            if (overReset(c)) return "Back to the default key";
            List<String> clash = Binds.clashes(k());
            if (!clash.isEmpty()) return bind.description() + ". Also bound to: " + String.join(", ", clash);
            return bind.description();
        }
    }
}
