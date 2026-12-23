package vantix.draw;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShaderStoreTest {
    @TempDir Path folder;

    private static ByteBuffer shader(int seed, int words) {
        ByteBuffer made = ByteBuffer.allocateDirect(words * 4).order(ByteOrder.nativeOrder());
        Random random = new Random(seed);
        while (made.hasRemaining()) made.putInt(random.nextInt());
        return made.flip().putInt(0, 0x07230203);
    }

    private static boolean has(ShaderStore store, int seed, int words) {
        ByteBuffer found = store.find(ShaderStore.name("a", seed));
        if (found == null) return false;
        assertEquals(shader(seed, words), found);
        MemoryUtil.memFree(found);
        return true;
    }

    @Test
    void keeps() {
        Path path = folder.resolve("a/b.bin");
        try (ShaderStore store = new ShaderStore(path)) {
            assertFalse(has(store, 1, 9));
            for (int i = 1; i < 40; i++) store.keep(ShaderStore.name("a", i), shader(i, 5 + i * 31));
            for (int i = 1; i < 40; i++) assertTrue(has(store, i, 5 + i * 31));
            // Someone else may read while this one writes, but not write.
            try (ShaderStore second = new ShaderStore(path)) {
                assertTrue(has(second, 7, 5 + 7 * 31));
                second.keep(ShaderStore.name("a", 99), shader(99, 9));
                assertFalse(has(second, 99, 9));
            }
        }
        try (ShaderStore store = new ShaderStore(path)) {
            for (int i = 1; i < 40; i++) assertTrue(has(store, i, 5 + i * 31));
        }
    }

    @Test
    void survivesDamage() throws Exception {
        Path path = folder.resolve("c.bin");
        try (ShaderStore store = new ShaderStore(path)) {
            for (int i = 1; i < 4; i++) store.keep(ShaderStore.name("a", i), shader(i, 50));
        }
        byte[] all = Files.readAllBytes(path);
        byte[] cut = Arrays.copyOf(all, all.length - 60);
        Files.write(path, cut);
        try (ShaderStore store = new ShaderStore(path)) {
            assertTrue(has(store, 2, 50));
            assertFalse(has(store, 3, 50));
            store.keep(ShaderStore.name("a", 3), shader(3, 50));
        }
        assertArrayEquals(all, Files.readAllBytes(path));
        all[8 + 40 + 100] ^= 1;
        Files.write(path, all);
        try (ShaderStore store = new ShaderStore(path)) {
            assertFalse(has(store, 1, 50));
            store.keep(ShaderStore.name("a", 1), shader(1, 50));
            assertTrue(has(store, 1, 50));
            assertTrue(has(store, 2, 50));
        }
        try (ShaderStore store = new ShaderStore(path)) {
            assertTrue(has(store, 1, 50));
        }
        Files.write(path, new byte[]{1, 2, 3});
        try (ShaderStore store = new ShaderStore(path)) {
            store.keep(ShaderStore.name("a", 1), shader(1, 50));
            assertTrue(has(store, 1, 50));
        }
    }

    @Test
    void partsStayApart() {
        assertNotEquals(ShaderStore.name("ab", "c"), ShaderStore.name("a", "bc"));
        assertEquals(ShaderStore.name("ab", 1), ShaderStore.name("ab", 1));
    }
}
