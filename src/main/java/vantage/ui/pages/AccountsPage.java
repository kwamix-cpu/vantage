package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widgets;
import vantage.ui.You;

/** Accounts (1.3.14): who you're playing as, and the way into the account switcher. */
public final class AccountsPage extends Page {
    @Override public String title() { return "Accounts"; }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override public void build(MenuScreen s, Layout l) {
        l.card("Accounts", "switch without restarting");
        l.add(new Widgets.Note(() -> "Playing as " + You.name()));
        l.add(new Widgets.Button("Switch or add account", Theme.Icon.PEOPLE, true, () -> You.switchAccount(s)));
        if (Minecraft.getInstance().level != null) l.add(new Widgets.Note(() -> "Leave your world or server first: accounts can only be switched from the main menu."));
        l.add(new Widgets.Note(() -> "Opens In-Game Account Switcher by The_Fireplace and VidTu, which comes with Vantage."));
        l.end();
    }
}
