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

import java.util.ArrayList;
import java.util.List;

/**
 * What the Open Vantage key shows (1.3.14-beta.3): the live game with your HUD on it, the logo in the middle and a Mods
 * button under it that opens the menu. Only mods that are on are here, with sample data where they need some.
 * Drag to move (snaps to the centre lines and to other modules), drag the corner or scroll to resize, double-click
 * for a module's settings, right-click to turn it off, arrows nudge, left Shift+R resets.
 */
public class HudEditorScreen extends VScreen {
    private static final int SNAP = 4, HANDLE = 6;

    private final Screen parent;
    private HudModule selected, dragging;
    private boolean resizing;
    private int offX, offY, resizeX0, resizeY0;
    private long lastClickAt;
    private HudModule lastClicked;
    private int guideX = -1, guideY = -1;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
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

    private static final int LOGO = 46, MODS_W = 132, MODS_H = 24;
    private float modsHover, homeAlpha = 1f;
    /** The Open Vantage key has been let go since this opened: pressing it again closes the editor. */
    private boolean armed;

    private int modsX() { return (width - MODS_W) / 2; }

    private int homeY = -1;

    private int modsY() { return homeY >= 0 ? homeY : height / 2 + 10; }

    /** Puts the logo and the button in the middle, or as near to it as they fit without covering the crosshair or a mod. */
    private void placeHome() {
        if (dragging != null && homeY >= 0) return;   // stays put while something is being moved
        List<HudModule.Box> taken = new ArrayList<>();
        for (HudModule m : Hud.MODULES) if (shown(m)) taken.add(box(m));
        int logoW = vantage.ui.Logo.widthFor(LOGO);
        homeY = freeY(taken, width, height, logoW);
    }

    /** The button's top: where both it and the logo above it are clear, else where only the button is, else the middle. */
    static int freeY(List<HudModule.Box> taken, int width, int height, int logoW) {
        int middle = height / 2 + 10, top = LOGO + 16, bottom = height - MODS_H - 30;
        List<HudModule.Box> all = new ArrayList<>(taken);
        all.add(new HudModule.Box(width / 2 - 8, height / 2 - 8, 16, 16));
        for (boolean logo : new boolean[]{true, false}) {
            for (int d = 0; d <= height; d += 2) {
                for (int y : new int[]{middle - d, middle + d}) {
                    if (y < top || y > bottom || !clear(all, (width - MODS_W) / 2, y, MODS_W, MODS_H)) continue;
                    if (!logo || clear(all, (width - logoW) / 2, y - LOGO - 12, logoW, LOGO)) return y;
                }
            }
        }
        return middle;
    }

    private static boolean clear(List<HudModule.Box> taken, int x, int y, int w, int h) {
        for (HudModule.Box b : taken) {
            if (x < b.x() + b.w() + 3 && b.x() < x + w + 3 && y < b.y() + b.h() + 3 && b.y() < y + h + 3) return false;
        }
        return true;
    }

    private boolean overMods(double mx, double my) { return dragging == null && selected == null && Theme.inside(mx, my, modsX(), modsY(), MODS_W, MODS_H); }

    private void drawHome(Gfx g, int mx, int my) {
        // out of the way while something is selected or moved, so what sits under it can be reached
        float to = dragging != null || selected != null ? 0.15f : 1f, step = vantage.config.Prefs.Appearance.ANIMATIONS.on() ? 0.25f : 1f;
        homeAlpha += (to - homeAlpha) * step;
        modsHover += ((overMods(mx, my) ? 1f : 0f) - modsHover) * step;
        vantage.ui.Logo.draw(g, (width - vantage.ui.Logo.widthFor(LOGO)) / 2, modsY() - LOGO - 12, LOGO, homeAlpha);
        int x = modsX(), y = modsY();
        Theme.frame(g, x, y, MODS_W, MODS_H, Theme.fade(Theme.mix(0xE60C1219, 0xF21C2735, modsHover), homeAlpha),
                Theme.fade(Theme.mix(0x40FFFFFF, Theme.accent(), modsHover), homeAlpha));
        String t = "Mods";
        int tw = Theme.width(font, t) + 13, tx = x + (MODS_W - tw) / 2;
        Theme.icon(g, Theme.Icon.HUD, tx, y + 8, Theme.fade(Theme.accentSoft(), homeAlpha));
        Theme.text(g, font, t, tx + 13, y + 8, Theme.fade(Theme.TEXT, homeAlpha));
    }

    // ------------------------------------------------------------------ the selected mod's buttons

    private static final int TOOL = 16;
    private static final Theme.Icon[] TOOLS = {Theme.Icon.GEAR, Theme.Icon.RESET, Theme.Icon.POWER};
    private static final String[] TOOL_TIPS = {"Settings", "Back to its place", "Turn off"};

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
            case 1 -> { m.resetLayout(); Settings.save(); }
            default -> turnOff(m);
        }
    }

    private void turnOff(HudModule m) {
        m.enabled.set(false);
        if (selected == m) selected = null;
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
        boolean texts = vantage.ui.MenuEdits.editing();
        vantage.ui.MenuEdits.frame(mx, my);
        // faint thirds grid: modules snap to the nearest screen point when dropped
        for (int i = 1; i < 3; i++) {
            g.fill(width * i / 3, 0, width * i / 3 + 1, height, 0x10FFFFFF);
            g.fill(0, height * i / 3, width, height * i / 3 + 1, 0x10FFFFFF);
        }
        if (dragging != null && !resizing) {
            if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, Theme.fade(Theme.accent(), 0.7f));
            if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, Theme.fade(Theme.accent(), 0.7f));
        }

        Hud.stack(font, width, height, true);
        placeHome();
        HudModule hover = moduleAt(mx, my);
        for (HudModule m : Hud.MODULES) {
            if (!shown(m)) continue;
            HudModule.Box b = box(m);
            vantage.ui.MenuEdits.probing(texts && pop == null);
            m.render(g, font, width, height, true);
            vantage.ui.MenuEdits.probing(false);
            boolean active = m == selected || m == dragging || m == hover;
            if (!active) continue;
            g.outline(b.x() - 2, b.y() - 2, b.w() + 4, b.h() + 4, Theme.accent());
            int hx = b.x() + b.w() - HANDLE + 1, hy = b.y() + b.h() - HANDLE + 1;
            g.fill(hx, hy, hx + HANDLE, hy + HANDLE, Theme.accent());
            g.fill(hx + 2, hy + 2, hx + HANDLE - 1, hy + HANDLE - 1, Theme.TEXT);
        }
        drawHome(g, mx, my);
        // the name and size of the one you're pointing at or moving, and nothing for the rest
        HudModule named = dragging != null ? dragging : hover;
        if (named != null && !overMods(mx, my) && toolAt(mx, my) < 0) {
            HudModule.Box b = box(named);
            label(g, named.displayName() + "  " + named.scale.i() + "%", b.x() + b.w() / 2,
                    named == selected && dragging == null ? (toolsY(b) < b.y() ? Math.min(height - 14, b.y() + b.h() + 5) : Math.max(2, b.y() - 16))
                            : b.y() - 16 >= 2 ? b.y() - 16 : b.y() + b.h() + 5);
        }
        drawTools(g, mx, my);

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
            return false;
        }
        if (evB == 1) { turnOff(m); return true; }
        if (evB == 0) {
            long now = System.currentTimeMillis();
            if (m == lastClicked && now - lastClickAt < 350) {
                Settings.save();
                Mc.setScreen(new MenuScreen(new ModulePage(m)).from(this));
                return true;
            }
            lastClicked = m;
            lastClickAt = now;
            selected = m;
            if (onHandle(m, mx, my)) {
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
        HudModule.Box b = box(m);
        dragging = m;
        resizing = true;
        resizeX0 = b.x();
        resizeY0 = b.y();
    }

    @Override
    protected boolean onDrag(double evX, double evY, int evB, double dx, double dy) {
        if (dragging == null) return false;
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
        guideX = guideY = -1;
        // snap: screen centre lines, then the edges of other modules
        if (Math.abs(x + b.w() / 2 - width / 2) < SNAP) { x = width / 2 - b.w() / 2; guideX = width / 2; }
        if (Math.abs(y + b.h() / 2 - height / 2) < SNAP) { y = height / 2 - b.h() / 2; guideY = height / 2; }
        for (HudModule o : Hud.MODULES) {
            if (o == dragging || !shown(o)) continue;
            HudModule.Box ob = box(o);
            if (guideX < 0) {
                if (Math.abs(x - ob.x()) < SNAP) { x = ob.x(); guideX = x; }
                else if (Math.abs(x + b.w() - (ob.x() + ob.w())) < SNAP) { x = ob.x() + ob.w() - b.w(); guideX = ob.x() + ob.w(); }
            }
            if (guideY < 0) {
                if (Math.abs(y - (ob.y() + ob.h() + 2)) < SNAP) { y = ob.y() + ob.h() + 2; guideY = y; }
                else if (Math.abs(y + b.h() + 2 - ob.y()) < SNAP) { y = ob.y() - b.h() - 2; guideY = ob.y(); }
            }
        }
        dragging.moveTo(x, y, font, width, height);
        return true;
    }

    @Override
    protected boolean onRelease(double evX, double evY, int evB) {
        if (dragging != null) {
            dragging = null;
            resizing = false;
            guideX = guideY = -1;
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
        selected = m;
        m.resize(m.scale.i() + (scrollY > 0 ? 5 : -5), font, width, height);
        Settings.save();
        return true;
    }

    @Override
    protected boolean onKey(int key) {
        if (pop != null) { if (key == 256) { pop = null; Widgets.TextBox.focused = null; return true; } return pop.key(ctx, key); }
        if (armed && vantage.Vantage.isOpenKey(key)) { onClose(); return true; }
        // Shift+R resets every layout (1.3.6-beta.16: R alone did, so one stray key press lost your whole layout).
        // Left Shift only: right Shift opens and closes this
        if (key == 82 && vantage.replay.Replay3DScreen.phys(340)) { Hud.resetAllLayouts(); return true; }
        if (selected != null) {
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
