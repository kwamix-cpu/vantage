package vantage.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.Vantage;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.config.Profiles;
import vantage.config.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The accounts you can play as (2.0.1): the one the launcher started the game with, and those in the In-Game Account Switcher mod inside
 * Overglow's jar, which keeps them safe and does the signing in. What each of them last did and wears is kept here.
 */
public final class Accounts {
    private Accounts() {}

    /** One account. saved is its place in the switcher, or null for the one only the launcher knows. */
    public record Who(UUID id, String name, UUID skin, Object saved) {}

    /** The account the game was started with, and what's needed to go back to it. Its key is only ever in memory. */
    private static Who launcher;
    private static Object launcherLogin;

    private static UUID now;
    private static JsonObject notes;
    private static boolean started;

    // ------------------------------------------------------------------ who there is

    /** Every account, the one you're playing as first. */
    public static List<Who> all() {
        List<Who> out = new ArrayList<>();
        out.add(current());
        for (Who w : saved()) if (!same(w, out.get(0))) out.add(w);
        if (launcher != null && out.stream().noneMatch(w -> same(w, launcher))) out.add(launcher);
        return out;
    }

    /** An account added without signing in has no id of its own that others share, so its name counts too. */
    private static boolean same(Who a, Who b) { return a.id.equals(b.id) || a.name.equalsIgnoreCase(b.name); }

    public static Who current() {
        var u = Minecraft.getInstance().getUser();
        for (Who w : saved()) if (w.id.equals(u.getProfileId()) || w.name.equalsIgnoreCase(u.getName())) return new Who(u.getProfileId(), u.getName(), w.skin, w.saved);
        return new Who(u.getProfileId(), u.getName(), u.getProfileId(), null);
    }

    private static List<Who> saved() {
        try {
            return Switcher.saved();
        } catch (LinkageError e) {
            return List.of();   // someone took the switcher out
        }
    }

    public static boolean canSwitch() {
        try {
            return Switcher.there();
        } catch (LinkageError e) {
            return false;
        }
    }

    public static PlayerSkin skin(Who w) { return w.id.equals(Minecraft.getInstance().getUser().getProfileId()) ? You.skin() : You.skin(w.skin, w.name); }

    // ------------------------------------------------------------------ switching

    /** Signs in as this account, and comes back to parent. */
    public static void play(Who w, Screen parent) {
        try {
            Switcher.agreed(parent, () -> Switcher.login(w, parent));
        } catch (LinkageError e) {
            Vantage.LOG.warn("In-Game Account Switcher isn't loaded", e);
        }
    }

    /** Asks for another account to keep, and comes back to parent. */
    public static void add(Screen parent) {
        try {
            Switcher.agreed(parent, () -> Switcher.add(parent));
        } catch (LinkageError e) {
            Vantage.LOG.warn("In-Game Account Switcher isn't loaded", e);
        }
    }

    /** Asks, then forgets this account. */
    public static void remove(Who w, Screen parent) {
        try {
            Switcher.remove(w, parent);
        } catch (LinkageError e) {
            Vantage.LOG.warn("In-Game Account Switcher isn't loaded", e);
        }
    }

    /** The switcher writes "Current Account" above the server list and puts its button there; the main menu has both. */
    public static void notOnServers() {
        try {
            Switcher.notOnServers();
        } catch (LinkageError e) {
            Vantage.LOG.debug("In-Game Account Switcher isn't loaded", e);
        }
    }

    /** The switcher's own classes, apart, so the game still starts when someone takes it out. */
    private static final class Switcher {
        static void notOnServers() {
            ru.vidtu.ias.config.IASConfig.serversText = false;
            ru.vidtu.ias.config.IASConfig.serversButton = false;
        }

        static boolean there() { return !ru.vidtu.ias.IAS.disabled(); }

        static List<Who> saved() {
            List<Who> out = new ArrayList<>();
            for (var a : List.copyOf(ru.vidtu.ias.config.IASStorage.ACCOUNTS)) out.add(new Who(a.uuid(), a.name(), a.skin(), a));
            return out;
        }

        static void remember() {
            var u = Minecraft.getInstance().getUser();
            launcherLogin = new ru.vidtu.ias.auth.LoginData(u.getName(), u.getProfileId(), u.getAccessToken(), u.getAccessToken().length() > 40);
        }

        /** The switcher's note about looking after its files, once, before its first use. */
        static void agreed(Screen parent, Runnable then) {
            if (ru.vidtu.ias.config.IASStorage.gameDisclaimerShown) { then.run(); return; }
            Mc.setScreen(new net.minecraft.client.gui.screens.AlertScreen(() -> {
                try {
                    ru.vidtu.ias.IAS.gameDisclaimerShownStorage();
                } catch (Throwable t) {
                    Vantage.LOG.warn("The account switcher's note couldn't be saved", t);
                }
                Mc.setScreen(parent);
                then.run();
            }, Component.translatable("ias.disclaimer.title"), Component.translatable("ias.disclaimer.text"), Component.translatable("gui.continue"), false));
        }

        /** Its pop-ups can only be made from inside it. */
        private static Screen popup(String name, Object... with) {
            try {
                for (var c : Class.forName("ru.vidtu.ias.screen." + name).getDeclaredConstructors()) {
                    if (c.getParameterCount() != with.length) continue;
                    c.setAccessible(true);
                    return (Screen) c.newInstance(with);
                }
                throw new NoSuchMethodException(name);
            } catch (ReflectiveOperationException | RuntimeException e) {
                throw new LinkageError("The account switcher has changed", e);
            }
        }

        static void login(Who w, Screen parent) {
            Screen s = popup("LoginPopupScreen", parent);
            var on = (ru.vidtu.ias.auth.handlers.LoginHandler) s;
            Mc.setScreen(s);
            if (w.saved == null) { on.success((ru.vidtu.ias.auth.LoginData) launcherLogin, false); return; }
            var a = (ru.vidtu.ias.account.Account) w.saved;
            if (a.canLogin()) ru.vidtu.ias.IAS.executor().execute(() -> a.login(on, null));
            else on.success(new ru.vidtu.ias.auth.LoginData(a.name(), ru.vidtu.ias.account.OfflineAccount.uuid(a.name()), "ias:offline", false), false);
        }

        static void add(Screen parent) {
            java.util.function.Consumer<ru.vidtu.ias.account.Account> done = a -> {
                Mc.setScreen(parent);
                ru.vidtu.ias.config.IASStorage.ACCOUNTS.removeIf(a::equals);
                ru.vidtu.ias.config.IASStorage.ACCOUNTS.add(a);
                keep();
            };
            Mc.setScreen(popup("AddPopupScreen", parent, false, done));
        }

        static void remove(Who w, Screen parent) {
            if (w.saved == null) return;
            Mc.setScreen(popup("DeletePopupScreen", parent, w.saved, (Runnable) () -> {
                ru.vidtu.ias.config.IASStorage.ACCOUNTS.removeIf(w.saved::equals);
                keep();
            }));
        }

        private static void keep() {
            try {
                ru.vidtu.ias.IAS.disclaimersStorage();
                ru.vidtu.ias.IAS.saveStorage();
            } catch (Throwable t) {
                Vantage.LOG.warn("The accounts couldn't be saved", t);
            }
        }
    }

    // ------------------------------------------------------------------ what each one last did and wears

    private static Path file() { return Settings.dir().resolve("accounts.json"); }

    private static JsonObject notes() {
        if (notes == null) {
            notes = new JsonObject();
            try {
                if (Files.exists(file())) notes = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            } catch (Exception e) {
                Vantage.LOG.warn("accounts.json couldn't be read", e);
            }
        }
        return notes;
    }

    private static JsonObject of(UUID id) {
        if (notes().get(id.toString()) instanceof JsonObject o) return o;
        JsonObject o = new JsonObject();
        notes().add(id.toString(), o);
        return o;
    }

    private static void write() {
        String text = notes().toString();
        vantage.data.Io.run(() -> {
            try {
                Files.createDirectories(file().getParent());
                Files.writeString(file(), text);
            } catch (Exception e) {
                Vantage.LOG.warn("accounts.json couldn't be saved", e);
            }
        });
    }

    private static String str(Who w, String key) {
        return notes().get(w.id.toString()) instanceof JsonObject o && o.has(key) ? o.get(key).getAsString() : "";
    }

    /** The id of the cape or wings this account wears. */
    public static String wears(Who w, boolean wings) {
        if (w.id.equals(now)) return (wings ? Prefs.Community.WINGS : Prefs.Community.CAPE).get();
        return str(w, wings ? "wings" : "cape");
    }

    /** Where it last played, or "". */
    public static String where(Who w) { return str(w, "where"); }

    /** The settings profile it last played with. */
    public static String profile(Who w) { return w.id.equals(now) ? Profiles.active() : str(w, "profile"); }

    /** "Used 3 days ago", or "" when it hasn't played yet. */
    public static String ago(Who w) {
        String at = str(w, "last");
        if (at.isEmpty()) return "";
        long days = Math.max(0, System.currentTimeMillis() - Long.parseLong(at)) / 86_400_000L;
        return days == 0 ? "Today" : days == 1 ? "Yesterday" : days + " days ago";
    }

    /** You joined a world or server. */
    public static void playing(String where) {
        UUID id = Minecraft.getInstance().getUser().getProfileId();
        JsonObject o = of(id);
        o.addProperty("last", Long.toString(System.currentTimeMillis()));
        o.addProperty("where", where);
        o.addProperty("profile", Profiles.active());
        dressed(o);
        write();
    }

    private static void dressed(JsonObject o) {
        o.addProperty("cape", Prefs.Community.CAPE.get());
        o.addProperty("wings", Prefs.Community.WINGS.get());
    }

    /** The game starts as this one. */
    public static boolean startsAs(Who w) { return notes().has("start") && notes().get("start").getAsString().equals(w.id.toString()); }

    public static void startAs(Who w, boolean on) {
        if (on) notes().addProperty("start", w.id.toString());
        else notes().remove("start");
        write();
    }

    /** Every tick: each account keeps its own cape and wings. */
    public static void tick() {
        var u = Minecraft.getInstance().getUser();
        if (u == null) return;
        UUID id = u.getProfileId();
        if (now == null) {
            now = id;
            launcher = new Who(id, u.getName(), id, null);
            try {
                Switcher.remember();
            } catch (LinkageError e) {
                // no switcher
            }
            return;
        }
        if (id.equals(now)) return;
        dressed(of(now));
        now = id;
        JsonObject o = of(id);
        Prefs.Community.CAPE.set(o.has("cape") ? o.get("cape").getAsString() : "");
        Prefs.Community.WINGS.set(o.has("wings") ? o.get("wings").getAsString() : "");
        write();
    }

    /** The main menu is up for the first time: signs in as the account you picked for that. */
    static void starting(Screen menu) {
        if (started || now == null || Mc.loading()) return;
        started = true;
        if (!notes().has("start") || notes().get("start").getAsString().equals(now.toString())) return;
        for (Who w : all()) if (startsAs(w)) { play(w, menu); return; }
    }
}
