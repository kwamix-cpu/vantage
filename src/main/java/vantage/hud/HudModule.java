package vantage.hud;

import net.minecraft.client.gui.Font;
import vantage.config.BoolOption;
import vantage.config.ChoiceOption;
import vantage.config.ColorOption;
import vantage.config.IntOption;
import vantage.config.Option;
import vantage.ui.Theme;

import java.util.ArrayList;
import java.util.List;
import vantage.compat.Gfx;

/**
 * One HUD element. Every module has the same base settings (on/off, position, size, background,
 * opacity, text shadow, colour) plus its own. Modules draw in their own unscaled space from (0, 0);
 * {@link Hud} moves and scales them onto the screen.
 *
 * Position is an anchor (one of nine screen points) plus an offset, so an element stays in its corner
 * or next to the crosshair at any window size or GUI scale.
 */
public abstract class HudModule {
    public static final String[] ANCHORS = {"Top left", "Top", "Top right", "Left", "Centre", "Right", "Bottom left", "Bottom", "Bottom right"};

    public final String id, name, description;
    public final BoolOption enabled;
    public final IntOption scale;
    public final ChoiceOption anchor;
    public final IntOption offX, offY;
    public final BoolOption background;
    public final IntOption opacity;
    public final BoolOption shadow;
    public final ColorOption color;
    // 1.3.13: more of the look and when it shows, for every element
    public final ColorOption labelColor;
    public final ColorOption bgColor;
    public final BoolOption border;
    public final ColorOption borderColor;
    public final BoolOption hideF3;
    public final BoolOption hideChat;
    public final BoolOption hideScreens;
    // 1.3.14: corners, padding and colour cycling, and when it shows, for every element
    public final ChoiceOption corner;
    public final IntOption cornerSize;
    /** 1.3.14-beta.25: how much bigger the background is than what is in it, instead of one padding for both. */
    public final IntOption bgWidth, bgHeight;
    public final BoolOption chroma;
    public final IntOption chromaSpeed;
    public final ChoiceOption fights;
    public final BoolOption hideTab;
    public final BoolOption hideThird;
    public final BoolOption hideSolo;
    /**
     * 1.3.14-beta.22: for elements that are a line of text: one colour for all of it, and brackets around it. Null for the others.
     * Since 1.3.14-beta.25 the brackets are there instead of the background: never both.
     */
    public BoolOption oneColour;
    public BoolOption bracketed;
    public ChoiceOption brackets;
    /** 1.3.14-beta.23: where the text sits in the room kept for it, for the elements that keep some. Null for the others. */
    public ChoiceOption textAlign;
    private final List<Option<?>> own = new ArrayList<>();

    /** 1.3.14-beta.11: this element's own settings in titled cards. */
    public record Group(String title, List<Option<?>> options) {}

    private final List<Group> groups = new ArrayList<>();
    private final java.util.Map<Option<?>, java.util.function.BooleanSupplier> when = new java.util.HashMap<>();

    /** 2.0.1: what the corners of the background can be. */
    public static final String[] CORNERS = {"Same as menu", "Rounded", "Square"};

    /** Which of {@link #CORNERS} every element has, or -1 when they differ. */
    public static int everyCorner() {
        int all = -1;
        for (HudModule m : Hud.MODULES) {
            if (all >= 0 && m.corner.i() != all) return -1;
            all = m.corner.i();
        }
        return all;
    }

    /** Gives every element these corners. */
    public static void everyCorner(int which) { for (HudModule m : Hud.MODULES) m.corner.set(which); }

    /** The radius the corners are drawn with, or -1 for the menu's. */
    protected int cornerRadius() { return switch (corner.i()) { case 1 -> cornerSize.i(); case 2 -> 0; default -> -1; }; }

    /** Whether it draws something the corners show on. */
    protected boolean cornered() { return panelled(); }

    protected HudModule(String id, String name, String description, boolean on, int anchor, int offX, int offY,
                        boolean background, int defaultColor) {
        this.id = id;
        this.name = name;
        this.description = description;
        String p = "hud." + id + ".";
        this.enabled = new BoolOption(p + "enabled", "Show " + name.toLowerCase().replace("hud", "HUD").replace("cps", "CPS").replace("fps", "FPS"), description, on);
        this.scale = new IntOption(p + "scale", "Size", "How big this element is", 100, 50, 300, 5, v -> v + "%");
        this.anchor = new ChoiceOption(p + "anchor", "Anchored to", "The screen point this element keeps its distance from", anchor, ANCHORS);
        this.offX = new IntOption(p + "x", "Offset X", "", offX, -4000, 4000, 1, null);
        this.offY = new IntOption(p + "y", "Offset Y", "", offY, -4000, 4000, 1, null);
        this.background = new BoolOption(p + "background", "Background", "Draw a dark panel behind this element", background);
        this.opacity = new IntOption(p + "opacity", "Background opacity", "", 80, 10, 100, 5, v -> v + "%");
        this.shadow = new BoolOption(p + "shadow", "Text shadow", "A shadow under the text so it reads on bright backgrounds", true);
        this.color = new ColorOption(p + "color", "Colour", "The highlight colour of this element", defaultColor, true);
        this.labelColor = new ColorOption(p + "labelColor", "Label colour", "The colour of the grey words, like \"CPS\" or \"FPS\"", Theme.LABEL, false);
        this.bgColor = new ColorOption(p + "bgColor", "Background colour", "The colour of the panel behind this element", SLAB, false);
        this.border = new BoolOption(p + "border", "Border", "A thin outline around the panel", false);
        this.borderColor = new ColorOption(p + "borderColor", "Border colour", "The colour of the outline", ColorOption.ACCENT, true);
        this.hideF3 = new BoolOption(p + "hideF3", "Hide with F3", "Hide this element while the debug screen is open", false);
        this.hideChat = new BoolOption(p + "hideChat", "Hide while chatting", "Hide this element while chat is open", false);
        this.hideScreens = new BoolOption(p + "hideScreens", "Hide in menus", "Hide this element while your inventory or another menu is open", false);
        this.corner = new ChoiceOption(p + "corner", "Corners", "Rounded or square corners on the background. Same as menu follows Rounded corners in Settings > Look", 0, CORNERS);
        this.cornerSize = new IntOption(p + "cornerSize", "Corner size", "How round the corners are", 6, 1, 12, 1, v -> v + " px");
        this.bgWidth = new IntOption(p + "bgWidth", "Background width", "How much wider the background is than usual", 0, -4, 80, 2, v -> v == 0 ? "Normal" : (v > 0 ? "+" : "") + v + " px");
        this.bgHeight = new IntOption(p + "bgHeight", "Background height", "How much taller the background is than usual", 0, -2, 60, 2, v -> v == 0 ? "Normal" : (v > 0 ? "+" : "") + v + " px");
        this.chroma = new BoolOption(p + "chroma", "Rainbow", "The highlight colour moves through every colour", false);
        this.chromaSpeed = new IntOption(p + "chromaSpeed", "Rainbow speed", "How quickly the colours change", 4, 1, 10, 1, String::valueOf);
        this.fights = new ChoiceOption(p + "inFights", "Fights", "Show it all the time, only while you fight, or only while you don't", 0, "Always show", "Only during fights", "Hide during fights");
        this.hideTab = new BoolOption(p + "hideTab", "Hide with player list", "Hide this element while the player list (Tab) is open", false);
        this.hideThird = new BoolOption(p + "hideThird", "Hide in third person", "Hide this element in third person (F5)", false);
        this.hideSolo = new BoolOption(p + "hideSolo", "Hide in singleplayer", "Hide this element in your own worlds", false);
    }

    /** Gives this element the text settings above. Called from its constructor. */
    protected void textLook() {
        String p = "hud." + id + ".";
        oneColour = new BoolOption(p + "oneColour", "One colour", "The whole text takes the highlight colour. Off: the words keep the label colour", true);
        bracketed = new BoolOption(p + "bracketed", "Brackets", "Brackets around the text while the background is off", true);
        brackets = new ChoiceOption(p + "wrap", "Bracket style", "What goes around the text", 0, "[ text ]", "( text )", "< text >");
    }

    /** The setting for where the text sits in its box. */
    protected void textPlace() {
        textAlign = new ChoiceOption("hud." + id + ".place", "Text position", "Where the text sits in its box", 0, "Centre", "Left", "Right");
    }

    /** Where text {@code tw} wide starts in a box {@code w} wide, keeping {@code edge} free on both sides. */
    protected int textX(int w, int tw, int edge) {
        return switch (textAlign == null ? 1 : textAlign.i()) {
            case 0 -> Math.max(edge, (w - tw + 1) / 2);
            case 2 -> Math.max(edge, w - edge - tw);
            default -> edge;
        };
    }

    /** Whether the menu or the HUD editor is open, where elements show sample text. */
    protected static boolean inMenu() {
        var s = vantage.compat.Mc.screen();
        return s instanceof HudEditorScreen || s instanceof vantage.ui.MenuScreen;
    }

    private boolean bracketsShown() { return bracketed != null && bracketed.on() && !background.on(); }

    protected String open() { return !bracketsShown() ? "" : switch (brackets.i()) { case 1 -> "("; case 2 -> "<"; default -> "["; }; }

    protected String close() { return !bracketsShown() ? "" : switch (brackets.i()) { case 1 -> ")"; case 2 -> ">"; default -> "]"; }; }

    /** How wide the brackets are together. */
    protected int bracketsWidth(Font f) { return Theme.width(f, open()) + Theme.width(f, close()); }

    /** The colour of the words beside a value drawn in {@code value}: the same one, unless One colour is off. */
    protected int wordCol(int value) { return oneColour != null && oneColour.on() ? value : labelCol(); }

    /** The same for the dimmer words. */
    protected int dimWordCol(int value) { return oneColour != null && oneColour.on() ? value : dimCol(); }

    /** Draws a piece of a line and returns where the next one starts. */
    protected int piece(Gfx g, Font f, String s, int x, int y, int color) {
        if (s.isEmpty()) return x;
        text(g, f, s, x, y, color);
        return x + Theme.width(f, s);
    }

    // ------------------------------------------------------------------ as wide as Keystrokes (1.3.14-beta.30)

    /** Text gets no smaller than this to fit a box as wide as the space bar; anything longer has a box of its own width. */
    private static final float SMALLEST = 0.6f;

    /** The width of the box behind a line of text: the space bar's in Keystrokes, on screen, or {@code tw + extra + 10} without a background. */
    protected int keysWide(int tw, int extra) {
        int own = tw + extra + 10;
        if (!panelled()) return own;
        int bar = Math.max(20, Math.round(Hud.KEYS.width(null) * Hud.KEYS.scaleF() / scaleF()));
        return bar - extra - 3 >= tw * SMALLEST ? bar : own;
    }

    /**
     * Starts a line {@code tw} wide in a box {@code w} wide and 14 tall, a little smaller when it wouldn't fit. Draw it at y = 3
     * from the x this gives back, then call {@code g.pop()}.
     */
    protected int startLine(Gfx g, int w, int tw) {
        g.push();
        if (tw <= w - 3) return textAlign == null ? (w - tw + 1) / 2 : textX(w, tw, Math.min(5, (w - tw) / 2));
        float k = (w - 3) / (float) tw;
        g.translate((w - tw * k) / 2f, 7 - 7 * k);
        g.scale(k, k);
        return 0;
    }

    /** The colour for labels (the grey words). Modules use this where they drew Theme.LABEL. */
    public int labelCol() { return labelColor.argb(); }

    /** The colour for the dimmest text: the label colour, faded. */
    public int dimCol() { return Theme.shade(labelColor.argb(), 0xFF000000, 0.35f); }

    /** Whether the shared visibility settings let it draw right now (in game, not in the editor). */
    public boolean visibleNow() {
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (fights.i() != 0 && vantage.combat.FightTracker.active() != (fights.i() == 1)) return false;
            if (hideTab.on() && mc.options.keyPlayerList.isDown()) return false;
            if (hideThird.on() && !mc.options.getCameraType().isFirstPerson()) return false;
            if (hideSolo.on() && mc.hasSingleplayerServer()) return false;
            if (hideF3.on() && net.minecraft.client.Minecraft.getInstance().getDebugOverlay().showDebugScreen()) return false;
            var s = vantage.compat.Mc.screen();
            if (hideChat.on() && s instanceof net.minecraft.client.gui.screens.ChatScreen) return false;
            if (hideScreens.on() && s != null && !(s instanceof net.minecraft.client.gui.screens.ChatScreen)) return false;
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** The shared Look and When-it-shows settings, in the order the settings page lists them. */
    public List<Option<?>> lookOptions() {
        List<Option<?>> l = new ArrayList<>(List.of(scale, color, chroma, chromaSpeed));
        if (oneColour != null) l.add(oneColour);
        l.add(labelColor);
        l.addAll(List.of(shadow, background));
        if (brackets != null) l.addAll(List.of(bracketed, brackets));
        if (textAlign != null) l.add(textAlign);
        l.addAll(List.of(corner, cornerSize));
        if (sizedBackground()) l.addAll(List.of(bgWidth, bgHeight));
        l.addAll(List.of(bgColor, opacity, border, borderColor));
        return l;
    }

    public List<Option<?>> visibilityOptions() { return List.of(fights, hideF3, hideChat, hideScreens, hideTab, hideThird, hideSolo); }

    /** Registers a module-specific option (shown on its settings page). */
    protected <T extends Option<?>> T own(T o) {
        own.add(o);
        if (groups.isEmpty()) groups.add(new Group("What it shows", new ArrayList<>()));
        groups.get(groups.size() - 1).options().add(o);
        return o;
    }

    /** The same, for a setting that only matters while {@code shown} holds: its row is left out otherwise. */
    protected <T extends Option<?>> T own(T o, java.util.function.BooleanSupplier shown) {
        when.put(o, shown);
        return own(o);
    }

    /** Starts a new card on the settings page: the options registered after this go in it. */
    protected void group(String title) { groups.add(new Group(title, new ArrayList<>())); }

    public List<Group> groups() { return groups; }

    /** Whether a setting changes anything right now (the rainbow's speed doesn't while the rainbow is off). */
    public boolean matters(Option<?> o) {
        if (o == chromaSpeed) return chroma.on();
        if (o == labelColor) return oneColour == null || !oneColour.on();
        if (o == corner) return cornered();
        if (o == cornerSize) return cornered() && corner.i() == 1;
        if (o == bgColor || o == opacity || o == border || o == bgWidth || o == bgHeight) return panelled();
        if (o == bracketed) return !background.on();
        if (o == brackets) return !background.on() && bracketed.on();
        if (o == borderColor) return panelled() && border.on();
        var w = when.get(o);
        return w == null || w.getAsBoolean();
    }

    public List<Option<?>> ownOptions() { return own; }

    public abstract Theme.Icon icon();

    /** Unscaled size. */
    public abstract int width(Font f);

    public abstract int height(Font f);

    /** Whether to draw right now in game (e.g. only during a fight). */
    public abstract boolean active();

    /** Draws at (0, 0) in unscaled space. In preview mode, draws sample data. */
    public abstract void draw(Gfx g, Font f, boolean preview);

    // ------------------------------------------------------------------ helpers for subclasses

    protected void text(Gfx g, Font f, String s, int x, int y, int color) {
        s = vantage.ui.MenuEdits.t(s);
        if (vantage.ui.MenuEdits.probing()) vantage.ui.MenuEdits.probe(g, s, x, y, Theme.width(f, s), 8);
        g.text(f, s, x, y, color, shadow.on());
    }

    protected void right(Gfx g, Font f, String s, int rightX, int y, int color) {
        text(g, f, s, rightX - Theme.width(f, s), y, color);
    }

    protected void centered(Gfx g, Font f, String s, int cx, int y, int color) {
        text(g, f, s, cx - Theme.width(f, s) / 2, y, color);
    }

    /** Whether there's a panel behind it. */
    protected boolean panelled() { return background.on(); }

    /** The extra background on the left and on the right of what's in it. */
    protected int padX() { return sizedBackground() ? bgWidth.i() / 2 : 0; }

    /** The same above and below. */
    protected int padY() { return sizedBackground() ? bgHeight.i() / 2 : 0; }

    /** Whether it has one background around everything, so its size can be set. */
    protected boolean sizedBackground() { return true; }

    /** The background panel (if switched on), with an optional coloured top edge. */
    protected void panel(Gfx g, int w, int h, boolean accentEdge) {
        if (!panelled()) return;
        // it grows outward from what the module drew, evenly on both sides
        g.push();
        g.translate(-padX(), -padY());
        slab(g, w + padX() * 2, h + padY() * 2, accentEdge);
        g.pop();
    }

    /** How much of the panel is there, for an element that fades out. */
    protected float fade = 1f;

    private void slab(Gfx g, int w, int h, boolean accentEdge) {
        int a = Math.round(opacity.i() * 2.55f * fade);
        // 1.3.4-beta.10: a flat dark slab, without the accent bar on its left edge since 1.3.14-beta.24. No border or
        // shine, so a full HUD stays light; panels with a header (accentEdge) get a faint accent wash on top
        if (border.on()) Theme.frame(g, 0, 0, w, h, Theme.tint(bgColor.get(), a), Theme.fade(borderColor.argb(), Math.min(1f, a / 255f + 0.3f * fade)));
        else Theme.box(g, 0, 0, w, h, Theme.tint(bgColor.get(), a));
        if (accentEdge) Theme.topEdge(g, 0, 0, w, h, Math.min(12, h / 3), Theme.fade(highlight(), (a / 255f + 0.2f * fade) * 0.10f));
    }

    /** The background colour, with this element's opacity, for modules that draw their own panels. */
    protected int slab() { return Theme.tint(bgColor.get(), Math.round(opacity.i() * 2.55f)); }

    /** The slab colour: a deep blue-black, a shade darker than the menu, so text reads over bright skies. */
    private static final int SLAB = 0x080C12;

    /** A faint light over the top of a HUD panel, so it reads as a surface rather than a flat block. */
    protected static void shine(Gfx g, int x, int y, int w, int h, float strength) {
        Theme.boxPart(g, x, y, w, h, Theme.fade(0x09FFFFFF, strength), x, y, x + w, y + h / 2);
        Theme.boxPart(g, x, y, w, h, Theme.fade(0x10FFFFFF, strength), x, y, x + w, y + 1);
    }

    public int highlight() {
        if (!chroma.on()) return color.argb();
        long cycle = 22_000L / chromaSpeed.i();
        return Theme.alpha(java.awt.Color.HSBtoRGB((System.currentTimeMillis() % cycle) / (float) cycle, 0.65f, 1f), color.argb() >>> 24);
    }

    /** The unscaled size with the padding around it. */
    public final int outerWidth(Font f) {
        if (!Hud.drawing) return width(f) + padX() * 2;
        if (widthPass != Hud.pass) { outerW = width(f) + padX() * 2; widthPass = Hud.pass; }
        return outerW;
    }

    public final int outerHeight(Font f) {
        if (!Hud.drawing) return height(f) + padY() * 2;
        if (heightPass != Hud.pass) { outerH = height(f) + padY() * 2; heightPass = Hud.pass; }
        return outerH;
    }

    /** The size for this drawing of the HUD (see Hud.pass): it's asked for two or three times each. */
    private int outerW, outerH, widthPass = -1, heightPass = -1;

    /** Draws it with its padding and its own corners, at (0, 0) in unscaled space. */
    public final void paint(Gfx g, Font f, boolean preview) {
        int before = Theme.hudRadius;
        Theme.hudRadius = cornerRadius();
        g.push();
        g.translate(padX(), padY());
        try {
            draw(g, f, preview);
        } finally {
            g.pop();
            Theme.hudRadius = before;
        }
    }

    // ------------------------------------------------------------------ placement

    public record Box(int x, int y, int w, int h) {
        public boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    public float scaleF() { return scale.i() / 100f; }

    /** The unscaled height that stays centred on its place when it's anchored to the middle; the rest hangs below. */
    protected int centredHeight(Font f) { return outerHeight(f); }

    private int scaledCentre(Font f) { return Math.max(1, Math.round(centredHeight(f) * scaleF())); }

    /**
     * Where Hud.stack() put this element in its corner's column (an offset from the corner, like offY), or
     * MIN_VALUE when it isn't stacked. Elements nobody has moved stack up in their corner with an even
     * gap, so turning several on never piles them on top of each other (1.3.4-beta.10).
     */
    int stackY = Integer.MIN_VALUE;

    /** Whether it's offered at all: not when the Vantage team locked it off for you, or for an unwritten custom text slot. */
    public final boolean listed() { return exists() && !vantage.remote.Locks.gone(enabled); }

    /** False for a custom text slot the owner hasn't written. */
    protected boolean exists() { return true; }

    /** The name the menu shows: the built-in one, or the owner's for a custom element. */
    public String displayName() { return name; }

    public String displayDescription() { return description; }

    /** The corner it started in before 1.3.14-beta.14 (anchor, x, y), when that's another one now; null for most. */
    private int[] oldCorner;

    /** Whoever had this element in its old corner keeps it stacking there. */
    protected final void stackedAt(int anchor, int x, int y) { oldCorner = new int[]{anchor, x, y}; }

    /** Still where it started, in a corner: it stacks with the others there. */
    boolean autoPlaced() {
        int a = anchor.i();
        if (a != 0 && a != 2 && a != 6 && a != 8) return false;
        return anchor.isDefault() && offX.isDefault() && offY.isDefault()
                || oldCorner != null && a == oldCorner[0] && offX.i() == oldCorner[1] && offY.i() == oldCorner[2];
    }

    public Box bounds(Font f, int sw, int sh) {
        float s = scaleF();
        int w, h, middle;
        vantage.ui.MenuEdits.hud(true);
        try {
            w = Math.max(1, Math.round(outerWidth(f) * s));
            h = Math.max(1, Math.round(outerHeight(f) * s));
            middle = scaledCentre(f);
        } finally {
            vantage.ui.MenuEdits.hud(false);
        }
        int col = anchor.i() % 3, row = anchor.i() / 3;
        int ax = col == 0 ? 0 : col == 1 ? sw / 2 : sw;
        int ay = row == 0 ? 0 : row == 1 ? sh / 2 : sh;
        int x = ax - (col == 0 ? 0 : col == 1 ? w / 2 : w) + offX.i();
        int y = ay - (row == 0 ? 0 : row == 1 ? middle / 2 : h) + (stackY != Integer.MIN_VALUE ? stackY : offY.i());
        return new Box(x, y, w, h);
    }

    /** Puts the element's top-left at (x, y), re-anchoring to the nearest screen point. */
    public void moveTo(int x, int y, Font f, int sw, int sh) {
        Box b = bounds(f, sw, sh);
        int cxm = x + b.w() / 2, cym = y + b.h() / 2;
        int col = cxm < sw / 3 ? 0 : cxm > sw * 2 / 3 ? 2 : 1;
        int row = cym < sh / 3 ? 0 : cym > sh * 2 / 3 ? 2 : 1;
        int ax = col == 0 ? 0 : col == 1 ? sw / 2 : sw;
        int ay = row == 0 ? 0 : row == 1 ? sh / 2 : sh;
        anchor.set(row * 3 + col);
        offX.set(x - (ax - (col == 0 ? 0 : col == 1 ? b.w() / 2 : b.w())));
        offY.set(y - (ay - (row == 0 ? 0 : row == 1 ? scaledCentre(f) / 2 : b.h())));
    }

    /** Changes the size, keeping the element's centre where it is. */
    public void resize(int pct, Font f, int sw, int sh) {
        Box before = bounds(f, sw, sh);
        int midX = before.x() + before.w() / 2, midY = before.y() + before.h() / 2;
        scale.set(pct);
        Box after = bounds(f, sw, sh);
        int nx = Math.max(0, Math.min(sw - after.w(), midX - after.w() / 2));
        int ny = Math.max(0, Math.min(sh - after.h(), midY - after.h() / 2));
        moveTo(nx, ny, f, sw, sh);
    }

    /** Back to where it starts: its place in the owner's default profile, or the one it ships with. */
    public void resetLayout() {
        for (Option<?> o : List.of(scale, anchor, offX, offY)) vantage.remote.DefaultProfile.reset(o);
    }

    /** Draws at its place on screen, scaled. */
    public void render(Gfx g, Font f, int sw, int sh, boolean preview) {
        Box b = bounds(f, sw, sh);
        float s = scaleF();
        g.push();
        g.translate(b.x(), b.y());
        g.scale(s, s);
        vantage.ui.MenuEdits.hud(true);
        try {
            paint(g, f, preview);
        } finally {
            vantage.ui.MenuEdits.hud(false);
            g.pop();
        }
    }
}
