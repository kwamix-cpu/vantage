package vantage.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import vantage.Vantage;
import vantage.compat.Mc;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Your party and its chat, and the servers on the Community page (1.3.15-beta.4). */
public final class Community {
    private Community() {}

    public record Member(UUID id, String name, boolean online, boolean leader) {}

    /** Someone who asked you into their party. */
    public record Ask(String id, String name) {}

    public record Said(String name, String text) {}

    private static volatile List<Member> party = List.of();
    private static List<Ask> asks = List.of();
    private static final List<Said> CHAT = new java.util.ArrayList<>();
    private static volatile boolean in;
    private static long lastParty, seenChat = -1;
    /** Something changed, maybe that you're in a party now. */
    private static boolean told;
    private static boolean asking;
    private static String error;

    public static List<Member> party() { return party; }

    public static List<Ask> asks() { return asks; }

    /** What was said in your party, the newest last. */
    public static List<Said> chat() { return CHAT; }

    /** What went wrong with asking for the party, or null. */
    public static String error() { return error; }

    static boolean in() { return in; }

    /** From a check-in: whether you're in a party at all. */
    static void inParty(boolean yes) { in = yes; }

    public static boolean leading() {
        for (Member m : party) if (m.leader) return m.id.equals(Minecraft.getInstance().getUser().getProfileId());
        return false;
    }

    /** You just joined or made one: ask for it now. */
    public static void joined() {
        in = true;
        lastParty = 0;
    }

    /** Something changed there. */
    public static void soon() {
        lastParty = 0;
        told = true;
    }

    public static void left() {
        in = false;
        party = List.of();
        CHAT.clear();
        seenChat = -1;
    }

    public static void tick(Minecraft mc) {
        PartyTrip.tick(mc);
        boolean looking = Chats.looking();
        if (!in && !party.isEmpty()) left();
        if (!in && !looking && !told && (asks.isEmpty() || lastParty != 0)) return;
        long now = System.currentTimeMillis(), gap = Chats.works() && Push.open() ? 30_000 : 10_000;
        if (asking || !Hub.signedIn() || Hub.blockedOnline() || now - lastParty < gap || vantage.net.Quiet.fighting()) return;
        lastParty = now;
        told = false;
        asking = true;
        Live.act("party", Hub.args("since", Math.max(0, seenChat)), r -> {
            asking = false;
            error = r.has("error") ? r.get("error").getAsString() : null;
            if (error != null) return;
            List<Ask> q = new java.util.ArrayList<>();
            if (r.get("asks") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject o) q.add(new Ask(Live.str(o, "id"), Live.str(o, "n")));
            asks = List.copyOf(q);
            if (!(r.get("party") instanceof JsonObject p)) { left(); return; }
            in = true;
            List<Member> m = new java.util.ArrayList<>();
            if (p.get("m") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject o) {
                UUID id = vantage.badge.Presence.id(Live.str(o, "u"));
                if (id != null) m.add(new Member(id, Live.str(o, "n"), Live.bool(o, "on"), Live.str(o, "u").equals(Live.str(p, "lead"))));
            }
            party = List.copyOf(m);
            String me = mc.getUser().getName();
            boolean first = seenChat < 0;   // what was said before you started the game isn't repeated
            if (first) seenChat = 0;
            if (r.get("chat") instanceof JsonArray c) for (JsonElement e : c) if (e instanceof JsonObject o) {
                if (Live.num(o, "id") <= seenChat) continue;
                seenChat = Live.num(o, "id");
                String n = Live.str(o, "n").equals("Vantage") ? "Overglow" : Live.str(o, "n");
                CHAT.add(new Said(n, Live.str(o, "text")));
                if (CHAT.size() > 60) CHAT.remove(0);
                if (!first && !me.equals(n) && !looking()) said("Party", n, Live.str(o, "text"));
            }
            PartyTrip.answered(r.get("go") instanceof JsonObject g ? g : null);
        });
    }

    /** The panel is open: it shows the party's chat itself. */
    private static boolean looking() { return Chats.looking(); }

    private static void said(String where, String who, String text) {
        Mc.chat(net.minecraft.network.chat.Component.literal("\u00a7b[" + where + "] \u00a7f" + who + "\u00a77: \u00a7f" + text));
    }

    /** /vantage p and /vantage c: to your party or your clan. */
    public static void send(boolean clan, String text) {
        Live.act(clan ? "clan_say" : "party_say", Hub.args("text", text), r -> {
            if (r.has("error")) Live.say("\u00a7fCouldn't send: " + r.get("error").getAsString() + ".");
            else {
                said(clan ? "Clan" : "Party", Minecraft.getInstance().getUser().getName(), text);
                lastParty = 0;
            }
        });
    }

    // ------------------------------------------------------------------ servers

    public static void join(String host) {
        Minecraft mc = Minecraft.getInstance();
        if (!ServerAddress.isValidAddress(host)) return;
        var from = new net.minecraft.client.gui.screens.TitleScreen();
        if (mc.level != null) mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(from, mc, ServerAddress.parseString(host),
                new ServerData(host, host, ServerData.Type.OTHER), false, null);
    }

    private static final Map<String, String> COUNTS = new ConcurrentHashMap<>();
    private static final Map<String, Long> COUNTED = new ConcurrentHashMap<>();

    /** "128 / 500", asked the way the server list does and at most once a minute; "..." until it answers. */
    public static String players(String host) {
        long now = System.currentTimeMillis();
        if (now - COUNTED.getOrDefault(host, 0L) > 60_000) {
            COUNTED.put(host, now);
            Thread t = new Thread(() -> COUNTS.put(host, ping(host)), "Vantage server count");
            t.setDaemon(true);
            t.start();
        }
        return COUNTS.getOrDefault(host, "...");
    }

    private static String ping(String host) {
        try {
            JsonObject p = status(host, -1);
            if (p == null) return "offline";
            p = p.getAsJsonObject("players");
            return p == null ? "online" : p.get("online").getAsInt() + " / " + p.get("max").getAsInt();
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't ask {} how many play", host, e);
            return "offline";
        }
    }

    /** What the server tells the server list, asked as this protocol; null when there's no such server. Not on the game thread. */
    static JsonObject status(String host, int protocol) throws Exception {

            var at = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(host)).orElse(null);
            if (at == null) return null;
            InetSocketAddress to = at.asInetSocketAddress();
            try (Socket s = new Socket()) {
                s.connect(to, 5000);
                s.setSoTimeout(5000);
                var out = new DataOutputStream(s.getOutputStream());
                var hello = new ByteArrayOutputStream();
                var h = new DataOutputStream(hello);
                varInt(h, 0);          // the handshake packet
                varInt(h, protocol);
                byte[] name = host.replaceFirst(":\\d+$", "").getBytes(StandardCharsets.UTF_8);
                varInt(h, name.length);
                h.write(name);
                h.writeShort(to.getPort());
                varInt(h, 1);
                varInt(out, hello.size());
                out.write(hello.toByteArray());
                out.write(new byte[]{1, 0});
                out.flush();
                var in = new DataInputStream(s.getInputStream());
                varInt(in);
                varInt(in);
                int n = varInt(in);
                if (n < 2 || n > 1_000_000) return new JsonObject();
                byte[] b = new byte[n];
                in.readFully(b);
                return com.google.gson.JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject();
            }
    }

    private static void varInt(DataOutputStream out, int v) throws java.io.IOException {
        while ((v & ~0x7F) != 0) {
            out.writeByte(v & 0x7F | 0x80);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    private static int varInt(DataInputStream in) throws java.io.IOException {
        int v = 0;
        for (int i = 0; i < 5; i++) {
            int b = in.readUnsignedByte();
            v |= (b & 0x7F) << i * 7;
            if ((b & 0x80) == 0) return v;
        }
        throw new java.io.IOException("bad number");
    }

    /** Runs a player action and says in a toast how it went. */
    public static void run(vantage.ui.MenuScreen s, String what, JsonObject args, String ok, Consumer<JsonObject> then) {
        Live.act(what, args, r -> {
            s.toast(r.has("error") ? "Couldn't: " + r.get("error").getAsString() + "." : ok);
            if (!r.has("error") && then != null) then.accept(r);
            s.requestRebuild();
        });
    }
}
