package vantix.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantix.Vantix;
import vantix.compat.Gfx;
import vantix.compat.Mc;
import vantix.compat.VScreen;
import vantix.config.Prefs;
import vantix.config.Settings;
import vantix.ui.pages.Pages;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Vantix's menu, and the game's Video Settings: a window with the pages on the left, search on top, and the open page. It is
 * drawn with the same widgets as Vantage's menu, so the two look alike.
 */
public final class MenuScreen extends VScreen {
    /** Sidebar width, top bar height, the title row under it, and one page in the sidebar. */
    private static final int SIDE_W = 136, TOP_H = 36, HEAD_H = 28, NAV_H = 21, BAR_H = 18;
    /** The smallest space the menu is laid out in; a scale that would leave less is lowered. */
    private static final int MIN_W = 440, MIN_H = 280;
    private static final int PANEL_BORDER = 0x339FB8D0;

    private final Screen parent;
    private Page root;
    private final Deque<Page> stack = new ArrayDeque<>();
    private Page shown;
    private final List<Widget> widgets = new ArrayList<>();
    private final Widget.Ctx ctx = new Widget.Ctx();
    private Widget pressed, popover;
    private boolean popoverPressed;
    private int wx, wy, ww, wh, cx, cy, cw, ch;
    private float k = 1;
    private int vw, vh;
    private double scroll, scrollTarget;
    private int contentH;
    private long lastNanos = System.nanoTime();
    private boolean rebuildRequested;
    private String toast;
    private long toastAt;

    private String query = "";
    private final Widgets.TextBox search = new Widgets.TextBox("menu.search", "Search settings...", () -> query, q -> {
        query = q;
        scroll = scrollTarget = 0;
        requestRebuild();
    });

    public MenuScreen(Screen parent) { this(parent, Pages.main().get(0)); }

    public MenuScreen(Screen parent, Page open) {
        super(Component.literal("Vantix"));
        this.parent = parent;
        root = open;
        Settings.look();
    }

    private Page current() { return stack.isEmpty() ? root : stack.peek(); }

    // ------------------------------------------------------------------ what pages and widgets use

    public void open(Page p) {
        query = "";
        if (Pages.main().contains(p)) {
            root = p;
            stack.clear();
        } else {
            stack.push(p);
        }
        scroll = scrollTarget = 0;
        popover = null;
        rebuild();
    }

    private void back() {
        stack.pop();
        scroll = scrollTarget = 0;
        rebuild();
    }

    /** Builds the page again after the current event. */
    public void requestRebuild() { rebuildRequested = true; }

    /** Opens a popover (given in screen coordinates), kept inside the screen. */
    public void openPopover(Widget w) {
        if (w.y + w.h > vh - 4) w.y = Math.max(4, w.y - w.h - 22);
        w.x = Math.max(4, Math.min(vw - w.w - 4, w.x));
        popover = w;
    }

    public void closePopover() { popover = null; }

    /** Converts a y position on the page to the screen. */
    public int screenY(int pageY) { return pageY - (int) Math.round(scroll); }

    /** A short message at the bottom of the window. */
    public void toast(String text) {
        toast = text;
        toastAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ layout

    /** How much bigger than the game's GUI the menu draws. */
    private float menuScale() {
        int scale = Prefs.Appearance.MENU_SCALE.i();
        if (scale <= 0) return 1;
        var window = Minecraft.getInstance().getWindow();
        double game = window.getGuiScale();
        while (scale > 1 && (window.getWidth() / scale < MIN_W || window.getHeight() / scale < MIN_H)) scale--;
        return game <= 0 ? 1 : (float) (scale / game);
    }

    @Override
    protected void init() {
        super.init();
        ctx.screen = this;
        layout();
    }

    private void layout() {
        k = menuScale();
        vw = Math.round(width / k);
        vh = Math.round(height / k);
        rebuild();
    }

    private void rebuild() {
        rebuildRequested = false;
        shown = query.isBlank() ? current() : new SearchPage(query);
        ww = Math.min(shown.preferredWidth(), vw - 12);
        wh = Math.min(shown.preferredHeight() + 40, vh - 12);
        wx = (vw - ww) / 2;
        wy = (vh - wh) / 2;
        cx = wx + SIDE_W + 16;
        cw = wx + ww - 16 - cx;
        cy = wy + TOP_H + HEAD_H + 10;
        ch = wy + wh - 12 - cy;
        widgets.clear();
        pressed = null;
        Layout l = new Layout(widgets, font, cx, cy + 2, cw - 6);
        shown.build(this, l);
        l.end();
        contentH = l.y() - cy;
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
    }

    private double maxScroll() { return Math.max(0, contentH - ch); }

    @Override
    public void onClose() { Mc.setScreen(parent); }

    @Override
    public void removed() {
        Settings.saveIfDirty();
        super.removed();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBackground(Gfx g, int mx, int my, float delta) {
        if (Prefs.Appearance.BLUR.on() || Minecraft.getInstance().level == null) drawVanillaBackground(g, mx, my, delta);
        int dim = Math.round(Prefs.Appearance.DIM.i() * 2.55f);
        if (dim > 0) g.fill(0, 0, width, height, Theme.alpha(0, dim));
    }

    private void setCtx(Gfx g, double mx, double my, float dt) {
        ctx.g = g;
        ctx.font = font;
        ctx.mx = (int) mx;
        ctx.my = (int) my;
        ctx.dt = dt * Prefs.Appearance.ANIM_SPEED.i() / 100f;
        ctx.screen = this;
    }

    @Override
    protected void draw(Gfx g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        drawVanilla(g, mx, my, delta);
        if (Math.abs(menuScale() - k) > 0.001f) { popover = null; layout(); }
        if (rebuildRequested) rebuild();
        g.push();
        g.scale(k, k);
        try {
            drawMenu(g, Math.round(mx / k), Math.round(my / k), dt);
        } finally {
            g.pop();
        }
    }

    private void drawMenu(Gfx g, int mx, int my, float dt) {
        scroll += (scrollTarget - scroll) * (Prefs.Appearance.ANIMATIONS.on() ? Math.min(1, dt * 18) : 1);
        if (Math.abs(scrollTarget - scroll) < 0.5) scroll = scrollTarget;

        int fill = Theme.alpha(Prefs.Appearance.GLASS.get(), Math.round(255 * Math.max(0.72f, Math.min(0.95f, Prefs.Appearance.OPACITY.i() / 100f))));
        Theme.glass(g, wx, wy, ww, wh, 0);
        Theme.frame(g, wx, wy, ww, wh, fill, PANEL_BORDER);
        Theme.boxPart(g, wx, wy, ww, wh, 0x22000000, wx + 1, wy + 1, wx + SIDE_W, wy + wh - 1);
        g.fill(wx + SIDE_W, wy + 1, wx + SIDE_W + 1, wy + wh - 1, Theme.LINE);
        g.fill(wx + SIDE_W + 1, wy + TOP_H, wx + ww - 1, wy + TOP_H + 1, Theme.LINE);
        int away = popover == null ? mx : -10000;
        drawSidebar(g, away, my);
        drawTop(g, away, my);

        int off = (int) Math.round(scroll);
        boolean in = popover == null && Theme.inside(mx, my, cx - 2, cy, cw + 4, ch);
        String tip = null;
        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
        g.push();
        g.translate(0, -off);
        setCtx(g, mx, in ? my + off : -10000, dt);
        for (Widget w : widgets) if (w.y + w.h >= cy + off - 2 && w.y <= cy + off + ch + 2) w.render(ctx);
        if (in) for (Widget w : widgets) if (w.over(ctx) && w.tooltip(ctx) != null) tip = w.tooltip(ctx);
        g.pop();
        g.disableScissor();
        if (maxScroll() > 0) {
            int barH = Math.max(18, (int) (ch * (ch / (double) contentH)));
            Theme.pill(g, cx + cw - 3, cy, 3, ch, Theme.LINE);
            Theme.pill(g, cx + cw - 3, cy + (int) ((ch - barH) * (scroll / maxScroll())), 3, barH, Theme.accent());
        }

        if (toast != null && System.currentTimeMillis() - toastAt < Prefs.Appearance.TOAST_SECONDS.i() * 1000L) {
            String t = Theme.fit(font, toast, cw - 20);
            int tw = Theme.width(font, t) + 16, tx = cx + (cw - tw) / 2, ty = wy + wh - 26;
            Theme.frame(g, tx, ty, tw, 16, Theme.POPUP, Theme.alpha(Theme.WARN, 0x80));
            Theme.text(g, font, t, tx + 8, ty + 4, Theme.WARN);
        }
        if (popover != null) {
            setCtx(g, mx, my, dt);
            popover.render(ctx);
        } else if (tip != null) {
            drawTooltip(g, tip, mx, my);
        }
    }

    private int navY(int i) { return wy + 44 + i * (NAV_H + 2); }

    private void drawSidebar(Gfx g, int mx, int my) {
        int x = wx + 10;
        Logo.draw(g, x, wy + 10, 20, 1f);
        int bx = x + Logo.widthFor(20) + 6;
        Theme.text(g, font, "VANTIX", bx, wy + 11, Theme.TEXT);
        Theme.small(g, font, "v" + Vantix.VERSION.split("[+]")[0], bx, wy + 22, Theme.DIM);
        List<Page> pages = Pages.main();
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            int y = navY(i);
            boolean sel = p == root && query.isBlank(), hot = Theme.inside(mx, my, wx + 6, y, SIDE_W - 12, NAV_H);
            if (sel) {
                Theme.frame(g, wx + 6, y, SIDE_W - 12, NAV_H, Theme.alpha(Theme.accent(), 0x26), Theme.alpha(Theme.accent(), 0x70));
                Theme.boxPart(g, wx + 6, y, SIDE_W - 12, NAV_H, Theme.accent(), wx + 7, y + 4, wx + 9, y + NAV_H - 4);
            } else if (hot) {
                Theme.box(g, wx + 6, y, SIDE_W - 12, NAV_H, Theme.ROW_HOVER);
            }
            Theme.icon(g, p.icon(), x + 4, y + 6, sel ? Theme.accentSoft() : hot ? Theme.TEXT : Theme.LABEL);
            Theme.text(g, font, p.title(), x + 17, y + 6, sel ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL);
        }
    }

    private int barY() { return wy + (TOP_H - BAR_H) / 2; }

    private int closeX() { return wx + ww - 10 - BAR_H; }

    private int headY() { return wy + TOP_H + 6; }

    private boolean canGoBack() { return !stack.isEmpty() && query.isBlank(); }

    private void drawTop(Gfx g, int mx, int my) {
        search.x = cx;
        search.y = barY();
        search.w = Math.max(90, Math.min(260, closeX() - 10 - cx));
        search.h = BAR_H;
        setCtx(g, mx, my, 0);
        search.render(ctx);
        boolean hot = Theme.inside(mx, my, closeX(), barY(), BAR_H, BAR_H);
        Theme.frame(g, closeX(), barY(), BAR_H, BAR_H, hot ? Theme.BAD : Theme.ROW, hot ? Theme.BORDER_HOT : Theme.BORDER);
        Theme.centered(g, font, "×", closeX() + BAR_H / 2, barY() + 5, Theme.TEXT);

        int x = cx, y = headY() + 6;
        if (canGoBack()) {
            boolean over = Theme.inside(mx, my, cx, y - 5, 18, 18);
            Theme.card(g, cx, y - 5, 18, 18, over ? Theme.ROW_HOVER : Theme.ROW, over);
            Theme.icon(g, Theme.Icon.BACK, cx + 5, y, Theme.TEXT);
            x += 24;
        }
        Theme.text(g, font, MenuEdits.upper(shown.title()), x, y, Theme.TEXT);
        g.fill(cx, headY() + HEAD_H - 3, wx + ww - 16, headY() + HEAD_H - 2, Theme.LINE);
    }

    private void drawTooltip(Gfx g, String tip, int mx, int my) {
        List<String> lines = Theme.wrap(font, tip, 210);
        int w = 0, h = lines.size() * 10 + 6;
        for (String s : lines) w = Math.max(w, Theme.width(font, s) + 10);
        int x = Math.max(4, Math.min(mx + 10, vw - w - 4)), y = Math.max(4, Math.min(my + 12, vh - h - 4));
        Theme.frame(g, x, y, w, h, Theme.POPUP, Theme.LINE);
        for (int i = 0; i < lines.size(); i++) Theme.text(g, font, lines.get(i), x + 5, y + 4 + i * 10, Theme.LABEL);
    }

    // ------------------------------------------------------------------ input

    private void pageCtx(double mx, double my) { setCtx(null, mx, my + Math.round(scroll), 0); }

    @Override
    protected boolean onClick(double evX, double evY, int button, boolean doubled) {
        double mx = evX / k, my = evY / k;
        if (popover != null) {
            setCtx(null, mx, my, 0);
            if (popover.over(ctx)) popoverPressed = popover.click(ctx, button);
            else popover = null;
            return true;
        }
        if (button == 0) {
            if (Theme.inside(mx, my, closeX(), barY(), BAR_H, BAR_H)) { onClose(); return true; }
            if (Theme.inside(mx, my, search.x, search.y, search.w, search.h)) {
                setCtx(null, mx, my, 0);
                search.click(ctx, button);
                return true;
            }
            List<Page> pages = Pages.main();
            for (int i = 0; i < pages.size(); i++) {
                if (!Theme.inside(mx, my, wx + 6, navY(i), SIDE_W - 12, NAV_H)) continue;
                if (pages.get(i) != root || !stack.isEmpty() || !query.isBlank()) { Widget.clickSound(); open(pages.get(i)); }
                return true;
            }
            if (canGoBack() && Theme.inside(mx, my, cx, headY() + 1, 18, 18)) { Widget.clickSound(); back(); return true; }
        }
        Widgets.TextBox.focused = null;
        if (!Theme.inside(mx, my, cx - 2, cy, cw + 4, ch)) return false;
        pageCtx(mx, my);
        for (int i = widgets.size() - 1; i >= 0; i--) {
            Widget w = widgets.get(i);
            if (w.over(ctx) && w.click(ctx, button)) {
                pressed = w;
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean onDrag(double evX, double evY, int button, double dx, double dy) {
        if (popoverPressed && popover != null) {
            setCtx(null, evX / k, evY / k, 0);
            popover.drag(ctx);
            return true;
        }
        if (pressed == null) return false;
        pageCtx(evX / k, evY / k);
        pressed.drag(ctx);
        return true;
    }

    @Override
    protected boolean onRelease(double evX, double evY, int button) {
        if (popoverPressed && popover != null) {
            setCtx(null, evX / k, evY / k, 0);
            popover.release(ctx);
        }
        popoverPressed = false;
        if (pressed != null) {
            pageCtx(evX / k, evY / k);
            pressed.release(ctx);
            pressed = null;
        }
        Settings.saveIfDirty();
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (popover != null) return true;
        if (maxScroll() > 0 && Theme.inside(mx / k, my / k, cx - 2, cy, cw + 4, ch)) {
            scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - scrollY * 28));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    protected boolean onKey(int key) {
        if (popover != null && popover.key(ctx, key) || search.key(ctx, key)) return true;
        for (Widget w : widgets) if (w.key(ctx, key)) return true;
        if (key != 256) return false;
        // Esc: the popover, then the search, then back a page, then out
        if (popover != null) popover = null;
        else if (!query.isBlank()) { query = ""; scroll = scrollTarget = 0; rebuild(); }
        else if (!stack.isEmpty()) back();
        else return false;
        return true;
    }

    @Override
    protected boolean onChar(int codepoint) {
        if (popover != null && popover.typed(ctx, codepoint) || search.typed(ctx, codepoint)) return true;
        for (Widget w : widgets) if (w.typed(ctx, codepoint)) return true;
        return false;
    }
}
