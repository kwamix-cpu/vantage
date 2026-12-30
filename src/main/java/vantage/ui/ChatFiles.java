package vantage.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.config.Option;
import vantage.config.Profiles;
import vantage.config.Settings;
import vantage.data.FightRecord;
import vantage.remote.Chats;
import vantage.remote.Hub;
import vantage.tweaks.Screenshots;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** What can go along with a chat message (2.0.1): pictures, a HUD profile, your crosshair, a replay, where you are. */
final class ChatFiles {
    private ChatFiles() {}

    /** Longest side of a picture that's sent, and its size in bytes: small enough for the server's free storage, big enough to read a sign on. */
    private static final int SIDE = 960, BYTES = 205_000, KEPT = 24;

    // ------------------------------------------------------------------ pictures you get

    static final class Pic {
        Identifier id;
        int w, h;
        byte[] jpeg;
        /** Why it can't be shown, or null. */
        String error;
        private boolean asked;
    }

    private static final Map<String, Pic> PICS = new LinkedHashMap<>(32, 0.75f, true);
    private static int loading, made;

    /** The picture of this message, loading it when it isn't there yet. */
    static Pic pic(Chats.Line l) {
        Pic p = PICS.computeIfAbsent(vantage.remote.Live.str(l.d(), "f"), k -> new Pic());
        if (p.asked || loading >= 2) return p;
        p.asked = true;
        loading++;
        Chats.fetch(l, data -> load(p, data, () -> { loading--; tidy(p); }), e -> { loading--; p.error = "This picture is gone"; });
        return p;
    }

    /** Unpacks a picture into p; done runs when that ended, also when it can't be shown. */
    static void load(Pic p, String data, Runnable done) {
        work(() -> {
            byte[] jpeg = Base64.getDecoder().decode(data);
            BufferedImage img = read(jpeg);
            double k = Math.min(1, 1920.0 / Math.max(img.getWidth(), img.getHeight()));
            int w = Math.max(8, (int) (img.getWidth() * k) / 8 * 8), h = Math.max(8, (int) (img.getHeight() * k) / 8 * 8);
            var sizes = Gfx.sizes(w, h, scaled(img, w, h).getRGB(0, 0, w, h, null, 0, w));
            Minecraft.getInstance().execute(() -> {
                p.id = Gfx.smooth("chat_pic_" + made++, sizes);
                p.w = w;
                p.h = h;
                p.jpeg = jpeg;
                done.run();
            });
        }, e -> { p.error = "This picture can't be shown"; done.run(); });
    }

    /** Only the newest ones stay on the graphics card. */
    private static void tidy(Pic now) {
        var it = PICS.values().iterator();
        while (PICS.size() > KEPT && it.hasNext()) {
            Pic old = it.next();
            if (old == now || old.id == null) continue;
            Gfx.release(old.id);
            it.remove();
        }
    }

    /** Looks at the size first, so a small file can't unpack into a giant picture. */
    static BufferedImage read(byte[] file) throws Exception {
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IllegalArgumentException("that isn't a picture");
            var r = readers.next();
            try {
                r.setInput(in, true, true);
                if ((long) r.getWidth(0) * r.getHeight(0) > 40_000_000L) throw new IllegalArgumentException("that picture is too big");
                return r.read(0);
            } finally {
                r.dispose();
            }
        }
    }

    /** Smaller by halves first, so nothing flickers away between the dots that are kept. */
    static BufferedImage scaled(BufferedImage img, int w, int h) {
        while (img.getWidth() >= 2 * w && img.getHeight() >= 2 * h) img = draw(img, Math.max(w, img.getWidth() / 2), Math.max(h, img.getHeight() / 2));
        return img.getWidth() == w && img.getHeight() == h && img.getType() == BufferedImage.TYPE_INT_RGB ? img : draw(img, w, h);
    }

    private static BufferedImage draw(BufferedImage img, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** A JPEG that fits what may be sent, with a new size: {jpeg, w, h}. */
    static Object[] shrink(BufferedImage img) throws Exception {
        int side = SIDE;
        while (true) {
            double k = Math.min(1, side / (double) Math.max(img.getWidth(), img.getHeight()));
            int w = Math.max(1, (int) Math.round(img.getWidth() * k)), h = Math.max(1, (int) Math.round(img.getHeight() * k));
            BufferedImage small = scaled(img, w, h);
            for (float q = 0.85f; q > 0.45f; q -= 0.1f) {
                byte[] b = jpeg(small, q);
                if (b.length <= BYTES) return new Object[]{b, w, h};
            }
            side = side * 3 / 4;
        }
    }

    private static byte[] jpeg(BufferedImage img, float quality) throws Exception {
        var w = ImageIO.getImageWritersByFormatName("jpeg").next();
        var out = new ByteArrayOutputStream();
        try (var o = ImageIO.createImageOutputStream(out)) {
            w.setOutput(o);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            w.write(null, new IIOImage(img, null, null), p);
        } finally {
            w.dispose();
        }
        return out.toByteArray();
    }

    /** Into the screenshots folder. Gives words for the person. */
    static String save(Pic p) {
        String name = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss").format(java.time.LocalDateTime.now()) + "_chat.jpg";
        try {
            Files.createDirectories(Screenshots.folder());
            Files.write(Screenshots.folder().resolve(name), p.jpeg);
            return "Saved in your screenshots.";
        } catch (Exception e) {
            return "Couldn't save it: " + Hub.msg(e);
        }
    }

    // ------------------------------------------------------------------ what you send

    /** Reads, shrinks and hands over a picture as the server wants it. ready and failed on the game thread. */
    static void picture(Path from, Consumer<JsonObject> ready, Consumer<String> failed) {
        work(() -> {
            if (Files.size(from) > 40_000_000) throw new IllegalArgumentException("that file is too big");
            Object[] s = shrink(read(Files.readAllBytes(from)));
            JsonObject o = Hub.args("kind", "pic", "data", Base64.getEncoder().encodeToString((byte[]) s[0]), "w", (Integer) s[1], "h", (Integer) s[2]);
            Minecraft.getInstance().execute(() -> ready.accept(o));
        }, e -> failed.accept("Couldn't send that picture: " + Hub.msg(e) + "."));
    }

    private interface Job { void run() throws Exception; }

    private static void work(Job job, Consumer<Throwable> failed) {
        Thread t = new Thread(() -> {
            try {
                job.run();
            } catch (Throwable e) {
                Vantage.LOG.debug("a chat file didn't work", e);
                Minecraft.getInstance().execute(() -> failed.accept(e));
            }
        }, "Vantage chat file");
        t.setDaemon(true);
        t.start();
    }

    /** The profile you're using, as it's shared: what you changed, without anything you typed. */
    static JsonObject hud() {
        JsonObject set = Profiles.toShare(Profiles.active());
        if (set == null) return null;
        int mods = 0;
        for (var m : vantage.hud.Hud.MODULES) if (m.enabled.own()) mods++;
        return Hub.args("kind", "hud", "data", pack(set.toString()), "name", Profiles.active(), "mods", mods);
    }

    /** Adds a profile someone sent; gives words for the person. */
    static String addHud(String name, String data) {
        try {
            String n = Profiles.add(name, JsonParser.parseString(unpack(data, 2_000_000)).getAsJsonObject());
            return n == null ? "Couldn't save that profile." : "Added as " + n + ". Pick it in Profiles.";
        } catch (Exception e) {
            return "That profile can't be read.";
        }
    }

    /** The settings of your crosshair as one word. */
    static String crosshair() {
        JsonObject o = new JsonObject();
        for (Option<?> x : Settings.all()) if (x.id.startsWith("crosshair.") && !x.isDefault()) o.add(x.id, x.toJson());
        return pack(o.toString());
    }

    /** Puts on a crosshair someone sent and gives back yours, or null when it can't be read. */
    static String useCrosshair(String code) {
        try {
            JsonObject o = JsonParser.parseString(unpack(code, 100_000)).getAsJsonObject();
            String mine = crosshair();
            for (Option<?> x : Settings.all()) {
                if (!x.id.startsWith("crosshair.")) continue;
                x.reset();
                JsonElement v = o.get(x.id);
                if (v != null && v.isJsonPrimitive()) try { x.fromJson(v); } catch (RuntimeException e) { x.reset(); }
            }
            Settings.markDirty();
            Settings.save();
            return mine;
        } catch (Exception e) {
            return null;
        }
    }

    static String pack(String s) {
        try {
            var out = new ByteArrayOutputStream();
            try (var z = new DeflaterOutputStream(out)) { z.write(s.getBytes(StandardCharsets.UTF_8)); }
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String unpack(String s, int most) throws java.io.IOException {
        try (var z = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(s)))) {
            byte[] b = z.readNBytes(most + 1);
            if (b.length > most) throw new java.io.IOException("too big");
            return new String(b, StandardCharsets.UTF_8);
        }
    }

    static void replay(FightRecord f, Consumer<JsonObject> ready, Consumer<String> failed) {
        vantage.remote.SharedReplays.packed(f, data -> ready.accept(Hub.args("kind", "replay", "data", data, "name", f.opponent, "res", f.resultText())), e -> failed.accept("Couldn't send it: " + e + "."));
    }

    /** Where you stand, or null outside a world. */
    static JsonObject where() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        var at = mc.player.blockPosition();
        var sd = mc.getCurrentServer();
        return Hub.args("k", "where", "srv", sd == null || sd.isLan() || sd.isRealm() ? "" : sd.ip, "dim", Mc.dimension(mc.level), "x", at.getX(), "y", at.getY(), "z", at.getZ());
    }
}
