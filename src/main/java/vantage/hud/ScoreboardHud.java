package vantage.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import vantage.compat.Gfx;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.config.Prefs;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The server's sidebar scoreboard as a HUD element (1.3.14), so it can be moved, resized and styled like the
 * others. The game still decides when there is one and which it is ({@link #take}); with this element off, or
 * locked off, the game draws its own as always.
 */
public final class ScoreboardHud extends HudModule {
    final BoolOption title = own(new BoolOption("hud.scoreboard.title", "Title", "The scoreboard's name at the top", true));
    final ChoiceOption titleAlign = own(new ChoiceOption("hud.scoreboard.titleAlign", "Title position", "Where the title sits", 1, "Left", "Centre", "Right"));
    final BoolOption titleBar = own(new BoolOption("hud.scoreboard.titleBar", "Title bar", "A darker strip behind the title", true));
    final IntOption titleBarOpacity = own(new IntOption("hud.scoreboard.titleBarOpacity", "Title bar strength", "How dark the strip behind the title is", 35, 5, 100, 5, v -> v + "%"));
    final BoolOption serverColours = own(new BoolOption("hud.scoreboard.colours", "Server's colours", "Keep the colours the server gave the text (off: your own)", true));
    final ColorOption titleColor = own(new ColorOption("hud.scoreboard.titleColor", "Title colour", "The title's colour with Server's colours off", ColorOption.ACCENT, true));
    final ColorOption lineColor = own(new ColorOption("hud.scoreboard.lineColor", "Line colour", "The lines' colour with Server's colours off", 0xFFFFFFFF, true));
    final ColorOption scoreColor = own(new ColorOption("hud.scoreboard.scoreColor", "Number colour", "The numbers' colour with Server's colours off", 0xFFFF5555, true));
    final IntOption spacing = own(new IntOption("hud.scoreboard.spacing", "Line spacing", "The height of each line", 9, 8, 16, 1, v -> v + " px"));
    final IntOption maxLines = own(new IntOption("hud.scoreboard.lines", "Most lines", "At most this many lines, from the top", 15, 1, 15, 1, String::valueOf));
    final IntOption minWidth = own(new IntOption("hud.scoreboard.minWidth", "Smallest width", "The panel is never narrower than this", 0, 0, 240, 10, v -> v == 0 ? "Fit the text" : v + " px"));
    final BoolOption hideBlank = own(new BoolOption("hud.scoreboard.hideBlank", "Hide empty lines", "Leave out the lines servers use as spacing", false));
    final BoolOption hideLast = own(new BoolOption("hud.scoreboard.hideLast", "Hide the last line", "Usually the server's address", false));

    ScoreboardHud() {
        super("scoreboard", "Scoreboard", "The server's sidebar scoreboard", true, 5, -4, 54, true, 0);
        own(Prefs.Tweaks.HIDE_SCORES);
        own(Prefs.Tweaks.HIDE_SCOREBOARD_FIGHT);
        own(Prefs.Tweaks.HIDE_SCOREBOARD);
    }

    @Override public Theme.Icon icon() { return Theme.Icon.LIST; }

    private record Line(Component name, Component score) {}

    private record Board(Component title, List<Line> lines) {}

    private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed()
            .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private Objective objective;
    private long offeredAt, readAt;
    private Board board;

    /** The game is about to draw this sidebar. True when Vantage draws it instead. */
    public boolean take(Objective o) {
        if (!enabled.on() || !listed() || vantage.remote.Hub.blockedAll() || vantage.session.SessionPlayer.active() != null) return false;
        if (o != objective) {
            objective = o;
            readAt = 0;
        }
        offeredAt = System.nanoTime();
        return true;
    }

    /** What's on the sidebar, read at most once a tick. */
    private Board live() {
        long now = System.nanoTime();
        if (board != null && readAt != 0 && now - readAt < 50_000_000L) return board;
        readAt = now;
        try {
            board = read(objective);
        } catch (RuntimeException e) {
            // the sidebar changed while it was read: keep the last one, the next tick reads it again
            if (board == null) board = new Board(Component.empty(), List.of());
        }
        return board;
    }

    private Board read(Objective o) {
        Scoreboard sb = o.getScoreboard();
        NumberFormat format = Prefs.Tweaks.HIDE_SCORES.on() ? BlankFormat.INSTANCE : o.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        List<Line> lines = new ArrayList<>();
        sb.listPlayerScores(o).stream().filter(s -> !s.isHidden()).sorted(ORDER).limit(15).forEach(s -> {
            PlayerTeam team = sb.getPlayersTeam(s.owner());
            lines.add(new Line(PlayerTeam.formatNameForTeam(team, s.ownerName()), s.formatValue(format)));
        });
        return trim(new Board(o.getDisplayName(), lines));
    }

    private Board trim(Board b) {
        List<Line> lines = new ArrayList<>(b.lines());
        if (hideLast.on() && !lines.isEmpty()) lines.remove(lines.size() - 1);
        if (hideBlank.on()) lines.removeIf(l -> l.name().getString().replaceAll("\u00a7.", "").isBlank());
        return new Board(b.title(), lines.size() > maxLines.i() ? new ArrayList<>(lines.subList(0, maxLines.i())) : lines);
    }

    private Board sample() {
        String[] names = {"Sword Duel", "", "Opponent: Steve", "Ping: 32 ms", "Duration: 1:24", "", "play.example.net"};
        int[] colors = {0xFFC700, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0x33EBFF};
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < names.length; i++)
            lines.add(new Line(Component.literal(names[i]).withColor(colors[i]),
                    Prefs.Tweaks.HIDE_SCORES.on() ? Component.empty() : Component.literal(String.valueOf(names.length - i)).withColor(0xFF5555)));
        return trim(new Board(Component.literal("SCOREBOARD").withStyle(s -> s.withColor(0xFFC700).withBold(true)), lines));
    }

    private boolean offered() { return objective != null && System.nanoTime() - offeredAt < 250_000_000L; }

    /** The menu and the editor show the real sidebar when there is one, else a sample. */
    private Board shown() {
        if (offered()) return live();
        var screen = vantage.compat.Mc.screen();
        return screen instanceof HudEditorScreen || screen instanceof vantage.ui.MenuScreen || board == null ? sample() : board;
    }

    private int headH() { return title.on() ? 11 : 1; }

    private int width(Font f, Board b) {
        int w = title.on() ? f.width(b.title()) : 0, gap = f.width(": ");
        for (Line l : b.lines()) {
            int sw = f.width(l.score());
            w = Math.max(w, f.width(l.name()) + (sw > 0 ? gap + sw : 0));
        }
        return Math.max(minWidth.i(), Math.max(20, w + 6));
    }

    @Override public int width(Font f) { return width(f, shown()); }

    @Override public int height(Font f) { return headH() + shown().lines().size() * spacing.i() + 1; }

    @Override public boolean active() { return offered(); }

    @Override public void draw(Gfx g, Font f, boolean preview) {
        Board b = shown();
        int w = width(f, b), h = headH() + b.lines().size() * spacing.i() + 1, px = padX(), py = padY();
        panel(g, w, h, false);
        if (title.on()) {
            if (titleBar.on() && background.on()) {
                g.push();
                g.translate(-px, -py);
                Theme.topEdge(g, 0, 0, w + px * 2, h + py * 2, headH() + py, Theme.alpha(0x000000, Math.round(titleBarOpacity.i() * 2.55f)));
                g.pop();
            }
            int tw = f.width(b.title());
            line(g, f, b.title(), titleAlign.i() == 0 ? 3 : titleAlign.i() == 1 ? (w - tw) / 2 : w - 3 - tw, 2, titleColor.argb());
        }
        int y = headH() + (spacing.i() - 8) / 2;
        for (Line l : b.lines()) {
            line(g, f, l.name(), 3, y, lineColor.argb());
            line(g, f, l.score(), w - 3 - f.width(l.score()), y, scoreColor.argb());
            y += spacing.i();
        }
    }

    private void line(Gfx g, Font f, Component c, int x, int y, int own) {
        if (serverColours.on()) g.text(f, c, x, y, 0xFFFFFFFF, shadow.on());
        else g.text(f, c.getString().replaceAll("\u00a7.", ""), x, y, own, shadow.on());
    }
}
