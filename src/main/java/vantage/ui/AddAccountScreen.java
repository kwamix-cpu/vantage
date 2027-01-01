package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.vidtu.ias.IAS;
import ru.vidtu.ias.account.Account;
import ru.vidtu.ias.account.MicrosoftAccount;
import ru.vidtu.ias.account.OfflineAccount;
import ru.vidtu.ias.auth.handlers.CreateHandler;
import ru.vidtu.ias.auth.microsoft.MSAuth;
import ru.vidtu.ias.auth.microsoft.MSAuthClient;
import ru.vidtu.ias.auth.microsoft.MSAuthServer;
import ru.vidtu.ias.config.IASConfig;
import ru.vidtu.ias.crypt.Crypt;
import ru.vidtu.ias.crypt.DummyCrypt;
import ru.vidtu.ias.crypt.HardwareCrypt;
import ru.vidtu.ias.crypt.PasswordCrypt;
import ru.vidtu.ias.platform.IStonecutter;
import ru.vidtu.ias.utils.exceptions.FriendlyException;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Adding an account (2.0.2): which kind, how its sign-in is locked, then Microsoft's page in the browser. In-Game Account Switcher talks to
 * Microsoft and locks what's saved. Only {@link Accounts} opens this, as the switcher can be missing.
 */
final class AddAccountScreen extends AccountFlow implements CreateHandler {
    private enum At { KIND, NAME, LOCK, PASSWORD, SIGN_IN }

    private final Consumer<Account> done;
    private At at;
    private volatile int step;
    /** What to do in the browser, and the code to type there when it needs one. */
    private volatile String todo = "", code = "";
    /** Asked once more: a name servers may refuse, or no lock at all. */
    private boolean sure;
    private boolean looking;
    /** The switcher's half while the browser is open. Both are only touched on the game's own thread. */
    private MSAuthServer server;
    private MSAuthClient client;

    AddAccountScreen(Screen parent, Consumer<Account> done) { this(parent, done, At.KIND); }

    private AddAccountScreen(Screen parent, Consumer<Account> done, At at) {
        super("Add account", null, parent);
        this.done = done;
        this.at = at;
    }

    private void go(At to) {
        at = to;
        sure = false;
        if (typing() != 0) focus();
        else unfocus();
        layout();
    }

    // ------------------------------------------------------------------ the screen

    @Override String heading() { return "Add account"; }

    @Override String status() {
        if (wrong != null) return "Couldn't add it";
        return switch (at) {
            case KIND -> "What kind of account?";
            case NAME -> looking ? "Looking for their skin" : "Offline account";
            case LOCK -> "Lock the saved sign-in with";
            case PASSWORD -> "Choose a password";
            case SIGN_IN -> "Signing in";
        };
    }

    @Override float lit() { return at == At.SIGN_IN ? Math.min(1, (step + 1) / 3f) : 0.2f; }

    @Override int typing() { return wrong != null || looking ? 0 : at == At.NAME ? 1 : at == At.PASSWORD ? 2 : 0; }

    @Override void typedNow() {
        if (sure) {
            sure = false;
            layout();
        }
    }

    @Override void place() {
        if (wrong != null) {
            above("Try again", Theme.Icon.RESET, 1, () -> Mc.setScreen(new AddAccountScreen(parent, done, At.LOCK)));
            bottom("Back", Theme.Icon.BACK, 0, this::onClose);
            return;
        }
        switch (at) {
            case KIND -> {
                choice(0, "Microsoft", "Plays on every server", Theme.Icon.GLOBE, 1, () -> go(At.LOCK));
                choice(1, "Offline", "No online servers", Theme.Icon.USER, 0, () -> go(At.NAME));
            }
            case LOCK -> {
                choice(0, "A password", "Safest, asked each time", Theme.Icon.KEYS, 1, () -> go(At.PASSWORD));
                choice(1, "This computer", "Only opens on this one", Theme.Icon.SHIELD, 0, () -> signIn(HardwareCrypt.INSTANCE_V2));
                if (IASConfig.allowNoCrypt) choice(2, sure ? "Really no lock?" : "No lock", sure ? "Click again to go on" : "Not safe at all", Theme.Icon.HELP, 4, () -> {
                    if (sure) {
                        signIn(DummyCrypt.INSTANCE);
                        return;
                    }
                    sure = true;
                    layout();
                });
            }
            case NAME -> { if (!looking) above(sure ? "Add anyway" : "Add", Theme.Icon.PLUS, 1, this::enter); }
            case PASSWORD -> above("Continue", Theme.Icon.CHECK, 1, this::enter);
            case SIGN_IN -> {}
        }
        boolean first = at == At.KIND || at == At.SIGN_IN || looking;
        bottom(first ? "Cancel" : "Back", first ? Theme.Icon.CLOSE : Theme.Icon.BACK, 0, first ? this::onClose : () -> go(at == At.PASSWORD ? At.LOCK : At.KIND));
    }

    @Override void middle(Gfx g, Font f, int mx, int my) {
        switch (at) {
            case NAME -> {
                lines(g, f, sure ? "Some servers refuse names like this one. Names have 3 to 16 letters, numbers or _." : "Type the name to play with. It works in singleplayer and on offline servers.", rowY(0) + 2, sure ? Theme.WARN : Theme.TEXT);
                if (!looking) typeBox(false);
            }
            case PASSWORD -> {
                lines(g, f, "You type it each time you switch to this account. Don't use your Microsoft password.", rowY(0) + 2, Theme.TEXT);
                typeBox(!IASConfig.passwordEchoing);
            }
            case SIGN_IN -> {
                steps(g, f, SignInSteps.ADDING, step);
                if (wrong != null || step > 0 || todo.isEmpty()) return;
                if (code.isEmpty()) lines(g, f, todo, rowY(3) + 2, Theme.LABEL);
                else {
                    lines(g, f, todo, rowY(3) + 2, Theme.LABEL);
                    Theme.right(g, f, code, left() + panelW(), rowY(0) - 13, Theme.TEXT);
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ what's typed

    @Override void enter() {
        String t = typed;
        if (t.isBlank()) return;
        if (at == At.PASSWORD) {
            signIn(new PasswordCrypt(t));
            return;
        }
        if (at != At.NAME || looking) return;
        boolean usual = t.matches("[A-Za-z0-9_]{3,16}");
        if (!usual) {
            if (sure) done.accept(new OfflineAccount(t, null));
            else {
                sure = true;
                layout();
            }
            return;
        }
        looking = true;
        unfocus();
        layout();
        MSAuth.nameToMcp(t).whenCompleteAsync((profile, none) -> {
            if (!cancelled()) done.accept(new OfflineAccount(t, profile == null ? null : profile.uuid()));
        }, Minecraft.getInstance());
    }

    // ------------------------------------------------------------------ signing in with Microsoft

    private void signIn(Crypt lock) {
        typed = "";
        go(At.SIGN_IN);
        say(SignInSteps.ADDING[0]);
        Minecraft mc = Minecraft.getInstance();
        try {
            if (IASConfig.useServerAuth()) {
                MSAuthServer s = new MSAuthServer(Component.translatable("ias.login.done").getString(), lock, this);
                server = s;
                CompletableFuture.runAsync(s, IAS.executor()).thenRunAsync(() -> {
                    if (cancelled()) return;
                    open(s.authUrl(), s.authUrl(), "The page is open in your browser and its link is copied. Don't send the link to anyone.", "");
                }, mc).exceptionally(this::failed);
            } else {
                MSAuthClient c = new MSAuthClient(lock, this);
                client = c;
                CompletableFuture.supplyAsync(c::start, IAS.executor()).thenCompose(a -> a).thenAcceptAsync(a -> {
                    if (cancelled()) return;
                    open(a.uri().toString(), a.user(), "Type the code above on the page in your browser. It's copied. Don't send it to anyone.", a.user());
                }, mc).exceptionally(this::failed);
            }
        } catch (Throwable t) {
            error(t);
        }
    }

    private Void failed(Throwable t) {
        error(t);
        return null;
    }

    private void open(String page, String copy, String words, String type) {
        Minecraft.getInstance().keyboardHandler.setClipboard(copy);
        todo = words;
        code = type;
        say(words);
        IStonecutter.openUrl(page);
    }

    @Override public boolean cancelled() { return Mc.screen() != this; }

    @Override public void stage(String stage, Object... args) {
        if (cancelled()) return;
        if (MicrosoftAccount.PROCESSING.equals(stage)) Minecraft.getInstance().execute(Mc::focusWindow);   // you're still in the browser
        int now = SignInSteps.adding(stage);
        if (now > step) {
            step = now;
            say(SignInSteps.ADDING[now]);
        }
    }

    @Override public void success(MicrosoftAccount account) {
        if (cancelled()) return;
        Minecraft.getInstance().execute(() -> { if (!cancelled()) done.accept(account); });
    }

    @Override public void error(Throwable t) {
        Vantage.LOG.error("Adding an account didn't work", t);
        if (cancelled()) return;
        FriendlyException known = FriendlyException.friendlyInChain(t);
        String words = SignInSteps.wrong(known == null ? null : known.key(), true);
        wrong = words;
        say(words);
        Minecraft.getInstance().execute(this::layout);
    }

    /** The link that signs you in doesn't stay in the clipboard, and nothing keeps listening for the browser. */
    @Override public void removed() {
        super.removed();
        var keys = Minecraft.getInstance().keyboardHandler;
        if (keys.getClipboard().toLowerCase(Locale.ROOT).contains(IAS.CLIENT_ID.toLowerCase(Locale.ROOT))) keys.setClipboard(" ");
        MSAuthServer s = server;
        MSAuthClient c = client;
        server = null;
        client = null;
        if (s != null || c != null) IAS.executor().execute(() -> {
            if (c != null) c.close();
            if (s != null) s.close();
        });
    }
}
