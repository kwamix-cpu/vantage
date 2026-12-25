package vantage.remote;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/**
 * Puts a downloaded update in the place of the Vantage jar after Minecraft has closed, and removes older Vantage jars
 * left beside it. Started by {@link Updater} as its own small Java process (from a copy of the jar, so the jar it
 * replaces isn't in use), because Windows won't let a running game's mod jar be deleted. Plain Java only: no Minecraft
 * or Fabric classes are on its classpath.
 *
 * <p>Args: game pid, old jar, downloaded jar ("-" to only clean up), new jar's path in the mods folder.
 */
public final class Swapper {
    private Swapper() {}

    private static final int TRIES = 60;

    public static void main(String[] args) throws Exception {
        if (args.length != 4) return;
        long pid = Long.parseLong(args[0]);
        // wait for the game to close (up to two minutes), then a moment for Windows to let go of the files
        ProcessHandle.of(pid).ifPresent(h -> {
            try {
                h.onExit().get(120, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
        });
        Thread.sleep(1500);
        Path old = Path.of(args[1]), target = Path.of(args[3]);
        if (!args[2].equals("-") && !swap(old, Path.of(args[2]), target, TRIES)) return;
        for (Path p : others(target)) System.out.println((delete(p, 10) ? "removed " : "couldn't remove ") + p);
    }

    /** The update in place of the old jar. False (and the old version stays) when the old jar can't be replaced. */
    static boolean swap(Path old, Path download, Path target, int tries) throws Exception {
        if (!Files.isRegularFile(download)) return false;
        Path part = target.resolveSibling(target.getFileName() + ".part"); // Fabric only loads .jar files
        Files.copy(download, part, StandardCopyOption.REPLACE_EXISTING);
        for (int i = 0; i < tries; i++) {
            try {
                // under another name the old jar has to go first, so there are never two
                if (!target.equals(old)) Files.deleteIfExists(old);
                Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(download);
                System.out.println("installed " + target);
                return true;
            } catch (Exception e) {
                Thread.sleep(1000);
            }
        }
        if (Files.exists(old)) Files.deleteIfExists(part); // keep the old version; Vantage tries again next time
        System.out.println("couldn't replace " + old + ", update left for next time");
        return false;
    }

    private static boolean delete(Path p, int tries) throws InterruptedException {
        for (int i = 0; i < tries; i++) {
            try {
                Files.deleteIfExists(p);
                return true;
            } catch (Exception e) {
                Thread.sleep(1000);
            }
        }
        return false;
    }

    /** Other Vantage jars for the same Minecraft version in the folder of this one. Ones for another version stay. */
    static List<Path> others(Path keep) {
        List<Path> out = new ArrayList<>();
        String mine = version(keep);
        int plus = mine == null ? -1 : mine.indexOf('+');
        if (plus < 0) return out;
        try (var files = Files.list(keep.toAbsolutePath().getParent())) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar") || !Files.isRegularFile(p) || Files.isSameFile(p, keep)) continue;
                String v = version(p);
                if (v != null && v.endsWith(mine.substring(plus))) out.add(p);
            }
        } catch (Exception e) {
            System.out.println("couldn't look for old Vantage jars: " + e);
        }
        return out;
    }

    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]*)\""), VERSION = Pattern.compile("\"version\"\\s*:\\s*\"([^\"]*)\"");

    /** The version of a Vantage jar, or null for any other file. The first id in fabric.mod.json is the mod's own. */
    static String version(Path jar) {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var e = z.getEntry("fabric.mod.json");
            if (e == null) return null;
            String json;
            try (InputStream in = z.getInputStream(e)) {
                json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            Matcher id = ID.matcher(json), v = VERSION.matcher(json);
            return id.find() && id.group(1).equals("vantage") && v.find() ? v.group(1) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
