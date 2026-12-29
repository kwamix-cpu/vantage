package vantage.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import vantage.Vantage;
import vantage.compat.Mc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Your friends, and the chats with them and in groups (2.0.1), as the check-in server has them (presence/src/social.js). It says
 * "chat" on the open line when there's something new; without that line they're asked for while the panel is open and at check-ins.
 * Everything here runs on the game thread.
 */
public final class Chats {
    private Chats() {}

    public record Person(String u, String n, boolean on, String srv, String tier, long seen) {}

    public record Line(long id, String u, String n, String t, long at, String k, JsonObject d) {
        public boolean is(String kind) { return k.equals(kind); }
    }

    /** name and lead are only there for groups. */
    public record Room(String id, List<Person> m, long at, String by, String t, String k, long last, int unread, boolean mute, String name, String lead) {
        public boolean group() { return name != null; }

        /** The other one, in a chat between two. */
        public Person other() {
            String me = me();
            for (Person p : m) if (!p.u.equals(me)) return p;
            return m.isEmpty() ? new Person("", "Player", false, "", "", 0) : m.get(0);
        }

        public String title() { return group() ? name : other().n; }
    }

    static final String NOT_YET = "This starts when the Overglow server gets its update.";

    private static List<Person> friends = List.of(), asks = List.of(), blocked = List.of();
    private static List<Room> rooms = List.of();
    private static final Map<String, TreeMap<Long, Line>> LINES = new HashMap<>();
    /** The server knows chats: null until it answered. */
    private static Boolean works;
    private static String friendsError, roomsError;
    private static boolean askingFriends, askingRooms, askingRoom, wantRooms, first = true, friendsKnown;
    private static long friendsAt, roomsAt, roomAt;
    /** The chat that's open in the panel, and when the panel last drew. */
    private static String open;
    private static boolean wantOpen;
    private static long lookedAt;
    private static int signIns = -1;

    public static List<Person> friends() { return friends; }

    public static List<Person> asks() { return asks; }

    public static List<Person> blocked() { return blocked; }

    public static List<Room> rooms() { return rooms; }

    /** What went wrong with the friends list or the chats, in words for the panel, or null. */
    public static String friendsError() { return friendsError; }

    public static String roomsError() { return Boolean.FALSE.equals(works) ? NOT_YET : roomsError; }

    public static boolean friendsKnown() { return friendsKnown; }

    public static boolean works() { return Boolean.TRUE.equals(works); }

    /** The server answered, and it's one from before 2.0.1. */
    public static boolean tooOld() { return Boolean.FALSE.equals(works); }

    public static String me() { return Minecraft.getInstance().getUser().getProfileId().toString().replace("-", ""); }

    public static Person friend(String u) {
        for (Person p : friends) if (p.u.equals(u)) return p;
        return null;
    }

    public static Room room(String id) {
        for (Room r : rooms) if (r.id.equals(id)) return r;
        return null;
    }

    /** The chat with this friend, or null when nothing was said yet. */
    public static Room with(String u) {
        for (Room r : rooms) if (!r.group() && r.other().u.equals(u)) return r;
        return null;
    }

    public static int unread() {
        int n = 0;
        for (Room r : rooms) if (!r.mute) n += r.unread;
        return n;
    }

    public static List<Line> lines(String room) {
        var l = LINES.get(room);
        return l == null ? List.of() : new ArrayList<>(l.values());
    }

    public static boolean loaded(String room) { return LINES.containsKey(room); }

    /** The panel is on screen, so all this is kept fresh. */
    public static void look(String room) {
        lookedAt = System.currentTimeMillis();
        if (room != null && !room.equals(open)) { wantOpen = true; }
        open = room;
    }

    public static boolean looking() { return System.currentTimeMillis() - lookedAt < 1_000; }

    /** The server has something new in a chat. */
    public static void soon() { wantRooms = wantOpen = true; }

    /** Friends or requests changed. */
    public static void friendsSoon() { friendsAt = 0; }

    /** A duel was asked or answered. */
    static void duelsSoon() { duelsAt = 0; }

    private static long duelsAt;
    private static boolean askingDuels;
    private static List<Duel> duels = List.of();

    /** res: "won", "lost" or "" for no result yet. on: accepted. mine: you asked. */
    public record Duel(String id, String opp, String res, boolean on, boolean mine, long at) {
        public boolean asks() { return !on && !mine; }
    }

    /** Your last duels, asked for while the panel is open. */
    public static List<Duel> duels() { return duels; }

    private static void askDuels() {
        askingDuels = true;
        duelsAt = System.currentTimeMillis();
        Live.act("duels", null, r -> {
            askingDuels = false;
            if (!(r.get("rows") instanceof JsonArray a)) return;
            List<Duel> l = new ArrayList<>();
            for (JsonElement e : a) if (e instanceof JsonObject o) l.add(new Duel(str(o, "id"), str(o, "opp"), str(o, "res"), Live.bool(o, "on"), Live.bool(o, "mine"), Live.num(o, "at")));
            duels = List.copyOf(l);
        });
    }

    private static String str(JsonObject o, String k) { return Live.str(o, k); }

    // ------------------------------------------------------------------ asking

    public static void tick(Minecraft mc) {
        Boards.tick(mc);
        if (signIns != Hub.signIns()) {   // another account, or the first sign-in
            signIns = Hub.signIns();
            friends = asks = blocked = List.of();
            rooms = List.of();
            LINES.clear();
            works = null;
            first = wantRooms = true;
            friendsKnown = false;
            friendsAt = roomsAt = duelsAt = 0;
            duels = List.of();
        }
        if (!Hub.signedIn() || Hub.blockedOnline() || Remote.paused()) return;
        long now = System.currentTimeMillis();
        boolean looking = looking(), line = Push.open();
        if (!askingFriends && (looking || friendsAt == 0 && friendsKnown) && now - friendsAt > 30_000) askFriends();
        if (looking && !askingDuels && now - duelsAt > 30_000) askDuels();
        long gap = Boolean.FALSE.equals(works) ? 10 * 60_000L : wantRooms ? 0 : !looking ? Long.MAX_VALUE : line ? 60_000 : 10_000;
        if (!askingRooms && now - roomsAt > Math.max(gap, 1_000) && !vantage.net.Quiet.fighting()) askRooms();
        if (looking && open != null && works() && !askingRoom && (wantOpen || now - roomAt > (line ? 60_000 : 5_000))) askRoom(open);
    }

    private static List<Person> people(JsonObject r, String k) {
        List<Person> out = new ArrayList<>();
        if (r.get(k) instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject o)
            out.add(new Person(str(o, "u"), str(o, "n"), Live.bool(o, "on"), str(o, "srv"), str(o, "tier"), Live.num(o, "seen")));
        return List.copyOf(out);
    }

    private static void askFriends() {
        askingFriends = true;
        friendsAt = System.currentTimeMillis();
        Live.act("friends", null, r -> {
            askingFriends = false;
            friendsError = r.has("error") ? r.get("error").getAsString() : null;
            if (friendsError != null) return;
            friendsKnown = true;
            List<Person> f = new ArrayList<>(people(r, "rows"));
            f.sort(java.util.Comparator.comparing((Person p) -> !p.on));   // online first, else as the server has them
            friends = List.copyOf(f);
            asks = people(r, "asks");
            blocked = people(r, "blocked");
        });
    }

    private static boolean unknown(String error) { return error.contains("unknown action") || error.contains("not found"); }

    private static void askRooms() {
        askingRooms = true;
        wantRooms = false;
        roomsAt = System.currentTimeMillis();
        Live.act("chats", null, r -> {
            askingRooms = false;
            roomsError = r.has("error") ? r.get("error").getAsString() : null;
            if (roomsError != null) {
                if (unknown(roomsError)) works = false;
                return;
            }
            works = true;
            List<Room> before = rooms, l = new ArrayList<>();
            if (r.get("rooms") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject o)
                l.add(new Room(str(o, "id"), people(o, "m"), Live.num(o, "at"), str(o, "by"), str(o, "t"), str(o, "k"), Live.num(o, "last"), (int) Live.num(o, "un"),
                        Live.bool(o, "mute"), o.has("name") ? str(o, "name") : null, o.has("lead") ? str(o, "lead") : null));
            rooms = List.copyOf(l);
            tell(before);
        });
    }

    /** New messages, in the game's chat: who and what. After a start only how many are waiting. */
    private static void tell(List<Room> before) {
        boolean start = first;
        first = false;
        if (start) {
            int n = unread();
            if (n > 0) Live.say("\u00a7fYou have " + n + (n == 1 ? " new message" : " new messages") + ". \u00a77Shift + Tab opens your chats.");
            return;
        }
        Map<String, Long> had = new HashMap<>();
        for (Room r : before) had.put(r.id, r.last);
        String me = Minecraft.getInstance().getUser().getName();
        for (Room r : rooms) {
            if (r.unread == 0 || r.mute || r.last <= had.getOrDefault(r.id, 0L) || r.by.equalsIgnoreCase(me) || looking() && r.id.equals(open)) continue;
            Mc.chat(Component.literal("\u00a7b[" + (r.group() ? r.name : "Chat") + "] \u00a7f" + r.by + "\u00a77: \u00a7f" + what(r.k, r.t)));
        }
    }

    /** A line of a chat in a few words. */
    public static String what(String kind, String text) {
        return switch (kind) {
            case "pic" -> "sent a picture";
            case "hud" -> "sent a HUD profile";
            case "cross" -> "sent a crosshair";
            case "replay" -> "sent a replay";
            case "where" -> "sent where they are";
            default -> text;
        };
    }

    private static void askRoom(String id) {
        askingRoom = true;
        wantOpen = false;
        roomAt = System.currentTimeMillis();
        var had = LINES.get(id);
        Live.act("chat", Hub.args("id", id, "since", had == null || had.isEmpty() ? 0 : had.lastKey()), r -> {
            askingRoom = false;
            if (r.has("error")) return;
            var l = LINES.computeIfAbsent(id, k -> new TreeMap<>());
            if (r.get("lines") instanceof JsonArray a) for (JsonElement e : a) if (e instanceof JsonObject o) put(l, o);
            rooms = rooms.stream().map(x -> x.id.equals(id) && x.unread > 0 ? new Room(x.id, x.m, x.at, x.by, x.t, x.k, x.last, 0, x.mute, x.name, x.lead) : x).toList();
        });
    }

    private static void put(TreeMap<Long, Line> l, JsonObject o) {
        long id = Live.num(o, "id");
        l.put(id, new Line(id, str(o, "u"), str(o, "n"), str(o, "t"), Live.num(o, "at"), str(o, "k"), o.get("d") instanceof JsonObject d ? d : new JsonObject()));
    }

    // ------------------------------------------------------------------ doing

    /** Something you sent, with what went wrong (or null) and the chat it went to. */
    public interface Sent { void done(String error, String room); }

    private static JsonObject to(Room r, String friend, JsonObject a) {
        if (r != null) a.addProperty("id", r.id); else a.addProperty("to", friend);
        return a;
    }

    /** To a chat, or to a friend you haven't written yet. what: text, or k with its fields. */
    public static void say(Room r, String friend, JsonObject what, Sent done) { Live.act("chat_say", to(r, friend, what), x -> sent(x, done)); }

    /** A picture, HUD profile or replay. */
    public static void file(Room r, String friend, JsonObject what, Sent done) { Hub.call("/chat/file", null, to(r, friend, what), x -> sent(x, done)); }

    private static void sent(JsonObject x, Sent done) {
        String error = x.has("error") ? x.get("error").getAsString() : null;
        if (error != null) { done.done(unknown(error) ? NOT_YET : "Couldn't send: " + error + ".", null); return; }
        String id = str(x, "id");
        if (x.get("line") instanceof JsonObject l && LINES.containsKey(id)) put(LINES.get(id), l);
        wantRooms = true;
        done.done(null, id);
    }

    /** What goes with a line (base64), kept as long as the game runs by whoever asked. */
    public static void fetch(Line l, Consumer<String> data, Consumer<String> failed) {
        Live.act("chat_file", Hub.args("f", str(l.d, "f")), r -> {
            if (r.has("error") || str(r, "data").isEmpty()) failed.accept(r.has("error") ? r.get("error").getAsString() : "that's gone");
            else data.accept(str(r, "data"));
        });
    }

    /** Any other action on friends or chats; done gets what went wrong, or null. Asks for the lists again. */
    public static void run(String what, JsonObject args, Consumer<String> done) {
        Live.act(what, args, r -> {
            String error = r.has("error") ? r.get("error").getAsString() : null;
            if (error != null) error = unknown(error) ? NOT_YET : "Couldn't: " + error + ".";
            friendsAt = 0;
            friendsKnown = true;
            duelsAt = 0;
            wantRooms = true;
            if (done != null) done.accept(error);
        });
    }

    /** A new group; done gets what went wrong, or null and its id. */
    public static void group(String name, List<String> players, Sent done) {
        JsonArray a = new JsonArray();
        players.forEach(a::add);
        Live.act("chat_group", Hub.args("name", name, "players", a), r -> {
            wantRooms = true;
            String error = r.has("error") ? r.get("error").getAsString() : null;
            done.done(error == null ? null : unknown(error) ? NOT_YET : "Couldn't: " + error + ".", str(r, "id"));
        });
    }

    /** Hides a reported line here too. */
    public static void hide(String room, long line) { if (LINES.get(room) != null) LINES.get(room).remove(line); }

    public static void forget(String room) {
        LINES.remove(room);
        rooms = rooms.stream().filter(r -> !r.id.equals(room)).toList();
        Vantage.LOG.debug("left chat {}", room);
    }
}
