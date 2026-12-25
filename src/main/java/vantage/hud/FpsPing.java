package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.IntOption;
import vantage.ui.Theme;
import vantage.compat.Gfx;
import vantage.compat.Mc;

/**
 * Frames per second, coloured by how good they are. Ping was part of it before 1.3.13 and is its own
 * element now ({@link PingHud}); {@link #show} only stays so old settings can be moved over once.
 */
public final class FpsPing extends HudModule {
    /** Before 1.3.13: "FPS and ping", "FPS only", "Ping only". Read once by {@link Hud#migrate()}, never shown. */
    final ChoiceOption show = new ChoiceOption("hud.fps.show", "Show", "Which numbers to show", 0, "FPS and ping", "FPS only", "Ping only");
    final ChoiceOption format = own(new ChoiceOption("hud.fps.format", "Format", "How the number is written", 0, "FPS 240", "240 FPS", "240"));
    final BoolOption colourBy = own(new BoolOption("hud.fps.colourBy", "Colour by FPS", "Green when it's high, yellow and red when it drops (off: the element's colour)", true));
    final IntOption good = own(new IntOption("hud.fps.good", "Good from", "FPS at or above this is green", 120, 30, 500, 10, v -> v + " FPS"));
    final IntOption bad = own(new IntOption("hud.fps.bad", "Bad below", "FPS under this is red", 30, 10, 240, 5, v -> v + " FPS"));
    final BoolOption frameTime = own(new BoolOption("hud.fps.frameTime", "Frame time", "Also show how long each frame takes, like \"4.2 ms\"", false));
    final BoolOption lows = own(new BoolOption("hud.fps.lows", "Lowest FPS", "Also show the lowest FPS of the last few seconds, to spot stutters", false));
    final IntOption refresh = own(new IntOption("hud.fps.refresh", "Update every", "How often the number changes", 250, 50, 1000, 50, v -> v + " ms"));

    // 1.3.14
    final vantage.config.BoolOption average = own(new vantage.config.BoolOption("hud.fps.average", "Average FPS", "Also show the average of the last few seconds", false));
    final vantage.config.IntOption onlyLow = own(new vantage.config.IntOption("hud.fps.onlyLow", "Only show below", "Hide it while your FPS is above this", 0, 0, 500, 10, v -> v == 0 ? "Always show" : v + " FPS"));
    final vantage.config.ChoiceOption word = own(new vantage.config.ChoiceOption("hud.fps.labelText", "Label text", "How FPS is written", 0, "FPS", "fps", "Frames"));

    FpsPing() {
        super("fps", "FPS", "Frames per second, coloured by how smooth the game runs", false, 0, 6, 158, true, 0);
        textLook();
        textPlace();
    }

    @Override public Theme.Icon icon() { return Theme.Icon.SIGNAL; }

    private int shownFps = -1, low = -1;
    private long shownAt, frameAt;
    private final int[] recent = new int[40];
    private int recentN, recentI;
    private long recentAt;

    private void sample() {
        long now = System.currentTimeMillis();
        int fps = Mc.fps();
        if (now - recentAt >= 100) { // ten samples a second, four seconds kept
            recentAt = now;
            recent[recentI] = fps;
            recentI = (recentI + 1) % recent.length;
            recentN = Math.min(recent.length, recentN + 1);
        }
        if (shownFps < 0 || now - shownAt >= refresh.i()) {
            shownFps = fps;
            shownAt = now;
            int m = Integer.MAX_VALUE;
            for (int i = 0; i < recentN; i++) m = Math.min(m, recent[i]);
            low = recentN == 0 ? fps : m;
        }
    }

    private String main(int fps) {
        return switch (format.i()) {
            case 1 -> fps + " " + word.text();
            case 2 -> String.valueOf(fps);
            default -> word.text() + " " + fps;
        };
    }

    private String extra(int fps, int lo) {
        StringBuilder sb = new StringBuilder();
        if (frameTime.on()) sb.append(" \u00b7 ").append(String.format("%.1f ms", 1000.0 / Math.max(1, fps)));
        if (lows.on()) sb.append(" \u00b7 low ").append(lo);
        if (average.on()) {
            long sum = 0;
            for (int i = 0; i < recentN; i++) sum += recent[i];
            sb.append(" \u00b7 avg ").append(recentN == 0 ? fps : sum / recentN);
        }
        return sb.toString();
    }

    /** The widest {@link #extra} usually gets. */
    private String extraRoom() {
        return (frameTime.on() ? " \u00b7 88.8 ms" : "") + (lows.on() ? " \u00b7 low 8888" : "") + (average.on() ? " \u00b7 avg 8888" : "");
    }

    @Override public int width(Font f) {
        boolean p = inMenu();
        int fps = p ? 240 : shownFps, lo = p ? 141 : low;
        return Math.max(Theme.width(f, main(Steady.eights(fps, 4)) + extraRoom()), Theme.width(f, main(fps) + extra(fps, lo))) + bracketsWidth(f) + 10;
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() { return onlyLow.i() == 0 || Mc.fps() < onlyLow.i(); }

    int colourFor(int fps) {
        if (!colourBy.on()) return highlight();
        return fps >= good.i() ? Theme.GOOD : fps >= (good.i() + bad.i()) / 2 ? highlight() : fps >= bad.i() ? Theme.WARN : Theme.BAD;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        if (!p) sample();
        int fps = p ? 240 : shownFps, lo = p ? 141 : low;
        String m = main(fps), e = extra(fps, lo);
        int w = Math.max(width(f), Theme.width(f, m + e) + bracketsWidth(f) + 10);
        panel(g, w, 14, false);
        int col = colourFor(fps), words = wordCol(col), space = Theme.width(f, " ");
        int x = piece(g, f, open(), textX(w, Theme.width(f, m + e) + bracketsWidth(f), 5), 3, col);
        if (format.i() == 0) x = piece(g, f, word.text(), x, 3, words) + space;
        x = piece(g, f, String.valueOf(fps), x, 3, col);
        if (format.i() == 1) x = piece(g, f, word.text(), x + space, 3, words);
        x = piece(g, f, e, x, 3, dimWordCol(col));
        piece(g, f, close(), x, 3, col);
    }
}
