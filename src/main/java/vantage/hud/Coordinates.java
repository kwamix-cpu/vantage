package vantage.hud;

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
        textLook(true);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.MAP; }

    private int lines() {
        return (layout.i() == 1 ? 1 : 3) + (facing.on() ? 1 : 0) + (biome.on() ? 1 : 0) + (angles.on() ? 1 : 0) + (hideNumbers.on() ? 0 : (other.on() ? 1 : 0) + (chunk.on() ? 1 : 0));
    }

    private String xyz(double x, double y, double z) {
        return axisLabels.on() ? "X " + num(x) + "  Y " + num(y) + "  Z " + num(z) : num(x) + sep() + num(y) + sep() + num(z);
    }

    @Override public int width(Font f) {
        String num = "-30000000" + (decimals.i() == 0 ? "" : decimals.i() == 1 ? ".0" : ".00");
        int w = layout.i() == 1 ? Theme.width(f, "X " + num + "  Y -64" + num.substring(9) + "  Z " + num) : Theme.width(f, "X  " + num);
        if (other.on()) w = Math.max(w, Theme.width(f, "Nether X -3750000 Z -3750000"));
        if (angles.on()) w = Math.max(w, Theme.width(f, "Yaw -180.0  Pitch -90.0"));
        if (chunk.on()) w = Math.max(w, Theme.width(f, "Chunk -1875000 -1875000 (15, 15)"));
        if (facing.on()) w = Math.max(w, Theme.width(f, "North (-Z)"));
        if (biome.on()) w = Math.max(w, Theme.width(f, "Windswept Gravelly Hills"));
        return w + bracketsWidth(f) + 10;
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

    @Override public void draw(Gfx g, Font f, boolean p) {
        Minecraft mc = Minecraft.getInstance();
        var pl = mc.player;
        double x = p || pl == null ? 128.5 : pl.getX(), y = p || pl == null ? 64 : pl.getY(), z = p || pl == null ? -342.3 : pl.getZ();
        int w = width(f);
        panel(g, w, height(f), false);
        int ty = 3;
        String[] axis = {"X", "Y", "Z"};
        double[] val = {x, y, z};
        if (layout.i() == 1) {
            line(g, f, xyz(x, y, z), ty, highlight());
            ty += lineGap.i();
        } else for (int i = 0; i < 3; i++) {
            int tx = piece(g, f, open(), 5, ty, highlight());
            if (axisLabels.on()) {
                text(g, f, axis[i], tx, ty, colourAxes.on() ? AXES[i] : wordCol(highlight()));
                tx += Theme.width(f, open().isEmpty() ? "X  " : "X ");
            }
            tx = piece(g, f, num(val[i]), tx, ty, highlight());
            piece(g, f, close(), tx, ty, highlight());
            ty += lineGap.i();
        }
        if (angles.on()) {
            float yaw = p || pl == null ? 37.5f : net.minecraft.util.Mth.wrapDegrees(pl.getYRot()), pitch = p || pl == null ? 4.2f : pl.getXRot();
            line(g, f, String.format("Yaw %.1f  Pitch %.1f", yaw, pitch), ty, plain());
            ty += lineGap.i();
        }
        if (other.on() && !hideNumbers.on()) {
            boolean nether = !p && mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
            double k = nether ? 8 : 1 / 8.0;
            line(g, f, (nether ? "Overworld X " : "Nether X ") + (int) Math.floor(x * k) + " Z " + (int) Math.floor(z * k), ty, wordCol(highlight()));
            ty += lineGap.i();
        }
        if (chunk.on() && !hideNumbers.on()) {
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            line(g, f, "Chunk " + (bx >> 4) + " " + (bz >> 4) + " (" + (bx & 15) + ", " + (bz & 15) + ")", ty, wordCol(highlight()));
            ty += lineGap.i();
        }
        if (facing.on()) {
            line(g, f, face(p || pl == null ? 180f : pl.getYRot()), ty, plain());
            ty += lineGap.i();
        }
        if (biome.on()) {
            String b = "Plains";
            if (!p && pl != null && mc.level != null) b = biomeName(mc, pl.blockPosition());
            line(g, f, Theme.fit(f, b, w - 10 - bracketsWidth(f)), ty, plain());
        }
    }

    private int plain() { return oneColour.on() ? highlight() : Theme.TEXT; }

    private void line(Gfx g, Font f, String s, int y, int color) { text(g, f, open() + s + close(), 5, y, color); }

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
