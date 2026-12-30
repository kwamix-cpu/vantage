package vantage.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.config.Settings;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Your skin files, and putting one on your Minecraft account so everyone sees it (2.0.1). */
public final class Skins {
    private Skins() {}

    /** The players that come with the game. */
    private static final String[] GAME = {"Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri"};
    private static final List<String> GAME_SLIM = List.of("Alex", "Efe", "Makena", "Noor");
    private static final URI PROFILE = URI.create("https://api.minecraftservices.com/minecraft/profile/skins");
    /** Minecraft takes about 20 a minute, so there's a short wait between two. */
    private static final long WAIT = 15_000;

    /** One skin you can pick. file: yours, or null for one of the game's. */
    public record Skin(String id, String name, boolean slim, Path file) {}

    private static List<Skin> list;

    private static Path dir() { return Settings.dir().resolve("skins"); }

    /** Yours first (the newest at the front), then the game's. */
    public static List<Skin> all() {
        if (list != null) return list;
        List<Skin> out = new ArrayList<>();
        JsonObject notes = notes();
        if (Files.isDirectory(dir())) try (var files = Files.list(dir())) {
            for (Path p : files.filter(p -> p.getFileName().toString().endsWith(".png")).sorted(java.util.Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed()).toList()) {
                String f = p.getFileName().toString();
                JsonObject n = notes.get(f) instanceof JsonObject o ? o : new JsonObject();
                out.add(new Skin(f, n.has("name") ? n.get("name").getAsString() : f.substring(0, f.length() - 4), n.has("slim") && n.get("slim").getAsBoolean(), p));
            }
        } catch (Exception e) {
            Vantage.LOG.warn("Couldn't list your skins", e);
        }
        for (String n : GAME) out.add(new Skin("game:" + n.toLowerCase(java.util.Locale.ROOT), n, GAME_SLIM.contains(n), null));
        return list = List.copyOf(out);
    }

    private static JsonObject notes() {
        try {
            return JsonParser.parseString(Files.readString(dir().resolve("skins.json"))).getAsJsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    private static void note(String file, Skin s) {
        JsonObject all = notes();
        if (s == null) all.remove(file);
        else {
            JsonObject o = new JsonObject();
            o.addProperty("name", s.name);
            o.addProperty("slim", s.slim);
            all.add(file, o);
        }
        try {
            Files.writeString(dir().resolve("skins.json"), all.toString());
        } catch (Exception e) {
            Vantage.LOG.warn("Couldn't save your skins' names", e);
        }
        list = null;
    }

    // ------------------------------------------------------------------ files

    /** Takes a skin file into your list. What's wrong with it, or null when it's in: then {@link #trying} is it. Render thread. */
    public static String add(Path from) {
        try {
            if (Files.size(from) > 1_000_000) return "That isn't a skin: skins are small pictures of 64 by 64.";
            BufferedImage img = ImageIO.read(from.toFile());
            if (img == null) return "That file isn't a picture. Skins are PNG files.";
            if (img.getWidth() != 64 || img.getHeight() != 64 && img.getHeight() != 32) return "That picture is " + img.getWidth() + " by " + img.getHeight() + ". A skin is 64 by 64.";
            BufferedImage full = whole(img);
            String name = from.getFileName().toString().replaceFirst("\\.[A-Za-z]+$", "").replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
            if (name.isEmpty()) name = "My skin";
            if (name.length() > 24) name = name.substring(0, 24).trim();
            String file = UUID.randomUUID().toString().substring(0, 8) + ".png";
            Files.createDirectories(dir());
            ImageIO.write(full, "png", dir().resolve(file).toFile());
            note(file, new Skin(file, name, slim(full), null));
            pick(file);
            return null;
        } catch (Exception e) {
            Vantage.LOG.warn("Couldn't add a skin", e);
            return "That file couldn't be opened.";
        }
    }

    /** Slim arms leave the last column of the arm's picture empty. */
    static boolean slim(BufferedImage img) {
        for (int y = 20; y < 32; y++) if (img.getRGB(54, y) >>> 24 != 0) return false;
        return true;
    }

    /** An old 64 x 32 skin with its left arm and leg filled in from the right ones, turned round as the game does. */
    static BufferedImage whole(BufferedImage in) {
        BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < 64; x++) out.setRGB(x, y, in.getRGB(x, y));
        if (in.getHeight() == 64) return out;
        for (int[] limb : new int[][]{{0, 16, 16, 48}, {40, 16, 32, 48}}) {   // leg, arm: from, to
            int fx = limb[0], fy = limb[1], tx = limb[2], ty = limb[3];
            flip(out, fx + 4, fy, tx + 4, ty, 4);
            flip(out, fx + 8, fy, tx + 8, ty, 4);
            flip(out, fx, fy + 4, tx + 8, ty + 4, 12);
            flip(out, fx + 4, fy + 4, tx + 4, ty + 4, 12);
            flip(out, fx + 8, fy + 4, tx, ty + 4, 12);
            flip(out, fx + 12, fy + 4, tx + 12, ty + 4, 12);
        }
        return out;
    }

    private static void flip(BufferedImage img, int fx, int fy, int tx, int ty, int h) {
        for (int y = 0; y < h; y++) for (int x = 0; x < 4; x++) img.setRGB(tx + 3 - x, ty + y, img.getRGB(fx + x, fy + y));
    }

    /** Takes one of your skins out of the list. */
    public static void remove(Skin s) {
        if (s.file == null) return;
        try {
            Files.deleteIfExists(s.file);
        } catch (Exception e) {
            Vantage.LOG.warn("Couldn't delete a skin", e);
        }
        note(s.id, null);
        if (s.id.equals(trying)) pick(null);
    }

    // ------------------------------------------------------------------ trying one on

    private static String trying;
    private static boolean arms;

    /** The skin being tried on, or null for the one you wear. */
    public static Skin trying() {
        if (trying != null) for (Skin s : all()) if (s.id.equals(trying)) return s;
        return null;
    }

    public static void pick(String id) {
        trying = id;
        Skin s = trying();
        if (s != null) arms = s.slim;
        said = "";
    }

    /** Whether the one being tried on has slim arms. */
    public static boolean slimArms() { return trying() == null ? You.skin().model() == PlayerModelType.SLIM : arms; }

    public static void slimArms(boolean slim) {
        Skin s = trying();
        if (s == null) return;
        arms = slim;
        if (s.file != null && s.slim != slim) note(s.id, new Skin(s.id, s.name, slim, null));
    }

    private static final Map<String, Identifier> PICTURES = new HashMap<>();

    /** How it looks on a player. Render thread. */
    public static PlayerSkin look(Skin s, boolean slim) {
        Identifier tex;
        if (s.file == null) tex = game(s, slim);
        else {
            tex = PICTURES.get(s.id);
            if (tex == null) {
                int[] px;
                try {
                    px = ImageIO.read(s.file.toFile()).getRGB(0, 0, 64, 64, null, 0, 64);
                } catch (Exception e) {
                    px = new int[64 * 64];
                }
                PICTURES.put(s.id, tex = Gfx.texture("skin_" + s.id.replace(".png", ""), 64, 64, px));
            }
        }
        return new PlayerSkin(new ClientAsset.ResourceTexture(tex, tex), null, null, slim ? PlayerModelType.SLIM : PlayerModelType.WIDE, true);
    }

    private static Identifier game(Skin s, boolean slim) { return Identifier.withDefaultNamespace("textures/entity/player/" + (slim ? "slim/" : "wide/") + s.id.substring(5) + ".png"); }

    /** What the player beside the list wears: the skin being tried on, or yours. */
    public static PlayerSkin shown() {
        Skin s = trying();
        return s == null ? You.skin() : look(s, arms);
    }

    // ------------------------------------------------------------------ putting it on your account

    private static volatile boolean busy;
    private static volatile String said = "";
    private static volatile boolean bad;
    private static long nextAt;

    public static boolean busy() { return busy; }

    /** What happened with the last one, or "". */
    public static String said() { return said; }

    public static boolean failed() { return bad; }

    /** Accounts that aren't signed in to Minecraft have no skin to change. */
    public static boolean signedIn() {
        var u = Minecraft.getInstance().getUser();
        return u.getProfileId().version() == 4 && u.getAccessToken() != null && u.getAccessToken().length() > 30;
    }

    /** Seconds until the next change can go, or 0. */
    public static int wait0() { return (int) Math.max(0, (nextAt - System.currentTimeMillis() + 999) / 1000); }

    public static void apply() {
        Skin s = trying();
        if (s == null || busy || wait0() > 0 || !signedIn()) return;
        boolean slim = arms;
        byte[] png;
        try (InputStream in = s.file != null ? Files.newInputStream(s.file) : Minecraft.getInstance().getResourceManager().open(game(s, slim))) {
            png = in.readAllBytes();
        } catch (Exception e) {
            said = "That skin's file couldn't be read.";
            bad = true;
            return;
        }
        PlayerSkin look = look(s, slim);
        busy = true;
        said = "";
        nextAt = System.currentTimeMillis() + WAIT;
        String token = Minecraft.getInstance().getUser().getAccessToken();
        CompletableFuture.supplyAsync(() -> send(PROFILE, token, slim, png)).thenAccept(wrong -> Minecraft.getInstance().execute(() -> {
            busy = false;
            bad = wrong != null;
            said = wrong != null ? wrong : "Done. This is your Minecraft skin now. Players around you see it once you join again.";
            if (wrong == null) You.changed(look);
        }));
    }

    /** Sends it to Minecraft. What went wrong, or null. */
    static String send(URI to, String token, boolean slim, byte[] png) {
        String edge = "----Overglow" + UUID.randomUUID().toString().replace("-", "");
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()) {
            var r = http.send(HttpRequest.newBuilder(to).timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + edge).POST(HttpRequest.BodyPublishers.ofByteArray(form(edge, slim, png))).build(), HttpResponse.BodyHandlers.discarding());
            return switch (r.statusCode()) {
                case 200, 204 -> null;
                case 401, 403 -> "Minecraft says you're not signed in any more. Restart the game from your launcher and try again.";
                case 429 -> "That's too many skin changes for now. Wait a minute and try again.";
                case 400 -> "Minecraft didn't take this picture. Try another skin file.";
                default -> "Minecraft's skin service has a problem now (" + r.statusCode() + "). Try again later.";
            };
        } catch (Exception e) {
            return "Minecraft's skin service can't be reached. Check your internet and try again.";
        }
    }

    static byte[] form(String edge, boolean slim, byte[] png) {
        var out = new ByteArrayOutputStream();
        out.writeBytes(("--" + edge + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic") + "\r\n--" + edge
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.writeBytes(png);
        out.writeBytes(("\r\n--" + edge + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }
}
