package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.vidtu.ias.IAS;
import ru.vidtu.ias.IASMinecraft;
import ru.vidtu.ias.auth.LoginData;
import ru.vidtu.ias.auth.handlers.LoginHandler;
import ru.vidtu.ias.config.IASConfig;
import ru.vidtu.ias.utils.exceptions.FriendlyException;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Switching to another account (2.0.2): they stand where you stand on the accounts screen and the light comes up on them as signing in goes on.
 * The signing in is In-Game Account Switcher's; it reports here, from other threads too. Only {@link Accounts} opens this, as the switcher can be missing.
 */
final class SignInScreen extends Stage implements LoginHandler {
    private static final String BOX = "signin.password";

    private final Accounts.Who who;
    private final Screen parent;
    private volatile int step;
    /** What went wrong, or null. */
    private volatile String wrong;
    /** Waiting for the password that locks the saved accounts, or null. */
    private volatile CompletableFuture<String> asked;
    private String typed = "";
    private float light;
    private final Widget.Ctx ctx = new Widget.Ctx();
    private final Widgets.TextBox box = new Widgets.TextBox(BOX, "Password", () -> typed, s -> typed = s, 32, null).secret();
    /** "Show nothing while typing a password", a setting of the switcher's. */
    private final Widgets.TextBox blank = new Widgets.TextBox(BOX, "Password", () -> "", s -> {}, 32, null);

    SignInScreen(Accounts.Who who, Screen parent) {
        super("Switching to " + who.name());
        this.who = who;
        this.parent = parent;
    }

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
            typed = "";
            Widgets.TextBox.focused = BOX;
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
        String words = SignInSteps.wrong(known == null ? null : known.key());
        wrong = words;
        say(words);
        Minecraft.getInstance().execute(this::layout);
    }

    /** For the narrator, which wants the game's own thread. */
    private static void say(String words) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.getNarrator().saySystemQueued(Component.literal(words)));
    }

    private void back() { if (!cancelled()) Mc.setScreen(parent); }

    // ------------------------------------------------------------------ the screen

    @Override protected void init() { layout(); }

    /** Another screen on top would call the switch off. */
    @Override boolean panelFits() { return false; }

    private void layout() {
        measure();
        buttons.clear();
        int x = left(), w = panelW(), h = Math.max(20, px(30)), last = rowY(5) + px(6);
        if (wrong != null) {
            buttons.add(new Button("Try again", Theme.Icon.RESET, 1, () -> Accounts.play(who, parent), x, last - h - Math.max(3, px(6)), w, h).centred());
            buttons.add(new Button("Back", Theme.Icon.BACK, 0, this::onClose, x, last, w, h).centred());
        } else {
            if (asked != null) buttons.add(new Button("Continue", Theme.Icon.CHECK, 1, this::enter, x, last - h - Math.max(3, px(6)), w, h).centred());
            buttons.add(new Button("Cancel", Theme.Icon.CLOSE, 0, this::onClose, x, last, w, h).centred());
        }
    }

    @Override protected void draw(Gfx g, int mx, int my, float delta) {
        colours();
        Font f = font();
        shade(g);
        boolean bad = wrong != null;
        float to = bad ? 0 : Math.min(1, (step + 1) / 3f);
        light += (to - light) * (moves() ? 0.12f : 1f);

        int cx = across(590), feet = Math.min(down(463), height - 50);
        SceneArt.glow(g, cx, feet, px(280), px(72), Theme.alpha(bad ? Theme.BAD : Theme.accent(), Math.round(bad ? 0x90 : 0x40 + 0xA0 * light)));
        person(g, who, 208 + sway(), cx, feet, px(290), 6 + Math.round(9 * light));

        int x = left(), w = panelW(), top = Math.max(10, down(75));
        Logo.draw(g, x, top, px(60), 1);
        float size = Math.min(Math.max(1.5f, 2.5f * u), (w + px(20)) / (float) Math.max(1, Theme.width(f, who.name())));
        int ny = top + px(60) + px(18);
        words(g, f, who.name(), x, ny, size, Theme.TEXT);
        Theme.text(g, f, bad ? "Couldn't switch" : asked != null ? "Password needed" : "Switching account", x, ny + Math.round(9 * size) + px(7), bad ? 0xFFFF8F9B : Theme.accentSoft());

        if (bad) {
            row(g, f, 0, Math.min(step, 2), true);
            lines(g, f, wrong, x, rowY(1) + 4, w);
        } else if (asked != null) {
            lines(g, f, "Type the password you set for saved accounts. It isn't your Microsoft password.", x, rowY(0) + 2, w);
            Widgets.TextBox b = IASConfig.passwordEchoing ? box : blank;
            b.x = x;
            b.y = rowY(2);
            b.w = w;
            b.h = Math.max(18, rowH());
            ctx.g = g;
            ctx.font = f;
            ctx.mx = mx;
            ctx.my = my;
            ctx.dt = delta / 20f;
            b.render(ctx);
        } else for (int i = 0; i < 3; i++) row(g, f, i, i, false);
        for (Button b : buttons) draw(g, f, b, mx, my);
        version(g, f, rowY(5) + px(6) + Math.max(20, px(30)));
    }

    private static void lines(Gfx g, Font f, String words, int x, int y, int w) {
        List<String> all = Theme.wrap(f, words, w);
        for (int i = 0; i < all.size(); i++) Theme.text(g, f, all.get(i), x, y + i * 10, Theme.TEXT);
    }

    /** One step: done, being done with three dots taking turns, still to come, or where it went wrong. */
    private void row(Gfx g, Font f, int at, int i, boolean bad) {
        int x = left(), y = rowY(at), w = panelW(), h = rowH(), ty = y + (h - 8) / 2;
        boolean done = !bad && i < step, now = !bad && i == step;
        Theme.frame(g, x, y, w, h, bad ? 0xD93A1620 : now ? 0xF026344C : 0xD9111C2D, bad ? Theme.alpha(Theme.BAD, 0x90) : now ? Theme.accent() : 0x1CFFFFFF);
        if (done || bad) Theme.icon(g, bad ? Theme.Icon.CLOSE : Theme.Icon.CHECK, x + 9, ty, bad ? 0xFFFF8F9B : 0xFF62EFC1);
        else Theme.dot(g, x + 13, ty + 4, 2, now ? Theme.accentSoft() : Theme.DIM);
        Theme.text(g, f, Theme.fit(f, SignInSteps.NAMES[i], w - 24 - (now ? 28 : 8)), x + 24, ty, done || now || bad ? Theme.TEXT : Theme.LABEL);
        if (!now) return;
        long turn = moves() ? System.currentTimeMillis() / 250 % 3 : -1;
        for (int d = 0; d < 3; d++) g.fill(x + w - 21 + d * 5, ty + 3, x + w - 19 + d * 5, ty + 5, d == turn || turn < 0 ? Theme.TEXT : 0x50FFFFFF);
    }

    // ------------------------------------------------------------------ typing the password

    private void enter() {
        CompletableFuture<String> f = asked;
        if (f == null || typed.isBlank()) return;
        String given = typed;
        typed = "";
        asked = null;
        Widgets.TextBox.focused = null;
        layout();
        f.complete(given);
    }

    @Override protected boolean onClick(double mx, double my, int button, boolean doubled) {
        if (super.onClick(mx, my, button, doubled)) return true;
        if (asked == null || wrong != null) return false;
        ctx.mx = (int) mx;
        ctx.my = (int) my;
        if (Theme.inside(mx, my, left(), rowY(2), panelW(), Math.max(18, rowH()))) return box.click(ctx, button);
        return false;
    }

    @Override protected boolean onKey(int key) {
        if (asked == null || key == 256) return false;   // Esc closes
        if (key == 257 || key == 335) {
            enter();
            return true;
        }
        return box.key(ctx, key);
    }

    @Override protected boolean onChar(int cp) { return asked != null && box.typed(ctx, cp); }

    @Override public void onClose() { Mc.setScreen(parent); }

    /** Also when something else takes the screen: whoever waits for the password hears there is none. */
    @Override public void removed() {
        typed = "";
        if (BOX.equals(Widgets.TextBox.focused)) Widgets.TextBox.focused = null;
        CompletableFuture<String> f = asked;
        asked = null;
        if (f != null) f.complete(null);
        super.removed();
    }
}
