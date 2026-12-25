package vantage.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NewestReleaseTest {
    private static String newest(String json) {
        var o = Updater.newest((JsonArray) JsonParser.parseString(json));
        return o == null ? null : o.get("tag_name").getAsString();
    }

    @Test void testersGetTheHighestVersionWhateverTheOrder() {
        assertEquals("v1.3.15-beta.10", newest("[{'tag_name':'v1.3.14'},{'tag_name':'v1.3.15-beta.2','prerelease':true},{'tag_name':'v1.3.15-beta.10','prerelease':true}]"));
        assertEquals("v1.3.15", newest("[{'tag_name':'v1.3.15-beta.10','prerelease':true},{'tag_name':'v1.3.15'}]"), "the full release beats its betas");
    }

    @Test void draftsNeverCount() {
        assertEquals("v1.3.14", newest("[{'tag_name':'v1.3.15-beta.3','draft':true},{'tag_name':'v1.3.14','draft':false}]"));
        assertNull(newest("[]"));
    }
}
