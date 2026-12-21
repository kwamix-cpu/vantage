package vantage.account;

import com.google.gson.JsonElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.ConnectScreen;
import vantage.Vantage;
import vantage.compat.GameAccount;
import vantage.compat.Mc;
import vantage.config.Settings;
import vantage.remote.Hub;
import vantage.remote.Remote;
import vantage.ui.MenuScreen;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The account switcher (1.3.14): add Microsoft accounts and change which one the game plays as, without restarting.
 * The account the launcher started with is always in the list. Only real Minecraft accounts can be added: Vantage's
 * staff badges and cosmetics go by name, so a made-up offline name could pose as someone else.
 */
public final class Accounts {
    private Accounts() {}

    /** An account in the list. */
    public record Entry(UUID id, String name, boolean launcher, boolean saved, boolean needsSignIn) {}

    /**
     * Vantage's app with Microsoft. Every app that signs in to Minecraft needs its own, approved by Mojang. It isn't
     * a secret. "microsoft_app" in client.json sets it without a new jar; empty means accounts can't be added yet.
     */
    private static final String APP_ID = "";

    /** A game token this close to running out is renewed instead of used. */
    private static final long SPARE_MS = 10 * 60_000L;

    static MicrosoftLogin.Endpoints endpoints = MicrosoftLogin.Endpoints.LIVE;

    private static AccountStore store;
    /** Who the launcher started the game as. */
    private static User launcher;
    /** Game tokens from this run, so switching back and forth doesn't sign in each time. Never saved. */
    private static final Map<UUID, MicrosoftLogin.Session> sessions = new ConcurrentHashMap<>();

    /** The sign-in waiting for the browser, and its page. */
    private static volatile MicrosoftLogin waiting;
    private static volatile String waitingUrl;
    private static volatile boolean busy;
    private static volatile String status = "";

    // ------------------------------------------------------------------ what the page shows

    public static String appId() {
        String id = Remote.current().get("microsoft_app") instanceof JsonElement e && e.isJsonPrimitive() ? e.getAsString().trim() : APP_ID;
        return id.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}") ? id : null;
    }

    /** Something is running: a sign-in or a switch. */
    public static boolean busy() { return busy; }

    /** Microsoft's sign-in page while Vantage waits for it, or null. */
    public static String waitingUrl() { return waitingUrl; }

    /** The last thing that happened, for the page. */
    public static String status() { return status; }

    /** Why the account can't change right now, or null when it can. Game thread. */
    public static String blocked() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null || mc.getConnection() != null || mc.getSingleplayerServer() != null || Mc.screen() instanceof ConnectScreen)
            return "Leave the world or server first, then switch.";
        return null;
    }

    public static boolean current(UUID id) { return id.equals(Minecraft.getInstance().getUser().getProfileId()); }

    /** The launcher's account, then the ones you added. Game thread. */
    public static List<Entry> list() {
        User l = launcher();
        List<Entry> out = new ArrayList<>();
        boolean listed = false;
        for (AccountStore.Saved s : store().list()) {
            boolean own = s.id().equals(l.getProfileId());
            listed |= own;
            out.add(new Entry(s.id(), s.name(), own, true, s.sealed() == null));
        }
        if (!listed) out.add(0, new Entry(l.getProfileId(), l.getName(), true, false, false));
        return out;
    }

    private static User launcher() {
        if (launcher == null) launcher = Minecraft.getInstance().getUser(); // asked for before any switch
        return launcher;
    }

    private static synchronized AccountStore store() {
        if (store == null) {
            store = new AccountStore(Settings.dir().resolve("accounts.json"), Path.of(System.getProperty("user.home"), ".vantage", "account.key"));
            try {
                store.load();
            } catch (Exception e) {
                Vantage.LOG.warn("Could not read the saved accounts: {}", e.toString());
            }
        }
        return store;
    }

    // ------------------------------------------------------------------ actions, all from the game thread

    /** Opens Microsoft's sign-in in the browser and saves the account that signs in. */
    public static void add() {
        String app = appId();
        if (busy || app == null) return;
        MicrosoftLogin login = new MicrosoftLogin(endpoints, app);
        waiting = login;
        run("Finish signing in in your browser.", () -> {
            try {
                MicrosoftLogin.Session s = login.withBrowser(url -> {
                    waitingUrl = url;
                    Minecraft.getInstance().execute(() -> {
                        Mc.openUrl(url);
                        rebuild();
                    });
                });
                keep(s);
                return "Added " + s.name() + ". Press Use to play as them.";
            } finally {
                waiting = null;
                waitingUrl = null;
            }
        });
    }

    /** Stops waiting for the browser. */
    public static void cancel() {
        MicrosoftLogin w = waiting;
        if (w != null) w.cancel();
    }

    /** Plays as this account from now on. {@code renew} gets a new token even if the last one still works. */
    public static void use(Entry e, boolean renew) {
        String no = blocked();
        if (busy) return;
        if (no != null) {
            status = no;
            rebuild();
            return;
        }
        User from = launcher();
        run("Switching to " + e.name() + "...", () -> {
            User user;
            if (e.saved() && !(e.launcher() && e.needsSignIn())) {
                MicrosoftLogin.Session s = session(e.id(), renew);
                user = new User(s.name(), s.id(), s.accessToken(), Optional.empty(), Optional.empty());
            } else {
                user = from;
            }
            Minecraft mc = Minecraft.getInstance();
            Runnable apply = GameAccount.prepare(mc, user);
            // you may have joined something while the sign-in ran
            return mc.submit(() -> {
                String why = blocked();
                if (why != null) return why;
                apply.run();
                Hub.accountChanged();
                Vantage.LOG.info("Now playing as {}", user.getName());
                return "You're now playing as " + user.getName() + ".";
            }).get();
        });
    }

    /** Takes an added account off the list and deletes its sign-in from this computer. */
    public static void remove(Entry e) {
        if (busy) return;
        sessions.remove(e.id());
        try {
            store().remove(e.id());
            status = "Removed " + e.name() + " from this computer.";
        } catch (Exception ex) {
            status = "Couldn't save the account list.";
            Vantage.LOG.warn("Could not save the account list: {}", ex.toString());
        }
        rebuild();
    }

    // ------------------------------------------------------------------ inside

    private static void keep(MicrosoftLogin.Session s) throws Exception {
        store().put(s.id(), s.name(), s.refreshToken());
        sessions.put(s.id(), s);
    }

    private static MicrosoftLogin.Session session(UUID id, boolean renew) throws Exception {
        MicrosoftLogin.Session s = sessions.get(id);
        if (!renew && s != null && s.expires() - System.currentTimeMillis() > SPARE_MS) return s;
        String token = store().refreshToken(id), app = appId();
        if (app == null) throw new MicrosoftLogin.LoginException("Vantage's Microsoft sign-in isn't available right now.");
        try {
            if (token == null) throw new MicrosoftLogin.SignInAgainException();
            s = new MicrosoftLogin(endpoints, app).withRefreshToken(token);
        } catch (MicrosoftLogin.SignInAgainException e) {
            sessions.remove(id);
            store().expire(id);
            throw e;
        }
        keep(s);
        return s;
    }

    private interface Job { String run() throws Exception; }

    /** Runs a job on its own thread; what it returns, or why it failed, becomes the status. */
    private static void run(String doing, Job job) {
        busy = true;
        status = doing;
        rebuild();
        Thread t = new Thread(() -> {
            String said;
            try {
                said = job.run();
            } catch (MicrosoftLogin.LoginException e) {
                said = e.getMessage();
            } catch (Throwable e) {
                said = "Something went wrong. Try again.";
                Vantage.LOG.warn("Account switcher failed", e);
            }
            status = said;
            busy = false;
            Minecraft.getInstance().execute(Accounts::rebuild);
        }, "Vantage accounts");
        t.setDaemon(true);
        t.start();
    }

    private static void rebuild() {
        if (Mc.screen() instanceof MenuScreen m) m.requestRebuild();
    }
}
