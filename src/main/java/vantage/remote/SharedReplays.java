package vantage.remote;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import vantage.data.FightRecord;
import vantage.replay.Arena;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Fight replays a player chose to share with the Vantage team (/vantage sharereplay), and staff opening them in the
 * 3D replay viewer. A shared replay is the fight's record and its arena (the blocks around the fight), zipped.
 */
public final class SharedReplays {
    private SharedReplays() {}

    private static final Gson GSON = new GsonBuilder().create();
    /** The server keeps replays up to about 1 MB once encoded. */
    private static final int MAX = 1_350_000;

    /** Shares a fight with a 3D replay. Game thread; done gets a message for the player. */
    public static void share(FightRecord f, String note, Consumer<String> done) { share(f, note, done, null); }

    /** withId: gets the shared replay's id instead of done, when it worked. */
    public static void share(FightRecord f, String note, Consumer<String> done, Consumer<String> withId) {
        if (f == null || !f.has3d()) { done.accept("That fight has no 3D replay to share."); return; }
        if (Hub.blockedOnline()) { done.accept("You're blocked from Overglow's online features."); return; }
        String fight = GSON.toJson(f);
        String arenaName = f.arena;
        String opp = f.opponent != null ? f.opponent : "";
        String result = f.resultText();
        Thread t = new Thread(() -> {
            try {
                String data = pack(fight, arenaName);
                JsonObject b = new JsonObject();
                b.addProperty("data", data);
                b.addProperty("opp", opp);
                b.addProperty("result", result);
                if (note != null) b.addProperty("note", note);
                Hub.call("/replay/share", null, b, r -> {
                    if (withId != null && Remote.str(r, "id") != null) { withId.accept(Remote.str(r, "id")); return; }
                    done.accept(r.has("error") ? "Couldn't share: " + r.get("error").getAsString()
                        : "Shared your fight against " + opp + " with the Overglow team.");
                });
            } catch (Throwable e) {
                net.minecraft.client.Minecraft.getInstance().execute(() -> done.accept("Couldn't share: " + Hub.msg(e)));
            }
        }, "Vantage share replay");
        t.setDaemon(true);
        t.start();
    }

    /** The fight and the blocks around it, zipped, as text. Not on the game thread. */
    private static String pack(String fight, String arenaName) throws Exception {
        JsonObject pack = new JsonObject();
        pack.add("fight", JsonParser.parseString(fight));
        if (arenaName != null) {
            Path p = Arena.dir().resolve(arenaName);
            if (Files.isRegularFile(p) && Files.size(p) < MAX) pack.addProperty("arena", Base64.getEncoder().encodeToString(Files.readAllBytes(p)));
        }
        String data = Base64.getEncoder().encodeToString(gzip(pack.toString()));
        if (data.length() > MAX) {
            pack.remove("arena"); // too big with the blocks: the fighters still replay, on flat ground
            data = Base64.getEncoder().encodeToString(gzip(pack.toString()));
        }
        if (data.length() > MAX) throw new IllegalStateException("this replay is too big to share");
        return data;
    }

    /** A fight to send on, without where in the world it was. Game thread; then done on the game thread too, or failed with why. */
    public static void packed(FightRecord f, Consumer<String> done, Consumer<String> failed) {
        JsonObject o = GSON.toJsonTree(f).getAsJsonObject();
        o.remove("dimension");
        o.addProperty("originX", f.originX - Math.floor(f.originX));   // where in the block, for the blocks around the fight
        o.addProperty("originY", f.originY - Math.floor(f.originY));
        o.addProperty("originZ", f.originZ - Math.floor(f.originZ));
        String arena = f.arena;
        Thread t = new Thread(() -> {
            try {
                String data = pack(o.toString(), arena);
                net.minecraft.client.Minecraft.getInstance().execute(() -> done.accept(data));
            } catch (Throwable e) {
                net.minecraft.client.Minecraft.getInstance().execute(() -> failed.accept(Hub.msg(e)));
            }
        }, "Vantage pack replay");
        t.setDaemon(true);
        t.start();
    }

    /** Staff: downloads a shared replay and opens it. done gets null when it opened, or what went wrong. */
    public static void open(String id, Consumer<String> done) {
        JsonObject a = new JsonObject();
        a.addProperty("id", id);
        Hub.staff("replay_get", a, r -> show(id, r, done));
    }

    /** The fight of the week: any player may open it. */
    public static void openFeatured(String item, Consumer<String> done) { Live.act("replay", Hub.args("id", item), r -> show(item, r, done)); }

    /** Opens a replay from an answer that has its "data". done gets null, or what went wrong. */
    public static void show(String id, JsonObject r, Consumer<String> done) {
        if (r.has("error")) { done.accept(r.get("error").getAsString()); return; }
        try {
            String json = gunzip(Base64.getDecoder().decode(r.get("data").getAsString()));
            JsonObject pack = JsonParser.parseString(json).getAsJsonObject();
            FightRecord f = GSON.fromJson(pack.get("fight"), FightRecord.class);
            f.arena = null;
            if (f.dimension == null) f.dimension = "";   // left out by packed()
            if (pack.has("arena")) {
                String name = "shared-" + id.replaceAll("[^A-Za-z0-9]", "") + ".arena";
                Files.createDirectories(Arena.dir());
                Files.write(Arena.dir().resolve(name), Base64.getDecoder().decode(pack.get("arena").getAsString()));
                f.arena = name;
            }
            if (!f.has3d()) { done.accept("That replay couldn't be read."); return; }
            done.accept(vantage.replay.Replay3D.open(f, vantage.compat.Mc.screen()));   // closing it goes back to where you were
        } catch (Throwable e) {
            done.accept("Couldn't open it: " + Hub.msg(e));
        }
    }

    private static byte[] gzip(String s) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(out)) { z.write(s.getBytes(StandardCharsets.UTF_8)); }
        return out.toByteArray();
    }

    private static String gunzip(byte[] b) throws Exception {
        try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(b))) {
            return new String(z.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
