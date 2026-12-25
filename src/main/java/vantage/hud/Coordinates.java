package vantage.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import vantage.compat.Gfx;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.ui.Theme;

/** Where you are: X Y Z, the way you face, and the biome. Idea from EvergreenHUD; written for Vantage. */
public final class Coordinates extends HudModule {
    final ChoiceOption decimals = own(new ChoiceOption("hud.coords.decimals", "Decimals", "How exact the numbers are", 0, "Whole blocks", "1 decimal", "2 decimals"));
    final BoolOption facing = own(new BoolOption("hud.coords.facing", "Facing", "The direction you look, like \"North (-Z)\"", true));
    final BoolOption biome = own(new BoolOption("hud.coords.biome", "Biome", "The biome you stand in", false));

    // 1.3.13
    final ChoiceOption layout = own(new ChoiceOption("hud.coords.layout", "Layout", "One axis per line, or all on one line", 0, "Lines", "One line"));
    final BoolOption axisLabels = own(new BoolOption("hud.coords.axis", "Axis letters", "The X, Y and Z in front of the numbers", true));
    final BoolOption angles = own(new BoolOption("hud.coords.angles", "Yaw and pitch", "Which way you look, in degrees", false));
    final BoolOption other = own(new BoolOption("hud.coords.other", "Other dimension", "Where you'd be in the Nether (or the Overworld from the Nether)", false));
    final BoolOption chunk = own(new BoolOption("hud.coords.chunk", "Chunk", "The chunk you're in, and where in it", false));

    // 1.3.14
    final vantage.config.ChoiceOption separator = own(new vantage.config.ChoiceOption("hud.coords.separator", "Between numbers", "For One line without axis letters", 0, ",", "/", "|"));
    final vantage.config.ChoiceOption shortFacing = own(new vantage.config.ChoiceOption("hud.coords.facingStyle", "Facing style", "How the direction is written", 0, "North (-Z)", "North", "N"));
    final vantage.config.BoolOption colourAxes = own(new vantage.config.BoolOption("hud.coords.colourAxes", "Colour the axes", "Red X, green Y and blue Z, like the game", false));
    final vantage.config.BoolOption hideNumbers = own(new vantage.config.BoolOption("hud.coords.hide", "Hide the numbers", "Write ??? instead, for streaming", false));
    final vantage.config.IntOption lineGap = own(new vantage.config.IntOption("hud.coords.spacing", "Line spacing", "The height of each line", 10, 9, 16, 1, v -> v + " px"));

    Coordinates() {
        super("coords", "Coordinates", "Your X, Y and Z, the way you're facing and the biome", false, 2, -6, 6, true, 0);
        textLook();
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.MAP; }

    private int lines() {
        return (layout.i() == 1 ? 1 : 3) + (facing.on() ? 1 : 0) + (biome.on() ? 1 : 0) + (angles.on() ? 1 : 0) + (hideNumbers.on() ? 0 : (other.on() ? 1 : 0) + (chunk.on() ? 1 : 0));
    }

    private String xyz(double x, double y, double z) { return xyz(num(x), num(y), num(z)); }

    private String xyz(String x, String y, String z) { return axisLabels.on() ? "X " + x + "  Y " + y + "  Z " + z : x + sep() + y + sep() + z; }

    /** Room for a number and its minus. */
    private String room(double v, int digits) {
        if (hideNumbers.on()) return "???";
        return "-" + Steady.eights((int) Math.floor(v), digits) + (decimals.i() == 0 ? "" : decimals.i() == 1 ? ".8" : ".88");
    }

    @Override public int width(Font f) {
        boolean p = inMenu();
        var pl = p ? null : Minecraft.getInstance().player;
        double x = pl == null ? 0 : pl.getX(), y = pl == null ? 0 : pl.getY(), z = pl == null ? 0 : pl.getZ();
        int w;
        if (layout.i() == 1) w = Theme.width(f, xyz(room(x, 4), room(y, 3), room(z, 4)));
        else w = (axisLabels.on() ? gap(f) : 0) + Math.max(Theme.width(f, room(x, 4)), Math.max(Theme.width(f, room(y, 3)), Theme.width(f, room(z, 4))));
        if (angles.on()) w = Math.max(w, Theme.width(f, "Yaw -888.8  Pitch -88.8"));
        if (facing.on()) for (int turn = 0; turn < 360; turn += 90) w = Math.max(w, Theme.width(f, face(turn)));
        if (!hideNumbers.on()) {
            boolean nether = nether(p);
            double k = nether ? 8 : 1 / 8.0;
            if (other.on()) w = Math.max(w, Theme.width(f, (nether ? "Overworld X -" : "Nether X -") + Steady.eights((int) (x * k), 4) + " Z -" + Steady.eights((int) (z * k), 4)));
            if (chunk.on()) w = Math.max(w, Theme.width(f, "Chunk -" + Steady.eights((int) (x / 16), 3) + " -" + Steady.eights((int) (z / 16), 3) + " (88, 88)"));
        }
        return Math.max(w + bracketsWidth(f), widest(f, written(f, p))) + 10;
    }

    private static boolean nether(boolean p) {
        var level = Minecraft.getInstance().level;
        return !p && level != null && level.dimension() == net.minecraft.world.level.Level.NETHER;
    }

    @Override public int height(Font f) { return lines() * lineGap.i() + 4; }

    @Override public boolean active() { return !vantage.config.Extras.Stream.ENABLED.on() || !vantage.config.Extras.Stream.COORDS.on(); }

    private String sep() { return separator.i() == 0 ? ", " : " " + separator.text() + " "; }

    private String num(double v) {
        if (hideNumbers.on()) return "???";
        return switch (decimals.i()) {
            case 1 -> String.format("%.1f", v);
            case 2 -> String.format("%.2f", v);
            default -> String.valueOf((int) Math.floor(v));
        };
    }

    /** What's written, line by line. */
    private List<Line> written(Font f, boolean p) {
        Minecraft mc = Minecraft.getInstance();
        var pl = mc.player;
        double x = p || pl == null ? 128.5 : pl.getX(), y = p || pl == null ? 64 : pl.getY(), z = p || pl == null ? -342.3 : pl.getZ();
        List<Line> lines = new ArrayList<>();
        String[] axis = {"X", "Y", "Z"};
        double[] val = {x, y, z};
        if (layout.i() == 1) {
            lines.add(new Line("", 0, xyz(x, y, z), highlight()));
        } else for (int i = 0; i < 3; i++) {
            lines.add(new Line(axisLabels.on() ? axis[i] : "", colourAxes.on() ? AXES[i] : wordCol(highlight()), num(val[i]), highlight()));
        }
        if (angles.on()) {
            float yaw = p || pl == null ? 37.5f : net.minecraft.util.Mth.wrapDegrees(pl.getYRot()), pitch = p || pl == null ? 4.2f : pl.getXRot();
            lines.add(new Line("", 0, String.format("Yaw %.1f  Pitch %.1f", yaw, pitch), plain()));
        }
        if (other.on() && !hideNumbers.on()) {
            boolean nether = nether(p);
            double k = nether ? 8 : 1 / 8.0;
            lines.add(new Line("", 0, (nether ? "Overworld X " : "Nether X ") + (int) Math.floor(x * k) + " Z " + (int) Math.floor(z * k), wordCol(highlight())));
        }
        if (chunk.on() && !hideNumbers.on()) {
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            lines.add(new Line("", 0, "Chunk " + (bx >> 4) + " " + (bz >> 4) + " (" + (bx & 15) + ", " + (bz & 15) + ")", wordCol(highlight())));
        }
        if (facing.on()) lines.add(new Line("", 0, face(p || pl == null ? 180f : pl.getYRot()), plain()));
        if (biome.on()) {
            String b = "Plains";
            if (!p && pl != null && mc.level != null) b = biomeName(mc, pl.blockPosition());
            lines.add(new Line("", 0, Theme.fit(f, b, Theme.width(f, "Windswept Gravelly Hills")), plain()));
        }
        return lines;
    }

    private int gap(Font f) { return Theme.width(f, open().isEmpty() ? "X  " : "X "); }

    private int widest(Font f, List<Line> lines) {
        int gap = gap(f), w = 0;
        for (Line l : lines) w = Math.max(w, (l.axis.isEmpty() ? 0 : gap) + Theme.width(f, l.text));
        return w + bracketsWidth(f);
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        List<Line> lines = written(f, p);
        // the lines start under each other, and all of them together sit in the middle of the panel
        int gap = gap(f), widest = widest(f, lines), w = Math.max(widest + 10, width(f));
        panel(g, w, height(f), false);
        int left = textX(w, widest, 5), ty = 3;
        for (Line l : lines) {
            int tx = piece(g, f, open(), left, ty, l.color);
            if (!l.axis.isEmpty()) {
                text(g, f, l.axis, tx, ty, l.axisColor);
                tx += gap;
            }
            tx = piece(g, f, l.text, tx, ty, l.color);
            piece(g, f, close(), tx, ty, l.color);
            ty += lineGap.i();
        }
    }

    private record Line(String axis, int axisColor, String text, int color) {}

    private int plain() { return oneColour.on() ? highlight() : Theme.TEXT; }

    private static final int[] AXES = {0xFFFF6B6B, 0xFF69DB7C, 0xFF74C0FC};

    private String face(float yaw) {
        String s = facing(yaw);
        return switch (shortFacing.i()) {
            case 1 -> s.substring(0, s.indexOf(' '));
            case 2 -> s.substring(0, 1);
            default -> s;
        };
    }

    static String facing(float yaw) {
        int d = Math.floorMod(Math.round(yaw / 90f), 4);
        return switch (d) {
            case 0 -> "South (+Z)";
            case 1 -> "West (-X)";
            case 2 -> "North (-Z)";
            default -> "East (+X)";
        };
    }

    private static String biomeName(Minecraft mc, BlockPos pos) {
        try {
            return mc.level.getBiome(pos).unwrapKey().map(k -> pretty(k.identifier().getPath())).orElse("?");
        } catch (Throwable t) {
            return "?";
        }
    }

    /** "windswept_gravelly_hills" as "Windswept Gravelly Hills". */
    static String pretty(String id) {
        StringBuilder sb = new StringBuilder();
        for (String part : id.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}
