package vantage.remote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The owner's new names stay when GitHub still hands out the file from before they were saved. */
class KeptWordsTest {
    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test void theReplacedFileIsNotBelievedForAWhile() {
        JsonObject a = json("{\"menu\":{\"text\":{\"CPS counter\":\"Clicks\"}}}"), b = json("{\"menu\":{\"text\":{\"CPS counter\":\"CPS\"}}}");
        assertFalse(Remote.Kept.outdated(a, 0));
        Remote.Kept.replace(a, b, 1000);
        assertTrue(Remote.Kept.outdated(json(a.toString()), 2000));
        assertFalse(Remote.Kept.outdated(b, 2000));
        assertFalse(Remote.Kept.outdated(json("{\"menu\":{}}"), 2000));   // someone else's change comes through
        Remote.Kept.replace(b, a, 3000);   // and back again
        assertFalse(Remote.Kept.outdated(a, 4000));
        assertTrue(Remote.Kept.outdated(b, 4000));
        assertFalse(Remote.Kept.outdated(b, 3000 + Remote.Kept.STALE_MS));
    }
}
