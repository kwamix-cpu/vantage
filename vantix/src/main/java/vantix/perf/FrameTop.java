package vantix.perf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Options;
import vantix.Vantix;

/**
 * The frame rate limit goes up to 1490, for fast screens. The game's own file only allows 260, so more than that is kept in a file beside it,
 * and the game still opens without Vantix.
 */
public final class FrameTop {
    /** No limit. */
    public static final int NONE = 1500;
    /** What that was before. */
    private static final int GAME = 260;

    private FrameTop() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("fpslimit.txt"); }

    /** What goes into the game's own file. */
    public static int stored(int limit) { return Math.min(limit, GAME); }

    public static void save(Options options) {
        int limit = options.framerateLimit().get();
        try {
            Files.writeString(file(), limit >= NONE ? "unlimited\n" : limit + "\n");
        } catch (IOException e) {
            Vantix.LOG.warn("Couldn't save the frame rate limit", e);
        }
    }

    public static void load(Options options, boolean first) {
        int game = options.framerateLimit().get(), ours = read();
        // when the game's file says something else, it was changed without Vantix, so it counts
        if (ours > 0 && (first || stored(ours) == stored(game))) options.framerateLimit().set(ours);
        else if (game >= GAME) options.framerateLimit().set(NONE);
    }

    private static int read() {
        try {
            if (!Files.exists(file())) return 0;
            String text = Files.readString(file()).trim();
            return text.equals("unlimited") ? NONE : Math.clamp(Integer.parseInt(text), 10, NONE);
        } catch (IOException | NumberFormatException e) {
            Vantix.LOG.warn("Couldn't read the frame rate limit", e);
            return 0;
        }
    }
}
