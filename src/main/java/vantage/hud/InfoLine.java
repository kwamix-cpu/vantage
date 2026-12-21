package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.compat.Gfx;
import vantage.ui.Theme;

/**
 * A one-line HUD element: a grey label and a value in the highlight colour, like "Speed 5.61 b/s".
 * The width follows a template of the longest value, so the panel doesn't twitch as numbers change.
 */
abstract class InfoLine extends HudModule {
    // 1.3.14: the same three text settings on every one-line element
    final vantage.config.BoolOption showLabel;
    final vantage.config.ChoiceOption labelCase;
    final vantage.config.ChoiceOption brackets;

    InfoLine(String id, String name, String description, int anchor, int offY) {
        this(id, name, description, anchor, -6, offY);
    }

    InfoLine(String id, String name, String description, int anchor, int offX, int offY) {
        super(id, name, description, false, anchor, offX, offY, true, 0);
        showLabel = own(new vantage.config.BoolOption("hud." + id + ".showLabel", "Show label", "The grey word in front of the value", true));
        labelCase = own(new vantage.config.ChoiceOption("hud." + id + ".labelCase", "Label style", "How the label is written", 0, "CAPITALS", "Normal", "lowercase"));
        brackets = own(new vantage.config.ChoiceOption("hud." + id + ".brackets", "Brackets", "Put the value in brackets", 0, "None", "[ value ]", "( value )", "< value >"));
    }

    /** The label as it's drawn, or "" for none. */
    private String shownLabel() {
        String l = showLabel.on() ? label() : "";
        if (l.isEmpty()) return l;
        return switch (labelCase.i()) {
            case 1 -> l;
            case 2 -> l.toLowerCase(java.util.Locale.ROOT);
            default -> l.toUpperCase(java.util.Locale.ROOT);
        };
    }

    private String wrap(String v) {
        return switch (brackets.i()) {
            case 1 -> "[" + v + "]";
            case 2 -> "(" + v + ")";
            case 3 -> "<" + v + ">";
            default -> v;
        };
    }

    /** The grey part in front, or "" for none. */
    abstract String label();

    /** The value now, or sample text in the menu preview. */
    abstract String value(boolean preview);

    /** The widest value this can show. */
    abstract String template();

    @Override public int width(Font f) {
        String l = shownLabel();
        return (l.isEmpty() ? 0 : Theme.width(f, l) + 5) + Theme.width(f, wrap(template())) + 12;
    }

    @Override public int height(Font f) { return 14; }

    @Override public boolean active() { return true; }

    /** The value shown in game, worked out at most once a tick (most are numbers formatted into text). */
    private String cached;
    private long cachedAt;

    private String shown(boolean preview) {
        if (preview) return value(true);
        long now = System.nanoTime();
        if (cached == null || now - cachedAt >= 50_000_000L) {
            cached = value(false);
            cachedAt = now;
        }
        return cached;
    }

    @Override public void draw(Gfx g, Font f, boolean p) {
        String l = shownLabel(), v = shown(p);
        if (v == null) v = "-";
        v = wrap(v);
        int lw = l.isEmpty() ? 0 : Theme.width(f, l) + 5;
        int w = Math.max(width(f), lw + Theme.width(f, v) + 12);
        panel(g, w, 14, false);
        if (!l.isEmpty()) text(g, f, l, 7, 3, dimCol());
        text(g, f, v, 7 + lw, 3, valueColor(p));
    }

    /** The value's colour: the element's colour unless a module colours it by what it shows. */
    int valueColor(boolean preview) { return highlight(); }
}
