package vantix.ctm;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.DyeColor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Connected glass, sandstone and bookshelves without a resource pack for it. The tiles are made from the textures in use:
 * where two blocks join, what's next to the edge goes on over it.
 */
final class OwnTiles {
    static final String NAMESPACE = "vantix";
    private static final String FOLDER = "joined/";
    /** The masks of a row's tiles: a start, a middle, an end, and one that's alone. */
    private static final int[] ROW = {16, 17, 1, 0};

    private OwnTiles() {}

    static void add(List<Rule> to, ResourceManager files) {
        List<String> glass = new ArrayList<>(List.of("glass", "tinted_glass"));
        for (DyeColor c : DyeColor.values()) glass.add(c.getSerializedName() + "_stained_glass");
        for (String s : glass) {
            rule(to, files, s, "", "ctm", s, 47, null, false);
            if (!s.equals("tinted_glass")) rule(to, files, s, "_pane", "ctm", s + "_pane", 47, "sides", false);
        }
        // only the game's own pictures: others can have anything at their edges
        for (String s : new String[]{"bookshelf", "cut_sandstone", "chiseled_sandstone", "cut_red_sandstone", "chiseled_red_sandstone"})
            rule(to, files, s, "", "horizontal", s, 4, "sides", true);
        for (String s : new String[]{"sandstone", "red_sandstone"}) rule(to, files, s, "", "top", null, 1, null, true);
    }

    private static void rule(List<Rule> to, ResourceManager files, String texture, String end, String method, String block, int tiles, String faces, boolean vanilla) {
        var file = files.getResource(file(texture));
        if (file.isEmpty() || vanilla && !file.get().sourcePackId().equals("vanilla") || !square(file.get())) return;
        Properties p = new Properties();
        p.setProperty("method", method);
        p.setProperty("matchTiles", texture);
        if (block != null) p.setProperty("matchBlocks", block);
        if (faces != null) p.setProperty("faces", faces);
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < tiles; i++) all.append(NAMESPACE + ':' + FOLDER).append(texture).append('/').append(i).append(' ');
        p.setProperty("tiles", all.toString());
        // after those of every pack
        p.setProperty("prioritize", "false");
        p.setProperty("weight", "-1000000");
        try {
            to.add(Rule.read(Identifier.fromNamespaceAndPath(NAMESPACE, FOLDER + texture + end + ".properties"), -1, p, files));
        } catch (Rule.Wrong e) {
            Rules.LOG.warn("{} can't be connected: {}", texture, e.getMessage());
        }
    }

    private static Identifier file(String texture) { return Identifier.withDefaultNamespace("textures/block/" + texture + ".png"); }

    /** Animated ones aren't. */
    private static boolean square(Resource file) {
        try (DataInputStream in = new DataInputStream(file.open())) {
            in.skipNBytes(16);
            int w = in.readInt();
            return w >= 16 && w == in.readInt();
        } catch (IOException e) {
            return false;
        }
    }

    /** Makes one of the tiles, or its glowing part when the texture has one. Null when there's none. */
    static Resource tile(ResourceManager files, Identifier id) {
        String path = id.getPath();
        int name = path.lastIndexOf('/') + 1, end = name;
        while (end < path.length() && Character.isDigit(path.charAt(end))) end++;
        String texture = path.substring(FOLDER.length(), name - 1);
        Resource from = files.getResource(file(texture + path.substring(end))).orElse(null);
        if (from == null || !square(from)) return null;
        int tile = Integer.parseInt(path, name, end, 10);
        return new Resource(from.source(), () -> new ByteArrayInputStream(draw(from, texture, tile)), from::metadata);
    }

    private static byte[] draw(Resource from, String texture, int tile) throws IOException {
        try (InputStream in = from.open(); NativeImage image = NativeImage.read(in)) {
            int size = image.getWidth();
            if (texture.endsWith("glass")) return joined(image, size, Joiner.mask(tile));
            if (!texture.equals("sandstone") && !texture.equals("red_sandstone")) return joined(image, size, ROW[tile]);
            // the ledge on top goes, for more of what's under it
            int[] out = new int[size * size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) out[y * size + x] = image.getPixel(x, y < size * 3 / 16 ? y + size * 7 / 16 : y);
            return png(out, size);
        }
    }

    private static byte[] joined(NativeImage image, int size, int mask) throws IOException {
        int edge = size / 16, last = size - 1 - edge;
        int[] out = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int sx = x < edge ? 0 : x > last ? 4 : -1, sy = y < edge ? 6 : y > last ? 2 : -1;
            boolean jx = sx >= 0 && (mask >> sx & 1) != 0, jy = sy >= 0 && (mask >> sy & 1) != 0;
            // the corner between them stays when there's no block on it
            if (jx && jy && (mask >> (sx == 0 ? sy == 2 ? 1 : 7 : sy == 2 ? 3 : 5) & 1) == 0) jx = jy = false;
            out[y * size + x] = image.getPixel(jx ? Math.clamp(x, edge, last) : x, jy ? Math.clamp(y, edge, last) : y);
        }
        return png(out, size);
    }

    private static byte[] png(int[] colors, int size) throws IOException {
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        Deflater quick = new Deflater(Deflater.BEST_SPEED);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(packed, quick))) {
            for (int y = 0; y < size; y++) {
                out.writeByte(0);
                for (int x = 0; x < size; x++) out.writeInt(Integer.rotateLeft(colors[y * size + x], 8));
            }
        } finally {
            quick.end();
        }
        ByteArrayOutputStream all = new ByteArrayOutputStream(), head = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(all), h = new DataOutputStream(head);
        out.writeLong(0x89504E470D0A1A0AL);
        h.writeInt(size);
        h.writeInt(size);
        h.write(new byte[]{8, 6, 0, 0, 0});
        part(out, "IHDR", head.toByteArray());
        part(out, "IDAT", packed.toByteArray());
        part(out, "IEND", new byte[0]);
        return all.toByteArray();
    }

    private static void part(DataOutputStream out, String name, byte[] in) throws IOException {
        byte[] n = name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        CRC32 sum = new CRC32();
        sum.update(n);
        sum.update(in);
        out.writeInt(in.length);
        out.write(n);
        out.write(in);
        out.writeInt((int) sum.getValue());
    }
}
