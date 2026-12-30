package vantage.remote;

import com.google.gson.JsonObject;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.network.Connection;
import vantage.Binds;
import vantage.compat.Mc;
import vantage.config.Prefs;

import java.util.Locale;

/**
 * The party goes along with its leader (2.0.1): when the leader joins a server, the others get a countdown and join it too unless they
 * pick "Stay here". Before anyone leaves where they are, their own game asks that server whether they'd get in.
 */
public final class PartyTrip {
    private PartyTrip() {}

    private static final long WAIT = 5_000;

    private static KeyMapping stay;

    // the leader's side
    private static Connection joined;
    private static long joinedAt;
    private static boolean toSay;

    // everyone else's
    private static String lastGo = "";
    private static String to, by;
    private static long leaveAt, askedAt;
    /** What the server answered: null for not yet, "" for fine, else why it's no use going. */
    private static volatile String answer;
    /** Where you went after the leader and where you were, until it's clear that it worked. */
    private static String going, before, tellLater;
    private static long wentAt;

    public static void init() { stay = Binds.add("Stay here (party)", "Stops the countdown when your party's leader joins another server", 78); }

    /** The server's address the way two of them can be compared. */
    static String plain(String addr) {
        String a = addr == null ? "" : addr.strip().toLowerCase(Locale.ROOT);
        if (a.endsWith(":25565")) a = a.substring(0, a.length() - 6);
        return a.endsWith(".") ? a.substring(0, a.length() - 1) : a;
    }

    /** Only servers others can reach: not this computer or the network at home. */
    static boolean reachable(String addr) {
        String a = plain(addr);
        return !a.isEmpty() && !a.startsWith("[") && !a.matches("^(localhost|127\\.|10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.|169\\.254\\.|0\\.).*");
    }

    private static String here(Minecraft mc) {
        var sd = mc.getCurrentServer();
        return mc.getConnection() == null || sd == null || sd.isLan() || sd.isRealm() ? null : sd.ip;
    }

    static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        // you joined a server: tell the party, once it's known that you lead one
        var net = mc.getConnection();
        Connection c = net == null || mc.player == null ? null : net.getConnection();   // stays the same while a network moves you between its servers
        if (c != joined) {
            joined = c;
            joinedAt = now;
            String at = here(mc);
            toSay = c != null && at != null && reachable(at);
            if (c != null && tellLater != null) {
                Live.say("\u00a7f" + tellLater);
                tellLater = null;
            }
        }
        if (toSay && now - joinedAt > 60_000) toSay = false;
        if (toSay && Prefs.Community.BRING.on() && Community.leading() && Chats.works()) {
            toSay = false;
            if (Community.party().stream().filter(Community.Member::online).count() > 1) Live.act("party_go", Hub.args("addr", here(mc)), null);
        }
        followed(mc, now);
        if (to == null) return;
        if (!Prefs.Community.FOLLOW.on() || Community.party().isEmpty() || Community.leading()) { to = null; return; }
        if (stay != null && stay.consumeClick() && Mc.screen() == null) { stay(); return; }
        if (vantage.net.Quiet.fighting()) { leaveAt = 0; return; }
        if (leaveAt == 0) leaveAt = now + WAIT;
        if (now < leaveAt || answer == null && now - askedAt < 12_000) return;
        String at = to, who = by, why = answer == null ? "it doesn't answer" : answer;
        to = null;
        if (!why.isEmpty()) { Live.say("\u00a7fYou stay here. " + who + " joined " + at + ", but " + why + "."); return; }
        before = here(mc);
        going = at;
        wentAt = now;
        Community.join(at);
    }

    /** It went wrong after all, for example because of a whitelist: back to where you were, and why. */
    private static void followed(Minecraft mc, long now) {
        if (going == null) return;
        if (mc.player != null || now - wentAt > 60_000) { going = null; return; }
        if (!(Mc.screen() instanceof DisconnectedScreen s)) return;
        String why = s.getNarrationMessage().getString().replaceAll("\\s+", " ").strip();
        String at = going;
        going = null;
        if (before == null) return;   // you were in the menus: the game's own screen says why
        tellLater = "You couldn't follow the party to " + at + ". " + why + (why.matches(".*[.!?]") ? "" : ".") + " You're back where you were.";
        Community.join(before);
    }

    /** From the server: where the leader went, or null. */
    static void answered(JsonObject go) {
        if (go == null) return;
        String id = Live.str(go, "id"), addr = Live.str(go, "addr");
        if (id.equals(lastGo)) return;
        lastGo = id;
        Minecraft mc = Minecraft.getInstance();
        if (!Prefs.Community.FOLLOW.on() || Community.leading() || !reachable(addr) || plain(addr).equals(plain(here(mc)))) return;
        to = addr;
        by = Live.str(go, "by");
        leaveAt = 0;
        answer = null;
        askedAt = System.currentTimeMillis();
        int mine = net.minecraft.SharedConstants.getCurrentVersion().protocolVersion();
        Thread t = new Thread(() -> {
            String a;
            try {
                a = why(Community.status(addr, mine), mine);
            } catch (Exception e) {
                a = "it doesn't answer";
            }
            if (addr.equals(to)) answer = a;
        }, "Vantage party server");
        t.setDaemon(true);
        t.start();
        vantage.combat.HitSounds.play(8, 1.2f);
    }

    /** Why there's no point in going, or "" when there is. */
    static String why(JsonObject status, int protocol) {
        if (status == null) return "it doesn't answer";
        if (status.get("version") instanceof JsonObject v && v.has("protocol") && Live.num(v, "protocol") != protocol && Live.num(v, "protocol") > 0) {
            String name = Live.str(v, "name");
            return "it needs another Minecraft version" + (name.isEmpty() || name.length() > 40 ? "" : " (" + name + ")");
        }
        if (status.get("players") instanceof JsonObject p && Live.num(p, "max") > 0 && Live.num(p, "online") >= Live.num(p, "max")) return "it's full";
        return "";
    }

    // ------------------------------------------------------------------ what's on screen

    public static boolean waiting() { return to != null; }

    public static String line() { return by + " joined " + to; }

    /** The seconds left, or -1 while a fight goes on. */
    public static int seconds() { return leaveAt == 0 ? -1 : (int) Math.max(0, (leaveAt - System.currentTimeMillis() + 999) / 1000); }

    public static float share() { return leaveAt == 0 ? 1 : Math.max(0, Math.min(1, (leaveAt - System.currentTimeMillis()) / (float) WAIT)); }

    public static String stayKey() { return stay == null || stay.isUnbound() ? "" : stay.getTranslatedKeyMessage().getString(); }

    public static void stay() {
        if (to == null) return;
        to = null;
        Live.say("\u00a7fYou stay here.");
    }
}
