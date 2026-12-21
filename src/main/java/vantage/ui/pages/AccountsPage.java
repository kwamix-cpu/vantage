package vantage.ui.pages;

import net.minecraft.client.Minecraft;
import vantage.account.Accounts;
import vantage.ui.Layout;
import vantage.ui.MenuScreen;
import vantage.ui.Page;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;
import vantage.ui.You;

import java.util.UUID;

/** The account switcher (1.3.14): every account you can play as, and adding one with Microsoft's sign-in. */
public final class AccountsPage extends Page {
    /** The account whose Remove was pressed once: the second press removes it. */
    private static UUID confirm;

    @Override public String title() { return "Accounts"; }

    @Override public Theme.Icon icon() { return Theme.Icon.PEOPLE; }

    @Override public void build(MenuScreen s, Layout l) {
        Layout[] c = l.columns();
        Layout a = c[0], b = c[1];
        a.card("Your accounts", "who you play as");
        for (Accounts.Entry e : Accounts.list()) a.add(new Row(e, s));
        String blocked = Accounts.blocked();
        String said = Accounts.status().isEmpty() && blocked != null ? blocked : Accounts.status();
        if (!said.isEmpty()) a.add(new Widgets.Note(() -> said));
        a.end();

        b.card("Add an account");
        String url = Accounts.waitingUrl();
        if (url != null) {
            b.row(new Widgets.Button("Copy the link", Theme.Icon.PAGE, false, () -> {
                        Minecraft.getInstance().keyboardHandler.setClipboard(url);
                        s.toast("Copied. Open it in any browser on this computer.");
                    }),
                    new Widgets.Button("Cancel", Theme.Icon.BACK, false, Accounts::cancel));
            b.add(new Widgets.Note(() -> "Microsoft's sign-in page opened in your browser. If it didn't, copy the link."));
        } else {
            boolean ready = Accounts.appId() != null;
            b.add(new Widgets.Button(() -> "Sign in with Microsoft", Theme.Icon.PEOPLE, true, () -> ready && !Accounts.busy(), Accounts::add));
            if (!ready) b.add(new Widgets.Note(() -> "Adding accounts isn't available yet: Vantage's Microsoft sign-in hasn't been switched on."));
        }
        b.add(new Widgets.Note(() -> "You sign in on Microsoft's own page, so Vantage never sees your password. The sign-in is saved encrypted on this "
                + "computer and only ever sent to Microsoft. Remove deletes it."));
        b.end();
        l.join(a, b);
    }

    /** An account: its face and name, then Use (Renew for the one you're on) and Remove. */
    private static final class Row extends Widget {
        private static final int BTN = 54;
        final Accounts.Entry e;
        final MenuScreen s;

        Row(Accounts.Entry e, MenuScreen s) {
            super(28);
            this.e = e;
            this.s = s;
        }

        private boolean active() { return Accounts.current(e.id()); }

        /** Signing in again only helps an account that isn't also the launcher's, which can still be used without it. */
        private boolean signIn() { return e.needsSignIn() && !e.launcher(); }

        private String useLabel() { return signIn() ? "Sign in" : active() ? e.saved() && !e.needsSignIn() ? "Renew" : "Active" : "Use"; }

        private boolean canUse() {
            if (Accounts.busy() || useLabel().equals("Active")) return false;
            return signIn() ? Accounts.appId() != null : Accounts.blocked() == null;
        }

        private boolean canRemove() { return e.saved() && !Accounts.busy() && (!active() || e.launcher()); }

        private int removeX() { return x + w - 6 - BTN; }

        private int useX() { return e.saved() ? removeX() - 4 - BTN : removeX(); }

        private boolean overButton(Ctx c, int bx) { return Theme.inside(c.mx, c.my, bx, y + 6, BTN, 16); }

        @Override public void render(Ctx c) {
            boolean act = active();
            Theme.card(c.g, x, y, w, h, act ? Theme.alpha(Theme.accent(), 0x26) : over(c) ? Theme.ROW_HOVER : Theme.ROW, act);
            You.face(c.g, c.font, e.id(), e.name(), x + 6, y + 6, 16);
            int room = useX() - x - 34;
            Theme.text(c.g, c.font, Theme.fit(c.font, e.name(), room), x + 28, y + 5, act ? 0xFFFFFFFF : Theme.TEXT);
            String sub = act ? "Playing now" : signIn() ? "Sign in again" : e.launcher() ? "From your launcher" : "Added";
            Theme.small(c.g, c.font, sub, x + 28, y + 17, signIn() ? Theme.WARN : act ? Theme.accentSoft() : Theme.DIM);
            button(c, useX(), useLabel(), canUse());
            if (e.saved()) button(c, removeX(), e.id().equals(confirm) ? "Sure?" : "Remove", canRemove());
        }

        private void button(Ctx c, int bx, String t, boolean enabled) {
            boolean hot = enabled && overButton(c, bx);
            Theme.card(c.g, bx, y + 6, BTN, 16, hot ? Theme.ROW_HOVER : Theme.CONTROL, hot);
            Theme.centered(c.g, c.font, t, bx + BTN / 2, y + 10, enabled ? Theme.TEXT : Theme.DIM);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            boolean remove = e.saved() && canRemove() && overButton(c, removeX());
            boolean sure = remove && e.id().equals(confirm);
            confirm = remove && !sure ? e.id() : null;
            if (remove) {
                clickSound();
                if (sure) Accounts.remove(e);
                return true;
            }
            if (!canUse() || !overButton(c, useX())) return false;
            clickSound();
            if (signIn()) Accounts.add();
            else Accounts.use(e, active());
            return true;
        }

        @Override public String tooltip(Ctx c) {
            if (overButton(c, useX()) && useLabel().equals("Renew")) return "Get a fresh session, if a server says yours is invalid";
            if (e.saved() && active() && !e.launcher() && overButton(c, removeX())) return "Switch to another account before removing this one";
            return null;
        }
    }
}
