package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import ru.vidtu.ias.IAS;
import ru.vidtu.ias.IASMinecraft;
import ru.vidtu.ias.auth.LoginData;
import ru.vidtu.ias.auth.handlers.LoginHandler;
import ru.vidtu.ias.config.IASConfig;
import ru.vidtu.ias.utils.exceptions.FriendlyException;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;

import java.util.concurrent.CompletableFuture;

/**
 * Switching to another account (2.0.2): they stand where you stand on the accounts screen and the light comes up on them as signing in goes on.
 * The signing in is In-Game Account Switcher's; it reports here, from other threads too. Only {@link Accounts} opens this, as the switcher can be missing.
 */
final class SignInScreen extends AccountFlow implements LoginHandler {
    private volatile int step;
    /** Waiting for the password that locks the saved accounts, or null. */
    private volatile CompletableFuture<String> asked;

    SignInScreen(Accounts.Who who, Screen parent) { super("Switching to " + who.name(), who, parent); }

    // ------------------------------------------------------------------ what the switcher reports

    @Override public boolean cancelled() { return Mc.screen() != this; }

    @Override public void stage(String stage, Object... args) {
        if (cancelled()) return;
        int now = SignInSteps.of(stage);
        if (now > step) {
            step = now;
            say(SignInSteps.NAMES[now]);
        }
    }

    @Override public CompletableFuture<String> password() {
        CompletableFuture<String> f = asked;
        if (f != null) return f;
        f = new CompletableFuture<>();
        asked = f;
        CompletableFuture<String> mine = f;
        Minecraft.getInstance().execute(() -> {
            if (cancelled()) {
                mine.complete(null);
                return;
            }
            focus();
            layout();
            say("Type your password for saved accounts");
        });
        return f;
    }

    @Override public void success(LoginData data, boolean changed) {
        if (cancelled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (data == null) {
            mc.execute(this::back);
            return;
        }
        stage("ias.login.services");
        if (changed) {
            try {
                IAS.disclaimersStorage();
                IAS.saveStorage();
            } catch (Throwable t) {
                Vantage.LOG.error("The accounts couldn't be saved", t);
            }
        }
        IASMinecraft.account(mc, data).thenRunAsync(() -> {
            step = SignInSteps.DONE;
            back();
        }, mc).exceptionally(t -> {
            error(new RuntimeException("Unable to change account.", t));
            return null;
        });
    }

    @Override public void error(Throwable t) {
        Vantage.LOG.error("Signing in didn't work", t);
        if (cancelled()) return;
        FriendlyException known = FriendlyException.friendlyInChain(t);
        String words = SignInSteps.wrong(known == null ? null : known.key(), false);
        wrong = words;
        say(words);
        Minecraft.getInstance().execute(this::layout);
    }

    private void back() { if (!cancelled()) Mc.setScreen(parent); }

    // ------------------------------------------------------------------ the screen

    @Override String heading() { return who.name(); }

    @Override String status() { return wrong != null ? "Couldn't switch" : asked != null ? "Password needed" : "Switching account"; }

    @Override float lit() { return Math.min(1, (step + 1) / 3f); }

    @Override int typing() { return asked != null && wrong == null ? 2 : 0; }

    @Override void place() {
        if (wrong != null) {
            above("Try again", Theme.Icon.RESET, 1, () -> Accounts.play(who, parent));
            bottom("Back", Theme.Icon.BACK, 0, this::onClose);
            return;
        }
        if (asked != null) above("Continue", Theme.Icon.CHECK, 1, this::enter);
        bottom("Cancel", Theme.Icon.CLOSE, 0, this::onClose);
    }

    @Override void middle(Gfx g, Font f, int mx, int my) {
        if (typing() == 0) {
            steps(g, f, SignInSteps.NAMES, step);
            return;
        }
        lines(g, f, "Type the password you set for saved accounts. It isn't your Microsoft password.", rowY(0) + 2, Theme.TEXT);
        typeBox(!IASConfig.passwordEchoing);
    }

    @Override void enter() {
        CompletableFuture<String> f = asked;
        if (f == null || typed.isBlank()) return;
        String given = typed;
        typed = "";
        asked = null;
        unfocus();
        layout();
        f.complete(given);
    }

    /** Also when something else takes the screen: whoever waits for the password hears there is none. */
    @Override public void removed() {
        CompletableFuture<String> f = asked;
        asked = null;
        if (f != null) f.complete(null);
        super.removed();
    }
}
