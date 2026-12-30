package vantage.config;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
import vantage.crosshair.Crosshair;
import vantage.tweaks.NameTagStyle;
import vantage.ui.Theme;

import static org.junit.jupiter.api.Assertions.*;

/** Every colour has an opacity (2.0.2-beta.5). */
class ColorOpacityTest {
    private static int made;

    private static ColorOption make(int def, boolean accent) { return new ColorOption("test.opacity" + made++, "", "", def, accent); }

    private static ColorOption read(ColorOption o, String json) { o.fromJson(new JsonPrimitive(json)); return o; }

    @Test void aColourPickedBeforeStaysSolid() {
        ColorOption o = read(make(0xFFFFFFFF, false), "#12ABCD");
        assertEquals(0xFF12ABCD, o.argb());
        assertEquals(100, o.opacity());
        assertEquals("#12ABCD", o.toJson().getAsString());
    }

    @Test void everyOpacityIsStillThereAfterSaving() {
        for (int def : new int[]{0xFF000000, ColorOption.ACCENT}) for (int p = 0; p <= 100; p++) {
            ColorOption o = make(def, true);
            o.opacity(p);
            assertEquals(p, o.opacity());
            ColorOption back = read(make(0xFFFFFFFF, true), o.toJson().getAsString());
            assertEquals(o.get(), back.get(), "at " + p + "%");
            assertEquals(def == ColorOption.ACCENT, back.isAccent());
        }
    }

    @Test void anotherColourKeepsTheOpacity() {
        ColorOption o = make(0xFFFFFFFF, true);
        o.opacity(50);
        o.pick(0xFFEF4444);
        assertEquals(0x80EF4444, o.argb());
        o.pick(ColorOption.ACCENT);
        assertTrue(o.isAccent());
        assertEquals(50, o.opacity());
        assertEquals(0x80, o.argb() >>> 24);
    }

    @Test void aSettingThatOnlyStartsWithTheAccentHasOpacityToo() {
        ColorOption o = make(ColorOption.ACCENT, false);
        o.opacity(30);
        assertTrue(o.isAccent());
        assertEquals(30, o.opacity());
    }

    @Test void aDefaultIsStillTheDefaultAfterARestart() {
        for (int def : new int[]{0x7FFFFFFF, 0x080C12, 0xFF000000}) {
            ColorOption o = make(def, false);
            assertTrue(read(o, o.toJson().getAsString()).isDefault(), Integer.toHexString(def));
        }
        // versions before saved the see-through white over an item as a solid one
        assertFalse(Upgrade.run(JsonParser.parseString("{'extra.cooldownColor':'#FFFFFF'}").getAsJsonObject()).has("extra.cooldownColor"));
        ColorOption solid = make(0x7FFFFFFF, false);
        solid.opacity(100);
        assertNotEquals("#FFFFFF", solid.toJson().getAsString());
        assertEquals(0xFFFFFFFF, read(solid, solid.toJson().getAsString()).argb());
    }

    @Test void staffCanTypeAnOpacity() {
        ColorOption o = make(0xFFFFFFFF, true);
        assertTrue(o.takes("#8012ABCD") && o.takes("accent 50%"));
        assertFalse(o.takes("accent 500%") || o.takes("#8012ABC") || make(0xFFFFFFFF, false).takes("accent 50%"));
    }

    @Test void itMultipliesWithTheOpacitySlidersThatWereThere() {
        try {
            Prefs.Crosshair.OPACITY.set(50);
            Prefs.Crosshair.OUTLINE_OPACITY.set(100);
            Prefs.Crosshair.OUTLINE_COLOR.opacity(50);
            assertEquals(0x40FF0000, Crosshair.withOpacity(0x80FF0000));
            assertEquals(0x80FF0000, Crosshair.withOpacity(0xFFFF0000));
            assertEquals(0x40000000, Crosshair.outlineArgb());
            Prefs.Tweaks.TAG_BG_OPACITY.set(100);
            Prefs.Tweaks.TAG_BG_COLOR.opacity(50);
            assertEquals(0x80000000, NameTagStyle.background(1));
        } finally {
            Settings.resetAll("crosshair.");
            Settings.resetAll("tweaks.");
        }
    }

    @Test void coloursKeepTheirOpacityWhenMixedAndFaded() {
        assertEquals(0x30123456, Theme.tint(0xFF123456, 0x30));
        assertEquals(0x18123456, Theme.tint(0x80123456, 0x30));
        assertEquals(0x30123456, Theme.tint(0x123456, 0x30));   // a plain colour without one counts as solid
        assertEquals(0x80, Theme.shade(0x80123456, 0xFFFFFFFF, 0.4f) >>> 24);
        assertEquals(Theme.mix(0xFF123456, 0xFFFFFFFF, 0.4f), Theme.shade(0xFF123456, 0xFFFFFFFF, 0.4f));
    }

    /** 2.0.2-beta.8: the menu stayed red with its colour at 0% and with Menu opacity at 20%. */
    @Test void theMenusColourFadesWithItsOwnOpacity() {
        assertEquals(0xF2FF0000, Theme.menuFill(0xFFFF0000, 0.95f));   // the look you start with
        int none = Theme.menuFill(0x01FF0000, 0.95f);
        assertTrue((none >> 16 & 255) < 0x20, Integer.toHexString(none));   // no red left
        assertTrue(none >>> 24 > 0x40 && none >>> 24 < 0x80, Integer.toHexString(none));   // but a shade, so text can be read
    }

    @Test void everyStepOfMenuOpacityShows() {
        int last = 0;
        for (int p = 20; p <= 95; p += 5) {
            int a = Theme.menuFill(0xFFFF0000, p / 100f) >>> 24;
            assertTrue(a > last, p + "%");
            last = a;
        }
        assertTrue(Theme.menuFill(0xFFFF0000, 0.2f) >>> 24 < 0x90);
    }
}
