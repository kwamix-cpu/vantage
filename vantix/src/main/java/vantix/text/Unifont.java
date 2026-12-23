package vantix.text;

import net.minecraft.client.gui.font.providers.UnihexProvider;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The big font with every language's letters, read again only when its file is another one than at the last loading of packs. */
public final class Unifont {
    private static final int KEEP = 4;
    private static final Map<Key, UnihexProvider> READ = new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, UnihexProvider> e) { return size() > KEEP; }
    };

    private Unifont() {}

    /** What the letters depend on: the file, and the widths a pack gives for some of them. */
    public record Key(String file, List<?> widths) {}

    public static Key key(byte[] file, List<?> widths) {
        try {
            return new Key(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file)), widths);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static synchronized UnihexProvider get(Key k) { return READ.get(k); }

    public static synchronized void put(Key k, UnihexProvider p) { READ.put(k, p); }
}
