package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;

/** Your ping to the server, coloured by how good it is (1.3.13: its own element, split from FPS). */
public final class PingHud extends HudModule {
    final ChoiceOption format = own(new ChoiceOption("hud.ping.format", "Format", "How the number is written", 0, "Ping 32 ms", "32 ms", "32"));
    final BoolOption colourBy = own(new BoolOption("hud.ping.colourBy", "Colour by ping", "Green when it's low, yellow and red when it climbs (off: the element's colour)", true));
    final IntOption good = own(new IntOption("hud.ping.good", "Good below", "Ping under this is green", 80, 10, 300, 5, v -> v + " ms"));
    final IntOption bad = own(new IntOption("hud.ping.bad", "Bad from", "Ping at or above this is red", 150, 20, 600, 10, v -> v + " ms"));
    final BoolOption bars = own(new BoolOption("hud.ping.bars", "Signal bars", "Four little bars, like the tab list", true));
    final BoolOption singleplayer = own(new BoolOption("hud.ping.singleplayer", "Show in singleplayer", "Show \"local\" in singleplayer (off: hide it there)", true));
    final BoolOption smooth = own(new BoolOption("hud.ping.smooth", "Smooth", "Average out quick jumps, so the number is easier to read", false));

    // 1.3.14
    final vantage.config.BoolOption theirs = own(new vantage.config.BoolOption("hud.ping.theirs", "Opponent's ping", "Also show the ping of who you're fighting", false));
    final vantage.config.IntOption onlyHigh = own(new vantage.config.IntOption("hud.ping.onlyHigh", "Only show above", "Hide it while your ping is lower than this", 0, 0, 500, 10, v -> v == 0 ? "Always show" : v + " ms"));
    final vantage.config.ChoiceOption word = own(new vantage.config.ChoiceOption("hud.ping.labelText", "Label text", "The word in front", 0, "Ping", "ping", "MS"));

    PingHud() {
        super("ping", "Ping", "Your ping to the server, coloured by how good it is", false, 0, 6, 176, true, 0);
        textLook();
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SIGNAL; }

    private float avg = -1;

    static int ping() {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.player == null || mc.getConnection() == null || mc.hasSingleplayerServer()) return -1;
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            return info == null ? -1 : info.getLatency();
        } catch (Throwable t) {
            return -1;
        }
    }

    private int current() {
        int p = ping();
        if (p < 0 || !smooth.on()) { avg = p; return p; }
        avg = avg < 0 ? p : avg * 0.8f + p * 0.2f;
        return Math.round(avg);
    }

    private String value(int ping) {
        if (ping < 0) return "local";
        return format.i() == 2 ? String.valueOf(ping) : ping + " ms";
    }

    private String lab() { return format.i() == 0 ? word.text() + " " : ""; }

    /** The ping drawn last: working it out again would smooth it twice. */
    private int shown = -1;

    @Override public int width(Font f) {
        boolean p = inMenu();
        int ping = p ? 32 : shown;
        String now = lab() + value(ping) + their(p), room = lab() + (ping < 0 ? value(ping) : value(Steady.eights(ping, 3))) + (theirs.on() ? " / 888" : "");
        return keysWide(Math.max(Theme.width(f, now), Theme.width(f, room)) + bracketsWidth(f), bars.on() ? 12 : 0);
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() { return (singleplayer.on() || ping() >= 0) && (onlyHigh.i() == 0 || ping() >= onlyHigh.i()); }

    /** " / 48 ms" for who you're fighting, or "" when nobody is or the server doesn't say. */
    private String their(boolean p) {
        if (!theirs.on()) return "";
        if (p) return " / 48";
        try {
            var t = vantage.combat.FightTracker.target();
            var info = t == null || !vantage.combat.FightTracker.active() ? null : Minecraft.getInstance().getConnection().getPlayerInfo(t.getUUID());
            return info == null ? "" : " / " + info.getLatency();
        } catch (Throwable e) {
            return "";
        }
    }

    /** How many of the four signal bars are lit: they follow the same marks as the colours. */
    static int lit(int ping, int good, int bad) { return ping < good ? 4 : ping < bad ? 3 : ping < bad * 2 ? 2 : 1; }

    int colourFor(int ping) {
        if (ping < 0) return wordCol(highlight());
        if (!colourBy.on()) return highlight();
        return ping < good.i() ? Theme.GOOD : ping < bad.i() ? Theme.WARN : Theme.BAD;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        int ping = p ? 32 : current();
        if (!p) shown = ping;
        String l = lab(), v = value(ping) + their(p);
        int w = width(f);
        panel(g, w, 14, false);
        int col = colourFor(ping);
        int x = piece(g, f, open(), startLine(g, w - (bars.on() ? 12 : 0), Theme.width(f, l + v) + bracketsWidth(f)), 3, col);
        x = piece(g, f, l, x, 3, wordCol(col));
        x = piece(g, f, v, x, 3, col);
        piece(g, f, close(), x, 3, col);
        g.pop();
        if (bars.on()) {
            int n = lit(ping, good.i(), bad.i());
            int bx = w - 13;
            for (int i = 0; i < 4; i++) {
                int bh = 2 + i * 2;
                g.fill(bx + i * 3, 11 - bh, bx + i * 3 + 2, 11, i < n ? col : Theme.fade(labelCol(), 0.35f));
            }
        }
    }
}
