package vantage.badge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The folder Vantage Launcher reads: what's kept in it and what's taken out of it. */
class LauncherShareTest {
    @TempDir Path dir;

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    private static JsonObject cape(String id, String a) { return json("{\"id\":\"" + id + "\",\"name\":\"Cape " + id + "\",\"a\":\"" + a + "\",\"b\":\"#C0D0E0\",\"own\":true}"); }

    @Test void newestFirstWithAPictureEach() throws Exception {
        assertTrue(LauncherShare.write(dir, List.of(cape("old", "#102030"), cape("new", "#FF0000")), List.of(json("{\"id\":\"w\",\"name\":\"Sky\",\"w\":{\"hue\":40}}")), "new", ""));
        JsonObject o = json(Files.readString(dir.resolve("cosmetics.json")));
        assertEquals("new", o.get("cape").getAsString());
        assertEquals("", o.get("wing").getAsString());
        JsonObject first = o.getAsJsonArray("capes").get(0).getAsJsonObject(), second = o.getAsJsonArray("capes").get(1).getAsJsonObject();
        assertEquals("new", first.get("id").getAsString());
        assertTrue(first.get("at").getAsLong() > second.get("at").getAsLong());
        var c = ImageIO.read(dir.resolve(first.get("picture").getAsString()).toFile());
        assertEquals(2 * c.getHeight(), c.getWidth());
        var w = ImageIO.read(dir.resolve(o.getAsJsonArray("wings").get(0).getAsJsonObject().get("picture").getAsString()).toFile());
        assertEquals(Wings.WIDE, w.getWidth());
        assertEquals(Wings.HIGH, w.getHeight());
    }

    @Test void picturesOfWhatIsGoneAreRemovedAndOtherFilesStay() throws Exception {
        LauncherShare.write(dir, List.of(cape("a", "#102030"), cape("b", "#FF0000")), List.of(), "", "");
        Files.writeString(dir.resolve("mine.png"), "x");
        LauncherShare.write(dir, List.of(cape("a", "#102030")), List.of(), "", "");
        try (var all = Files.list(dir)) { assertEquals(3, all.count()); }   // one cape, the list and the other file
    }

    @Test void onlyTheLookChangesAPicture() {
        JsonObject a = cape("a", "#102030"), b = a.deepCopy();
        b.addProperty("name", "Renamed");
        b.addProperty("own", false);
        assertEquals(LauncherShare.mark(a), LauncherShare.mark(b));
        assertNotEquals(LauncherShare.mark(a), LauncherShare.mark(cape("a", "#102031")));
    }

    @Test void aFileFromTheLauncherIsReadOnce() throws Exception {
        Path f = dir.resolve("watch.json");
        Files.writeString(f, "{\"fight\":123}");
        assertEquals(123, LauncherShare.taken(f).get("fight").getAsLong());
        assertNull(LauncherShare.taken(f));
        Files.writeString(f, "not json {");
        assertNull(LauncherShare.taken(f));
        assertFalse(Files.exists(f));
    }

    @Test void picksPutOnAndTakeOff() {
        var cape = vantage.config.Prefs.Community.CAPE;
        var wings = vantage.config.Prefs.Community.WINGS;
        wings.set("w1");
        assertTrue(LauncherShare.pick(json("{\"cape\":\"c1\"}")));
        assertEquals("c1", cape.get());
        assertEquals("w1", wings.get());
        assertTrue(LauncherShare.pick(json("{\"wings\":\"\"}")));
        assertEquals("", wings.get());
        assertFalse(LauncherShare.pick(json("{\"cape\":5}")));
        cape.set("");
    }
}
