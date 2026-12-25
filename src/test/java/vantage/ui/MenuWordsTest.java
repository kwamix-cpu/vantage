package vantage.ui;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuWordsTest {
    @Test void layingOutInTheMiddleOfAFrameKeepsTheNewWords() {
        MenuEdits.useLive(JsonParser.parseString("{\"text\":{\"CPS counter\":\"CPS\"}}"));
        try {
            assertEquals("CPS counter", MenuEdits.t("CPS counter"));   // not the menu
            assertEquals("CPS", MenuEdits.word("CPS counter"));
            MenuEdits.scope(true);
            MenuEdits.scope(true);
            MenuEdits.scope(false);
            assertEquals("CPS", MenuEdits.t("CPS counter"));
            MenuEdits.scope(false);
            assertEquals("CPS counter", MenuEdits.t("CPS counter"));
        } finally {
            MenuEdits.useLive(null);
        }
    }
}
