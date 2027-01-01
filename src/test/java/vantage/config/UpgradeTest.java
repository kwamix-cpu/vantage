package vantage.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Settings from before 1.3.14-beta.11, whose elements were merged, keep what the player saw. */
class UpgradeTest {
    private static JsonObject run(String json) { return Upgrade.run(JsonParser.parseString(json).getAsJsonObject()); }

    @Test void theReachShowsWithTheHitForEveryone() { assertFalse(run("{'hud.hit.real':false}").has("hud.hit.real")); }

    @Test void aimAngleAloneTakesItsPlaceAndLook() {
        JsonObject j = run("{'hud.aimangle.enabled':true,'hud.aimangle.x':40,'hud.aimangle.top':false,'hud.pitch.enabled':false,'hud.pitch.scale':150,'hud.pitch.y':99}");
        assertTrue(j.get("hud.pitch.enabled").getAsBoolean());
        assertEquals("Their hitbox", j.get("hud.pitch.show").getAsString());
        assertEquals("Left", j.get("hud.pitch.anchor").getAsString());
        assertEquals(40, j.get("hud.pitch.x").getAsInt());
        assertEquals(70, j.get("hud.pitch.y").getAsInt());
        assertFalse(j.has("hud.pitch.scale"));
        assertFalse(j.get("hud.aimangle.top").getAsBoolean());
        assertFalse(j.has("hud.aimangle.enabled"));
    }

    @Test void bothAimElementsBecomeOneWhereThePitchWas() {
        JsonObject j = run("{'hud.aimangle.enabled':true,'hud.pitch.enabled':true,'hud.pitch.y':30}");
        assertEquals("Both", j.get("hud.pitch.show").getAsString());
        assertEquals(30, j.get("hud.pitch.y").getAsInt());
    }

    @Test void aimAngleOffChangesNothing() {
        JsonObject j = run("{'hud.aimangle.enabled':false,'hud.pitch.enabled':true}");
        assertFalse(j.has("hud.pitch.show"));
        assertTrue(j.get("hud.pitch.enabled").getAsBoolean());
    }

    @Test void reachAloneBecomesThePanel() {
        JsonObject j = run("{'hud.reach.enabled':true,'hud.reach.hide':0,'hud.reach.decimals':1,'hud.reach.colourBy':true,'hud.hit.enabled':false,'hud.hit.which':'Only 3-blocks'}");
        assertTrue(j.get("hud.hit.enabled").getAsBoolean());
        assertEquals("Panel", j.get("hud.hit.style").getAsString());
        assertTrue(j.get("hud.hit.stay").getAsBoolean());
        assertFalse(j.get("hud.hit.tier").getAsBoolean());
        assertEquals(1, j.get("hud.hit.decimals").getAsInt());
        assertEquals("How far it was", j.get("hud.hit.colour").getAsString());
        assertEquals("Every hit", j.get("hud.hit.which").getAsString());
        assertEquals("Top left", j.get("hud.hit.anchor").getAsString());
        assertFalse(j.has("hud.reach.decimals"));
    }

    @Test void reachBesideTheIndicatorOnlyAddsWhatItMissed() {
        // the indicator is on unless it was turned off, and shared settings leave out what's at its default
        JsonObject j = run("{'hud.reach.enabled':true,'hud.reach.average':true,'hud.hit.tierColours':false}");
        assertFalse(j.has("hud.hit.style"));
        assertTrue(j.get("hud.hit.average").getAsBoolean());
        assertEquals("Highlight colour", j.get("hud.hit.colour").getAsString());
    }

    @Test void smoothMenuLettersFromBeta9AreForgotten() {
        assertFalse(run("{'app.menuFont':'Smooth'}").has("app.menuFont"));
        assertEquals("Smooth", Prefs.Appearance.MENU_FONT.text());   // the default since 2.0.0
    }

    @Test void hudLettersStartAsMinecraftsUnlessAnotherFontWasPicked() {
        assertEquals("Minecraft", Prefs.Appearance.HUD_FONT.text());
        JsonObject old = run("{'app.hudFont':'Smooth'}");
        assertFalse(old.has("app.hudFont") || old.has("app.hudLetters"));
        assertEquals("Inter", run("{'app.hudFont':'Inter'}").get("app.hudLetters").getAsString());
        assertEquals("Smooth", run("{'app.hudLetters':'Smooth'}").get("app.hudLetters").getAsString());   // picked since
    }

    @Test void normalAndHeavyBlurGetWeakerOnce() {
        JsonObject j = run("{'extra.blurType':'OV1','extra.blurStrength':75,'extra.blurTrail':50,'extra.blurWay':'Every way'}");
        assertEquals(45, j.get("extra.blurStrength").getAsInt());
        assertFalse(j.has("extra.blurTrail") || j.has("extra.blurWay"));
        assertEquals(50, run("{'extra.blurType':'OV1','extra.blurStrength':50}").get("extra.blurStrength").getAsInt());
        assertEquals(50, run("{'extra.blurType':'OV2','extra.blurStrength':50,'extra.blurTrail':50}").get("extra.blurStrength").getAsInt());
    }

    @Test void everyoneGetsTheSmoothBlurOnce() {
        JsonObject j = run("{'extra.blur':true,'extra.blurKind':'Camera','extra.blurStrength':40}");
        assertTrue(j.get("extra.blur").getAsBoolean());
        assertFalse(j.has("extra.blurKind") || j.has("extra.blurStrength"));
        assertEquals(70, run("{'extra.blurType':'OV4','extra.blurStrength':70}").get("extra.blurStrength").getAsInt());
        assertEquals("OV4", run("{'extra.blurType':'Echo'}").get("extra.blurType").getAsString());
    }

    @Test void shakeSwitchesBecomeStrengths() {
        JsonObject j = run("{'extra.noWorldBob':true,'extra.noHandBob':false}");
        assertEquals(0, j.get("extra.shakeWorldBob").getAsInt());
        assertFalse(j.has("extra.shakeHandBob"));
        assertFalse(j.has("extra.noWorldBob"));
    }

    @Test void tintLooksTheSameAndHitboxesKeepToPlayers() {
        JsonObject j = run("{'tweaks.tintOpacity':20,'tweaks.hitboxPlayers':true,'hud.watermark.enabled':true}");
        assertEquals("#CCFF0000", j.get("tweaks.tintColor").getAsString());
        assertFalse(j.get("tweaks.hitboxOnMobs").getAsBoolean());
        assertFalse(j.has("hud.watermark.enabled"));
    }

    @Test void runsOnce() {
        JsonObject j = run("{'hud.aimangle.enabled':true,'hud.reach.enabled':true,'extra.noSway':true,'tweaks.tintOpacity':70}");
        j.addProperty("hud.pitch.enabled", false);
        j.addProperty("extra.shakeSway", 50);
        String before = j.toString();
        assertEquals(before, Upgrade.run(j).toString());
    }

    @Test void pickedBracketsGoAroundTheWholeText() {
        JsonObject j = run("{'hud.server.brackets':'( value )','hud.speed.brackets':'None','hud.sprint.brackets':false}");
        assertEquals("( text )", j.get("hud.server.wrap").getAsString());
        assertFalse(j.has("hud.speed.wrap"));
        assertFalse(j.has("hud.sprint.wrap"));
        assertFalse(j.has("hud.sprint.brackets"));
    }

    @Test void textMovesToTheMiddleUnlessItWasOnTheRight() {
        JsonObject j = run("{'hud.server.align':'Left','hud.speed.align':'Right'}");
        assertFalse(j.has("hud.server.place"));
        assertEquals("Right", j.get("hud.speed.place").getAsString());
        assertFalse(j.has("hud.speed.align"));
    }

    @Test void coloredBarsAreGone() {
        assertEquals("{\"hud.fps.border\":true}", run("{'hud.fps.accentBar':true,'hud.hit.bar':true,'hud.hit.barSide':'Top','hud.coach.bar':true,'hud.fps.border':true}").toString());
    }

    @Test void noBracketsBecomesTheSwitch() {
        JsonObject j = run("{'hud.cps.wrap':'None','hud.fps.wrap':'( text )','hud.cps.wrapForPanel':true,'hud.speed.fit':true}");
        assertEquals("{\"hud.fps.wrap\":\"( text )\"}", j.toString());
    }

    @Test void paddingBecomesWidthAndHeight() {
        assertEquals("{\"hud.fps.bgWidth\":8,\"hud.fps.bgHeight\":8}", run("{'hud.fps.padding':4,'hud.cps.padding':0}").toString());
        assertEquals("{\"hud.armor.look\":\"Hotbar slots\"}", run("{'hud.armor.style':'Hotbar slots','hud.armor.percent':true}").toString());
        assertEquals("{}", run("{'hud.armor.style':'Only items'}").toString());
    }

    @Test void labelWordsTurnedSmallByMistakeStartOver() {
        JsonObject j = run("{'hud.fps.word':'fps','hud.cps.word':'Clicks','hud.combo.word':'Combo','hud.ping.word':'ping','hud.ping.labelText':'MS'}");
        assertFalse(j.has("hud.fps.word"));
        assertFalse(j.has("hud.fps.labelText"));
        assertEquals("Clicks", j.get("hud.cps.labelText").getAsString());
        assertFalse(j.has("hud.combo.labelText"));
        assertEquals("MS", j.get("hud.ping.labelText").getAsString());
        // picked after the fix, small stays small
        assertEquals("fps", run("{'hud.fps.labelText':'fps'}").get("hud.fps.labelText").getAsString());
    }

    @Test void everyChoiceComesBackAsItWasSaved() {
        ChoiceOption o = new ChoiceOption("test.word", "", "", 0, "FPS", "fps", "Frames");
        for (int i = 0; i < o.names.length; i++) {
            o.set(i);
            var saved = o.toJson();
            o.set((i + 1) % o.names.length);
            o.fromJson(saved);
            assertEquals(i, o.i());
        }
        o.fromJson(new com.google.gson.JsonPrimitive("FRAMES"));
        assertEquals(2, o.i());
    }

    @Test void theCornerSliderBecomesAChoice() {
        JsonObject j = run("{'hud.fps.corners':0,'hud.cps.corners':-1,'hud.ping.corners':9}");
        assertEquals("Square", j.get("hud.fps.corner").getAsString());
        assertFalse(j.has("hud.cps.corner"));
        assertEquals("Rounded", j.get("hud.ping.corner").getAsString());
        assertEquals(9, j.get("hud.ping.cornerSize").getAsInt());
        assertFalse(j.has("hud.ping.corners"));
        assertEquals(j, run(j.toString()));
    }
}
