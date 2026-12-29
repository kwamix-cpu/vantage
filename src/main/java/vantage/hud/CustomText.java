package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.compat.Gfx;
import vantage.config.Extras.Stream;
import vantage.ui.MenuEdits;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * A HUD element the owner makes (1.3.7-beta.4): its own name and description, and lines of text ("|" between
 * them) with values in braces, like "Ping {ping} ms on {server}", sent to every Vantage player in client.json.
 * Players get the usual size, colour, background and placement settings for it. Eight slots; an empty slot
 * isn't in the menu or the HUD. Only shows what other elements already show (no information a player couldn't see).
 */
public final class CustomText extends HudModule {
    /** The values a custom line can show. */
    public static final String[] VALUES = {"fps", "ping", "cps", "x", "y", "z", "facing", "time", "date", "server", "name"};

    private final int slot;
    // 1.3.14
    final vantage.config.ChoiceOption align;
    final vantage.config.IntOption spacing;
    final vantage.config.ColorOption textColor;
    final vantage.config.BoolOption colourValues;

    CustomText(int slot) {
        super("custom" + (slot + 1), "Custom text " + (slot + 1), "A line of text from the Overglow team", true, 2, -6, 6, true, 0);
        textLook();
        this.slot = slot;
        String p = "hud.custom" + (slot + 1) + ".";
        align = own(new vantage.config.ChoiceOption(p + "align", "Text position", "Where the lines sit in the panel", 0, "Left", "Centre", "Right"));
        spacing = own(new vantage.config.IntOption(p + "spacing", "Line spacing", "The height of each line", 10, 9, 16, 1, v -> v + " px"));
        textColor = own(new vantage.config.ColorOption(p + "textColor", "Text colour", "The colour of the written words", 0xFFFFFFFF, true), () -> !oneColour.on());
        colourValues = own(new vantage.config.BoolOption(p + "values", "Colour the values", "Values like ping take the highlight colour", true), () -> !oneColour.on());
    }

    @Override public Theme.Icon icon() { return Theme.Icon.PAGE; }

    private String source() { return MenuEdits.custom(slot, 1); }

    @Override public String displayName() {
        String n = MenuEdits.custom(slot, 0);
        return n.isBlank() ? name : n;
    }

    @Override public String displayDescription() {
        String d = MenuEdits.custom(slot, 2);
        return d.isBlank() ? "Made by the Overglow team: " + source() : d;
    }

    /** The lines: "|" starts a new one. */
    private List<String> lines() {
        List<String> out = new ArrayList<>();
        for (String l : source().split("\\|")) if (!l.isBlank()) out.add(l.strip());
        return out;
    }

    @Override protected boolean exists() { return !source().isBlank(); }

    @Override public boolean active() { return exists(); }

    @Override public int height(Font f) { return Math.max(1, lines().size()) * spacing.i() + 4; }

    /** A value with room for longer numbers, or a piece as it is. */
    private static String room(String[] part) {
        if (part[0] == null || part[1].equals("hidden")) return part[1];
        return switch (part[0]) {
            case "fps" -> Steady.room(part[1], 4);
            case "ping" -> Steady.room(part[1], 3);
            case "cps" -> Steady.room(part[1], 2);
            case "x", "z" -> "-" + Steady.room(part[1].replace("-", ""), 4);
            case "y" -> "-" + Steady.room(part[1].replace("-", ""), 3);
            default -> part[1];
        };
    }

    @Override public int width(Font f) {
        boolean p = inMenu();
        int w = 0;
        for (String line : lines()) {
            int lw = 0;
            for (String[] part : parts(line, p)) lw += Math.max(Theme.width(f, part[1]), Theme.width(f, room(part)));
            w = Math.max(w, lw);
        }
        return Math.max(20, w + 12 + bracketsWidth(f));
    }

    @Override public void draw(Gfx g, Font f, boolean preview) {
        List<String> ls = lines();
        if (ls.isEmpty()) return;
        int w = width(f);
        for (String line : ls) {
            int lw = 12 + bracketsWidth(f);
            for (String[] p : parts(line, preview)) lw += Theme.width(f, p[1]);
            w = Math.max(w, lw);
        }
        panel(g, w, height(f), ls.size() > 1);
        int y = 3;
        for (String line : ls) {
            int lw = bracketsWidth(f);
            for (String[] p : parts(line, preview)) lw += Theme.width(f, p[1]);
            int x = align.i() == 0 ? 7 : align.i() == 1 ? (w - lw) / 2 : w - 6 - lw;
            int edge = oneColour.on() ? highlight() : textColor.argb();
            x = piece(g, f, open(), x, y, edge);
            for (String[] p : parts(line, preview)) {
                text(g, f, p[1], x, y, !oneColour.on() && (p[0] == null || !colourValues.on()) ? textColor.argb() : highlight());
                x += Theme.width(f, p[1]);
            }
            piece(g, f, close(), x, y, edge);
            y += spacing.i();
        }
    }

    /** The line as {kind, text} pieces: kind null for written text, else the value's name. */
    private static List<String[]> parts(String s, boolean preview) {
        List<String[]> out = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            int a = s.indexOf('{', i), b = a < 0 ? -1 : s.indexOf('}', a);
            if (a < 0 || b < 0) { out.add(new String[]{null, s.substring(i)}); break; }
            if (a > i) out.add(new String[]{null, s.substring(i, a)});
            String key = s.substring(a + 1, b).trim().toLowerCase(java.util.Locale.ROOT);
            String v = value(key, preview);
            if (v == null) out.add(new String[]{null, s.substring(a, b + 1)});
            else out.add(new String[]{key, v});
            i = b + 1;
        }
        return out;
    }

    static boolean where(String key) { return key.equals("x") || key.equals("y") || key.equals("z"); }

    private static String value(String key, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        // Each value is drawn on its own, so Stream mode can't tell from the text that these are coordinates.
        if (!preview && where(key) && Stream.ENABLED.on() && Stream.COORDS.on()) return "hidden";
        try {
            return switch (key) {
                case "fps" -> String.valueOf(mc.getFps());
                case "ping" -> {
                    if (preview || p == null || mc.getConnection() == null || mc.hasSingleplayerServer()) yield preview ? "42" : "-";
                    var info = mc.getConnection().getPlayerInfo(p.getUUID());
                    yield info == null ? "-" : String.valueOf(info.getLatency());
                }
                case "cps" -> String.valueOf(preview ? 9 : HudEvents.cps());
                case "x" -> p == null ? "0" : String.valueOf(p.blockPosition().getX());
                case "y" -> p == null ? "64" : String.valueOf(p.blockPosition().getY());
                case "z" -> p == null ? "0" : String.valueOf(p.blockPosition().getZ());
                case "facing" -> p == null ? "north" : p.getDirection().getName();
                case "time" -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
                case "date" -> java.time.LocalDate.now().toString();
                case "server" -> {
                    if (preview && mc.getCurrentServer() == null && !mc.hasSingleplayerServer()) yield "play.example.net";
                    if (mc.hasSingleplayerServer()) yield "Singleplayer";
                    var sd = mc.getCurrentServer();
                    yield sd == null ? "-" : sd.ip;
                }
                case "name" -> mc.getUser().getName();
                default -> null;
            };
        } catch (Throwable t) {
            return "-";
        }
    }
}
