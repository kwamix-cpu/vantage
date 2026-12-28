package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.player.Player;
import vantage.combat.AimTrack;
import vantage.compat.Gfx;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.ui.Fmt;
import vantage.ui.Theme;

/**
 * Aim HUD (1.3.13, from KwamiX's AimHud mod): the angle you look at, under the crosshair, and since 1.3.14-beta.11 also
 * what Aim angle showed: their hitbox from where you stand and how far your crosshair is off it. Hitboxes don't turn, so
 * at a diagonal you're facing a corner and the box looks up to 41% wider. Display only: it never touches your aim or input.
 */
public final class PitchHud extends HudModule {
    /** The width of the part about them, and of the view from above in it. */
    private static final int W = 124, VIEW = 44;

    final ChoiceOption show = own(new ChoiceOption("hud.pitch.show", "Show", "The angle you look at, the hitbox of who you aim at, or both", 0,
            "Your angle", "Their hitbox", "Both"));

    { group("Your angle"); }
    final IntOption decimals = own(new IntOption("hud.pitch.decimals", "Decimals", "How exact the angle is", 2, 0, 3, 1,
            v -> v == 0 ? "Whole degrees" : v + (v == 1 ? " decimal" : " decimals")), this::mine);
    final BoolOption showYaw = own(new BoolOption("hud.pitch.yaw", "Left / right too", "Also show which way you face, left and right (yaw)", false), this::mine);
    final ChoiceOption labelStyle = own(new ChoiceOption("hud.pitch.label", "Label", "A word in front of the angle", 0, "None", "Pitch", "P / Y"), this::mine);
    final BoolOption arrow = own(new BoolOption("hud.pitch.arrow", "Up / down arrow", "A small arrow that shows if you look up or down", false), this::mine);
    final BoolOption degreeSign = own(new BoolOption("hud.pitch.degree", "Degree sign", "Write \u00b0 after the number", true), this::mine);
    final BoolOption upPositive = own(new BoolOption("hud.pitch.up", "Up is positive", "Count looking up as positive (the game counts it as negative)", false), this::mine);
    final BoolOption ladder = own(new BoolOption("hud.pitch.bar", "Level bar", "A small bar that shows how far off level you are", false), this::mine);

    { group("Level aim"); }
    final IntOption levelAt = own(new IntOption("hud.pitch.levelAt", "Level at", "The angle that counts as level, if yours is not 0", 0, -450, 450, 5,
            v -> String.format("%.1f\u00b0", v / 10f)), this::mine);
    final IntOption nearZero = own(new IntOption("hud.pitch.near", "Level within", "How close to level gets the level colour", 10, 1, 100, 1,
            v -> String.format("%.1f\u00b0", v / 10f)), this::mine);
    final ColorOption levelColor = own(new ColorOption("hud.pitch.levelColor", "Level colour", "The colour while your aim is level", 0xFF55FF55, false), this::mine);
    final BoolOption steep = own(new BoolOption("hud.pitch.steep", "Warn when steep", "Another colour when you look far up or down", false), this::mine);
    final IntOption steepFrom = own(new IntOption("hud.pitch.steepFrom", "Steep from", "How far from level counts as steep", 30, 5, 85, 5, v -> v + "\u00b0"), () -> mine() && steep.on());
    final ColorOption steepColor = own(new ColorOption("hud.pitch.steepColor", "Steep colour", "The colour while you look far up or down", 0xFFFF5A5F, false), () -> mine() && steep.on());

    { group("Their hitbox"); }
    final BoolOption topDown = own(new BoolOption("hud.aimangle.top", "View from above", "Draw their box from above", true), this::theirs);
    final BoolOption aimLine = own(new BoolOption("hud.aimangle.line", "Aim line", "The line from you to where you aim, in the view from above", true), () -> theirs() && topDown.on());
    final BoolOption angle = own(new BoolOption("hud.aimangle.angle", "Angle", "The angle of their box in degrees, and if you face a corner", true), this::theirs);
    final BoolOption offsets = own(new BoolOption("hud.aimangle.off", "Crosshair offset", "How many degrees your crosshair is off their middle", true), this::theirs);
    final IntOption hideAfter = own(new IntOption("hud.aimangle.hide", "Hide after", "Time with no one to aim at before this part hides", 3, 0, 60, 1,
            v -> v == 0 ? "Never" : v + " s"), this::theirs);

    { group("Hitbox colours"); }
    final IntOption cornerFrom = own(new IntOption("hud.aimangle.corner", "Corner from", "The angle that counts as facing a corner", 30, 15, 44, 1, v -> v + "\u00b0"), this::theirs);
    final ColorOption cornerColor = own(new ColorOption("hud.aimangle.cornerColor", "Corner colour", "When you face a corner", Theme.GOOD, false), this::theirs);
    final ColorOption onColor = own(new ColorOption("hud.aimangle.onColor", "On target", "Your crosshair is on their box", Theme.GOOD, false), () -> theirs() && offsets.on());
    final ColorOption offColor = own(new ColorOption("hud.aimangle.offColor", "Off target", "Your crosshair is off their box", Theme.WARN, false), () -> theirs() && offsets.on());

    PitchHud() {
        super("pitch", "Aim HUD", "The angle you look at, and your angle to their hitbox", false, 4, 0, 82, false, 0xFFFFFFFF);
        textLook();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.CROSSHAIR; }

    private boolean mine() { return show.i() != 1; }

    private boolean theirs() { return show.i() != 0; }

    // ------------------------------------------------------------------ your angle

    private final Fmt pf = new Fmt(), yf = new Fmt();

    private String num(Fmt fmt, float v) {
        if (Math.abs(v) < 0.5 / Math.pow(10, decimals.i())) v = 0;   // level is "0.0", never "-0.0"
        return fmt.of("%." + decimals.i() + "f" + (degreeSign.on() ? "\u00b0" : ""), v);
    }

    private String text(float pitch, float yaw) {
        if (upPositive.on()) pitch = -pitch;
        String lab = switch (labelStyle.i()) {
            case 1 -> "Pitch ";
            case 2 -> "P ";
            default -> "";
        };
        String s = (arrow.on() ? (Math.abs(pitch) < 0.005f ? "\u2022 " : (pitch < 0) != upPositive.on() ? "\u25b2 " : "\u25bc ") : "") + lab + num(pf, pitch);
        if (showYaw.on()) s += (labelStyle.i() == 2 ? "  Y " : labelStyle.i() == 1 ? "  Yaw " : "  ") + num(yf, net.minecraft.util.Mth.wrapDegrees(yaw));
        return open() + s + close();
    }

    private int angleWidth(Font f) { return Theme.width(f, text(-88.888f, -179.999f)) + (background.on() ? 10 : 2); }

    private int angleHeight() { return (background.on() ? 14 : 10) + (ladder.on() ? 4 : 0); }

    private void drawAngle(Gfx g, Font f, int w, boolean p) {
        var pl = Minecraft.getInstance().player;
        float pitch = p || pl == null ? 0.42f : pl.getXRot(), yaw = p || pl == null ? 37.5f : pl.getYRot();
        String s = text(pitch, yaw);
        float off = pitch - levelAt.i() / 10f;
        int col = Math.abs(off) < nearZero.i() / 10f ? levelColor.argb() : steep.on() && Math.abs(off) >= steepFrom.i() ? steepColor.argb() : highlight();
        if (ladder.on()) {
            int aw = angleWidth(f), x0 = (w - aw) / 2, by = background.on() ? 13 : 10, mid = w / 2, len = Math.round(Math.min(1f, Math.abs(off) / 90f) * (aw / 2f - 4));
            g.fill(x0 + 4, by, x0 + aw - 4, by + 1, Theme.fade(labelCol(), 0.35f));
            g.fill(off < 0 ? mid - len : mid, by - 1, off < 0 ? mid + 1 : mid + len + 1, by + 2, col);
        }
        text(g, f, s, (w - Theme.width(f, s)) / 2, background.on() ? 3 : 1, col);
    }

    // ------------------------------------------------------------------ their hitbox

    private long lastSeen;

    private int targetWidth() { return !topDown.on() ? 72 : angle.on() || offsets.on() ? W : VIEW + 8; }

    private int targetHeight() {
        int lines = Math.max(1, (angle.on() ? 1 : 0) + (offsets.on() ? 2 : 0));
        return Math.max(topDown.on() ? VIEW + 8 : 0, 6 + lines * 11 + 2);
    }

    /** Whether there's someone to show, or there was a moment ago. */
    private boolean seen() {
        long now = System.currentTimeMillis();
        if (AimTrack.target(Minecraft.getInstance()) != null) lastSeen = now;
        return hideAfter.i() == 0 || lastSeen > 0 && now - lastSeen < hideAfter.i() * 1000L;
    }

    private final Fmt yawFmt = new Fmt(), pitchFmt = new Fmt();

    private void drawTarget(Gfx g, Font f, boolean p) {
        int h = targetHeight(), w = targetWidth();
        Minecraft mc = Minecraft.getInstance();
        Player t = p ? null : AimTrack.target(mc);
        AimTrack.Aim a = p ? new AimTrack.Aim(0.3f, 0.6f, 4.2f, -1.5f, 31f, 0.37f, 2.9)
                : t == null || mc.player == null ? null : AimTrack.aim(mc.player, t, AimTrack.partialTick());
        int tx = topDown.on() ? VIEW + 8 : 6;
        if (topDown.on()) drawTop(g, a, mc, t, p, 4, (h - VIEW) / 2);
        if (topDown.on() && !angle.on() && !offsets.on()) return;
        if (a == null) {
            text(g, f, "No target", tx, 6, dimCol());
            return;
        }
        int y = 5;
        if (angle.on() || !offsets.on()) {
            boolean corner = a.viewAngle() >= cornerFrom.i();
            String view = Math.round(a.viewAngle()) + "\u00b0 " + (corner ? "corner" : a.viewAngle() <= 12 ? "flat" : "angled");
            text(g, f, Theme.fit(f, view, w - tx - 4), tx, y, corner ? cornerColor.argb() : highlight());
            y += 11;
        }
        if (offsets.on()) {
            boolean inside = Math.abs(a.u()) <= 1 && a.v() >= 0 && a.v() <= 1;
            int col = inside ? onColor.argb() : offColor.argb();
            text(g, f, yawFmt.of("%s %.1f\u00b0", a.yawOff() >= 0 ? "R" : "L", Math.abs(a.yawOff())), tx, y, col);
            y += 11;
            text(g, f, pitchFmt.of("%s %.1f\u00b0", a.pitchOff() >= 0 ? "Low" : "High", Math.abs(a.pitchOff())), tx, y, col);
        }
    }

    /** Their box from above: a square that turns with your angle to it, and your aim line from the bottom. */
    private void drawTop(Gfx g, AimTrack.Aim a, Minecraft mc, Player t, boolean p, int x0, int y0) {
        g.fill(x0, y0, x0 + VIEW, y0 + VIEW, Theme.fade(Theme.CONTROL, 0.35f));
        int cx = x0 + VIEW / 2, cy = y0 + VIEW / 2 - 6;
        // box corners relative to you, rotated so you're looking up the panel
        double ang;
        if (p) ang = Math.toRadians(31);
        else if (a == null || t == null || mc.player == null) ang = 0;
        else {
            float pt = AimTrack.partialTick();
            net.minecraft.world.phys.Vec3 tp = t.getPosition(pt), mp = mc.player.getPosition(pt);
            double lx = tp.x - mp.x, lz = tp.z - mp.z;
            ang = -Math.atan2(lx, lz);
        }
        double s = 9;
        double[][] c = {{-s, -s}, {s, -s}, {s, s}, {-s, s}};
        int[][] pt = new int[4][2];
        for (int i = 0; i < 4; i++) {
            double rx = c[i][0] * Math.cos(ang) - c[i][1] * Math.sin(ang);
            double ry = c[i][0] * Math.sin(ang) + c[i][1] * Math.cos(ang);
            pt[i][0] = cx + (int) Math.round(rx);
            pt[i][1] = cy + (int) Math.round(ry);
        }
        int boxCol = a == null ? Theme.OFF : a.viewAngle() >= cornerFrom.i() ? cornerColor.argb() : highlight();
        for (int i = 0; i < 4; i++) line(g, pt[i][0], pt[i][1], pt[(i + 1) % 4][0], pt[(i + 1) % 4][1], boxCol);
        // you, at the bottom, and your aim line toward the box
        int yx = cx, yy = y0 + VIEW - 4;
        g.fill(yx - 1, yy - 1, yx + 2, yy + 2, 0xFFFFFFFF);
        if (a != null && aimLine.on()) {
            double off = Math.toRadians(Math.max(-40, Math.min(40, a.yawOff())));
            int ex = yx + (int) Math.round(Math.sin(off) * (VIEW - 6)), ey = yy - (int) Math.round(Math.cos(off) * (VIEW - 6));
            line(g, yx, yy, ex, ey, Theme.fade(0xFFFFFFFF, 0.6f));
        }
    }

    private static void line(Gfx g, int x1, int y1, int x2, int y2, int col) {
        int n = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= n; i++) {
            int x = x1 + Math.round((x2 - x1) * (i / (float) Math.max(1, n)));
            int y = y1 + Math.round((y2 - y1) * (i / (float) Math.max(1, n)));
            g.fill(x, y, x + 1, y + 1, col);
        }
    }

    // ------------------------------------------------------------------ both

    @Override public int width(Font f) {
        return Math.max(mine() ? angleWidth(f) : 0, theirs() ? targetWidth() : 0);
    }

    /** Always the size of everything it can show, so your angle doesn't move when someone comes near. */
    @Override public int height(Font f) { return (mine() ? angleHeight() : 0) + (theirs() ? targetHeight() : 0); }

    /** Your angle stays under the crosshair; the part about them hangs below it. */
    @Override protected int centredHeight(Font f) { return mine() ? angleHeight() + padY() * 2 : super.centredHeight(f); }

    @Override public boolean active() { return Minecraft.getInstance().player != null && (mine() || seen()); }

    @Override public void draw(Gfx g, Font f, boolean p) {
        int w = width(f);
        boolean target = theirs() && (p || seen());
        if (!target) {
            int aw = angleWidth(f);
            g.push();
            g.translate((w - aw) / 2f, 0);
            panel(g, aw, angleHeight(), false);
            g.pop();
        } else panel(g, w, height(f), false);
        if (mine()) drawAngle(g, f, w, p);
        if (!target) return;
        g.push();
        g.translate((w - targetWidth()) / 2, mine() ? angleHeight() : 0);
        drawTarget(g, f, p);
        g.pop();
    }
}
