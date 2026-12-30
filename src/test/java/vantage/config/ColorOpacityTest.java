package vantage.config;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;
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

    private static com.google.gson.JsonObject old(String json) { return Upgrade.run(JsonParser.parseString(json).getAsJsonObject()); }

    /** 2.0.2-beta.9: one opacity for a colour, its own. */
    @Test void theSlidersGoIntoTheColours() {
        var j = old("""
                {"app.menuOpacity":20,"app.glass":"#80FF0000","hud.fps.opacity":40,"hud.cps.opacity":50,"hud.cps.bgColor":"#123456","hud.keys.fill":45,
                "crosshair.opacity":50,"crosshair.color":"#12ABCD","crosshair.outlineOpacity":100,"tweaks.tagBgOpacity":0,"tweaks.tagBgColor":"accent",
                "extra.vignetteStrength":100,"tweaks.tintStrength":60,"tweaks.tintCrit":"#80123456"}""");
        assertEquals("#1AFF0000", j.get("app.glass").getAsString());
        assertEquals("#66080C12", j.get("hud.fps.bgColor").getAsString());
        assertEquals("#80123456", j.get("hud.cps.bgColor").getAsString().replace("#7F", "#80"));
        assertEquals("accent 50%", j.get("hud.keys.color").getAsString());
        assertEquals("12ABCD", j.get("crosshair.color").getAsString().substring(3));
        assertEquals(127.5, Integer.parseInt(j.get("crosshair.color").getAsString().substring(1, 3), 16), 1);
        assertEquals(127.5, Integer.parseInt(j.get("crosshair.outlineColor").getAsString().substring(1, 3), 16), 1);
        assertTrue(j.has("crosshair.critColor") && j.has("tweaks.tintOther"));
        assertEquals("accent 0%", j.get("tweaks.tagBgColor").getAsString());
        assertEquals("#FF000000", j.get("extra.vignetteColor").getAsString());
        assertEquals("#99FF0000", j.get("tweaks.tintColor").getAsString());
        assertEquals("#4D123456", j.get("tweaks.tintCrit").getAsString());
        for (String gone : new String[]{"app.menuOpacity", "hud.fps.opacity", "hud.keys.fill", "crosshair.opacity", "crosshair.outlineOpacity", "tweaks.tagBgOpacity",
                "extra.vignetteStrength", "tweaks.tintStrength"}) assertFalse(j.has(gone), gone);
        assertEquals(j, old(j.toString()));   // only once
    }

    @Test void whatNobodyChangedIsStillTheDefault() {
        var j = old("""
                {"app.menuOpacity":95,"app.glass":"#0E1724","crosshair.opacity":100,"crosshair.color":"#FFFFFF","crosshair.outlineOpacity":70,"crosshair.outlineColor":"#000000",
                "tweaks.tagBgOpacity":25,"tweaks.tagBgColor":"#000000","extra.vignetteStrength":50,"extra.vignetteColor":"#000000",
                "tweaks.tintStrength":30,"tweaks.tintColor":"#FF0000","tweaks.tintCrit":"#FFD43B","tweaks.tintArrow":"#4DABF7","tweaks.tintBlast":"#B794F6","tweaks.tintOther":"#FF922B"}""");
        for (Option<?> o : new Option<?>[]{Prefs.Appearance.GLASS, Prefs.Crosshair.DEFAULT_COLOR, Prefs.Crosshair.OUTLINE_COLOR, Prefs.Tweaks.TAG_BG_COLOR, Extras.Overlays.VIGNETTE_COLOR,
                Prefs.Tweaks.TINT_COLOR, Prefs.Tweaks.TINT_CRIT, Prefs.Tweaks.TINT_ARROW, Prefs.Tweaks.TINT_BLAST, Prefs.Tweaks.TINT_OTHER})
            assertEquals(o.defaultJson(), j.get(o.id), o.id);
    }

    /** Settings that only hold what's changed: a colour without its slider had the slider's usual opacity. */
    @Test void aColourOnItsOwnTakesTheUsualOpacity() {
        assertEquals("#CC123456", old("{'hud.fps.bgColor':'#123456'}").get("hud.fps.bgColor").getAsString());
        assertEquals("#FF123456", old("{'hud.fps.bgColor':'#FF123456'}").get("hud.fps.bgColor").getAsString());
    }

    @Test void nametagsWithoutABox() {
        try {
            assertEquals(0x40000000, NameTagStyle.background(1));
            Prefs.Tweaks.TAG_BG_COLOR.opacity(0);
            assertEquals(0, NameTagStyle.background(1));
        } finally {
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
            int a = Theme.menuFill(Theme.alpha(0xFF0000, Math.round(p * 2.55f)), 0.95f) >>> 24;
            assertTrue(a > last, p + "%");
            last = a;
        }
        assertTrue(Theme.menuFill(0x33FF0000, 0.95f) >>> 24 < 0x90);
    }
}
