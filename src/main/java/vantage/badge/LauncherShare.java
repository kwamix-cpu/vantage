package vantage.badge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import vantage.Vantage;
import vantage.compat.Mc;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.data.Store;
import vantage.remote.Hub;
import vantage.remote.Live;
import vantage.replay.Replay3D;
import vantage.ui.TitleMenuScreen;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * What Vantage and Vantage Launcher tell each other, in config/vantage/launcher (2.0.3). Vantage keeps your capes and wings there with a
 * picture of each; the launcher leaves what you picked and the replay you want to see, and they're done the next time the game starts.
 * Nothing in there says who you are.
 */
public final class LauncherShare {
    private LauncherShare() {}

    /** Goes up when the same design is painted another way, so the kept pictures are made again. */
    private static final int PAINTED = 1;
    private static final int WAIT = 100, RETRY = 400;

    private static int seen = -1, wait = WAIT;
    private static String wornCape = "", wornWings = "";
    private static boolean seenAsPlayer;
    private static volatile boolean writing, missing;
    private static long watch;

    private static Path dir() { return Settings.dir().resolve("launcher"); }

    /** Does what the launcher asked for. Once, when the game starts and the settings are loaded. */
    public static void init() {
        try {
            Files.createDirectories(dir());   // the launcher shows its replay buttons once this is here
            JsonObject picks = taken(dir().resolve("picks.json"));
            if (picks != null && pick(picks)) Settings.save();
            JsonObject show = taken(dir().resolve("watch.json"));
            if (show != null) watch = Live.num(show, "fight");
        } catch (Exception e) {
            Vantage.LOG.debug("couldn't read what the launcher left", e);
        }
    }

    /** Puts on what was picked; an empty one takes it off. Whether anything was picked. */
    static boolean pick(JsonObject picks) {
        boolean any = false;
        for (String k : new String[]{"cape", "wings"}) {
            if (!(picks.get(k) instanceof com.google.gson.JsonPrimitive p) || !p.isString() || p.getAsString().length() > 64) continue;
            (k.equals("cape") ? Prefs.Community.CAPE : Prefs.Community.WINGS).set(p.getAsString());
            any = true;
        }
        return any;
    }

    /** A file the launcher left, which is gone afterwards so it's only done once. */
    static JsonObject taken(Path file) throws IOException {
        if (!Files.isRegularFile(file)) return null;
        String text = Files.size(file) > 65_536 ? "" : Files.readString(file);
        Files.delete(file);
        try {
            return JsonParser.parseString(text) instanceof JsonObject o ? o : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void tick(Minecraft mc) {
        if (watch != 0 && !Mc.loading() && (Mc.screen() instanceof TitleScreen || Mc.screen() instanceof TitleMenuScreen)) {
            long start = watch;
            watch = 0;
            for (FightRecord f : Store.fights()) if (f.start == start) {
                Replay3D.open(f, Mc.screen());   // from here the game first asks for a world to play it in
                break;
            }
        }
        if (--wait > 0 || writing || Live.revision() == 0) return;
        wait = WAIT;
        String cape = Prefs.Community.CAPE.get(), wings = Prefs.Community.WINGS.get();
        if (seen == Live.revision() && seenAsPlayer == Hub.asPlayer && cape.equals(wornCape) && wings.equals(wornWings) && !missing) return;
        seen = Live.revision();
        seenAsPlayer = Hub.asPlayer;
        wornCape = cape;
        wornWings = wings;
        List<JsonObject> capes = yours("capes"), pairs = yours("wings");
        Path to = dir();
        writing = true;
        Thread t = new Thread(() -> {
            try {
                missing = !write(to, capes, pairs, cape, wings);
                if (missing) wait = RETRY;
            } catch (Throwable e) {
                missing = false;   // not over and over
                Vantage.LOG.debug("couldn't keep the capes for the launcher", e);
            } finally {
                writing = false;
            }
        }, "Vantage launcher pictures");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** What you may wear, as in the locker. */
    private static List<JsonObject> yours(String list) {
        List<JsonObject> out = new ArrayList<>();
        for (JsonObject c : Live.all(list)) if (Live.bool(c, "own") && !(Hub.asPlayer && Live.bool(c, "hid"))) out.add(c);
        return out;
    }

    /** Keeps both lists with their pictures. False when a picture isn't here yet, so it's worth another try. Not on the game's thread. */
    static boolean write(Path dir, List<JsonObject> capes, List<JsonObject> wings, String cape, String wing) throws IOException {
        Files.createDirectories(dir);
        Set<String> used = new HashSet<>();
        JsonObject o = new JsonObject();
        o.addProperty("cape", cape);
        o.addProperty("wing", wing);
        int late = 0;
        for (boolean isCape : new boolean[]{true, false}) {
            List<JsonObject> from = isCape ? capes : wings;
            JsonArray rows = new JsonArray();
            for (int i = from.size() - 1; i >= 0; i--) {   // the server adds new ones at the end
                JsonObject c = from.get(i);
                String file = (isCape ? "cape-" : "wings-") + mark(c) + ".png";
                if (!Files.exists(dir.resolve(file))) {
                    BufferedImage img = isCape ? cape(c) : wings(c);
                    if (img == null) { late++; continue; }
                    Path tmp = dir.resolve(file + ".tmp");
                    ImageIO.write(img, "png", tmp.toFile());
                    Files.move(tmp, dir.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                }
                used.add(file);
                JsonObject row = new JsonObject();
                row.addProperty("id", Live.str(c, "id"));
                row.addProperty("name", Live.str(c, "name"));
                row.addProperty("picture", file);
                row.addProperty("at", i);
                rows.add(row);
            }
            o.add(isCape ? "capes" : "wings", rows);
        }
        Path tmp = dir.resolve("cosmetics.json.tmp");
        Files.writeString(tmp, o.toString());
        Files.move(tmp, dir.resolve("cosmetics.json"), StandardCopyOption.REPLACE_EXISTING);
        try (DirectoryStream<Path> all = Files.newDirectoryStream(dir, "*.png")) {
            for (Path p : all) {
                String n = p.getFileName().toString();
                if (n.matches("(cape|wings)-[0-9a-f]{16}\\.png") && !used.contains(n)) Files.deleteIfExists(p);
            }
        }
        return late == 0;
    }

    /** What a design looks like, in a few letters: its name and who has it don't change the picture. */
    static String mark(JsonObject c) {
        JsonObject look = c.deepCopy();
        for (String k : new String[]{"own", "hid", "name", "who", "maker", "from", "until"}) look.remove(k);
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest((PAINTED + look.toString()).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h, 0, 8);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BufferedImage cape(JsonObject c) {
        CapeArt.Look k = CapeArt.Look.of(c);
        return k.ready() ? image(64 * CapeArt.S, 32 * CapeArt.S, CapeArt.paint(k)) : null;
    }

    private static BufferedImage wings(JsonObject c) {
        Wings.Paint p = Wings.Design.of(c).paint();
        return p.own() == null || p.own().here() ? image(Wings.WIDE, Wings.HIGH, Wings.wing(p, 0, 1)) : null;
    }

    private static BufferedImage image(int w, int h, int[] px) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, w, h, px, 0, w);
        return img;
    }
}
