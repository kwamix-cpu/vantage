package vantix.draw;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.lwjgl.Version;
import org.lwjgl.system.MemoryUtil;
import vantix.Vantix;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * Shaders the game has translated for the graphics card before, kept in one file so the next start and the next reload
 * needn't translate them again. The file only ever grows at its end, and starts over once it's big: a game that stops
 * halfway through a write loses that one shader. A second game with the same folder reads it and leaves it as it is.
 */
public final class ShaderStore implements AutoCloseable {
    /** The first number of the file, changed when its form changes. */
    private static final long START = 0x56414e5453485231L;
    /** The first number of every translated shader. */
    private static final int SPIRV = 0x07230203;
    private static final long FULL = 96L << 20;
    /** A shader's name takes 32 bytes, then its size and its check sum. */
    private static final int HEAD = 40;

    private static @Nullable ShaderStore game;

    public static synchronized ShaderStore game() {
        if (game == null) {
            String version = FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("game");
            game = new ShaderStore(FabricLoader.getInstance().getGameDir().resolve("vantix").resolve("shaders-" + version + ".bin"));
        }
        return game;
    }

    /** All a translated shader depends on, as one short name. Each part's length counts too, so parts can't run together. */
    public static ByteBuffer name(Object... parts) {
        try {
            MessageDigest all = MessageDigest.getInstance("SHA-256");
            add(all, Version.getVersion());
            for (Object part : parts) add(all, String.valueOf(part));
            return ByteBuffer.wrap(all.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void add(MessageDigest all, String part) {
        byte[] bytes = part.getBytes(StandardCharsets.UTF_8);
        all.update(ByteBuffer.allocate(4).putInt(0, bytes.length));
        all.update(bytes);
    }

    private record Place(long at, int size, int sum) {}

    private final Map<ByteBuffer, Place> places = new HashMap<>();
    private @Nullable FileChannel file;
    private boolean writes;
    private long end;

    ShaderStore(Path path) {
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            file = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
            FileLock lock = null;
            try {
                lock = file.tryLock(Long.MAX_VALUE - 1, 1, false);
            } catch (IOException | java.nio.channels.OverlappingFileLockException e) {
                Vantix.LOG.debug("Another game writes {}", path);
            }
            writes = lock != null;
            list();
            if (writes && (end == 0 || end > FULL)) {
                places.clear();
                file.truncate(0);
                write(ByteBuffer.allocate(8).putLong(0, START), 0);
                end = 8;
            } else if (writes && file.size() > end) {
                file.truncate(end);
            }
        } catch (IOException | RuntimeException e) {
            Vantix.LOG.warn("Can't keep translated shaders in {}", path, e);
            close();
        }
    }

    /** Finds what the file holds, up to the first thing that isn't whole. */
    private void list() throws IOException {
        long size = file.size();
        ByteBuffer first = ByteBuffer.allocate(8);
        if (size < 8 || !read(first, 0) || first.getLong(0) != START) return;
        end = 8;
        while (end + HEAD <= size) {
            ByteBuffer head = ByteBuffer.allocate(HEAD);
            if (!read(head, end)) return;
            int length = head.getInt(32);
            if (length < 20 || (length & 3) != 0 || end + HEAD + length > size) return;
            byte[] name = new byte[32];
            head.get(0, name);
            places.put(ByteBuffer.wrap(name), new Place(end + HEAD, length, head.getInt(36)));
            end += HEAD + length;
        }
    }

    private boolean read(ByteBuffer to, long at) throws IOException {
        while (to.hasRemaining()) {
            int n = file.read(to, at + to.position());
            if (n < 0) return false;
        }
        to.flip();
        return true;
    }

    private void write(ByteBuffer from, long at) throws IOException {
        while (from.hasRemaining()) at += file.write(from, at);
    }

    private static int sum(ByteBuffer of) {
        CRC32 sum = new CRC32();
        sum.update(of.duplicate());
        return (int) sum.getValue();
    }

    /** The translated shader in memory that the caller has to free, or null when it isn't known. */
    public @Nullable ByteBuffer find(ByteBuffer name) {
        Place place;
        synchronized (this) {
            if (file == null || (place = places.get(name)) == null) return null;
        }
        ByteBuffer found = MemoryUtil.memAlloc(place.size);
        try {
            if (read(found, place.at) && sum(found) == place.sum && found.getInt(0) == SPIRV) return found;
        } catch (IOException e) {
            Vantix.LOG.debug("Can't read a translated shader", e);
        }
        MemoryUtil.memFree(found);
        synchronized (this) {
            places.remove(name);
        }
        return null;
    }

    public synchronized void keep(ByteBuffer name, ByteBuffer shader) {
        int size = shader.remaining();
        if (!writes || file == null || size < 20 || (size & 3) != 0 || places.containsKey(name)) return;
        try {
            Place place = new Place(end + HEAD, size, sum(shader));
            // The shader first: without its head it isn't there yet.
            write(shader.duplicate(), place.at);
            write(ByteBuffer.allocate(HEAD).put(0, name, 0, 32).putInt(32, size).putInt(36, place.sum), end);
            places.put(name, place);
            end = place.at + size;
        } catch (IOException e) {
            Vantix.LOG.warn("Can't keep translated shaders any longer", e);
            writes = false;
        }
    }

    @Override
    public synchronized void close() {
        try {
            if (file != null) file.close();
        } catch (IOException e) {
            Vantix.LOG.debug("Can't close the translated shaders", e);
        }
        file = null;
        places.clear();
    }
}
