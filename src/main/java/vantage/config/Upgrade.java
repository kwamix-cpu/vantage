package vantage.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Settings saved by an older Vantage, brought over to this one before they're read: a settings file, a profile, a backup
 * or pasted settings. Each step looks for a setting that no longer exists and takes it out, so it runs once.
 */
public final class Upgrade {
    private Upgrade() {}

    /** Every HUD element's shared settings. */
    private static final String[] SHARED = {"enabled", "scale", "anchor", "x", "y", "background", "opacity", "shadow", "color", "labelColor", "bgColor",
            "border", "borderColor", "accentBar", "hideF3", "hideChat", "hideScreens", "corners", "padding", "chroma", "chromaSpeed", "inFights",
            "hideTab", "hideThird", "hideSolo"};

    public static JsonObject run(JsonObject j) {
        aim(j);
        hit(j);
        shake(j);
        watermark(j);
        looks(j);
        brackets(j);
        place(j);
        bars(j);
        boxes(j);
        words(j);
        rooms(j);
        letters(j);
        hudLetters(j);
        synced(j);
        corners(j);
        blur(j);
        cooldown(j);
        opacities(j);
        return j;
    }

    /** 1.3.14-beta.11: Aim angle became the "their hitbox" part of the Aim HUD. */
    private static void aim(JsonObject j) {
        if (!j.has("hud.aimangle.enabled")) return;
        if (on(j, "hud.aimangle.enabled", false)) {
            if (on(j, "hud.pitch.enabled", false)) {
                j.addProperty("hud.pitch.show", "Both");
            } else {
                move(j, "hud.aimangle.", "hud.pitch.", "Left", 6, 70);
                j.addProperty("hud.pitch.show", "Their hitbox");
            }
        }
        drop(j, "hud.aimangle.", SHARED);
    }

    /** 1.3.14-beta.11: Reach display became the panel style of the Hit indicator. */
    private static void hit(JsonObject j) {
        if (j.has("hud.hit.tierColours")) {
            if (!on(j, "hud.hit.tierColours", true)) j.addProperty("hud.hit.colour", "Highlight colour");
            j.remove("hud.hit.tierColours");
        }
        if (!j.has("hud.reach.enabled")) return;
        if (on(j, "hud.reach.enabled", false)) {
            if (on(j, "hud.hit.enabled", true)) {
                // both were on: the indicator already shows the reach, so it only takes over what it didn't have
                j.addProperty("hud.hit.reach", true);
                if (on(j, "hud.reach.average", false)) j.addProperty("hud.hit.average", true);
            } else {
                move(j, "hud.reach.", "hud.hit.", "Top left", 6, 120);
                j.addProperty("hud.hit.style", "Panel");
                j.addProperty("hud.hit.reach", true);
                j.addProperty("hud.hit.tier", false);
                j.addProperty("hud.hit.which", "Every hit");
                int hide = number(j, "hud.reach.hide", 3);
                if (hide == 0) j.addProperty("hud.hit.stay", true);
                else j.addProperty("hud.hit.duration", hide * 1000);
                j.addProperty("hud.hit.decimals", number(j, "hud.reach.decimals", 2));
                j.addProperty("hud.hit.blocks", on(j, "hud.reach.suffix", true));
                j.addProperty("hud.hit.label", on(j, "hud.reach.label", true));
                j.addProperty("hud.hit.average", on(j, "hud.reach.average", false));
                j.addProperty("hud.hit.colour", on(j, "hud.reach.colourBy", false) ? "How far it was" : "Highlight colour");
                j.addProperty("hud.hit.far", number(j, "hud.reach.far", 28));
                j.addProperty("hud.hit.close", number(j, "hud.reach.close", 20));
            }
        }
        drop(j, "hud.reach.", SHARED);
        drop(j, "hud.reach.", "hide", "decimals", "suffix", "label", "average", "colourBy", "far", "close");
    }

    /** 1.3.14-beta.11: the View shake switches became strengths, on the Old Animations page. */
    private static void shake(JsonObject j) {
        String[][] ids = {{"extra.noWorldBob", "extra.shakeWorldBob"}, {"extra.noHandBob", "extra.shakeHandBob"},
                {"extra.noWorldHurt", "extra.shakeWorldHurt"}, {"extra.noHandHurt", "extra.shakeHandHurt"}, {"extra.noSway", "extra.shakeSway"}};
        for (String[] id : ids) {
            if (on(j, id[0], false)) j.addProperty(id[1], 0);
            j.remove(id[0]);
        }
    }

    /** 1.3.14-beta.11: the tint's strength counted backwards (100% was no flash), and hitboxes got a switch for each kind. */
    private static void looks(JsonObject j) {
        if (j.has("tweaks.tintOpacity")) {
            j.addProperty("tweaks.tintStrength", 100 - number(j, "tweaks.tintOpacity", 70));
            j.remove("tweaks.tintOpacity");
        }
        if (on(j, "tweaks.hitboxPlayers", false)) {
            for (String kind : new String[]{"Mobs", "Crystals", "Thrown", "Other"}) j.addProperty("tweaks.hitboxOn" + kind, false);
        }
        j.remove("tweaks.hitboxPlayers");
    }

    /** 1.3.14-beta.22: brackets go around the whole text, on every text element. Whoever had picked a kind keeps it. */
    private static void brackets(JsonObject j) {
        for (String id : new String[]{"sprint", "speed", "clock", "day", "memory", "server", "playtime"}) {
            JsonElement old = j.remove("hud." + id + ".brackets");
            if (old == null || !old.isJsonPrimitive() || j.has("hud." + id + ".wrap")) continue;
            String kind = old.getAsString();
            if (kind.contains("value")) j.addProperty("hud." + id + ".wrap", kind.replace("value", "text"));
        }
    }

    /** 1.3.14-beta.23: text sits in the middle of its box. It used to start at the left; whoever had picked the right keeps it. */
    private static void place(JsonObject j) {
        for (String id : new String[]{"speed", "clock", "day", "memory", "server", "playtime"}) {
            JsonElement old = j.remove("hud." + id + ".align");
            if (old != null && old.isJsonPrimitive() && old.getAsString().equals("Right") && !j.has("hud." + id + ".place")) j.addProperty("hud." + id + ".place", "Right");
        }
    }

    /** 1.3.14-beta.24: no element has a coloured bar on its edge any more. */
    private static void bars(JsonObject j) {
        for (String id : new java.util.ArrayList<>(j.keySet())) if (id.startsWith("hud.") && id.endsWith(".accentBar")) j.remove(id);
        drop(j, "hud.hit.", "bar", "barSide");
        drop(j, "hud.coach.", "bar");
    }

    /** 1.3.14-beta.25: brackets are for when there's no background, with their own switch, and every box can fit its text. */
    private static void boxes(JsonObject j) {
        for (String id : new java.util.ArrayList<>(j.keySet())) {
            if (!id.startsWith("hud.")) continue;
            if (id.endsWith(".padding")) {
                int pad = number(j, id, 0) * 2;
                String el = id.substring(0, id.length() - "padding".length());
                j.remove(id);
                if (pad == 0) continue;
                if (!j.has(el + "bgWidth")) j.addProperty(el + "bgWidth", pad);
                if (!j.has(el + "bgHeight")) j.addProperty(el + "bgHeight", pad);
            } else if (id.endsWith(".wrapForPanel")) j.remove(id);
            else if (id.endsWith(".wrap") && j.get(id).toString().equals("\"None\"")) j.remove(id);
        }
        for (String id : new String[]{"speed", "clock", "day", "memory", "server", "playtime"}) j.remove("hud." + id + ".fit");
        // Armour status starts in its Clean style: the number of uses, left of each piece. Whoever had the slots keeps them
        JsonElement style = j.remove("hud.armor.style");
        if (style != null && style.toString().equals("\"Hotbar slots\"") && !j.has("hud.armor.look")) j.add("hud.armor.look", style);
        drop(j, "hud.armor.", "percent", "side");
    }

    /**
     * 1.3.14-beta.27: "FPS" used to come back as "fps" on every start, so a saved small one says nothing about what was picked.
     * Those start at the default again; every other word is kept.
     */
    private static void words(JsonObject j) {
        for (String[] w : new String[][]{{"fps", "fps"}, {"cps", "cps"}, {"ping", "ping"}, {"combo", "Combo"}}) {
            String el = "hud." + w[0] + ".";
            JsonElement old = j.remove(el + "word");
            if (old == null || !old.isJsonPrimitive() || old.getAsString().equals(w[1]) || j.has(el + "labelText")) continue;
            j.add(el + "labelText", old);
        }
    }

    /** 1.3.14-beta.29: every box keeps the same room for its numbers, so there's no switch for it. */
    private static void rooms(JsonObject j) {
        for (String id : new java.util.ArrayList<>(j.keySet())) if (id.startsWith("hud.") && id.endsWith(".hug")) j.remove(id);
    }

    /** 1.3.15-beta.10: menus are in Minecraft's font unless you pick the smooth one. It was the default in beta.9, so a saved one wasn't picked. */
    private static void letters(JsonObject j) { drop(j, "app.", "menuFont"); }

    /** 2.0.4: HUD mods are in Minecraft's font unless you pick another. "Smooth" was the default, so a saved one wasn't picked; any other font was. */
    private static void hudLetters(JsonObject j) {
        JsonElement old = j.remove("app.hudFont");
        if (old == null || j.has("app.hudLetters") || old.toString().equals("\"Smooth\"") || old.toString().equals("1")) return;
        j.add("app.hudLetters", old);
    }

    /** 1.3.17-beta.10: the reach shows together with the hit unless you turn that off; it was off for everyone, so a saved one wasn't picked. */
    private static void synced(JsonObject j) { drop(j, "hud.hit.", "real"); }

    /** 2.0.1: the corners are the menu's, rounded or square, with a size of their own for the rounded ones. It was one slider. */
    private static void corners(JsonObject j) {
        for (String id : new java.util.ArrayList<>(j.keySet())) {
            if (!id.startsWith("hud.") || !id.endsWith(".corners")) continue;
            String el = id.substring(0, id.length() - "corners".length());
            int px = number(j, id, -1);
            j.remove(id);
            if (px < 0 || j.has(el + "corner")) continue;
            j.addProperty(el + "corner", px == 0 ? "Square" : "Rounded");
            if (px > 0) j.addProperty(el + "cornerSize", px);
        }
    }

    /** 2.0.2-beta.2: motion blur is the new Smooth kind for everyone, at its own strength. The other kinds can be picked again. */
    private static void blur(JsonObject j) {
        if (j.remove("extra.blurKind") != null) j.remove("extra.blurStrength");
        // 2.0.2-beta.3: the kinds are numbered
        String[] names = {"Smooth", "Camera", "Film", "Echo", "Speed"};
        JsonElement kind = j.get("extra.blurType");
        for (int i = 0; i < names.length; i++) {
            if (kind != null && kind.toString().equals('"' + names[i] + '"')) j.addProperty("extra.blurType", "OV" + (i + 1));
        }
        // 2.0.2-beta.4: the Normal and Heavy looks got weaker, for whoever is on one too. Older settings still have a trail length
        j.remove("extra.blurWay");
        if (j.remove("extra.blurTrail") == null || !j.has("extra.blurType") || !j.get("extra.blurType").getAsString().equals("OV1")) return;
        if (number(j, "extra.blurMiddle", 0) != 0 || number(j, "extra.blurTurnFrom", 0) != 0) return;
        int strength = number(j, "extra.blurStrength", 50);
        if (strength == 50) j.addProperty("extra.blurStrength", 35);
        if (strength == 75) j.addProperty("extra.blurStrength", 45);
    }

    /** 2.0.2-beta.5: colours have an opacity. This one's see-through white was saved as a solid one, which hid the item. */
    private static void cooldown(JsonObject j) {
        JsonElement old = j.get("extra.cooldownColor");
        if (old != null && old.toString().equals("\"#FFFFFF\"")) j.remove("extra.cooldownColor");
    }

    /** 2.0.2-beta.9: a colour's own opacity took the place of the slider beside it. What was set on both is multiplied, so it looks the same. */
    private static void opacities(JsonObject j) {
        fold(j, "app.glass", 0x0E1724, "app.menuOpacity", 95);
        for (String id : new java.util.ArrayList<>(j.keySet())) {
            if (!id.startsWith("hud.")) continue;
            if (id.endsWith(".opacity") || id.endsWith(".bgColor")) {
                String el = id.substring(0, id.lastIndexOf('.') + 1);
                fold(j, el + "bgColor", 0x080C12, el + "opacity", 80);
            }
        }
        // 90% was the held key's usual fill
        if (j.has("hud.keys.fill")) scale(j, "hud.keys.color", "accent", Math.round(number(j, "hud.keys.fill", 90) / 0.9f), true);
        j.remove("hud.keys.fill");

        int whole = number(j, "crosshair.opacity", 100);
        fold(j, "crosshair.outlineColor", 0, "crosshair.outlineOpacity", 70);
        if (whole != 100) {
            scale(j, "crosshair.outlineColor", hex(ColorOption.of(0, 70)), whole, false);
            Object[][] colours = {{"color", 0xFFFFFF}, {"onPlayerColor", 0xFF4D4D}, {"critColor", 0x38D9FF}, {"critOnPlayerColor", 0xFF6BD6}, {"flashColor", 0xFFD43B}};
            for (Object[] c : colours) scale(j, "crosshair." + c[0], hex((int) c[1] | 0xFF000000), whole, true);
        }
        j.remove("crosshair.opacity");

        fold(j, "tweaks.tagBgColor", 0, "tweaks.tagBgOpacity", 25);
        fold(j, "extra.vignetteColor", 0, "extra.vignetteStrength", 50);
        JsonElement tint = j.get("tweaks.tintStrength");
        Object[][] tints = {{"tintColor", 0xFF0000}, {"tintCrit", 0xFFD43B}, {"tintArrow", 0x4DABF7}, {"tintBlast", 0xB794F6}, {"tintOther", 0xFF922B}};
        for (Object[] c : tints) {
            if (tint != null) j.add("tweaks.tintStrength", tint);
            fold(j, "tweaks." + c[0], (int) c[1], "tweaks.tintStrength", 30);
        }
    }

    /**
     * One colour and its slider, which started at {@code usual}. Settings that leave out what's at its default can have either
     * without the other. A colour that starts see-through is always saved with its opacity since, so one without is an old one.
     */
    private static void fold(JsonObject j, String colour, int rgb, String slider, int usual) {
        JsonElement old = j.get(colour);
        boolean plain = old != null && old.isJsonPrimitive() && old.getAsString().matches("#?[0-9A-Fa-f]{6}");
        if (j.has(slider) || plain) scale(j, colour, hex(rgb | 0xFF000000), number(j, slider, usual), false);
        j.remove(slider);
    }

    /** Makes a saved colour this much fainter. {@code start}: what it is when it isn't there. {@code solid}: whether it starts solid. */
    private static void scale(JsonObject j, String id, String start, int percent, boolean solid) {
        JsonElement e = j.get(id);
        String s = e != null && e.isJsonPrimitive() ? e.getAsString().trim() : start;
        float by = ColorOption.toAlpha(percent) / 255f;
        try {
            if (s.toLowerCase(java.util.Locale.ROOT).startsWith("accent")) {
                String p = s.replaceAll("\\D", "");
                int left = Math.min(100, Math.round((p.isEmpty() ? 100 : Integer.parseInt(p)) * percent / 100f));
                j.addProperty(id, left == 100 ? "accent" : "accent " + left + "%");
                return;
            }
            String digits = s.replace("#", "");
            int v = Integer.parseUnsignedInt(digits, 16), a = digits.length() > 6 ? v >>> 24 : 255;
            a = Math.max(1, Math.min(255, Math.round(a * by)));
            j.addProperty(id, solid && a == 255 ? String.format("#%06X", v & 0xFFFFFF) : hex(a << 24 | v & 0xFFFFFF));
        } catch (NumberFormatException broken) {
            j.remove(id);
        }
    }

    private static String hex(int argb) { return String.format("#%08X", argb); }

    /** 1.3.14-beta.11: there's no watermark any more. */
    private static void watermark(JsonObject j) { drop(j, "hud.watermark.", SHARED); }

    /** Puts one element where the other was, looking the same. Settings it doesn't have were at the old element's defaults. */
    private static void move(JsonObject j, String from, String to, String anchor, int x, int y) {
        for (String s : SHARED) {
            if (j.has(from + s)) j.add(to + s, j.get(from + s));
            else j.remove(to + s);
        }
        j.addProperty(to + "enabled", true);
        if (!j.has(to + "anchor")) j.addProperty(to + "anchor", anchor);
        if (!j.has(to + "x")) j.addProperty(to + "x", x);
        if (!j.has(to + "y")) j.addProperty(to + "y", y);
        if (!j.has(to + "background")) j.addProperty(to + "background", true);
        if (!j.has(to + "color")) j.addProperty(to + "color", "accent");
    }

    private static void drop(JsonObject j, String prefix, String... ids) { for (String s : ids) j.remove(prefix + s); }

    private static boolean on(JsonObject j, String id, boolean def) {
        JsonElement e = j.get(id);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : def;
    }

    private static int number(JsonObject j, String id, int def) {
        JsonElement e = j.get(id);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsInt() : def;
    }
}
