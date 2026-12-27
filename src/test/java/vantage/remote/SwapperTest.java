package vantage.remote;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class SwapperTest {
    @TempDir Path dir;

    private Path jar(String name, String id, String version) throws Exception {
        Path p = dir.resolve(name);
        Files.createDirectories(p.getParent());
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(p))) {
            z.putNextEntry(new ZipEntry("fabric.mod.json"));
            z.write(("{\"schemaVersion\": 1, \"id\": \"" + id + "\", \"version\": \"" + version + "\", \"depends\": {\"x\": \"1\"}}").getBytes());
        }
        return p;
    }

    private List<String> mods() throws Exception {
        try (var s = Files.list(dir.resolve("mods"))) { return s.map(p -> p.getFileName().toString()).sorted().toList(); }
    }

    private void run(Path jar, Path download, Path... old) throws Exception {
        List<String> args = new java.util.ArrayList<>(List.of(String.valueOf(Long.MAX_VALUE), jar.toString(), download == null ? "-" : download.toString()));
        for (Path p : old) args.add(p.toString());
        Swapper.main(args.toArray(new String[0]));
    }

    @Test void theSameFileIsUpdatedEveryTime() throws Exception {
        Path mine = jar("mods/vantage-1.3.15+26.2.jar", "vantage", "1.3.15+26.2");
        run(mine, jar("update/a.jar", "vantage", "1.3.16+26.2"));
        run(mine, jar("update/a.jar", "vantage", "1.3.17+26.2"));
        assertEquals(List.of("vantage-1.3.15+26.2.jar"), mods());
        assertEquals("1.3.17+26.2", Swapper.version(mine));
        assertFalse(Files.exists(dir.resolve("update/a.jar")));
    }

    @Test void turnedOffCopiesAreFoundAndRemovedWhenNamed() throws Exception {
        Path mine = jar("mods/vantage-26.2.jar", "vantage", "1.3.17+26.2");
        Path off = jar("mods/vantage-1.3.16+26.2.jar.disabled", "vantage", "1.3.16+26.2");
        jar("mods/vantage-1.3.16+26.3.jar.disabled", "vantage", "1.3.16+26.3");
        jar("mods/other.jar.disabled", "other", "1.0+26.2");
        assertEquals(List.of(off), Swapper.others(mine, true));
        assertEquals(List.of(), Swapper.others(mine, false));
        run(mine, null, off);
        assertEquals(List.of("other.jar.disabled", "vantage-1.3.16+26.3.jar.disabled", "vantage-26.2.jar"), mods());
    }

    @Test void onlyOldVantageJarsForThisMinecraftAreCleanedUp() throws Exception {
        Path mine = jar("mods/vantage-26.2.jar", "vantage", "1.3.17+26.2");
        jar("mods/vantage-1.3.14+26.2.jar", "vantage", "1.3.14+26.2");
        jar("mods/Vantage (1).jar", "vantage", "1.3.15-beta.6+26.2");
        jar("mods/vantage-1.3.14+26.3.jar", "vantage", "1.3.14+26.3");
        jar("mods/vantage-addon.jar", "vantage-addon", "1.0+26.2");
        Files.writeString(dir.resolve("mods/broken.jar"), "not a jar");
        run(mine, null);
        assertEquals(List.of("broken.jar", "vantage-1.3.14+26.3.jar", "vantage-26.2.jar", "vantage-addon.jar"), mods());
    }

    @Test void noDownloadLeavesTheOldJar() throws Exception {
        Path old = jar("mods/vantage-26.2.jar", "vantage", "1.3.17+26.2");
        assertFalse(Swapper.swap(old, dir.resolve("gone.jar"), 1));
        assertEquals("1.3.17+26.2", Swapper.version(old));
    }
}
