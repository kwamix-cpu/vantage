package vantage.ui;

import net.minecraft.client.gui.Font;

import vantage.config.Option;

import java.util.ArrayList;
import java.util.List;

/**
 * Stacks widgets down a page. Cards group rows: {@code card("Title")} ... {@code end()} draws a card
 * behind everything added in between.
 */
public final class Layout {
    public static final int GAP = 6, CARD_PAD = 9, CARD_GAP = 14, TIGHT_GAP = 10;
    /** Sections are cards (1.3.4-beta.9), so their rows sit this far inside the card's edges. */
    private static final int SIDE_PAD = 9;

    private List<Widget> out;
    private final Font font;
    private final int x0, w0;
    private int y;
    private Widgets.CardBg card;
    private int cardTop, cardFrom;

    public Layout(List<Widget> out, Font font, int x, int y, int w) {
        this.out = out;
        this.font = font;
        this.x0 = x;
        this.y = y;
        this.w0 = w;
    }

    public int width() { return (card != null ? w0 - SIDE_PAD * 2 : w0) - inset * 2; }

    private int left() { return (card != null ? x0 + SIDE_PAD : x0) + inset; }

    /** How far rows are pulled in on both sides, under a switch they belong to. */
    private int inset;

    public int y() { return y; }

    public void gap(int g) { endLine(); y += g; }

    /** Closer together, for pages that are mostly settings (1.3.14-beta.25). */
    private boolean tight;

    public Layout tight() {
        tight = true;
        return this;
    }

    private int space() { return tight ? 4 : GAP; }

    private int pad() { return tight ? 4 : CARD_PAD; }

    /** Low rows for these settings, two or three beside each other. */
    public void options(List<? extends Option<?>> os) { for (Option<?> o : os) add(Widgets.option(o)); }

    /** The same for any rows and buttons. */
    public void cells(List<? extends Widget> ws) { for (Widget w : ws) if (wanted(w)) place(w); }

    private static final int ROW_GAP = 4;
    /** The line that rows are being put on beside each other: its top, how many are on it, the first of them. */
    private int lineY, onLine;
    private Widget first;

    /** The next row goes on a line of its own. */
    private void endLine() { onLine = 0; }

    /** Puts a row beside the one before it when there's room. One whose name and control need more gets a whole line. */
    private void flow(Widget wd) {
        int cols = Math.max(1, Math.min(2, width() / 185)), cw = (width() - ROW_GAP * (cols - 1)) / cols;
        boolean whole = false;
        if (wd instanceof Widgets.LabelRow r) {
            r.dense = r.compact = true;
            r.w = width();
            int needs = r.needs(font);
            // switches go two beside each other; anything you set gets a line, with its control always in the same place
            whole = needs > cw || !(r instanceof Widgets.BoolRow || r instanceof Widgets.SwitchRow) || r instanceof Widgets.BoolRow b && b.unfold != null;
            if (needs > width() && r instanceof Widgets.SliderRow) r.dense = false;   // a narrow column: the track goes under the name
        }
        if (onLine > 0 && !whole && onLine < cols) {
            y = lineY;
        } else {
            if (onLine > 0) y += ROW_GAP - space();
            lineY = y;
            onLine = 0;
            first = wd;
        }
        wd.x = left() + onLine * (cw + ROW_GAP);
        wd.y = y;
        wd.w = whole ? width() : cw;
        wd.measure(font);
        out.add(wd);
        onLine = whole ? cols : onLine + 1;
        y = Math.max(y, lineY) + wd.h + space();
    }

    /** A switch and the settings that only count while it's on, folded under it until you press its gear. */
    public void fold(vantage.config.BoolOption o, List<? extends Option<?>> under, boolean open, Runnable flip) {
        Widget row = Widgets.option(o);
        if (row instanceof Widgets.BoolRow b && !under.isEmpty()) {
            b.unfold = flip;
            b.open = open || filter != null;
        }
        if (!wanted(row) && under.stream().noneMatch(u -> wanted(Widgets.option(u)))) return;
        boolean unfolded = !under.isEmpty() && o.on() && (open || filter != null);
        if (unfolded) endLine();
        place(row);
        if (!unfolded) return;
        endLine();
        Widgets.Inset bg = new Widgets.Inset();
        bg.x = left();
        bg.w = width();
        bg.y = y;
        out.add(bg);
        y += 6;
        inset += 12;
        for (Option<?> u : under) add(Widgets.option(u));
        endLine();
        inset -= 12;
        y += 6 - space();
        bg.h = y - bg.y;
        y += space();
    }

    /** What's typed in the page's search box, as words, or null: rows that don't match are left out, and so are empty cards. */
    private List<String[]> filter;
    private String cardTitle = "";
    private int cardRows;

    void filter(String typed) {
        List<String[]> w = SearchPage.words(typed);
        filter = w.isEmpty() ? null : w;
    }

    private boolean wanted(Widget w) {
        if (filter == null || w instanceof Widgets.Heading || w instanceof Widgets.CardBg) return true;
        String words = w.words();
        return words != null && SearchPage.matches(filter, words + " " + cardTitle);
    }

    private void place(Widget w) {
        cardRows++;
        flow(w);
    }

    /** Full-width widget; settings rows go beside each other instead. */
    public <T extends Widget> T add(T wd) {
        if (!wanted(wd)) return wd;
        if (wd instanceof Widgets.LabelRow r && r.low()) {
            place(wd);
            return wd;
        }
        endLine();
        wd.x = left();
        wd.y = y;
        wd.w = width();
        wd.measure(font);
        out.add(wd);
        y += wd.h + space();
        return wd;
    }

    /** Widgets side by side, sharing the width equally. */
    public void row(Widget... ws) {
        endLine();
        if (filter != null) {
            for (Widget w : ws) if (w instanceof Widgets.LabelRow) add(w);
            return;
        }
        int n = ws.length, cw = (width() - space() * (n - 1)) / n, h = 0;
        for (int i = 0; i < n; i++) {
            Widget wd = ws[i];
            wd.x = left() + i * (cw + space());
            wd.y = y;
            wd.w = cw;
            wd.measure(font);
            out.add(wd);
            h = Math.max(h, wd.h);
        }
        for (Widget wd : ws) wd.h = h; // side by side widgets line up
        y += h + space();
    }

    /** A grid of widgets, n per row. */
    public void grid(int cols, List<? extends Widget> ws) {
        for (int i = 0; i < ws.size(); i += cols) {
            Widget[] r = new Widget[cols];
            int k = 0;
            for (; k < cols && i + k < ws.size(); k++) r[k] = ws.get(i + k);
            for (; k < cols; k++) r[k] = new Spacer(0);   // row makes it as tall as the rest
            row(r);
        }
    }

    /**
     * Two columns side by side from here down; the left one takes {@code frac} of the width. Build into
     * each, then call {@link #join} to carry on below the taller one.
     */
    public Layout[] split(float frac) {
        if (card != null) end();
        int lw = Math.round((w0 - CARD_GAP) * frac);
        Layout a = new Layout(out, font, x0, y, lw), b = new Layout(out, font, x0 + lw + CARD_GAP, y, w0 - lw - CARD_GAP);
        a.tight = b.tight = tight;
        a.filter = b.filter = filter;
        return new Layout[]{a, b};
    }

    /** Ends the columns made by {@link #split} and continues below the tallest. */
    public void join(Layout... cols) {
        endLine();
        int bottom = y;
        for (Layout c : cols) {
            c.end();
            bottom = Math.max(bottom, c.y);
        }
        y = bottom;
    }

    public int fullWidth() { return w0; }

    /** True when there's room for two columns of cards side by side (the full menu size). */
    public boolean wide() { return w0 >= 600; }

    /** For {@link #only}: the first card, whatever its title. */
    public static final String FIRST = "\u0000first";
    private java.util.Set<String> only;
    private int cards;
    /** Where the shown widgets go while a card that isn't wanted is built, and where the page was. */
    private List<Widget> kept;
    private int keptY;

    /** From here on only the cards with these titles are put on the page; none given means all of them. */
    public Layout only(String... titles) {
        only = titles.length == 0 ? null : java.util.Set.of(titles);
        cards = 0;
        return this;
    }

    /** Two equal columns when wide, else this layout twice (one column, top to bottom). Call {@link #join} after. */
    public Layout[] columns() { return wide() && only == null ? split(0.5f) : new Layout[]{this, this}; }

    public void card(String title) { card(title, null); }

    public void card(String title, String right) {
        endLine();
        if (card != null) end();
        cards++;
        if (only != null && !(title != null && only.contains(title)) && !(cards == 1 && only.contains(FIRST))) {
            kept = out;
            keptY = y;
            out = new ArrayList<>();
        }
        card = new Widgets.CardBg();
        card.plain = tight;
        cardTitle = title == null ? "" : title;
        cardRows = 0;
        cardFrom = out.size();
        card.x = x0;
        card.y = y;
        card.w = w0;
        cardTop = y;
        out.add(card);
        y += pad();
        if (title != null) add(new Widgets.Heading(title, right));
    }

    public void end() {
        endLine();
        if (card == null) return;
        if (filter != null && cardRows == 0) {   // nothing in it matches what's typed
            while (out.size() > cardFrom) out.remove(out.size() - 1);
            y = cardTop;
            card = null;
            back();
            return;
        }
        y += pad() - space();
        card.h = y - cardTop;
        card = null;
        y += gap(tight);
        back();
    }

    /** The room under a card. */
    static int gap(boolean tight) { return tight ? TIGHT_GAP : CARD_GAP; }

    /** Back on the page after a card that isn't wanted. */
    private void back() {
        if (kept == null) return;
        out = kept;
        y = keptY;
        kept = null;
    }

    /** Empty space that takes a grid slot. */
    public static final class Spacer extends Widget {
        public Spacer(int h) { super(h); }

        @Override public void render(Ctx c) {}
    }
}
