package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.remote.Updater;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Pictures the owner put in the Vantage repo (nowhere else), for the news and server pages. Game thread, except the download. */
public final class Pictures {
    private Pictures() {}

    public record Pic(Identifier id, int w, int h) {}

    private static final Map<String, Pic> LOADED = new HashMap<>();
    private static final java.util.Set<String> ASKED = new java.util.HashSet<>();
    private static HttpClient http;

    /** The picture, or null while it loads or when there is none. */
    public static Pic get(String path) {
        if (path == null || !path.matches("(?i)[\\w./-]{1,116}\\.png") || path.contains("..")) return null;
        Pic p = LOADED.get(path);
        if (p != null || !ASKED.add(path)) return p;
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        URI at = URI.create("https://raw.githubusercontent.com/" + Updater.REPO + "/main/" + path.replaceFirst("^/+", ""));
        http.sendAsync(HttpRequest.newBuilder(at).timeout(Duration.ofSeconds(20)).header("User-Agent", "Vantage").build(), HttpResponse.BodyHandlers.ofByteArray())
                .thenAccept(r -> {
                    try {
                        if (r.statusCode() != 200 || r.body().length > 4_000_000) return;
                        try (var in = javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(r.body()))) {
                            var readers = javax.imageio.ImageIO.getImageReadersByFormatName("png");
                            if (!readers.hasNext()) return;
                            var reader = readers.next();
                            reader.setInput(in, true, true);
                            int w = reader.getWidth(0), h = reader.getHeight(0);   // looked at before the pixels are read
                            if (w < 1 || h < 1 || w > 2048 || h > 2048) return;
                            int[] px = reader.read(0).getRGB(0, 0, w, h, null, 0, w);
                            reader.dispose();
                            Minecraft.getInstance().execute(() -> {
                                LOADED.put(path, new Pic(Gfx.texture("pic_" + Integer.toHexString(path.hashCode()), w, h, px), w, h));
                                if (vantage.compat.Mc.screen() instanceof MenuScreen ms) ms.requestRebuild();
                            });
                        }
                    } catch (Throwable t) {
                        Vantage.LOG.debug("couldn't read picture {}", path, t);
                    }
                }).exceptionally(t -> { Vantage.LOG.debug("couldn't load picture {}", path, t); return null; });
        return null;
    }
}
