package vantage.ui;

import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.config.Option;
import vantage.config.Prefs;
import vantage.config.TextOption;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import vantage.compat.Gfx;

/** The standard menu widgets. Every row is the same height family so pages line up. */
public final class Widgets {
    public static final int ROW = 30, SLIDER = 34, PAD = 8, COMPACT = 22, DENSE = 20;

    private Widgets() {}

    // ------------------------------------------------------------------ small controls (draw only)

    public static void switchKnob(Gfx g, int x, int y, float anim, boolean enabled) {
        int track = Theme.mix(Theme.OFF, Theme.accent(), anim);
        if (!enabled) track = Theme.CONTROL;
        Theme.pill(g, x, y, 24, 12, track);
        if (anim < 0.98f) Theme.pill(g, x, y, 24, 12, Theme.alpha(0xFFFFFF, Math.round(14 * (1 - anim))));
        int kx = x + 2 + Math.round(anim * 12);
        Theme.pill(g, kx, y + 2, 8, 8, enabled ? (anim > 0.5f ? Theme.onAccent() : Theme.LABEL) : Theme.DIM);
    }

    public static void button(Gfx g, Font f, int x, int y, int w, int h, String text, Theme.Icon icon,
                       boolean primary, boolean hot, boolean enabled) {
        if (enabled && primary) {
            Theme.box(g, x, y, w, h, hot ? Theme.lighten(Theme.accent()) : Theme.accent());
        } else {
            Theme.card(g, x, y, w, h, enabled && hot ? Theme.ROW_HOVER : Theme.CONTROL, enabled && hot);
        }
        // never spill out of the button: drop the icon, then shorten the text with "..."
        int room = w - 8;
        if (icon != null && !text.isEmpty() && Theme.width(f, text) + 11 > room) icon = null;
        if (Theme.width(f, text) > room) text = Theme.fit(f, text, room);
        int tw = Theme.width(f, text) + (icon == null ? 0 : text.isEmpty() ? 8 : 11);
        int tx = x + (w - tw) / 2;
        int col = !enabled ? Theme.DIM : primary ? Theme.onAccent() : Theme.TEXT;
        if (icon != null) {
            Theme.icon(g, icon, tx, y + (h - 8) / 2, col);
            tx += 11;
        }
        if (primary && enabled) Theme.textFlat(g, f, text, tx, y + (h - 8) / 2, col);   // a shadow behind dark letters only smudges them
        else Theme.text(g, f, text, tx, y + (h - 8) / 2, col);
    }

    /** The box of something to pick: the picked one has the theme's edge and tint, like a mod that's on. */
    static void chip(Gfx g, int x, int y, int w, int h, boolean on, boolean hot) {
        Theme.frame(g, x, y, w, h, on ? Theme.tint(Theme.accent(), 0x36) : hot ? Theme.ROW_HOVER : 0x0CFFFFFF, on ? Theme.accent() : hot ? Theme.BORDER_HOT : 0x12FFFFFF);
    }

    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<String> HEX = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();

    /** "#RRGGBB" for a colour, remembered: colour rows show the same few every frame. */
    public static String hex(int argb) {
        int rgb = argb & 0xFFFFFF;
        String s = HEX.get(rgb);
        if (s == null) {
            if (HEX.size() > 256) HEX.clear();   // dragging in the picker makes many
            s = String.format("#%06X", rgb);
            HEX.put(rgb, s);
        }
        return s;
    }

    /** Live text on menu pages is re-read this often instead of every frame (5 times a second). */
    static final long REFRESH_MS = 200;

    // ------------------------------------------------------------------ option rows

    /**
     * A shorter row for any option, for pages with several columns: the description moves into a tooltip
     * on the row instead of being written under the label.
     */
    public static Widget compact(Option<?> o) {
        Widget w = option(o);
        if (w instanceof LabelRow r) r.compact = true;
        return w;
    }

    /** A row for any option: label, description, and its control. */
    public static Widget option(Option<?> o) {
        // 1.3.4-beta.12: every setting row is the short kind; what it does shows when you point at it
        Widget w = row(o);
        if (w instanceof LabelRow r) r.compact = true;
        return w;
    }

    /** A switch that also runs something when it's flipped, like showing the settings that go with it. */
    public static Widget option(BoolOption o, Runnable changed) {
        Widget w = option(o);
        if (w instanceof BoolRow r) r.changed = changed;
        return w;
    }

    /** Like {@link #option}, but it says what it does when you point at it (the Connection settings do). */
    public static Widget described(Option<?> o) {
        Widget w = option(o);
        if (w instanceof LabelRow r) r.described = true;
        return w;
    }

    private static Widget row(Option<?> o) {
        // locked for everyone by the Vantage team (client.json): show what it's locked to instead of a control
        if (o.locked()) {
            InfoRow r = new InfoRow(o.label, "Locked by the Overglow team for now"
                    + (o.lockNote() != null ? ": " + o.lockNote() : "."),
                    () -> "Locked: " + shown(o), () -> Theme.DIM);
            r.editKey = "opt:" + o.id;
            r.described = true;   // why it can't be changed
            return r;
        }
        if (o instanceof BoolOption b) return new BoolRow(b);
        if (o instanceof IntOption i) return new SliderRow(i);
        if (o instanceof ChoiceOption ch) return ch.names == Face.NAMES ? new FontRow(ch) : new ChoiceRow(ch);
        if (o instanceof ColorOption co) return new ColorRow(co);
        if (o instanceof TextOption t) return new InfoRow(t.label, "", () -> t.get().isBlank() ? "Automatic" : t.get());
        throw new IllegalArgumentException("No row for " + o.getClass());
    }

    /** An option's value as text, for locked rows and the Staff page. */
    public static String shown(Option<?> o) {
        if (o instanceof BoolOption b) return b.on() ? "On" : "Off";
        if (o instanceof IntOption i) return i.text();
        if (o instanceof ChoiceOption ch) return ch.text();
        if (o instanceof ColorOption co) return (co.isAccent() ? "Accent" : hex(co.get())) + (co.opacity() < 100 ? " " + co.opacity() + "%" : "");
        return String.valueOf(o.get());
    }

    /** Shared drawing for label + description rows, with room on the right for a control. */
    abstract static class LabelRow extends Widget {
        final String label, desc;
        final Option<?> option;      // the setting it shows, may be null
        /** What the owner's menu edit mode offers for this row's label: "opt:id" to set it for everyone. */
        String editKey;
        int controlW;

        LabelRow(String label, String desc, Option<?> option, int h) {
            super(h);
            this.label = label;
            this.desc = desc == null ? "" : desc;
            this.option = option;
            this.editKey = option != null ? "opt:" + option.id : null;
        }

        java.util.List<String> lines = java.util.List.of();
        /** Description as a tooltip, not under the label: a shorter row (see {@link #compact}). */
        boolean compact;
        /** Whether {@link #desc} shows when you point at a compact row (1.3.14: only Connection and locked settings). */
        boolean described;

        /** A low row without its own outline, for {@link Layout#options}. */
        boolean dense;

        /** Whether it can be a low row: everything it says is on one line. */
        boolean low() { return compact || desc.isEmpty(); }

        /** How wide a dense row has to be to show its whole name and its control. */
        int needs(Font f) {
            sizeControl(f);
            return Theme.width(f, label) + PAD * 2 + controlW + 8;
        }

        /** The row behind the text. */
        void back(Ctx c, boolean hot) {
            hoverColor(c, Theme.ROW, Theme.ROW_HOVER);
            if (dense) {
                // no box of its own, so a page of settings isn't a wall of boxes; only the one you point at lights up
                if (hover > 0.02f) Theme.box(c.g, x, y, w, h, Theme.alpha(0xFFFFFF, Math.round(16 * hover)));
            } else Theme.box(c.g, x, y, w, h, Theme.alpha(0xFFFFFF, Math.round(9 + 14 * hover)));
        }

        /** Width of the control on the right, known once the font is. */
        void sizeControl(Font f) {}

        int textW() { return w - PAD * 2 - controlW - 8; }

        @Override public void measure(Font f) {
            sizeControl(f);
            if (compact) {
                lines = java.util.List.of();
                h = dense ? DENSE : COMPACT;
                return;
            }
            lines = Theme.wrap(f, desc, textW());
            h = Math.max(ROW, lines.isEmpty() ? ROW : 17 + lines.size() * 10 + 4);
        }

        @Override public String words() { return label + " " + desc; }

        /** Where the name starts: after a control on the left. */
        int textAt() { return PAD; }

        void drawFrame(Ctx c) {
            back(c, hover > 0.5f);
            MenuEdits.key(editKey);
            Theme.text(c.g, c.font, Theme.fit(c.font, label, textW()), x + textAt(), y + (lines.isEmpty() ? (h - 8) / 2 : 6), Theme.TEXT);
            MenuEdits.key(null);
            for (int i = 0; i < lines.size(); i++) Theme.text(c.g, c.font, lines.get(i), x + PAD, y + 17 + i * 10, Theme.DIM);
        }

        @Override public String tooltip(Ctx c) {
            return compact && described && !desc.isEmpty() ? desc : null;
        }
    }

    static final class BoolRow extends LabelRow {
        final BoolOption o;
        Runnable changed;
        float anim;

        /** The settings that go with it are folded under it, with a gear on the right to show them. Null for none. */
        Runnable unfold;
        boolean open;

        /** In a low row the switch is in front of the name. */
        @Override int textAt() { return dense ? PAD + 32 : PAD; }

        @Override int textW() { return dense ? w - textAt() - (unfold != null ? 26 : 4) : super.textW(); }

        @Override int needs(Font f) { return dense ? PAD + 32 + Theme.width(f, label) + (unfold != null ? 26 : 4) : super.needs(f); }

        private boolean overGear(Ctx c) { return unfold != null && o.on() && Theme.inside(c.mx, c.my, x + w - 24, y, 24, h); }

        BoolRow(BoolOption o) {
            super(o.label, o.description, o, ROW);
            this.o = o;
            this.controlW = 24;
            this.anim = o.on() ? 1 : 0;
        }

        @Override public void render(Ctx c) {
            drawFrame(c);
            float target = o.on() ? 1 : 0;
            anim = Prefs.Appearance.ANIMATIONS.on() ? anim + (target - anim) * Math.min(1f, c.dt * 16f) : target;
            switchKnob(c.g, dense ? x + PAD : x + w - PAD - 24, y + (h - 12) / 2, anim, true);
            if (unfold != null && o.on()) Theme.icon(c.g, open ? Theme.Icon.UP : Theme.Icon.GEAR, x + w - 16, y + (h - 8) / 2, overGear(c) || open ? Theme.TEXT : Theme.LABEL);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            if (overGear(c)) { clickSound(); unfold.run(); return true; }
            boolean was = o.on();
            o.toggle();
            clickSound();
            if (changed != null && o.on() != was) changed.run();
            return true;
        }
    }

    /** A slider's track, filled up to a share of it. */
    private static void track(Gfx g, int x, int y, int w, float share, boolean hot) {
        Theme.pill(g, x, y, w, 4, Theme.OFF);
        int fill = Math.round(share * w), end = Theme.mix(Theme.accent(), Theme.accent2(), share);
        // the filled part runs from the accent into violet, ending in a white knob with an accent ring
        if (fill > 0) Theme.gradientPill(g, x, y, Math.max(4, fill), 4, Theme.accent(), end);
        int kx = x + fill;
        if (hot) Theme.pill(g, kx - 6, y - 4, 12, 12, Theme.tint(Theme.accent(), 60));
        Theme.pill(g, kx - 4, y - 2, 8, 8, end);
        Theme.pill(g, kx - 3, y - 1, 6, 6, hot ? 0xFFFFFFFF : 0xFFE6ECF5);
    }

    static final class SliderRow extends LabelRow {
        final IntOption o;
        boolean dragging;

        SliderRow(IntOption o) {
            super(o.label, o.description, o, SLIDER);
            this.o = o;
            this.controlW = 0;
        }

        @Override public void measure(Font f) {
            lines = compact ? java.util.List.of() : Theme.wrap(f, desc, w - PAD * 2 - 60);
            h = trackY0() + (compact ? 9 : 12);
            if (!dense) return;
            // all on one line: the name, the track, the value
            h = DENSE;
            valueW = valueWidth(f);
            denseTrack = Math.max(TRACK, Math.min(w / 2, w - Theme.width(f, label) - valueW - PAD * 2 - 22));
        }

        private static final int TRACK = 40;
        private int valueW, denseTrack;

        private int valueWidth(Font f) {
            return Math.max(Theme.width(f, o.text()), Math.max(Theme.width(f, o.text(o.min)), Theme.width(f, o.text(o.max))));
        }

        @Override int needs(Font f) { return Theme.width(f, label) + PAD * 2 + 22 + TRACK + valueWidth(f); }

        int trackY0() { return dense ? DENSE / 2 - 2 : compact ? 18 : 17 + lines.size() * 10 + (lines.isEmpty() ? 5 : 6); }

        int trackX() { return dense ? x + w - PAD - denseTrack : x + PAD; }
        int trackW() { return dense ? denseTrack : w - PAD * 2; }

        private int textY() { return y + (dense ? (h - 8) / 2 : 6); }

        @Override public void render(Ctx c) {
            back(c, hover > 0.5f || dragging);
            String v = o.text();
            Theme.text(c.g, c.font, Theme.fit(c.font, label, (dense ? trackX() - 12 : x + w - PAD) - Theme.width(c.font, v) - 6 - (x + PAD)), x + PAD, textY(), Theme.TEXT);
            for (int i = 0; i < lines.size(); i++) Theme.text(c.g, c.font, lines.get(i), x + PAD, y + 17 + i * 10, Theme.DIM);
            Theme.right(c.g, c.font, v, dense ? trackX() - 12 : x + w - PAD, textY(), dense ? Theme.LABEL : Theme.TEXT);
            int ty = y + trackY0();
            track(c.g, trackX(), ty, trackW(), (o.i() - o.min) / (float) Math.max(1, o.max - o.min), dragging || over(c));
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            if (dense ? c.mx < trackX() - 6 : c.my < y + trackY0() - 6) return true;
            dragging = true;
            drag(c);
            return true;
        }

        @Override public void drag(Ctx c) {
            if (!dragging) return;
            double f = Math.max(0, Math.min(1, (c.mx - trackX()) / (double) trackW()));
            int v = (int) Math.round(f * (o.max - o.min) / o.step) * o.step + o.min;
            o.set(v);
        }

        @Override public void release(Ctx c) { dragging = false; }

        @Override public String tooltip(Ctx c) {
            return compact && described && !dragging && !desc.isEmpty() ? desc : null;
        }
    }

    static class ChoiceRow extends LabelRow {
        final ChoiceOption o;

        ChoiceRow(ChoiceOption o) {
            super(o.label, o.description, o, ROW);
            this.o = o;
        }

        @Override void sizeControl(Font f) {
            int longest = 0;
            for (String n : o.names) longest = Math.max(longest, Theme.width(f, n));
            controlW = Math.min(w / 2, Math.max(dense ? 110 : 0, longest + 34));
        }

        @Override public void render(Ctx c) {
            drawFrame(c);
            int bx = x + w - PAD - controlW, by = y + (h - 16) / 2;
            boolean hot = Theme.inside(c.mx, c.my, bx, by, controlW, 16);
            if (!dense) Theme.card(c.g, bx, by, controlW, 16, hot ? Theme.ROW_HOVER : Theme.CONTROL, hot);
            boolean left = hot && c.mx < bx + controlW / 3.0;
            Theme.icon(c.g, Theme.Icon.LEFT, bx + 3, by + 4, left ? Theme.TEXT : Theme.accentSoft());
            Theme.icon(c.g, Theme.Icon.RIGHT, bx + controlW - 11, by + 4, hot && !left ? Theme.TEXT : Theme.accentSoft());
            value(c, bx + controlW / 2, by + 4);
        }

        void value(Ctx c, int cx, int ty) { Theme.centered(c.g, c.font, Theme.fit(c.font, o.text(), controlW - 24), cx, ty, Theme.TEXT); }

        @Override public boolean click(Ctx c, int button) {
            int bx = x + w - PAD - controlW;
            boolean back = button == 1 || (button == 0 && c.mx < bx + controlW / 3.0 && c.mx >= bx);
            if (button != 0 && button != 1) return false;
            if (back) o.previous(); else o.next();
            clickSound();
            return true;
        }
    }

    /** Picks a font: its name is written in it, and clicking the name lists them all. */
    static final class FontRow extends ChoiceRow {
        FontRow(ChoiceOption o) { super(o); }

        @Override void value(Ctx c, int cx, int ty) { Face.with(o.i(), () -> Theme.centered(c.g, c.font, o.text(), cx, ty, Theme.TEXT)); }

        @Override public boolean click(Ctx c, int button) {
            int bx = x + w - PAD - controlW;
            if (button != 0 || c.mx < bx + 14 || c.mx >= bx + controlW - 14) return super.click(c, button);
            c.screen.openPopover(new FontPopover(o, bx + controlW, c.screen.screenY(y + (h - 16) / 2 + 18)));
            clickSound();
            return true;
        }
    }

    /** Every font, each name in its own letters. */
    static final class FontPopover extends Widget {
        private static final int LINE = 15;
        final ChoiceOption o;

        FontPopover(ChoiceOption o, int rightX, int topY) {
            super(0);
            this.o = o;
            this.w = 124;
            this.h = o.names.length * LINE + 6;
            this.x = rightX - w;
            this.y = topY;
        }

        private int at(Ctx c) { return Theme.inside(c.mx, c.my, x + 3, y + 3, w - 6, o.names.length * LINE) ? (int) (c.my - y - 3) / LINE : -1; }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, Theme.POPUP, Theme.LINE);
            int hot = at(c);
            for (int i = 0; i < o.names.length; i++) {
                int yy = y + 3 + i * LINE;
                boolean on = o.i() == i;
                if (on || hot == i) Theme.box(c.g, x + 3, yy, w - 6, LINE - 1, on ? Theme.tint(Theme.accent(), 0x38) : 0x14FFFFFF);
                String name = o.names[i];
                int color = on || hot == i ? Theme.TEXT : Theme.LABEL;
                Face.with(i, () -> Theme.text(c.g, c.font, name, x + 10, yy + 3, color));
                if (on) Theme.icon(c.g, Theme.Icon.CHECK, x + w - 15, yy + 3, Theme.accentSoft());
            }
        }

        @Override public boolean click(Ctx c, int button) {
            int i = at(c);
            if (button != 0 || i < 0) return true;
            o.set(i);
            clickSound();
            c.screen.closePopover();
            return true;
        }
    }

    static final class ColorRow extends LabelRow {
        final ColorOption o;

        ColorRow(ColorOption o) {
            super(o.label, o.description, o, ROW);
            this.o = o;
            this.controlW = 94;   // "Light blue 50%"
        }

        @Override public void render(Ctx c) {
            drawFrame(c);
            int bx = x + w - PAD - controlW, by = y + (h - 16) / 2;
            boolean hot = Theme.inside(c.mx, c.my, bx, by, controlW, 16);
            if (!dense) Theme.card(c.g, bx, by, controlW, 16, hot ? Theme.ROW_HOVER : Theme.CONTROL, hot);
            else if (hot) Theme.box(c.g, bx, by, controlW, 16, 0x14FFFFFF);
            if (dense) Theme.box(c.g, bx + 2, by + 2, 12, 12, 0x60FFFFFF);
            Theme.swatch(c.g, bx + 3, by + 3, 10, 10, o.argb());
            String name = o.isAccent() ? "Accent" : ColorNames.of(o.argb()), solid = o.opacity() < 100 ? " " + o.opacity() + "%" : "";
            Theme.text(c.g, c.font, Theme.fit(c.font, name, controlW - 19 - Theme.width(c.font, solid)) + solid, bx + 17, by + 4, Theme.LABEL);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            int bx = x + w - PAD - controlW, by = y + (h - 16) / 2;
            c.screen.openPopover(new ColorPopover(o, bx + controlW, c.screen.screenY(by + 18)));
            clickSound();
            return true;
        }
    }

    /**
     * Colour picker that opens under a colour row: a grid of quick swatches, then a saturation and
     * brightness square and a hue bar for any colour, and for a setting how solid the colour is. Swatches pick
     * and close; drag in the square or a bar to fine-tune, and the colour changes live.
     */
    public static final class ColorPopover extends Widget {
        private final java.util.function.IntSupplier argb;
        private final java.util.function.IntConsumer set;
        private final boolean allowAccent;
        private final java.util.function.BooleanSupplier accent;
        /** The setting whose opacity the last bar changes, or null: capes, roles and the like only take solid colours. */
        private final ColorOption solid;
        static final int CELL = 14, COLS = 8, SV_H = 52, HUE_H = 8, SOLID_H = 24;
        /** The picker's own hue, saturation and brightness, so the hue survives greys. */
        float hue, sat, val;
        /** 0 nothing, 1 dragging in the square, 2 dragging the hue bar, 3 dragging the opacity bar. */
        int dragging;

        public ColorPopover(ColorOption o, int rightX, int topY) {
            this(o::argb, o::pick, o.allowAccent, o::isAccent, o, rightX, topY);
        }

        /** For a colour that isn't a setting. */
        public ColorPopover(java.util.function.IntSupplier argb, java.util.function.IntConsumer set, int rightX, int topY) {
            this(argb, set, false, () -> false, null, rightX, topY);
        }

        private ColorPopover(java.util.function.IntSupplier argb, java.util.function.IntConsumer set, boolean allowAccent, java.util.function.BooleanSupplier accent, ColorOption solid, int rightX, int topY) {
            super(0);
            this.solid = solid;
            this.argb = argb;
            this.set = set;
            this.allowAccent = allowAccent;
            this.accent = accent;
            int n = Theme.PALETTE.length;
            this.w = COLS * (CELL + 3) + 9;
            this.h = ((n + COLS - 1) / COLS) * (CELL + 3) + 9 + (allowAccent ? 18 : 0) + SV_H + HUE_H + 22 + (solid != null ? SOLID_H : 0);
            this.x = rightX - w;
            this.y = topY;
            float[] hsv = toHsv(argb.getAsInt());
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
        }

        int gridTop() { return y + 5 + (allowAccent ? 18 : 0); }

        int svTop() { return gridTop() + ((Theme.PALETTE.length + COLS - 1) / COLS) * (CELL + 3) + 2; }

        int hueTop() { return svTop() + SV_H + 4; }

        int solidTop() { return hueTop() + HUE_H + 16; }

        int innerX() { return x + 5; }

        int innerW() { return w - 10; }

        @Override public void render(Ctx c) {
            Theme.frame(c.g, x, y, w, h, Theme.POPUP, Theme.LINE);
            int yy = y + 5;
            if (allowAccent) {
                boolean sel = accent.getAsBoolean();
                boolean hot = Theme.inside(c.mx, c.my, x + 5, yy, w - 10, 14);
                Theme.box(c.g, x + 5, yy, w - 10, 14, sel ? Theme.accent() : hot ? Theme.ROW_HOVER : Theme.ROW);
                Theme.centered(c.g, c.font, "Follow accent colour", x + w / 2, yy + 3, Theme.TEXT);
                yy += 18;
            }
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                int cx = x + 5 + (i % COLS) * (CELL + 3), cy = yy + (i / COLS) * (CELL + 3);
                boolean sel = !accent.getAsBoolean() && (argb.getAsInt() | 0xFF000000) == Theme.PALETTE[i];
                boolean hot = Theme.inside(c.mx, c.my, cx, cy, CELL, CELL);
                if (sel || hot) Theme.box(c.g, cx - 1, cy - 1, CELL + 2, CELL + 2, sel ? Theme.TEXT : Theme.LABEL);
                Theme.box(c.g, cx, cy, CELL, CELL, Theme.PALETTE[i]);
            }

            // saturation (left to right) and brightness (top to bottom) for the current hue
            int sx = innerX(), sy = svTop(), sw = innerW();
            for (int i = 0; i < sw; i++) {
                int top = fromHsv(hue, i / (float) (sw - 1), 1f);
                c.g.fillGradient(sx + i, sy, sx + i + 1, sy + SV_H, top, 0xFF000000);
            }
            int px = sx + Math.round(sat * (sw - 1)), py = sy + Math.round((1f - val) * (SV_H - 1));
            c.g.outline(px - 2, py - 2, 5, 5, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);

            // hue bar
            int hy = hueTop();
            for (int i = 0; i < sw; i++) c.g.fill(sx + i, hy, sx + i + 1, hy + HUE_H, fromHsv(i / (float) sw, 1f, 1f));
            int hx = sx + Math.round(hue * (sw - 1));
            c.g.fill(hx - 1, hy - 1, hx + 2, hy + HUE_H + 1, 0xFFFFFFFF);
            c.g.fill(hx, hy, hx + 1, hy + HUE_H, 0xFF000000);

            // how solid it is: from see-through to the full colour
            if (solid != null) {
                int oy = solidTop(), rgb = argb.getAsInt(), pct = solid.opacity();
                Theme.text(c.g, c.font, "Opacity", sx, oy - 11, Theme.LABEL);
                Theme.right(c.g, c.font, pct + "%", sx + sw, oy - 11, Theme.TEXT);
                for (int i = 0; i < sw; i += HUE_H / 2)
                    for (int j = 0; j < 2; j++)
                        c.g.fill(sx + i, oy + j * HUE_H / 2, sx + Math.min(sw, i + HUE_H / 2), oy + (j + 1) * HUE_H / 2, (i / (HUE_H / 2) + j) % 2 == 0 ? 0xFFC3CAD6 : 0xFF5B6473);
                for (int i = 0; i < sw; i++) c.g.fill(sx + i, oy, sx + i + 1, oy + HUE_H, Theme.alpha(rgb, Math.round(255f * i / (sw - 1))));
                int ox = sx + Math.round(pct / 100f * (sw - 1));
                c.g.fill(ox - 1, oy - 1, ox + 2, oy + HUE_H + 1, 0xFFFFFFFF);
                c.g.fill(ox, oy, ox + 1, oy + HUE_H, 0xFF000000);
            }

            // the picked colour, its name, and small its code for who wants it
            int by = hy + HUE_H + 4 + (solid != null ? SOLID_H : 0);
            Theme.swatch(c.g, sx, by, 12, 12, argb.getAsInt());
            Theme.text(c.g, c.font, ColorNames.of(argb.getAsInt()), sx + 16, by + 2, Theme.TEXT);
            String code = hex(argb.getAsInt());
            Theme.small(c.g, c.font, code, sx + sw - 36, by + 4, Theme.DIM);
        }

        @Override public boolean click(Ctx c, int button) {
            int yy = y + 5;
            if (allowAccent) {
                if (Theme.inside(c.mx, c.my, x + 5, yy, w - 10, 14)) { set.accept(ColorOption.ACCENT); c.screen.closePopover(); clickSound(); return true; }
                yy += 18;
            }
            for (int i = 0; i < Theme.PALETTE.length; i++) {
                int cx = x + 5 + (i % COLS) * (CELL + 3), cy = yy + (i / COLS) * (CELL + 3);
                if (Theme.inside(c.mx, c.my, cx, cy, CELL, CELL)) {
                    set.accept(Theme.PALETTE[i]);
                    c.screen.closePopover();
                    clickSound();
                    return true;
                }
            }
            if (Theme.inside(c.mx, c.my, innerX(), svTop(), innerW(), SV_H)) dragging = 1;
            else if (Theme.inside(c.mx, c.my, innerX(), hueTop() - 2, innerW(), HUE_H + 4)) dragging = 2;
            else if (solid != null && Theme.inside(c.mx, c.my, innerX(), solidTop() - 2, innerW(), HUE_H + 4)) dragging = 3;
            drag(c);
            return true;
        }

        @Override public void drag(Ctx c) {
            if (dragging == 0) return;
            float fx = Math.max(0f, Math.min(1f, (c.mx - innerX()) / (float) (innerW() - 1)));
            if (dragging == 3) {
                solid.opacity(Math.round(fx * 100));
                return;
            }
            if (dragging == 1) {
                sat = fx;
                val = 1f - Math.max(0f, Math.min(1f, (c.my - svTop()) / (float) (SV_H - 1)));
            } else {
                hue = Math.min(fx, 0.999f);
            }
            set.accept(fromHsv(hue, sat, val));
        }

        @Override public void release(Ctx c) { dragging = 0; }

        /** ARGB (opaque) from hue, saturation and brightness, each 0..1. */
        static int fromHsv(float h, float s, float v) {
            float hh = (h - (float) Math.floor(h)) * 6f;
            int i = (int) hh;
            float f = hh - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
            float r, g, b;
            switch (i) {
                case 0 -> { r = v; g = t; b = p; }
                case 1 -> { r = q; g = v; b = p; }
                case 2 -> { r = p; g = v; b = t; }
                case 3 -> { r = p; g = q; b = v; }
                case 4 -> { r = t; g = p; b = v; }
                default -> { r = v; g = p; b = q; }
            }
            return 0xFF000000 | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
        }

        /** Hue, saturation and brightness (0..1) of an ARGB colour. */
        static float[] toHsv(int argb) {
            float r = ((argb >> 16) & 255) / 255f, g = ((argb >> 8) & 255) / 255f, b = (argb & 255) / 255f;
            float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
            float h = 0f;
            if (d > 0) {
                if (max == r) h = ((g - b) / d) % 6f;
                else if (max == g) h = (b - r) / d + 2f;
                else h = (r - g) / d + 4f;
                h /= 6f;
                if (h < 0) h += 1f;
            }
            return new float[]{h, max == 0 ? 0f : d / max, max};
        }
    }

    // ------------------------------------------------------------------ other rows

    /** Label, description, and a value on the right. */
    public static final class InfoRow extends LabelRow {
        final Supplier<String> value;
        final Supplier<Integer> color;

        public InfoRow(String label, String desc, Supplier<String> value) { this(label, desc, value, () -> Theme.LABEL); }

        public InfoRow(String label, String desc, Supplier<String> value, Supplier<Integer> color) {
            super(label, desc, null, ROW);
            this.value = value;
            this.color = color;
        }

        @Override void sizeControl(Font f) {
            controlW = Math.min(w / 2, Math.max(60, Theme.width(f, value.get()) + 4));
        }

        @Override public void render(Ctx c) {
            drawFrame(c);
            Theme.right(c.g, c.font, Theme.fit(c.font, value.get(), controlW + 16), x + w - PAD, y + (h - 8) / 2, color.get());
        }
    }

    /** A switch for a setting that isn't one of Vantage's options. What it does shows when you point at it. */
    public static final class SwitchRow extends LabelRow {
        final BooleanSupplier on;
        final Runnable flip;
        float anim;

        public SwitchRow(String label, String desc, BooleanSupplier on, Runnable flip) {
            super(label, desc, null, ROW);
            this.on = on;
            this.flip = flip;
            compact = described = true;
            controlW = 24;
            anim = on.getAsBoolean() ? 1 : 0;
        }

        @Override int textAt() { return dense ? PAD + 32 : PAD; }

        @Override int textW() { return dense ? w - textAt() - 4 : super.textW(); }

        @Override public void render(Ctx c) {
            drawFrame(c);
            float target = on.getAsBoolean() ? 1 : 0;
            anim = Prefs.Appearance.ANIMATIONS.on() ? anim + (target - anim) * Math.min(1f, c.dt * 16f) : target;
            switchKnob(c.g, dense ? x + PAD : x + w - PAD - 24, y + (h - 12) / 2, anim, true);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            clickSound();
            flip.run();
            return true;
        }
    }

    /** A slider for a setting that isn't one of Vantage's options. The value is used when you let go. */
    public static final class NumberRow extends LabelRow {
        final Supplier<Float> share;
        final Supplier<String> text;
        final java.util.function.DoubleConsumer show;
        final Runnable use;
        boolean dragging;

        public NumberRow(String label, String desc, Supplier<Float> share, Supplier<String> text, java.util.function.DoubleConsumer show, Runnable use) {
            super(label, desc, null, SLIDER);
            this.share = share;
            this.text = text;
            this.show = show;
            this.use = use;
            compact = described = true;
        }

        private java.util.function.IntConsumer nudge;

        /** With a - and a + for one step at a time. */
        public NumberRow nudge(java.util.function.IntConsumer by) { nudge = by; return this; }

        private static final int NUDGE = 12;

        /** -1 on the -, 1 on the +, else 0. */
        private int nudgeAt(Ctx c) {
            if (nudge == null || c.my < y + 3 || c.my >= y + 15) return 0;
            int right = x + w - PAD + 3;
            return c.mx >= right - NUDGE && c.mx < right ? 1 : c.mx >= right - NUDGE * 2 && c.mx < right - NUDGE ? -1 : 0;
        }

        @Override public void measure(Font f) { h = 27; }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, hoverColor(c, Theme.ROW, Theme.ROW_HOVER), hover > 0.5f || dragging);
            String v = text.get();
            int end = x + w - PAD - (nudge == null ? 0 : NUDGE * 2);
            Theme.text(c.g, c.font, Theme.fit(c.font, label, end - x - PAD * 2 - Theme.width(c.font, v)), x + PAD, y + 6, Theme.TEXT);
            Theme.right(c.g, c.font, v, end, y + 6, Theme.TEXT);
            if (nudge != null) {
                int hot = nudgeAt(c), right = x + w - PAD + 3;
                Theme.centered(c.g, c.font, "-", right - NUDGE - NUDGE / 2, y + 6, hot < 0 ? Theme.accentSoft() : Theme.LABEL);
                Theme.centered(c.g, c.font, "+", right - NUDGE / 2, y + 6, hot > 0 ? Theme.accentSoft() : Theme.LABEL);
            }
            track(c.g, x + PAD, y + 18, w - PAD * 2, share.get(), dragging || over(c));
        }

        @Override public boolean click(Ctx c, int button) {
            if (button != 0) return false;
            int by = nudgeAt(c);
            if (by != 0) { clickSound(); nudge.accept(by); use.run(); return true; }
            if (c.my < y + 12) return true;
            dragging = true;
            drag(c);
            return true;
        }

        @Override public void drag(Ctx c) {
            if (dragging) show.accept(Math.max(0, Math.min(1, (c.mx - x - PAD) / (double) (w - PAD * 2))));
        }

        @Override public void release(Ctx c) {
            if (dragging) use.run();
            dragging = false;
        }

        @Override public String tooltip(Ctx c) { return dragging || desc.isEmpty() ? null : desc; }
    }

    /** A setting that isn't Vantage's own (the game's), as "< value >": left click for the next, right click for the one before. */
    public static final class CycleRow extends LabelRow {
        final Supplier<String> value;
        final java.util.function.IntConsumer step;

        /** With what it does, for when you point at it. */
        public CycleRow(String label, String desc, Supplier<String> value, java.util.function.IntConsumer step) {
            super(label, desc, null, ROW);
            this.value = value;
            this.step = step;
            compact = described = true;
            controlW = 116;
        }

        public CycleRow(String label, Supplier<String> value, java.util.function.IntConsumer step) {
            super(label, "", null, ROW);
            this.compact = true;
            this.value = value;
            this.step = step;
            this.controlW = 96;
        }

        private int boxX() { return x + w - PAD - controlW; }

        @Override public void render(Ctx c) {
            drawFrame(c);
            int bx = boxX(), by = y + (h - 14) / 2;
            boolean hot = Theme.inside(c.mx, c.my, bx, by, controlW, 14);
            Theme.frame(c.g, bx, by, controlW, 14, hot ? Theme.ROW_HOVER : Theme.CONTROL, hot ? Theme.BORDER_HOT : Theme.BORDER);
            Theme.text(c.g, c.font, "<", bx + 5, by + 3, Theme.DIM);
            Theme.text(c.g, c.font, ">", bx + controlW - 10, by + 3, Theme.DIM);
            Theme.centered(c.g, c.font, Theme.fit(c.font, value.get(), controlW - 24), bx + controlW / 2, by + 3, Theme.TEXT);
        }

        @Override public boolean click(Ctx c, int button) {
            if (button > 1) return false;
            step.accept(button == 1 || c.mx < boxX() + 16 && c.mx >= boxX() ? -1 : 1);
            clickSound();
            return true;
        }
    }

    /** Label, description and a button. */
    public static final class ActionRow extends LabelRow {
        final String button;
        final Runnable action;
        final boolean primary;

        public ActionRow(String label, String desc, String button, boolean primary, Runnable action) {
            super(label, desc, null, ROW);
            this.button = button;
            this.action = action;
            this.primary = primary;
        }

        /** What the owner's menu edit mode hides this row by. */
        public ActionRow key(String k) {
            editKey = k;
            return this;
        }

        int bw(Font f) { return Math.max(56, Theme.width(f, button) + 16); }

        @Override void sizeControl(Font f) { controlW = bw(f); }

        @Override public void render(Ctx c) {
            drawFrame(c);
            int bx = x + w - PAD - controlW, by = y + (h - 16) / 2;
            button(c.g, c.font, bx, by, controlW, 16, button, null, primary, Theme.inside(c.mx, c.my, bx, by, controlW, 16), true);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0) return false;
            int bx = x + w - PAD - bw(c.font), by = y + (h - 16) / 2;
            if (!Theme.inside(c.mx, c.my, bx, by, bw(c.font), 16)) return false;
            clickSound();
            action.run();
            return true;
        }
    }

    /** A plain button. */
    public static final class Button extends Widget {
        final Supplier<String> text;
        final Theme.Icon icon;
        final boolean primary;
        final BooleanSupplier enabled;
        final Runnable action;

        public Button(String text, Theme.Icon icon, boolean primary, Runnable action) {
            this(() -> text, icon, primary, () -> true, action);
        }

        public Button(Supplier<String> text, Theme.Icon icon, boolean primary, BooleanSupplier enabled, Runnable action) {
            super(18);
            this.text = text;
            this.icon = icon;
            this.primary = primary;
            this.enabled = enabled;
            this.action = action;
        }

        @Override public void render(Ctx c) {
            button(c.g, c.font, x, y, w, h, text.get(), icon, primary, over(c), enabled.getAsBoolean());
        }

        @Override public boolean click(Ctx c, int b) {
            if (b != 0 || !enabled.getAsBoolean()) return false;
            clickSound();
            action.run();
            return true;
        }

        /** The whole label when it had to be shortened to fit. */
        @Override public String tooltip(Ctx c) {
            String t = text.get();
            return Theme.width(c.font, t) + (icon != null ? 11 : 0) > w - 8 ? t : null;
        }
    }

    /** Small heading text inside a card. */
    public static final class Heading extends Widget {
        final String text;
        final String right;

        public Heading(String text, String right) {
            super(18);
            this.text = text;
            this.right = right;
        }

        @Override public void render(Ctx c) {
            // the title in capitals, like the replay viewer's panels, with a short accent underline
            String t = Face.smooth() ? MenuEdits.t(text) : MenuEdits.upper(text);
            int tw = Theme.width(c.font, t);
            if (right != null) {
                String r = Theme.fit(c.font, right, Math.max(0, w - tw - 16));
                if (!r.isEmpty()) Theme.small(c.g, c.font, r, x + w - 2 - Math.round(Theme.width(c.font, r) * Theme.smallScale(c.g)), y + 5, Theme.DIM);
            }
            MenuEdits.key(MenuEdits.page == null ? null : "card:" + MenuEdits.page + "/" + text);
            Theme.text(c.g, c.font, t, x + 1, y + 4, Theme.TEXT);
            MenuEdits.key(null);
            if (!Face.smooth()) Theme.gradientBox(c.g, x + 1, y + 14, Math.min(tw, 24), 1, Theme.accent(), Theme.tint(Theme.accent2(), 0));
        }
    }

    /** A line of dim text. */
    public static final class Note extends Widget {
        final Supplier<String> text;

        public Note(Supplier<String> text) {
            super(12);
            this.text = text;
        }

        @Override public void measure(Font f) {
            h = Math.max(1, Theme.wrap(f, text.get(), w - 4).size()) * 10 + 4;
        }

        /** The text, asked for again at most every REFRESH_MS: some notes are worked out from every saved fight. */
        private String shown;
        private long shownAt;

        @Override public void render(Ctx c) {
            long now = System.currentTimeMillis();
            if (shown == null || now - shownAt >= REFRESH_MS || now < shownAt) {
                shown = text.get();
                shownAt = now;
            }
            java.util.List<String> lines = Theme.wrap(c.font, shown, w - 4);
            for (int i = 0; i < lines.size() && i * 10 < h; i++) Theme.text(c.g, c.font, lines.get(i), x + 2, y + 2 + i * 10, Theme.DIM);
        }
    }

    /** The background of a card; drawn behind the widgets that follow it. */
    public static final class CardBg extends Widget {
        public CardBg() { super(0); }

        @Override public void render(Ctx c) {
            // each section is a panel on the page; the rows in it have no box of their own (2.0.0)
            Theme.frame(c.g, x, y, w, h, CARD_FILL, 0x14FFFFFF);
        }

        /** Whether the cards around it are close together, as on pages of settings. */
        boolean tight;

        static final int CARD_FILL = 0x0EBFD6F5;
    }

    /** Behind the settings folded out under a switch. */
    static final class Inset extends Widget {
        Inset() { super(0); }

        @Override public void render(Ctx c) { Theme.box(c.g, x, y, w, h, 0x10FFFFFF); }
    }

    /** A 3 x 2 grid of label / value cells with a title, like the fight summary. */
    public static final class StatGrid extends Widget {
        final String title;
        final Supplier<String[]> cells;   // label, value, label, value, ...
        final int[] colors;
        private int cols = 3;
        /** The cells, asked for again at most every REFRESH_MS: some grids add up every saved fight. */
        private String[] shown;
        private long shownAt;

        /** Cells per row (3 unless set): wide pages use more so long grids take fewer rows. */
        public StatGrid cols(int n) { cols = Math.max(1, n); return this; }

        public StatGrid(String title, Supplier<String[]> cells, int... colors) {
            super(70);
            this.title = title;
            this.cells = cells;
            this.colors = colors;
        }

        /** Tall enough for every row of cells: 3 per row, 22 high, under the title. */
        @Override public void measure(Font f) {
            String[] cl = cells.get();
            int rows = Math.max(1, (cl.length / 2 + cols - 1) / cols);
            h = 25 + rows * 22 + 2;
        }

        @Override public void render(Ctx c) {
            Theme.card(c.g, x, y, w, h, Theme.ROW, false);
            Theme.text(c.g, c.font, Face.smooth() ? MenuEdits.t(title) : MenuEdits.upper(title), x + PAD, y + 7, Theme.TEXT);
            Theme.hline(c.g, x + 1, x + w - 1, y + 19, Theme.LINE);
            long now = System.currentTimeMillis();
            if (shown == null || now - shownAt >= REFRESH_MS || now < shownAt) {
                shown = cells.get();
                shownAt = now;
            }
            String[] cl = shown;
            int colW = (w - 8) / cols;
            for (int i = 0; i * 2 + 1 < cl.length; i++) {
                int col = i % cols, row = i / cols;
                int cx0 = x + 4 + col * colW, yy = y + 25 + row * 22;
                Theme.text(c.g, c.font, Theme.fit(c.font, cl[i * 2], colW - 8), cx0 + 4, yy, Theme.DIM);
                int color = i < colors.length && colors[i] != 0 ? colors[i] : Theme.TEXT;
                Theme.text(c.g, c.font, Theme.fit(c.font, cl[i * 2 + 1], colW - 8), cx0 + 4, yy + 10, color);
            }
        }
    }

    /** Selectable chips (filters, segments). */
    public static final class Chips extends Widget {
        final String[] names;
        final java.util.function.IntSupplier selected;
        final java.util.function.IntConsumer choose;

        public Chips(String[] names, java.util.function.IntSupplier selected, java.util.function.IntConsumer choose) {
            super(16);
            this.names = names;
            this.selected = selected;
            this.choose = choose;
        }

        /** Each chip's offset from x and y; worked out for the width the layout gives. */
        private int[] ox = new int[0], oy = new int[0];
        private int laidW = -1;

        /** Lays the chips out left to right, starting a new line when the next one wouldn't fit. */
        private void lay(Font f) {
            if (laidW == w && ox.length == names.length) return;
            laidW = w;
            ox = new int[names.length];
            oy = new int[names.length];
            int xx = 0, line = 0;
            for (int i = 0; i < names.length; i++) {
                int cw = Theme.width(f, names[i]) + 12;
                if (xx > 0 && w > 0 && xx + cw > w) { line++; xx = 0; }
                ox[i] = xx;
                oy[i] = line * 20;
                xx += cw + 4;
            }
            h = 16 + line * 20;
        }

        @Override public void measure(Font f) { lay(f); }

        @Override public void render(Ctx c) {
            lay(c.font);
            for (int i = 0; i < names.length; i++) {
                int cx = x + ox[i], cy = y + oy[i], cw = Theme.width(c.font, names[i]) + 12;
                boolean sel = selected.getAsInt() == i, hot = Theme.inside(c.mx, c.my, cx, cy, cw, 16);
                chip(c.g, cx, cy, cw, 16, sel, hot);
                Theme.text(c.g, c.font, names[i], cx + 6, cy + 4, sel ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL);
            }
        }

        @Override public boolean click(Ctx c, int b) {
            lay(c.font);
            for (int i = 0; i < names.length; i++) {
                int cx = x + ox[i], cy = y + oy[i], cw = Theme.width(c.font, names[i]) + 12;
                if (Theme.inside(c.mx, c.my, cx, cy, cw, 16)) {
                    choose.accept(i);
                    clickSound();
                    return true;
                }
            }
            return false;
        }
    }

    /** A one-line text box (a search field). Click to type; Esc or a click elsewhere stops typing. */
    public static final class TextBox extends Widget {
        /** The id of the text box being typed in, or null. Kept across rebuilds. */
        public static String focused;
        final String id, placeholder;
        final java.util.function.Supplier<String> get;
        final java.util.function.Consumer<String> set;
        final int max;
        final Theme.Icon icon;

        public TextBox(String id, String placeholder, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set) {
            this(id, placeholder, get, set, 24, Theme.Icon.SEARCH);
        }

        /** A text box for up to max characters, with an icon in front (null for none). */
        public TextBox(String id, String placeholder, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set,
                       int max, Theme.Icon icon) {
            super(18);
            this.id = id;
            this.placeholder = placeholder;
            this.get = get;
            this.set = set;
            this.max = max;
            this.icon = icon;
        }

        boolean on() { return id.equals(focused); }

        private boolean secret;

        /** Shows dots instead of what's typed (a PIN). */
        public TextBox secret() {
            secret = true;
            return this;
        }

        @Override public void render(Ctx c) {
            boolean on = on();
            int fill = on ? Theme.ROW_HOVER : hoverColor(c, Theme.ROW, Theme.ROW_HOVER);
            Theme.frame(c.g, x, y, w, h, fill, on ? Theme.tint(Theme.accent(), 0xB0) : hover > 0.5f ? Theme.BORDER_HOT : Theme.BORDER);
            String t = secret ? "\u2022".repeat(get.get().length()) : get.get();
            if (icon != null) Theme.icon(c.g, icon, x + 6, y + (h - 8) / 2, on ? Theme.accentSoft() : Theme.LABEL);
            int ty = y + (h - 8) / 2, tx = icon != null ? x + 18 : x + 6;
            if (t.isEmpty() && !on) {
                if (w > 40) Theme.text(c.g, c.font, Theme.fit(c.font, placeholder, w - 24), tx, ty, Theme.DIM);
            } else {
                String shown = Theme.fitLeft(c.font, t, w - 28);
                Theme.text(c.g, c.font, shown, tx, ty, Theme.TEXT);
                if (on && (System.currentTimeMillis() / 500) % 2 == 0)
                    c.g.fill(tx + Theme.width(c.font, shown) + 1, ty - 1, tx + Theme.width(c.font, shown) + 2, ty + 9, Theme.TEXT);
            }
            if (!t.isEmpty()) Theme.text(c.g, c.font, "\u00d7", x + w - 10, ty, Theme.LABEL);
        }

        @Override public boolean click(Ctx c, int b) {
            if (b == 0 && !get.get().isEmpty() && c.mx >= x + w - 14) { set.accept(""); clickSound(); return true; }
            focused = id;
            return true;
        }

        @Override public boolean typed(Ctx c, int cp) {
            if (!on() || cp < 32 || cp == 127) return false;
            String t = get.get();
            if (t.length() + Character.charCount(cp) <= max) set.accept(t + Character.toString(cp));
            return true;
        }

        @Override public boolean key(Ctx c, int key) {
            if (!on()) return false;
            if (key == 86 && (vantage.compat.Mc.keyDown(341) || vantage.compat.Mc.keyDown(345) || vantage.compat.Mc.keyDown(343) || vantage.compat.Mc.keyDown(347))) {   // Ctrl or Cmd + V
                String t = get.get() + net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\r\n]+$", "").replace("\r", "").replace("\n", "\\n").replace('\t', ' ');
                set.accept(t.length() > max ? t.substring(0, max) : t);
                return true;
            }
            if (key == 259) { String t = get.get(); if (!t.isEmpty()) set.accept(t.substring(0, t.offsetByCodePoints(t.length(), -1))); return true; }  // Backspace
            if (key == 256 || key == 257 || key == 335) { focused = null; return true; }  // Esc, Enter
            return key >= 32 && key <= 96;   // letters and numbers type here, not as keybinds
        }

        @Override public String tooltip(Ctx c) { return on() ? null : icon == Theme.Icon.SEARCH ? "Click to search" : "Click to type"; }
    }
}
