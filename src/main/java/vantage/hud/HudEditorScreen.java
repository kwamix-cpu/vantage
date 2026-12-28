package vantage.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.config.Settings;
import vantage.ui.MenuScreen;
import vantage.ui.Theme;
import vantage.ui.Widget;
import vantage.ui.Widgets;
import vantage.ui.pages.ModulePage;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;

/**
 * What the Open Vantage key shows (1.3.14-beta.3): the live game with your HUD on it, the logo in place of the crosshair and a Mods
 * button under it that opens the menu. Only mods that are on are here, with sample data where they need some.
 * Drag to move (snaps to the centre lines and to other modules' centres and edges; hold Ctrl to move freely), drag the corner or scroll to resize, double-click
 * for a module's settings, right-click to turn it off, arrows nudge, left Shift+R resets.
 */
public class HudEditorScreen extends VScreen {
    private static final int HANDLE = 6;

    private final Screen parent;
    private HudModule selected, dragging;
    private boolean resizing;
    private int offX, offY, resizeX0, resizeY0;
    private long lastClickAt;
    private HudModule lastClicked;
    /** What the dragged module is lined up with now, or null. */
    private Snap.Hit snapX, snapY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
    }

    /** Opens with this mod selected. */
    public HudEditorScreen select(HudModule m) {
        selected = m;
        return this;
    }

    @Override
    public void onClose() {
        Settings.save();
        Mc.setScreen(parent);
    }

    // Keep the world visible; from the title screen there is no world, so draw the normal backdrop
    @Override
    protected void drawBackground(Gfx g, int mx, int my, float delta) {
        if (Minecraft.getInstance().level == null) drawVanillaBackground(g, mx, my, delta);
    }

    private HudModule.Box box(HudModule m) { return m.bounds(font, width, height); }

    private boolean onHandle(HudModule m, double mx, double my) {
        HudModule.Box b = box(m);
        return mx >= b.x() + b.w() - HANDLE && mx < b.x() + b.w() + 3 && my >= b.y() + b.h() - HANDLE && my < b.y() + b.h() + 3;
    }

    // ------------------------------------------------------------------ the logo and the Mods button

    private static final int LOGO = 34, MODS_DOWN = 30, MODS_W = 132, MODS_H = 24, NAME_W = 44;
    private float modsHover, homeAlpha = 1f;
    /** The Open Vantage key has been let go since this opened: pressing it again closes the editor. */
    private boolean armed;

    private int modsX() { return modsX(width, extraShown(0)); }

    /** Mods in the middle, together with the shirt beside it when that shows. */
    static int modsX(int width, boolean shirt) { return (width - MODS_W - (shirt ? SQ + 5 : 0)) / 2; }

    private int modsY() { return height / 2 + MODS_DOWN; }

    private boolean overMods(double mx, double my) {
        if (clean || dragging != null || selected != null) return false;
        HudModule m = moduleAt(mx, my);
        return onButton(mx, my, modsX(), modsY(), m == null ? null : box(m));
    }

    /** Whether a click here is for the button: a mod lying on it takes its own clicks, but one that hides it all leaves its middle. */
    static boolean onButton(double mx, double my, int x, int y, HudModule.Box mod) {
        if (mod == null) return Theme.inside(mx, my, x, y, MODS_W, MODS_H);
        boolean hidesIt = mod.contains(x, y) && mod.contains(x + MODS_W - 1, y + MODS_H - 1);
        return hidesIt && Theme.inside(mx, my, x + (MODS_W - NAME_W) / 2, y, NAME_W, MODS_H);
    }

    private void drawHome(Gfx g, int mx, int my) {
        // out of the way while something is selected or moved, so what sits under it can be reached
        float to = dragging != null || selected != null ? 0.15f : 1f, step = vantage.config.Prefs.Appearance.ANIMATIONS.on() ? 0.25f : 1f;
        homeAlpha += (to - homeAlpha) * step;
        modsHover += ((overMods(mx, my) ? 1f : 0f) - modsHover) * step;
        int[] mid = vantage.crosshair.Crosshair.centre2();
        vantage.ui.Logo.drawCentred(g, mid[0], mid[1], LOGO, homeAlpha);
        int x = modsX(), y = modsY();
        Theme.frame(g, x, y, MODS_W, MODS_H, Theme.fade(Theme.mix(0xE60C1219, 0xF21C2735, modsHover), homeAlpha),
                Theme.fade(Theme.mix(0x40FFFFFF, Theme.accent(), modsHover), homeAlpha));
        String t = "Mods";
        int tw = Theme.width(font, t) + 13, tx = x + (MODS_W - tw) / 2;
        Theme.icon(g, Theme.Icon.HUD, tx, y + 8, Theme.fade(Theme.accentSoft(), homeAlpha));
        Theme.text(g, font, t, tx + 13, y + 8, Theme.fade(Theme.TEXT, homeAlpha));
    }

    // ------------------------------------------------------------------ Cosmetics beside Mods, help and the eye in the bottom left

    private static final int SQ = 24, EDGE = 6;
    /** The keys list is open; and everything but your HUD is out of sight. */
    private boolean help, clean;

    static int extraX(int i, int width, boolean shirt) { return i == 0 ? modsX(width, shirt) + MODS_W + 5 : EDGE + (i - 1) * (SQ + 5); }

    /** Help and the eye; {@link #modsY} for Cosmetics. */
    static int extraY(int i, int height) { return i == 0 ? height / 2 + MODS_DOWN : height - SQ - EDGE; }

    private int extraX(int i) { return extraX(i, width, extraShown(0)); }

    private int extraY(int i) { return extraY(i, height); }

    /** Cosmetics, help and the eye; the last one alone while only your HUD shows. */
    private boolean extraShown(int i) { return i == 2 || !clean && (i == 1 || !vantage.ui.pages.Pages.LOCKER.gone()); }

    /** Which one is under the mouse, or -1. A mod lying on one takes its own clicks. */
    private int extraAt(double mx, double my) {
        if (dragging != null || selected != null || moduleAt(mx, my) != null) return -1;
        for (int i = 0; i < 3; i++) if (extraShown(i) && Theme.inside(mx, my, extraX(i), extraY(i), SQ, SQ)) return i;
        return -1;
    }

    private void drawExtras(Gfx g, int mx, int my) {
        int hot = extraAt(mx, my);
        for (int i = 0; i < 3; i++) {
            if (!extraShown(i)) continue;
            Theme.Icon icon = i == 0 ? vantage.ui.pages.Pages.LOCKER.icon() : i == 1 ? Theme.Icon.HELP : clean ? Theme.Icon.EYE_OFF : Theme.Icon.EYE;
            square(g, extraX(i), extraY(i), icon, hot == i || i == 1 && help, clean ? 0.6f : homeAlpha);
        }
        if (hot == 0) label(g, vantage.ui.pages.Pages.LOCKER.title(), extraX(0) + SQ / 2, extraY(0) + SQ + 5);
        else if (hot > 0) {   // beside them, so it stays on the screen
            String t = hot == 1 ? "Keys and mouse" : clean ? "Show the buttons" : "Only show my HUD";
            label(g, t, extraX(2) + SQ + 9 + Theme.width(font, t) / 2, extraY(hot) + 8);
        }
    }

    private void square(Gfx g, int x, int y, Theme.Icon icon, boolean hot, float a) {
        Theme.frame(g, x, y, SQ, SQ, Theme.fade(hot ? 0xF21C2735 : 0xE60C1219, a), Theme.fade(hot ? Theme.accent() : 0x40FFFFFF, a));
        Theme.icon(g, icon, x + 8, y + 8, Theme.fade(hot ? Theme.TEXT : Theme.accentSoft(), a));
    }

    private void useExtra(int i) {
        switch (i) {
            case 0 -> { Settings.save(); Mc.setScreen(new MenuScreen(vantage.ui.pages.Pages.LOCKER).from(parent)); }
            case 1 -> help = !help;
            default -> { clean = !clean; help = false; }
        }
    }

    private static final String[][] KEYS = {{"Drag", "Move a mod"}, {"Ctrl while dragging", "Move without snapping"}, {"Drag empty space", "Pick several mods"}, {"Ctrl + click", "Add or remove one"},
            {"Corner or scroll", "Change the size"}, {"Double-click", "Open its settings"}, {"Right-click", "Turn it off"}, {"Arrow keys", "Move one step"}, {"0", "Normal size"},
            {"Ctrl + Z, Ctrl + Y", "Step back, step forward"}, {"Left Shift + R", "Reset the whole layout"}, {"Esc", "Back to the game"}};

    private void drawHelp(Gfx g) {
        int w = 250, h = 26 + KEYS.length * 14, x = EDGE, y = Math.max(4, extraY(1) - h - 6);
        Theme.frame(g, x, y, w, h, 0xF20C1219, Theme.BORDER);
        Theme.text(g, font, "Keys and mouse", x + 10, y + 9, Theme.TEXT);
        for (int i = 0; i < KEYS.length; i++) {
            Theme.text(g, font, KEYS[i][0], x + 10, y + 24 + i * 14, Theme.accentSoft());
            Theme.text(g, font, KEYS[i][1], x + 122, y + 24 + i * 14, Theme.LABEL);
        }
    }

    // ------------------------------------------------------------------ several at once, and stepping back

    /** The mods picked together; empty when it's one or none. They move as one. */
    private final java.util.Set<HudModule> group = new java.util.LinkedHashSet<>();
    /** Where the box around empty space started, or null. */
    private int[] boxFrom;
    private int boxX, boxY;

    /** Where every mod was, before each change; and the ones stepped back from. The armour can also be fixed to the hotbar. */
    private record Spot(HudModule m, int anchor, int x, int y, int scale, int hotbar) {}

    private final java.util.ArrayDeque<java.util.List<Spot>> before = new java.util.ArrayDeque<>(), after = new java.util.ArrayDeque<>();

    private static java.util.List<Spot> spots() {
        java.util.List<Spot> out = new java.util.ArrayList<>();
        for (HudModule m : Hud.MODULES) out.add(new Spot(m, m.anchor.i(), m.offX.i(), m.offY.i(), m.scale.i(), Hud.ARMOR.place.i()));
        return out;
    }

    /** Remembers where everything is, just before it changes. */
    private void remember() {
        java.util.List<Spot> now = spots();
        if (now.equals(before.peek())) return;
        before.push(now);
        after.clear();
        while (before.size() > 50) before.removeLast();
    }

    /** Goes to the newest remembered layout that isn't the one on screen. */
    private void step(java.util.ArrayDeque<java.util.List<Spot>> from, java.util.ArrayDeque<java.util.List<Spot>> to) {
        java.util.List<Spot> now = spots();
        while (now.equals(from.peek())) from.pop();
        if (from.isEmpty()) return;
        to.push(now);
        for (Spot s : from.pop()) {
            s.m.anchor.set(s.anchor);
            s.m.offX.set(s.x);
            s.m.offY.set(s.y);
            s.m.scale.set(s.scale);
            Hud.ARMOR.place.set(s.hotbar);
        }
        Settings.save();
    }

    private static boolean ctrl() { return vantage.replay.Replay3DScreen.phys(341) || vantage.replay.Replay3DScreen.phys(345); }

    /** Moves everything picked by this much, as far as the one nearest the edge can go. */
    private void moveGroup(int dx, int dy) {
        for (HudModule m : group) {
            HudModule.Box b = box(m);
            dx = Math.max(-b.x(), Math.min(width - b.w() - b.x(), dx));
            dy = Math.max(-b.y(), Math.min(height - b.h() - b.y(), dy));
        }
        if (dx == 0 && dy == 0) return;
        java.util.Map<HudModule, HudModule.Box> at = new java.util.LinkedHashMap<>();
        for (HudModule m : group) at.put(m, box(m));
        for (var e : at.entrySet()) e.getKey().moveTo(e.getValue().x() + dx, e.getValue().y() + dy, font, width, height);
    }

    // ------------------------------------------------------------------ the selected mod's buttons

    private static final int TOOL = 16;
    private static final Theme.Icon[] TOOLS = {Theme.Icon.GEAR, Theme.Icon.POWER};
    private static final String[] TOOL_TIPS = {"Settings", "Turn off"};

    private int toolsX(HudModule.Box b) { return Math.max(2, Math.min(width - TOOLS.length * (TOOL + 2) - 2, b.x() + b.w() / 2 - TOOLS.length * (TOOL + 2) / 2)); }

    private int toolsY(HudModule.Box b) { return b.y() - TOOL - 5 >= 2 ? b.y() - TOOL - 5 : Math.min(height - TOOL - 2, b.y() + b.h() + 5); }

    private int toolAt(double mx, double my) {
        if (selected == null || dragging != null) return -1;
        HudModule.Box b = box(selected);
        for (int i = 0; i < TOOLS.length; i++) if (Theme.inside(mx, my, toolsX(b) + i * (TOOL + 2), toolsY(b), TOOL, TOOL)) return i;
        return -1;
    }

    private void drawTools(Gfx g, int mx, int my) {
        if (selected == null || dragging != null) return;
        HudModule.Box b = box(selected);
        int x = toolsX(b), y = toolsY(b), hot = toolAt(mx, my);
        for (int i = 0; i < TOOLS.length; i++) {
            Theme.frame(g, x, y, TOOL, TOOL, i == hot ? Theme.BUTTON_HOVER : Theme.overlayFill(), i == hot ? Theme.BORDER_HOT : Theme.BORDER);
            Theme.icon(g, TOOLS[i], x + 4, y + 4, i == hot ? Theme.TEXT : Theme.LABEL);
            x += TOOL + 2;
        }
        if (hot >= 0) label(g, TOOL_TIPS[hot], toolsX(b) + hot * (TOOL + 2) + TOOL / 2, y - 14 >= 2 ? y - 14 : y + TOOL + 3);
    }

    private void label(Gfx g, String t, int cx, int y) {
        int w = Theme.width(font, t) + 8, x = Math.max(2, Math.min(width - w - 2, cx - w / 2));
        Theme.box(g, x, y, w, 12, 0xD00C1219);
        Theme.text(g, font, t, x + 4, y + 2, Theme.TEXT);
    }

    private void useTool(int i) {
        HudModule m = selected;
        switch (i) {
            case 0 -> { Settings.save(); Mc.setScreen(new MenuScreen(new ModulePage(m)).from(this)); }
            default -> turnOff(m);
        }
    }

    private void turnOff(HudModule m) {
        m.enabled.set(false);
        if (selected == m) selected = null;
        group.remove(m);
        Settings.save();
    }

    /** Only mods that are on, and that you have, are in the editor at all. */
    private static boolean shown(HudModule m) { return m.enabled.on() && m.listed(); }

    /** The owner's buttons along the bottom: Edit text, then Save and Stop while editing. */
    private int editX() { return width / 2 - (vantage.ui.MenuEdits.editing() ? 62 : 30); }
    private int stopX() { return width / 2 + 2; }

    // ------------------------------------------------------------------ owner: HUD text for everyone (1.3.7-beta.4)

    private vantage.ui.RenamePopover pop;
    private final Widget.Ctx ctx = new Widget.Ctx();

    private Widget.Ctx ctx(Gfx g, double mx, double my) {
        ctx.g = g;
        ctx.font = font;
        ctx.mx = (int) mx;
        ctx.my = (int) my;
        ctx.dt = 0.016f;
        return ctx;
    }
    private int btnY() { return height - 26; }

    @Override
    protected void draw(Gfx g, int mx, int my, float delta) {
        drawVanilla(g, mx, my, delta);
        if (!armed && !vantage.Vantage.openKeyHeld()) armed = true;
        if (selected != null && !shown(selected)) selected = null;
        group.removeIf(m -> !shown(m));
        boolean texts = vantage.ui.MenuEdits.editing();
        vantage.ui.MenuEdits.frame(mx, my);
        // faint thirds grid: modules snap to the nearest screen point when dropped
        for (int i = 1; i < 3; i++) {
            g.fill(width * i / 3, 0, width * i / 3 + 1, height, 0x10FFFFFF);
            g.fill(0, height * i / 3, width, height * i / 3 + 1, 0x10FFFFFF);
        }
        if (dragging != null && !resizing) {
            HudModule.Box b = box(dragging);
            int line = Theme.fade(Theme.accent(), 0.8f);
            if (snapX != null) {
                HudModule.Box o = snapX.with();
                g.fill(snapX.line(), o == null ? 0 : Math.min(b.y(), o.y()) - 6, snapX.line() + 1, o == null ? height : Math.max(b.y() + b.h(), o.y() + o.h()) + 6, line);
                partner(g, o);
            }
            if (snapY != null) {
                HudModule.Box o = snapY.with();
                g.fill(o == null ? 0 : Math.min(b.x(), o.x()) - 6, snapY.line(), o == null ? width : Math.max(b.x() + b.w(), o.x() + o.w()) + 6, snapY.line() + 1, line);
                partner(g, o);
            }
        }

        Hud.stack(font, width, height, true);
        if (!clean) drawHome(g, mx, my);   // under the mods, so it never hides one
        drawExtras(g, mx, my);
        HudModule hover = moduleAt(mx, my);
        for (HudModule m : Hud.MODULES) {
            if (!shown(m)) continue;
            HudModule.Box b = box(m);
            vantage.ui.MenuEdits.probing(texts && pop == null);
            m.render(g, font, width, height, true);
            vantage.ui.MenuEdits.probing(false);
            boolean active = m == selected || m == dragging || m == hover || group.contains(m);
            if (!active) continue;
            g.outline(b.x() - 2, b.y() - 2, b.w() + 4, b.h() + 4, Theme.accent());
            int hx = b.x() + b.w() - HANDLE + 1, hy = b.y() + b.h() - HANDLE + 1;
            g.fill(hx, hy, hx + HANDLE, hy + HANDLE, Theme.accent());
            g.fill(hx + 2, hy + 2, hx + HANDLE - 1, hy + HANDLE - 1, Theme.TEXT);
        }
        // the name and size of the one you're pointing at or moving, and nothing for the rest
        HudModule named = dragging != null ? dragging : hover;
        if (named != null && !overMods(mx, my) && toolAt(mx, my) < 0) {
            HudModule.Box b = box(named);
            label(g, vantage.ui.MenuEdits.word(named.displayName()) + "  " + named.scale.i() + "%", b.x() + b.w() / 2,
                    named == selected && dragging == null ? (toolsY(b) < b.y() ? Math.min(height - 14, b.y() + b.h() + 5) : Math.max(2, b.y() - 16))
                            : b.y() - 16 >= 2 ? b.y() - 16 : b.y() + b.h() + 5);
        }
        drawTools(g, mx, my);
        if (help) drawHelp(g);
        if (boxFrom != null) {
            int x1 = Math.min(boxFrom[0], boxX), y1 = Math.min(boxFrom[1], boxY), bw = Math.abs(boxX - boxFrom[0]), bh = Math.abs(boxY - boxFrom[1]);
            g.fill(x1, y1, x1 + bw, y1 + bh, Theme.alpha(Theme.accent(), 0x28));
            g.outline(x1, y1, bw, bh, Theme.accent());
        }

        String hov = texts && pop == null ? vantage.ui.MenuEdits.hovered() : null;
        if (hov != null) {
            float[] hb = vantage.ui.MenuEdits.hoveredBox();
            int x1 = (int) Math.floor(hb[0]) - 2, y1 = (int) Math.floor(hb[1]) - 2, x2 = (int) Math.ceil(hb[2]) + 2, y2 = (int) Math.ceil(hb[3]) + 2;
            g.outline(x1, y1, x2 - x1, y2 - y1, Theme.WARN);
        }
        if (texts) label(g, "Editing HUD text for everyone: click a word to rename it, then Save", width / 2, 6);
        if (vantage.ui.MenuEdits.allowed()) {
            if (!texts) button(g, editX(), "Edit text", false, mx, my);
            else {
                button(g, editX(), vantage.ui.MenuEdits.saving() ? "Saving" : "Save", vantage.ui.MenuEdits.dirty(), mx, my);
                button(g, stopX(), "Stop", false, mx, my);
            }
        }
        String msg = vantage.ui.MenuEdits.message;
        if (msg != null && System.currentTimeMillis() - vantage.ui.MenuEdits.messageAt < 6000) {
            int mw = Theme.width(font, msg) + 16;
            Theme.frame(g, width / 2 - mw / 2, btnY() - 44, mw, 16, Theme.overlayFill(), Theme.alpha(Theme.WARN, 0x80));
            Theme.centered(g, font, msg, width / 2, btnY() - 40, Theme.WARN);
        }
        if (pop != null) pop.render(ctx(g, mx, my));
    }

    /** The module the dragged one is lined up with. */
    private static void partner(Gfx g, HudModule.Box o) {
        if (o != null) g.outline(o.x() - 2, o.y() - 2, o.w() + 4, o.h() + 4, Theme.fade(Theme.accent(), 0.5f));
    }

    private void button(Gfx g, int x, String text, boolean primary, int mx, int my) {
        boolean hot = Theme.inside(mx, my, x, btnY(), 60, 18);
        if (primary) {
            int a = hot ? Theme.lighten(Theme.accent()) : Theme.accent();
            Theme.gradientBox(g, x, btnY(), 60, 18, a, Theme.mix(a, Theme.accent2(), 0.55f));
        } else {
            Theme.card(g, x, btnY(), 60, 18, hot ? Theme.BUTTON_HOVER : Theme.overlayFill(), hot);
        }
        Theme.centered(g, font, text, x + 30, btnY() + 5, Theme.TEXT);
    }

    private HudModule moduleAt(double mx, double my) {
        for (int i = Hud.MODULES.size() - 1; i >= 0; i--) {
            HudModule m = Hud.MODULES.get(i);
            if (!shown(m)) continue;
            if (box(m).contains(mx, my) || (m == selected && onHandle(m, mx, my))) return m;
        }
        return null;
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean onClick(double evX, double evY, int evB, boolean doubled) {
        double mx = evX, my = evY;
        if (pop != null) {
            if (pop.over(ctx(null, mx, my))) pop.click(ctx, evB);
            else { pop = null; Widgets.TextBox.focused = null; }
            return true;
        }
        if (evB == 0 && vantage.ui.MenuEdits.allowed()) {
            if (Theme.inside(mx, my, editX(), btnY(), 60, 18)) {
                Widget.clickSound();
                if (!vantage.ui.MenuEdits.editing()) vantage.ui.MenuEdits.start();
                else if (vantage.ui.MenuEdits.dirty()) vantage.ui.MenuEdits.save();
                return true;
            }
            if (vantage.ui.MenuEdits.editing() && Theme.inside(mx, my, stopX(), btnY(), 60, 18)) {
                Widget.clickSound();
                vantage.ui.MenuEdits.stop();
                return true;
            }
        }
        if (vantage.ui.MenuEdits.editing() && (evB == 0 || evB == 1) && vantage.ui.MenuEdits.hovered() != null
                && !Theme.inside(mx, my, editX(), btnY(), stopX() + 60 - editX(), 18) && !overMods(mx, my)) {
            pop = new vantage.ui.RenamePopover(vantage.ui.MenuEdits.hovered(), null, (int) mx + 4, (int) my + 4, true,
                    () -> pop = null);
            pop.x = Math.max(4, Math.min(width - pop.w - 4, pop.x));
            pop.y = Math.max(4, Math.min(height - pop.h - 4, pop.y));
            return true;
        }
        if (evB == 0) {
            int tool = toolAt(mx, my);
            if (tool >= 0) { Widget.clickSound(); useTool(tool); return true; }
            int extra = extraAt(mx, my);
            if (extra >= 0) { Widget.clickSound(); useExtra(extra); return true; }
            if (overMods(mx, my)) {
                Widget.clickSound();
                Settings.save();
                Mc.setScreen(new MenuScreen().from(parent));
                return true;
            }
            if (selected != null && onHandle(selected, mx, my)) { startResize(selected); return true; }
        }
        HudModule m = moduleAt(mx, my);
        if (m == null) {
            selected = null;
            if (!ctrl()) group.clear();
            if (evB != 0) return false;
            boxFrom = new int[]{(int) mx, (int) my};
            boxX = (int) mx;
            boxY = (int) my;
            return true;
        }
        if (evB == 1) { turnOff(m); return true; }
        if (evB == 0) {
            if (ctrl()) {
                if (selected != null) group.add(selected);
                selected = null;
                if (!group.remove(m)) group.add(m);
                return true;
            }
            if (!group.contains(m)) group.clear();
            long now = System.currentTimeMillis();
            if (m == lastClicked && now - lastClickAt < 350) {
                Settings.save();
                Mc.setScreen(new MenuScreen(new ModulePage(m)).from(this));
                return true;
            }
            lastClicked = m;
            lastClickAt = now;
            selected = group.isEmpty() ? m : null;
            remember();
            if (group.isEmpty() && onHandle(m, mx, my)) {
                startResize(m);
            } else {
                HudModule.Box b = box(m);
                dragging = m;
                resizing = false;
                offX = (int) mx - b.x();
                offY = (int) my - b.y();
            }
            return true;
        }
        return false;
    }

    private void startResize(HudModule m) {
        remember();
        HudModule.Box b = box(m);
        dragging = m;
        resizing = true;
        resizeX0 = b.x();
        resizeY0 = b.y();
    }

    @Override
    protected boolean onDrag(double evX, double evY, int evB, double dx, double dy) {
        if (boxFrom != null) {
            boxX = (int) evX;
            boxY = (int) evY;
            return true;
        }
        if (dragging == null) return false;
        if (!group.isEmpty()) {
            HudModule.Box at = box(dragging);
            moveGroup((int) evX - offX - at.x(), (int) evY - offY - at.y());
            return true;
        }
        if (resizing) {
            int bw = dragging.outerWidth(font), bh = dragging.outerHeight(font);
            double s = Math.max((evX - resizeX0) / Math.max(1, bw), (evY - resizeY0) / Math.max(1, bh));
            dragging.scale.set((int) Math.round(s * 20) * 5);
            HudModule.Box now = box(dragging);
            dragging.moveTo(Math.min(resizeX0, width - now.w()), Math.min(resizeY0, height - now.h()), font, width, height);
            return true;
        }
        HudModule.Box b = box(dragging);
        int x = (int) evX - offX, y = (int) evY - offY;
        x = Math.max(0, Math.min(width - b.w(), x));
        y = Math.max(0, Math.min(height - b.h(), y));
        snapX = snapY = null;
        if (!vantage.replay.Replay3DScreen.phys(341) && !vantage.replay.Replay3DScreen.phys(345)) {
            java.util.List<HudModule.Box> others = new java.util.ArrayList<>();
            for (HudModule o : Hud.MODULES) if (o != dragging && shown(o)) others.add(box(o));
            HudModule.Box at = new HudModule.Box(x, y, b.w(), b.h());
            snapX = Snap.across(at, others, width);
            snapY = Snap.down(at, others, height);
            if (snapX != null) x = snapX.pos();
            if (snapY != null) y = snapY.pos();
        }
        dragging.moveTo(x, y, font, width, height);
        return true;
    }

    @Override
    protected boolean onRelease(double evX, double evY, int evB) {
        if (boxFrom != null) {
            int x1 = Math.min(boxFrom[0], boxX), y1 = Math.min(boxFrom[1], boxY), x2 = Math.max(boxFrom[0], boxX), y2 = Math.max(boxFrom[1], boxY);
            boxFrom = null;
            if (x2 - x1 < 4 && y2 - y1 < 4) return true;
            for (HudModule m : Hud.MODULES) {
                if (!shown(m)) continue;
                HudModule.Box b = box(m);
                if (b.x() < x2 && b.x() + b.w() > x1 && b.y() < y2 && b.y() + b.h() > y1) group.add(m);
            }
            if (group.size() == 1) {
                selected = group.iterator().next();
                group.clear();
            }
            return true;
        }
        if (dragging != null) {
            dragging = null;
            resizing = false;
            snapX = snapY = null;
            Settings.save();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        HudModule m = moduleAt(mx, my);
        if (m == null) m = selected;
        if (m == null || scrollY == 0) return super.mouseScrolled(mx, my, scrollX, scrollY);
        remember();
        group.clear();
        selected = m;
        m.resize(m.scale.i() + (scrollY > 0 ? 5 : -5), font, width, height);
        Settings.save();
        return true;
    }

    @Override
    protected boolean onKey(int key) {
        if (pop != null) { if (key == 256) { pop = null; Widgets.TextBox.focused = null; return true; } return pop.key(ctx, key); }
        if (key == 256 && net.minecraft.client.Minecraft.getInstance().level != null) { Settings.save(); Mc.setScreen(null); return true; }   // straight back to the game
        if (armed && vantage.Vantage.isOpenKey(key)) { onClose(); return true; }
        // Shift+R resets every layout (1.3.6-beta.16: R alone did, so one stray key press lost your whole layout).
        // Left Shift only: right Shift opens and closes this
        if (key == 82 && vantage.replay.Replay3DScreen.phys(340)) { remember(); Hud.resetAllLayouts(); return true; }
        if (ctrl() && key == 90) { step(before, after); return true; }
        if (ctrl() && key == 89) { step(after, before); return true; }
        if (!group.isEmpty()) {
            switch (key) {
                case 262, 263, 264, 265 -> {
                    remember();
                    moveGroup(key == 262 ? 1 : key == 263 ? -1 : 0, key == 264 ? 1 : key == 265 ? -1 : 0);
                    Settings.save();
                }
                case 259, 261 -> { for (HudModule m : java.util.List.copyOf(group)) turnOff(m); }
                default -> { return false; }
            }
            return true;
        }
        if (selected != null) {
            switch (key) {   // only keys that change something: any other one would throw away what Ctrl+Y brings back
                case 262, 263, 264, 265, 61, 334, 45, 333, 48, 320 -> remember();
                case 259, 261 -> {}
                default -> { return false; }
            }
            HudModule.Box b = box(selected);
            int nx = b.x(), ny = b.y();
            switch (key) {
                case 262 -> nx++;
                case 263 -> nx--;
                case 264 -> ny++;
                case 265 -> ny--;
                case 61, 334 -> { selected.resize(selected.scale.i() + 5, font, width, height); Settings.save(); return true; }
                case 45, 333 -> { selected.resize(selected.scale.i() - 5, font, width, height); Settings.save(); return true; }
                case 48, 320 -> { selected.resize(100, font, width, height); Settings.save(); return true; }
                case 259, 261 -> { turnOff(selected); return true; }
                default -> { return false; }
            }
            selected.moveTo(Math.max(0, Math.min(width - b.w(), nx)), Math.max(0, Math.min(height - b.h(), ny)), font, width, height);
            Settings.save();
            return true;
        }
        return false;
    }

    @Override
    protected boolean onChar(int codepoint) { return pop != null && pop.typed(ctx, codepoint); }
}
