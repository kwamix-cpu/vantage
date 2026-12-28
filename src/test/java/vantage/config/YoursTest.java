package vantage.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** What a profile switch leaves alone. */
class YoursTest {
    @Test void whatIsAboutYouStays() {
        for (String id : new String[]{"updates.mode", "staff.token", "share.name", "community.cape", "app.openKeyMoved"}) assertTrue(Settings.yours(id), id);
        for (String id : new String[]{"hud.fps.enabled", "hud.fps.scale", "theme.accent"}) assertFalse(Settings.yours(id), id);
    }
}
