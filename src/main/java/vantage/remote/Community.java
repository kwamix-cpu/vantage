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

    private static volatile List<Member> party = List.of();
    private static volatile boolean in;
    private static long lastParty, seenChat = -1;
    private static boolean asking;

    public static List<Member> party() { return party; }

    /** From a check-in: whether you're in a party at all. */
    static void inParty(boolean yes) { in = yes; }

    /** You just joined or made one: ask for it now. */
    public static void joined() {
        in = true;
        lastParty = 0;
    }

    public static void left() {
        in = false;
        party = List.of();
        seenChat = -1;
    }

    public static void tick(Minecraft mc) {
        if (!in) { if (!party.isEmpty()) left(); return; }
        long now = System.currentTimeMillis();
        if (asking || mc.player == null || !Hub.signedIn() || now - lastParty < 10_000 || vantage.net.Quiet.fighting()) return;
        lastParty = now;
        asking = true;
        Live.act("party", Hub.args("since", Math.max(0, seenChat)), r -> {
            asking = false;
            if (r.has("error")) return;
            if (!(r.get("party") instanceof JsonObject p)) { left(); return; }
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
                seenChat = Math.max(seenChat, Live.num(o, "id"));
                if (!first && !me.equals(Live.str(o, "n"))) said("Party", Live.str(o, "n"), Live.str(o, "text"));
            }
        });
    }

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
            var at = ServerNameResolver.DEFAULT.resolveAddress(ServerAddress.parseString(host)).orElse(null);
            if (at == null) return "offline";
            InetSocketAddress to = at.asInetSocketAddress();
            try (Socket s = new Socket()) {
                s.connect(to, 5000);
                s.setSoTimeout(5000);
                var out = new DataOutputStream(s.getOutputStream());
                var hello = new ByteArrayOutputStream();
                var h = new DataOutputStream(hello);
                varInt(h, 0);          // the handshake packet
                varInt(h, -1);         // any protocol: only the status is asked for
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
                if (n < 2 || n > 1_000_000) return "online";
                byte[] b = new byte[n];
                in.readFully(b);
                JsonObject p = com.google.gson.JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("players");
                return p == null ? "online" : p.get("online").getAsInt() + " / " + p.get("max").getAsInt();
            }
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't ask {} how many play", host, e);
            return "offline";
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
