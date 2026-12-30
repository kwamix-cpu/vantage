package vantage.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import vantage.compat.Gfx;

/** Asks before an account is taken off the list (2.0.2). */
final class RemoveAccountScreen extends AccountFlow {
    private final Runnable yes;

    RemoveAccountScreen(Accounts.Who who, Screen parent, Runnable yes) {
        super("Remove " + who.name(), who, parent);
        this.yes = yes;
    }

    @Override String heading() { return who.name(); }

    @Override String status() { return "Remove this account?"; }

    @Override float lit() { return 0; }

    @Override boolean red() { return true; }

    @Override void place() {
        above("Remove account", Theme.Icon.TRASH, 4, () -> {
            yes.run();
            onClose();
        });
        bottom("Keep it", Theme.Icon.BACK, 0, this::onClose);
    }

    @Override void middle(Gfx g, Font f, int mx, int my) {
        lines(g, f, "It only leaves this list. Nothing happens to the Minecraft account, and you can add it again.", rowY(0) + 2, Theme.TEXT);
    }
}
