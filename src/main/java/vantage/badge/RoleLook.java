package vantage.badge;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import vantage.remote.Live;

import java.util.List;

/**
 * How a role looks in front of a name: an icon, one or two colours that can move, and the letters (1.3.17-beta.11). Made in the designer.
 * Every step of 100 ms has its own colours, so what's drawn can be kept for that long.
 *
 * @param icon      one of {@link CapeArt#symbols()}, or "" for none
 * @param nameColor the colour of the player's name, or -1 to leave it
 */
public record RoleLook(String text, String icon, int color, int color2, boolean fade, String move, int speed, boolean bold, boolean italic, boolean under, String around, int nameColor) {
    /** What the colours can do. The first is nothing. */
    public static final String[] MOVES = {"Still", "Flow", "Pulse", "Rainbow", "Shine", "Blink", "Sparkle"};
    /** What can go around the letters. */
    public static final String[] AROUND = {"", "[]", "()", "<>", "{}", "||", "--", "**"};
    /** The first icon's letter in Vantage's own font. They're in the order of {@link CapeArt#symbols()}. */
    static final int FIRST_ICON = 0xE100;

    /** From what's kept. o: the "look", which roles made before 1.3.17-beta.11 don't have. */
    public static RoleLook of(String text, int color, JsonObject o) {
        String t = text == null ? "" : text.replace('\u00a7', ' ').trim();
        if (t.length() > 16) t = t.substring(0, 16);
        if (o == null) return new RoleLook(t, "", color, color, false, "", 2, true, false, false, "", -1);
        String move = Live.str(o, "an"), around = Live.str(o, "br"), icon = Live.str(o, "ic");
        return new RoleLook(t, CapeMarks.symbols().contains(icon) ? icon : "", color, Live.color(o, "c2", color), Live.bool(o, "fade"), List.of(MOVES).indexOf(move) > 0 ? move : "",
                (int) Math.max(1, Math.min(5, Live.num(o, "sp") == 0 ? 2 : Live.num(o, "sp"))), !Live.bool(o, "thin"), Live.bool(o, "ital"), Live.bool(o, "under"), List.of(AROUND).contains(around) ? around : "",
                Live.str(o, "nc").isEmpty() ? -1 : Live.color(o, "nc", -1));
    }

    public boolean moves() { return !move.isEmpty(); }

    /** The moment it is now, or always the same one when nothing moves. */
    public long step() { return moves() ? System.currentTimeMillis() / 100 : 0; }

    /** The colour at a place in it (0 the first letter, 1 the last) at a moment. */
    int at(float where, long step) {
        float round = step % (60 / speed) / (float) (60 / speed), wave = 0.5f - 0.5f * (float) Math.cos((where + round) * 2 * Math.PI);
        int still = fade ? CapeArt.mix(color, color2, where) : color;
        return 0xFFFFFF & switch (move) {
            case "Flow" -> CapeArt.mix(color, color2, wave);
            case "Pulse" -> CapeArt.mix(still, color2 == color ? 0xFFFFFF : color2, 0.5f - 0.5f * (float) Math.cos(round * 2 * Math.PI));
            case "Rainbow" -> java.awt.Color.HSBtoRGB(where * 0.5f + round, 0.65f, 1);
            case "Shine" -> CapeArt.mix(still, 0xFFFFFF, Math.max(0, 1 - Math.abs(where - (round * 2.4f - 0.5f)) * 3.5f) * 0.9f);
            case "Blink" -> round < 0.5f ? still : CapeArt.mix(still, 0x000000, 0.6f);
            case "Sparkle" -> CapeArt.mix(still, 0xFFFFFF, CapeArt.noise((int) (step / 2), Math.round(where * 40)) > 0.8f ? 0.85f : 0);
            default -> still;
        };
    }

    private Style style(int color) { return Style.EMPTY.withColor(color).withBold(bold ? Boolean.TRUE : null).withItalic(italic ? Boolean.TRUE : null).withUnderlined(under ? Boolean.TRUE : null); }

    /** The icon as text, in this colour. */
    private static Component icon(String name, int color) {
        return Component.literal(String.valueOf((char) (FIRST_ICON + CapeMarks.symbols().indexOf(name)))).withStyle(Style.EMPTY.withFont(Roles.FONT).withColor(color));
    }

    /** The icon alone at a moment, or null when it has none. */
    Component iconAt(long step) { return icon.isEmpty() ? null : icon(icon, at(0, step)); }

    /** The icon and the letters, at a moment. */
    Component draw(long step) {
        MutableComponent m = Component.empty();
        if (!icon.isEmpty()) m.append(iconAt(step)).append(text.isEmpty() ? "" : " ");
        return m.append(letters(step));
    }

    /** Only the letters. */
    Component letters(long step) {
        if (text.isEmpty()) return Component.empty();
        String all = around.isEmpty() ? text : around.charAt(0) + text + around.charAt(1);
        if (!fade && (move.isEmpty() || move.equals("Pulse") || move.equals("Blink"))) return Component.literal(all).withStyle(style(at(0, step)));
        MutableComponent m = Component.empty();
        int n = all.codePointCount(0, all.length());
        for (int i = 0, k = 0; i < all.length(); k++) {
            int cp = all.codePointAt(i);
            m.append(Component.literal(Character.toString(cp)).withStyle(style(at(n < 2 ? 0 : k / (float) (n - 1), step))));
            i += Character.charCount(cp);
        }
        return m;
    }
}
