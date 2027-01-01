package vantage.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import vantage.config.Prefs;
import vantage.config.Settings;
import vantage.data.Store;
import vantage.ui.pages.ModsPage;
import vantage.ui.pages.Pages;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import vantage.compat.Gfx;
import vantage.compat.Mc;
import vantage.compat.VScreen;

/**
 * Vantage's menu (1.3.15-beta.9): one window with every page along the top, your profiles on the left with Edit layout under
 * them (or the page's own list, on Waypoints and Cosmetics), then the open page: its tabs or name with a search box beside
 * them, and what's on it. Pages scroll and are clipped to their area; sub-pages (a module's settings) open with a back button.
 */
public class MenuScreen extends VScreen {
    /** Sidebar width, top bar height and the tabs/title row under it. */
    private static final int SIDE_W = 132, TOP_H = 42, HEAD_H = 30;

    /** This page has the window to itself (Cosmetics, 2.0.1): no other pages along the top. Null for the menu. */
    private final Page alone;
    private List<Page> pages;
    private Page root;                          // the sidebar page that's open
    private final Deque<Page> stack = new ArrayDeque<>(); // sub-pages on top of it
    private final List<Widget> widgets = new ArrayList<>();
    private final List<Widget> side = new ArrayList<>();
    private final Widget.Ctx ctx = new Widget.Ctx();
    private Widget pressed;
    private boolean pressedSide;
    private Widget popover;
    /** The mouse went down inside the popover, so drags and the release go to it. */
    private boolean popoverPressed;
    /** Set while the fixed side panel handles a click, so popovers it opens aren't moved by the page's scroll. */
    private boolean inSide;
    private int wx, wy, ww, wh, cx, cy, cw, ch;  // window and page area
    private int sx, sy, sw, sh;                  // side panel, sw = 0 when the page has none
    /** Menu scale: everything is drawn k times the game's GUI size, in a vw x vh space. */
    private float k = 1;
    private int vw, vh;
    /** The smallest space the menu is laid out in; a scale that would leave less is lowered. */
    private static final int MIN_W = 440, MIN_H = 280;
    private double scroll, scrollTarget, sideScroll;
    private int contentH, sideH;
    private long lastNanos = System.nanoTime();
    private boolean rebuildRequested;
    private int builtFightsRev = Integer.MIN_VALUE;
    /** The Open Vantage key has been let go since the menu opened: pressing it again closes the menu. */
    private boolean armed;
    private String toast;
    private long toastAt;

    /** What's typed in the search box of a mod's own page: only its settings that match are shown. */
    private String filter = "";
    private final Widgets.TextBox filterBox = new Widgets.TextBox("menu.filter", "Search here...", () -> filter, q -> {
        filter = q;
        scroll = scrollTarget = 0;
        requestRebuild();
    });

    /** What's typed in the search box. While it isn't empty, the page shows every matching setting instead. */
    private String query = "";
    private final Widgets.TextBox search = new Widgets.TextBox("menu.search", "Search...", () -> query, q -> {
        query = q;
        scroll = scrollTarget = 0;
        requestRebuild();
    });

    /** The screen to go back to when the menu closes (Mod Menu's list, the main menu), or null to close to the game. */
    private Screen parent;

    public MenuScreen() { this((Page) null); }

    /** Opens the menu from another screen, such as Mod Menu; closing it goes back there. */
    public MenuScreen(Screen parent) {
        this((Page) null);
        this.parent = parent;
    }

    /** Bumps each time the menu opens, so pages can reset what they're viewing (the kit tabs) to what you play. */
    public static int opens;

    public MenuScreen(Page open) {
        super(Component.literal(open == Pages.LOCKER ? "Cosmetics" : Brand.NAME));
        opens++;
        alone = open == Pages.LOCKER && !open.gone() ? open : null;
        pages = alone != null ? List.of(alone) : sidebarPages();
        // opening the menu starts on the Mods page; only a page asked for opens elsewhere
        root = open != null && !open.gone() ? Pages.home(open) : pages.get(0);
        if (!isMain(root)) {
            stack.push(root);
            root = pages.get(0);
        }
        Page news = open == null ? vantage.ui.pages.NewsPage.unread() : null;   // a welcome or what's new, once
        if (news != null) stack.push(news);
    }

    /** Cosmetics, on a screen of its own; closing it goes back to {@code parent}. */
    public static MenuScreen cosmetics(Screen parent) { return new MenuScreen(Pages.LOCKER).from(parent); }

    /** Closing the menu goes back to {@code parent} (the main menu) instead of the game. */
    public MenuScreen from(Screen parent) {
        this.parent = parent;
        return this;
    }

    public Page current() { return stack.isEmpty() ? root : stack.peek(); }

    /** The sidebar in the owner's order, without hidden pages (they show, dimmed, while editing the menu). */
    private static List<Page> sidebarPages() {
        List<Page> all = MenuEdits.sort("sidebar", Pages.main(), Page::key), out = new ArrayList<>();
        for (Page p : all) if (p != Pages.SETTINGS && !MenuEdits.gone("page:" + p.key())) out.add(p);
        return out.isEmpty() ? all : out;
    }

    /** Pages that open on their own instead of on top of another: the side menu's, and Settings (the gear on top). */
    private boolean isMain(Page p) { return p == Pages.SETTINGS || pages.contains(p); }

    private int builtShape;
    private int builtEdits = Integer.MIN_VALUE, builtLocks = vantage.remote.Locks.revision();

    /** The owner changed the menu (or a new one came in): new sidebar, page built again. */
    private void editsChanged() {
        builtEdits = MenuEdits.revision();
        builtLocks = vantage.remote.Locks.revision();
        if (alone == null) pages = sidebarPages();
        else if (alone.gone()) { onClose(); return; }
        stack.removeIf(Page::gone);
        if (!isMain(root) || root.gone()) root = pages.get(0);
        rebuildRequested = true;
    }

    /** The page being drawn: the search results while something is typed in the search box, else the open page. */
    private Page shown() { return query.isBlank() ? current() : new SearchPage(query); }

    private Page shownPage;

    /** Whether the open page's panel on the right has room now. */
    public boolean hasSide() { return sw > 0; }

    /** The panel on the right shows something else now: from its top. */
    public void freshSide() { sideScroll = 0; rebuildRequested = true; }

    /** Types into the search box (used by tests). */
    public void devSearch(String q) {
        query = q;
        requestRebuild();
    }

    // ------------------------------------------------------------------ navigation

    public void open(Page p) {
        if (p.gone()) { toast("The Overglow team locked " + p.title() + " for now."); return; }
        if (p == Pages.LOCKER && alone == null) {   // it has a screen of its own
            Settings.saveIfDirty();
            Mc.setScreen(cosmetics(this));
            return;
        }
        query = filter = "";
        Pages.left();
        p = Pages.home(p);
        if (isMain(p)) {
            root = p;
            stack.clear();
        } else {
            stack.push(p);
        }
        scroll = scrollTarget = 0;
        popover = null;
        rebuild();
    }

    public void back() {
        filter = "";
        Pages.left();
        if (deeper(current())) current().up(current().path().size() - 1);
        else if (!stack.isEmpty()) stack.pop();
        scroll = scrollTarget = 0;
        rebuild();
    }

    /** Something is open in the page that its tabs don't show (a player, a cape). */
    private static boolean deeper(Page p) { return p.path() != null && p.path().size() > p.levels(); }

    /** The page now shows something else (another tab): from the top, after the current event. */
    public void fresh() {
        filter = "";
        Pages.left();
        Widgets.TextBox.focused = null;
        scroll = scrollTarget = 0;
        rebuildRequested = true;
    }

    /** A page on top was clicked: it opens on the tab you had, without what was open in that. */
    private void openHome(Page p) {
        p.up(p.levels());
        open(p);
    }

    /** Rebuild the page after the current event (lists that changed, etc.). */
    public void requestRebuild() { rebuildRequested = true; }

    /** When something on this page is due to be asked for again, so chats and live views keep going while you stay on it. */
    private static long dueAt = Long.MAX_VALUE;

    /** While a page is built: what it shows is only good until then. */
    public static void due(long at) { dueAt = Math.min(dueAt, at); }

    /** Opens a popover (given in screen coordinates), kept inside the screen. */
    public void openPopover(Widget w) {
        if (w.y + w.h > vh - 4) w.y = Math.max(4, w.y - w.h - 22);
        w.x = Math.max(4, Math.min(vw - w.w - 4, w.x));
        popover = w;
    }

    /** Converts a y position on the page to the screen (pages scroll; the side panel doesn't). */
    public int screenY(int pageY) { return inSide ? pageY - (int) Math.round(sideScroll) : pageY - (int) Math.round(scroll); }

    /** The first line of the page that shows, in page positions. */
    public int pageTop() { return cy + (int) Math.round(scroll); }

    public void closePopover() { popover = null; }

    /** Asks first, then opens a web page in the browser, and comes back here. */
    public void openLink(String url) {
        net.minecraft.client.gui.screens.ConfirmLinkScreen.confirmLinkNow(this, java.net.URI.create(url), false);
    }

    /** A short message at the bottom of the window. */
    public void toast(String text) {
        toast = text;
        toastAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ layout

    /**
     * How much bigger than the game's GUI the menu draws: 1 for Auto, else the chosen scale over the game's.
     * A chosen scale that would leave less than MIN_W x MIN_H is lowered, like Minecraft's own GUI scale.
     */
    private float menuScale() {
        int choice = Prefs.Appearance.MENU_SCALE.i();
        if (choice <= 0) return 1;
        Minecraft mc = Minecraft.getInstance();
        double game = mc.getWindow().getGuiScale();
        int fbW = mc.getWindow().getWidth(), fbH = mc.getWindow().getHeight();
        int scale = choice;
        while (scale > 1 && (fbW / scale < MIN_W || fbH / scale < MIN_H)) scale--;
        return game <= 0 ? 1 : (float) (scale / game);
    }

    @Override
    protected void init() {
        super.init();
        layout();
        ctx.screen = this;
    }

    /** Tells the font how many screen pixels one of the menu's units is. */
    private void base() { Face.base((float) (k * Minecraft.getInstance().getWindow().getGuiScale())); }

    private void layout() {
        k = menuScale();
        vw = Math.round(width / k);
        vh = Math.round(height / k);
        base();
        rebuild();
    }

    /** Sizes the window (the same for every page), fitted to the screen. */
    private void fitWindow() {
        Page p = shownPage != null ? shownPage : current();
        ww = Math.min(p.preferredWidth(), vw - 12);
        wh = Math.min(p.preferredHeight(), vh - 12);
        wx = (vw - ww) / 2;
        wy = (vh - wh) / 2;
        int px = wx + SIDE_W + 16, pw = wx + ww - 16 - px;
        int sideW = query.isBlank() ? p.sideWidth() : 0;
        if (sideW > 0 && pw - sideW - 10 < p.leastWidth()) sideW = 0;   // too narrow: no side panel
        sw = sideW;
        cx = px;
        cw = sideW > 0 ? pw - sideW - 10 : pw;
        cy = wy + TOP_H + HEAD_H + 10;
        ch = wy + wh - 12 - cy;
        sectionTabs = null;
        List<Page.Section> sections = query.isBlank() && stack.isEmpty() && !deeper(p) ? p.sections() : null;
        if (sections != null && sections.size() > 1) sectionTabs = new MoreWidgets.Tabs(sections, this::openSection);
        sx = cx + cw + 10;
        sy = wy + TOP_H + 4;
        sh = wy + wh - 8 - sy;
    }

    /** The page's sections, in place of its name; null for a page without any, and while something is open in one. */
    private MoreWidgets.Tabs sectionTabs;

    private void openSection(Page.Section to) {
        query = "";
        current().up(current().levels());
        to.go().run();
        fresh();
    }

    /** Which line each tab goes on when they're this wide, with this gap between them and this much room. */
    static int[] lines(int[] widths, int gap, int room) {
        int[] out = new int[widths.length];
        int x = 0;
        for (int i = 0; i < widths.length; i++) {
            if (i > 0) out[i] = x + widths[i] > room ? out[i - 1] + 1 : out[i - 1];
            x = (i > 0 && out[i] == out[i - 1] ? x : 0) + widths[i] + gap;
        }
        return out;
    }

    /** The cards on the page that can swap places while editing the menu. */
    private List<MenuEdits.Run> runs = List.of();

    private void rebuild() {
        base();
        MenuEdits.scope(true);
        try {
            rebuildNow();
        } finally {
            MenuEdits.scope(false);
        }
    }

    /** The page's name for its card order: its title, and which tab. */
    private String pageKey(Page p) {
        if (!query.isBlank()) return null;
        if (p.path() != null) return p.path().isEmpty() ? p.key() : p.key() + "#" + String.join("/", p.path());
        return p.tabs() != null && stack.isEmpty() ? p.key() + "#" + p.selectedTab() : p.key();
    }

    private void rebuildNow() {
        rebuildRequested = false;
        dueAt = Long.MAX_VALUE;
        builtFightsRev = vantage.data.Store.fightsRevision();
        builtEdits = MenuEdits.revision();
        shownPage = shown();
        builtShape = shownPage.shape();
        fitWindow();
        widgets.clear();
        side.clear();
        pressed = null;
        drag = 0;
        MenuEdits.page = pageKey(shownPage);
        Layout l = new Layout(widgets, font, cx, cy + 2, cw - 8);
        if (filtering()) l.filter(filter);
        shownPage.build(this, l);
        if (sw == 0 && query.isBlank() && shownPage.sideWidth() > 0 && shownPage.sideBelow()) {   // no room beside the page: under it
            l.end();
            l.gap(8);
            shownPage.buildSide(this, l);
        }
        l.end();
        contentH = l.y() - cy;
        runs = MenuEdits.page != null ? MenuEdits.arrange(widgets, MenuEdits.page) : List.of();
        if (!runs.isEmpty()) {
            int bottom = cy;
            for (Widget w : widgets) bottom = Math.max(bottom, w.y + w.h);
            contentH = Math.min(contentH, bottom - cy + Layout.CARD_GAP);
        }
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        if (sw > 0) {
            Layout s = new Layout(side, font, sx + 8, sy + 6, sw - 16);
            shownPage.buildSide(this, s);
            s.end();
            sideH = s.y() - sy;
            sideScroll = Math.max(0, Math.min(maxSideScroll(), sideScroll));
        }
    }

    /** The search box looks through this page only. */
    private boolean filtering() { return query.isBlank() && current().searchable(); }

    private Widgets.TextBox box() { return filtering() ? filterBox : search; }

    private double maxScroll() { return Math.max(0, contentH - ch); }

    private double maxSideScroll() { return Math.max(0, sideH + 4 - sh); }

    @Override
    public void onClose() {
        Settings.saveIfDirty();
        Store.saveIfDirty();
        if (parent != null) Mc.setScreen(parent);
        else super.onClose();
    }

    /** Esc: out of Vantage and back in the game (or on the title screen), however deep you were. */
    private void leave() {
        Widgets.TextBox.focused = null;
        Settings.saveIfDirty();
        Store.saveIfDirty();
        Mc.setScreen(Minecraft.getInstance().level == null ? parent : null);
    }

    @Override
    public void removed() {
        Pages.left();
        vantage.badge.Capes.held = -1;
        Settings.saveIfDirty();
        Store.saveIfDirty();
        super.removed();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void drawBackground(Gfx g, int mx, int my, float delta) {
        if (Prefs.Appearance.BLUR.on() || Minecraft.getInstance().level == null) {
            drawVanillaBackground(g, mx, my, delta);
        }
        int dim = Math.round(Prefs.Appearance.DIM.i() * 2.55f);
        if (dim > 0) g.fill(0, 0, width, height, Theme.alpha(0, dim));
        Seasonal.draw(g, width, height);
    }

    private void setCtx(Gfx g, int mx, int my, float dt) {
        ctx.g = g;
        ctx.font = font;
        ctx.mx = mx;
        ctx.my = my;
        ctx.dt = dt * Prefs.Appearance.ANIM_SPEED.i() / 100f;
        ctx.screen = this;
    }

    @Override
    protected void draw(Gfx g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        if (!armed && !vantage.Vantage.openKeyHeld()) armed = true;
        drawVanilla(g, mx, my, delta);
        MenuEdits.scope(true);
        try {
            drawEdited(g, mx, my, dt);
        } finally {
            MenuEdits.scope(false);
            MenuEdits.probing(false);
        }
    }

    private void drawEdited(Gfx g, int mx, int my, float dt) {
        base();
        MenuEdits.frame(mx, my);
        if (builtEdits != MenuEdits.revision() || builtLocks != vantage.remote.Locks.revision()) editsChanged();
        if (!MenuEdits.editing() && drag != 0) drag = 0;
        if (Math.abs(menuScale() - k) > 0.001f) { popover = null; layout(); }
        if (shownPage != null && shownPage.shape() != builtShape) rebuildRequested = true;
        if (current().showsFights() && builtFightsRev != vantage.data.Store.fightsRevision() && popover == null) rebuildRequested = true;
        if (System.currentTimeMillis() >= dueAt && popover == null && pressed == null && drag == 0) rebuildRequested = true;
        if (rebuildRequested) rebuild();
        g.push();
        g.scale(k, k);
        Theme.textOn(windowFill());
        try {
            drawMenu(g, Math.round(mx / k), Math.round(my / k), dt);
        } finally {
            Theme.textOn(0xFF000000);
            g.pop();
        }
        // edit mode: a box round the text under the mouse
        String hov = MenuEdits.hovered();
        if (hov != null && popover == null && drag == 0) {
            float[] b = MenuEdits.hoveredBox();
            int x1 = (int) Math.floor(b[0]) - 2, y1 = (int) Math.floor(b[1]) - 2, x2 = (int) Math.ceil(b[2]) + 2, y2 = (int) Math.ceil(b[3]) + 2;
            g.outline(x1, y1, x2 - x1, y2 - y1, Theme.accent());
        }
    }

    /** The glass of the window, or the background of the theme you wear. */
    private static int windowFill() {
        var own = vantage.remote.Live.byId("themes", Prefs.Community.THEME.get());
        if (own == null || !own.has("bg")) return Theme.menuFill(0.95f);
        return Theme.menuFill(Theme.alpha(vantage.remote.Live.color(own, "bg", Prefs.Appearance.GLASS.get()), Prefs.Appearance.GLASS.get() >>> 24), 0.95f);
    }

    private static final int PANEL_BORDER = 0x339FB8D0;

    private void drawMenu(Gfx g, int mx, int my, float dt) {
        scroll += (scrollTarget - scroll) * (Prefs.Appearance.ANIMATIONS.on() ? Math.min(1, dt * 18) : 1);
        if (Math.abs(scrollTarget - scroll) < 0.5) scroll = scrollTarget;

        // the window, its sidebar, the line under the top bar
        Theme.glass(g, wx, wy, ww, wh, 0);
        Theme.frame(g, wx, wy, ww, wh, windowFill(), PANEL_BORDER);
        Theme.boxPart(g, wx, wy, ww, wh, 0x22000000, wx + 1, wy + 1, wx + SIDE_W, wy + wh - 1);
        g.fill(wx + SIDE_W, wy + 1, wx + SIDE_W + 1, wy + wh - 1, Theme.LINE);
        g.fill(wx + SIDE_W + 1, wy + TOP_H, wx + ww - 1, wy + TOP_H + 1, Theme.LINE);
        if (sw > 0) {
            g.fill(sx - 5, wy + TOP_H + 1, sx - 4, wy + wh - 1, Theme.LINE);
            Theme.boxPart(g, wx, wy, ww, wh, 0x18000000, sx - 4, wy + TOP_H + 1, wx + ww - 1, wy + wh - 1);
        }
        boolean free = popover == null;
        MenuEdits.probing(free && drag == 0);
        drawSidebar(g, free ? mx : -10000, my);
        drawTopBar(g, free ? mx : -10000, my);
        drawHead(g, free ? mx : -10000, my);

        // page, clipped to its area and scrolled
        int off = (int) Math.round(scroll);
        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
        g.push();
        g.translate(0, -off);
        boolean inContent = Theme.inside(mx, my, cx - 2, cy, cw + 4, ch) && free;
        MenuEdits.probing(inContent && drag == 0);
        setCtx(g, mx, inContent && drag == 0 ? my + off : -10000, dt);
        for (Widget w : widgets) {
            if (w.y + w.h < cy + off - 2 || w.y > cy + off + ch + 2) continue;
            w.render(ctx);
        }
        MenuEdits.probing(false);
        if (MenuEdits.editing()) drawCardMarks(g, inContent ? mx : -10000, my + off);
        String tip = null;
        if (inContent) for (Widget w : widgets) if (w.over(ctx)) { String t = w.tooltip(ctx); if (t != null) tip = t; }
        g.pop();
        g.disableScissor();

        if (maxScroll() > 0) {
            int barH = Math.max(18, (int) (ch * (ch / (double) contentH)));
            int barY = cy + (int) ((ch - barH) * (scroll / maxScroll()));
            Theme.pill(g, cx + cw - 3, cy, 3, ch, Theme.LINE);
            Theme.pill(g, cx + cw - 3, barY, 3, barH, Theme.accent());
        }

        // the fixed side panel
        if (sw > 0) {
            int soff = (int) Math.round(sideScroll);
            g.enableScissor(sx, sy, sx + sw, sy + sh);
            g.push();
            g.translate(0, -soff);
            boolean inSidePanel = Theme.inside(mx, my, sx, sy, sw, sh) && free;
            MenuEdits.probing(inSidePanel && drag == 0);
            setCtx(g, mx, inSidePanel ? my + soff : -10000, dt);
            for (Widget w : side) w.render(ctx);
            MenuEdits.probing(false);
            if (inSidePanel) for (Widget w : side) if (w.over(ctx)) { String t = w.tooltip(ctx); if (t != null) tip = t; }
            g.pop();
            g.disableScissor();
        }

        MenuEdits.probing(false);
        if (drag != 0 && dragging) drawDrag(g, mx, my);
        if (MenuEdits.editing() && drag == 0 && popover == null && MenuEdits.hovered() != null) {
            String k2 = MenuEdits.hoveredKey();
            tip = "Right-click to rename" + (MenuEdits.hideable(k2) ? " or hide" : "")
                    + (k2 != null && (k2.startsWith("card:") || k2.startsWith("page:") || k2.startsWith("hud:")) ? ". Drag to move" : "");
        }

        // toast at the bottom of the page
        if (toast != null && System.currentTimeMillis() - toastAt < Prefs.Appearance.TOAST_SECONDS.i() * 1000L) {
            String t = Theme.fit(font, toast, cw - 20);
            int tw = Theme.width(font, t) + 16, tx = cx + (cw - tw) / 2, ty = wy + wh - 26;
            Theme.frame(g, tx, ty, tw, 16, Theme.POPUP, Theme.alpha(Theme.WARN, 0x80));
            Theme.text(g, font, t, tx + 8, ty + 4, Theme.WARN);
        }

        if (popover != null) {
            setCtx(g, mx, my, dt);
            popover.render(ctx);
        }
        if (tip == null) tip = chromeTip;
        if (tip != null && popover == null) drawTooltip(g, tip, mx, my);
    }

    // ------------------------------------------------------------------ the left column

    private String chromeTip;
    private static final int NAV_H = 20, NAV_STEP = 23;
    private double navScroll;

    private int footY() { return wy + wh - 30; }

    /** Edit layout is the wide button at the bottom, Reset layout the small one beside it. */
    private int editW() { return SIDE_W - 20 - 22; }

    private long resetAsked;

    /** What the left column lists: the open page's own list, or your profiles. */
    private List<Page.Nav> nav() {
        List<Page.Nav> own = query.isBlank() || alone != null ? lister().nav(this) : null;
        if (own != null) return own;
        List<Page.Nav> out = new ArrayList<>();
        String on = vantage.config.Profiles.active();
        for (String p : vantage.config.Profiles.list()) out.add(new Page.Nav(p, null, null, p.equals(on), () -> {
            if (p.equals(vantage.config.Profiles.active()) || !vantage.config.Profiles.use(p)) return;
            toast("Switched to " + p + ".");
            rebuild();
        }));
        return out;
    }

    /** Whose list is on the left. */
    private Page lister() { return alone != null && current().nav(this) == null ? alone : current(); }

    private boolean ownNav() { return alone != null || query.isBlank() && current().nav(this) != null; }

    /** The small buttons over the big one: only under your profiles. */
    private static final String[] PROFILE_BUTTONS = {"New profile", "Share profiles"};

    private int smallY(int i) { return footY() - 46 + i * 20; }

    private int navTop() { return wy + TOP_H + (alone != null ? 14 : 26); }

    private int navBottom() { return (ownNav() ? footY() : smallY(0)) - 6; }

    private double maxNav() { return Math.max(0, nav().size() * NAV_STEP - (navBottom() - navTop())); }

    private void drawSidebar(Gfx g, int mx, int my) {
        int x = wx + 10, top = navTop(), bottom = navBottom();
        String tip = null;
        boolean own = ownNav();
        if (MenuEdits.editing()) {
            Theme.small(g, font, "EDITING THE MENU", x + 2, wy + TOP_H + 12, Theme.WARN);
            chromeTip = null;
            drawTools(g, mx, my);
            return;
        }
        if (alone == null) Theme.small(g, font, own ? railName(current()) : "Profiles", x + 2, wy + TOP_H + 12, Theme.DIM);
        navScroll = Math.max(0, Math.min(maxNav(), navScroll));
        int ny = top - (int) Math.round(navScroll);
        g.enableScissor(wx + 1, top, wx + SIDE_W, bottom);
        for (Page.Nav n : nav()) {
            if (ny + NAV_H >= top && ny <= bottom) {
                boolean hot = my >= top && my < bottom && Theme.inside(mx, my, x, ny, SIDE_W - 20, NAV_H);
                if (n.on()) {
                    Theme.box(g, x, ny, SIDE_W - 20, NAV_H, Theme.tint(Theme.accent(), 0x2C));
                    Theme.pill(g, x, ny + 5, 2, NAV_H - 10, Theme.accent());
                } else if (hot) Theme.box(g, x, ny, SIDE_W - 20, NAV_H, 0x12FFFFFF);
                int tx = x + 9, c = n.on() ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL;
                if (n.icon() != null) {
                    Theme.icon(g, n.icon(), tx, ny + 6, n.on() ? Theme.accentSoft() : c);
                    tx += 15;
                }
                int right = x + SIDE_W - 28;
                if (n.count() != null) {
                    Theme.right(g, font, n.count(), right, ny + 6, Theme.DIM);
                    right -= Theme.width(font, n.count()) + 6;
                }
                if (!own && (n.on() || hot)) {   // rename or delete it
                    boolean pen = hot && mx >= right - 14;
                    Theme.icon(g, Theme.Icon.BRUSH, right - 8, ny + 6, pen ? Theme.TEXT : Theme.DIM);
                    if (pen) tip = "Rename or delete profiles";
                    right -= 16;
                }
                Theme.text(g, font, Theme.fit(font, n.name(), right - tx), tx, ny + 6, c);
            }
            ny += NAV_STEP;
        }
        g.disableScissor();

        int fy = footY();
        Page.Tool button = own ? lister().navButton() : null;
        if (own) {
            if (button != null) Widgets.button(g, font, x, fy, SIDE_W - 20, 18, button.tip(), button.icon(), true, Theme.inside(mx, my, x, fy, SIDE_W - 20, 18), true);
            chromeTip = null;
            return;
        }
        for (int i = 0; i < PROFILE_BUTTONS.length; i++) {
            boolean hot = Theme.inside(mx, my, x, smallY(i), SIDE_W - 20, 17);
            Theme.frame(g, x, smallY(i), SIDE_W - 20, 17, hot ? 0x18FFFFFF : 0, hot ? Theme.BORDER_HOT : Theme.BORDER);
            Theme.centered(g, font, PROFILE_BUTTONS[i], x + (SIDE_W - 20) / 2, smallY(i) + 5, hot ? Theme.TEXT : Theme.LABEL);
        }
        // Edit layout at the bottom with Reset layout beside it, whatever page is open
        int bw = editW(), rx = x + bw + 4;
        boolean rHot = Theme.inside(mx, my, rx, fy, 18, 18), sure = System.currentTimeMillis() - resetAsked < 4000;
        Widgets.button(g, font, x, fy, bw, 18, "Edit layout", Theme.Icon.MOVE, true, Theme.inside(mx, my, x, fy, bw, 18), true);
        Theme.frame(g, rx, fy, 18, 18, rHot ? Theme.ROW_HOVER : Theme.CONTROL, sure ? Theme.WARN : rHot ? Theme.BORDER_HOT : Theme.BORDER);
        Theme.icon(g, Theme.Icon.RESET, rx + 5, fy + 5, sure ? Theme.WARN : rHot ? Theme.TEXT : Theme.LABEL);
        if (rHot) tip = sure ? "Click again to reset the layout" : "Reset layout: puts every HUD mod back in its starting place";
        chromeTip = tip;
    }

    private boolean clickSidebar(double mx, double my) {
        int x = wx + 10, w = SIDE_W - 20;
        if (my >= navTop() && my < navBottom()) {
            int i = (int) Math.floor((my - navTop() + Math.round(navScroll)) / NAV_STEP);
            List<Page.Nav> nav = nav();
            if (mx >= x && mx < x + w && i >= 0 && i < nav.size() && (my - navTop() + Math.round(navScroll)) % NAV_STEP < NAV_H) {
                Widget.clickSound();
                Widgets.TextBox.focused = null;
                if (!ownNav() && mx >= x + SIDE_W - 42) open(Pages.SETTINGS.at(vantage.ui.pages.SettingsPage.PROFILES));
                else {
                    if (alone != null && lister() == alone) stack.clear();
                    nav.get(i).go().run();
                }
                return true;
            }
            return false;
        }
        if (ownNav()) {
            Page.Tool b = lister().navButton();
            if (b == null || !Theme.inside(mx, my, x, footY(), w, 18)) return false;
            Widget.clickSound();
            b.run().run();
            return true;
        }
        if (Theme.inside(mx, my, x, smallY(0), w, 17)) {
            Widget.clickSound();
            String n = vantage.config.Profiles.create("Profile");
            toast("Made " + n + " from your current settings.");
            open(Pages.SETTINGS.at(vantage.ui.pages.SettingsPage.PROFILES));
            return true;
        }
        if (Theme.inside(mx, my, x, smallY(1), w, 17)) { Widget.clickSound(); open(new vantage.ui.pages.SharePage()); return true; }
        if (Theme.inside(mx, my, x, footY(), editW(), 18)) {
            Widget.clickSound();
            Mc.setScreen(new vantage.hud.HudEditorScreen(this));
            return true;
        }
        if (Theme.inside(mx, my, x + editW() + 4, footY(), 18, 18)) {
            Widget.clickSound();
            if (System.currentTimeMillis() - resetAsked >= 4000) { resetAsked = System.currentTimeMillis(); toast("Click it again to put every HUD mod back in its starting place."); return true; }
            resetAsked = 0;
            vantage.hud.Hud.resetAllLayouts();
            toast("Every HUD element is back in its starting place.");
            return true;
        }
        return false;
    }

    /** The name along the top: the page title, shortened where it's long. */
    private static String railName(Page p) {
        String t = p.title();
        return switch (t) {
            case "Replay Settings" -> "Replays";
            case "HUD" -> "Mods";
            case "Waypoints" -> "Map";
            default -> t;
        };
    }

    // ------------------------------------------------------------------ top bar

    /** "v1.3.3-beta.20", without the Minecraft version the jar's version carries after the +. */
    private static String versionLabel() {
        String v = vantage.Vantage.VERSION;
        int plus = v.indexOf('+');
        return "v" + (plus > 0 ? v.substring(0, plus) : v);
    }

    private static final int BAR_H = 18;

    private int barY() { return wy + (TOP_H - BAR_H) / 2; }

    private int closeX() { return wx + ww - 10 - BAR_H; }

    // the pages along the top, then what's on the right; everything gets shorter in a small window
    private int[] navX = new int[0], navW = new int[0];
    private int pagePad, youW, keyW;
    private boolean pageIcons;

    /** Settings, Keybinds and Edit the menu: not on a screen that's only one page. */
    private boolean tools() { return alone == null; }

    private int cardX() { return closeX() - 5 - youW; }

    private int keysX() { return cardX() - 5 - keyW; }

    private int cogX() { return keysX() - 5 - BAR_H; }

    private int editX() { return cogX() - 5 - BAR_H; }

    private void layoutTop() {
        int n = pages.size();
        if (navX.length != n) { navX = new int[n]; navW = new int[n]; }
        int names = 0;
        for (Page p : pages) names += Theme.width(font, MenuEdits.t(railName(p)));
        int x = wx + SIDE_W + 14, fixed = 3 * (BAR_H + 5) + 10 + (MenuEdits.allowed() ? BAR_H + 5 : 0), room = wx + ww - x - fixed;
        int you = Math.min(110, Theme.width(font, You.name()) + 27), keys = Theme.width(font, "Keybinds") + 22;
        pageIcons = false;
        pagePad = 9;
        keyW = keys;
        youW = you;
        if (names + n * 20 + keyW + youW + 5 > room) youW = BAR_H;
        if (names + n * 20 + keyW + youW + 5 > room) pagePad = 5;
        if (names + n * 12 + keyW + youW + 5 > room) keyW = BAR_H;
        if (names + n * 12 + keyW + youW + 5 > room) pageIcons = true;
        for (int i = 0; i < n; i++) {
            navX[i] = x;
            navW[i] = pageIcons ? 20 : Theme.width(font, MenuEdits.t(railName(pages.get(i)))) + 2 * pagePad;
            x += navW[i] + 2;
        }
    }

    private void drawPages(Gfx g, int mx, int my) {
        int y = barY();
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            boolean sel = p == root && query.isBlank(), hot = Theme.inside(mx, my, navX[i], y, navW[i], BAR_H);
            if (sel) Theme.box(g, navX[i], y, navW[i], BAR_H, Theme.CONTROL);
            else if (hot) Theme.box(g, navX[i], y, navW[i], BAR_H, 0x12FFFFFF);
            boolean locked = vantage.remote.Locks.marked("page:" + p.key()), hidden = MenuEdits.hidden("page:" + p.key());
            int c = locked || hidden ? Theme.WARN : sel ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL;
            MenuEdits.key("page:" + p.key());
            if (pageIcons) Theme.icon(g, p.icon(), navX[i] + 6, y + 5, c);
            else Theme.text(g, font, railName(p), navX[i] + pagePad, y + 5, c);
            MenuEdits.key(null);
            if (hot && (pageIcons || locked || hidden)) chromeTip = p.title() + (locked ? ": locked" : hidden ? ": hidden" : "");
        }
    }

    // ------------------------------------------------------------------ editing the menu (owner, Mod Mode)

    private static final String[] TOOLS = {"Save for everyone", "Undo", "Reset all", "Done"};
    private boolean confirmDone;

    private int toolY(int i) { return navTop() + i * 24; }

    private void drawTools(Gfx g, int mx, int my) {
        int x = wx + 10, w = SIDE_W - 20;
        boolean dirty = MenuEdits.dirty(), saving = MenuEdits.saving();
        boolean[] on = {dirty && !saving, dirty && !saving, !saving, !saving};
        for (int i = 0; i < TOOLS.length; i++) {
            boolean hot = Theme.inside(mx, my, x, toolY(i), w, BAR_H);
            Widgets.button(g, font, x, toolY(i), w, BAR_H, TOOLS[i], null, i == 0, hot, on[i]);
            if (hot) chromeTip = switch (i) {
                case 0 -> "Commit your menu edits to client.json: every Overglow player gets them";
                case 1 -> "Throw away what you haven't saved";
                case 2 -> "Clear every edit: the menu as it ships. Save to give it to everyone";
                default -> "Stop editing the menu";
            };
        }
        Theme.small(g, font, saving ? "Saving..." : dirty ? "Not saved yet" : "Nothing changed", x + 2, toolY(TOOLS.length) + 4, dirty ? Theme.WARN : Theme.DIM);
    }

    private boolean clickTools(double mx, double my) {
        for (int i = 0; i < TOOLS.length; i++) {
            if (!Theme.inside(mx, my, wx + 10, toolY(i), SIDE_W - 20, BAR_H)) continue;
            boolean dirty = MenuEdits.dirty();
            if (MenuEdits.saving()) return true;
            switch (i) {
                case 0 -> { if (dirty) { Widget.clickSound(); MenuEdits.save(); } }
                case 1 -> { if (dirty) { Widget.clickSound(); MenuEdits.undo(); toast("Back to the menu everyone has."); } }
                case 2 -> { Widget.clickSound(); MenuEdits.resetAll(); toast("Every edit cleared. Save for everyone to give them the menu as it ships."); }
                default -> {
                    Widget.clickSound();
                    if (dirty && !confirmDone) {
                        confirmDone = true;
                        toast("Your edits aren't saved. Press Done again to throw them away.");
                        return true;
                    }
                    MenuEdits.stop();
                }
            }
            if (i != 3) confirmDone = false;
            return true;
        }
        return false;
    }

    /** While editing: titled cards show they can be dragged; hidden ones are dimmed. Page space. */
    private void drawCardMarks(Gfx g, int mx, int myPage) {
        int off = (int) Math.round(scroll);
        g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
        g.push();
        g.translate(0, -off);
        for (MenuEdits.Run r : runs) {
            for (MenuEdits.Card c : r.cards) {
                if (c.title == null) continue;
                Widgets.CardBg b = c.bg;
                if (MenuEdits.hidden(c.key(MenuEdits.page))) {
                    Theme.box(g, b.x, b.y, b.w, b.h, 0x90000000);
                    Theme.small(g, font, "HIDDEN", b.x + b.w - 34, b.y + 7, Theme.WARN);
                }
                Widget h = heading(c);
                if (h != null && Theme.inside(mx, myPage, h.x, h.y, h.w, h.h)) g.outline(b.x, b.y, b.w, b.h, Theme.tint(Theme.accent(), 0xA0));
            }
        }
        g.pop();
        g.disableScissor();
    }

    private static Widget heading(MenuEdits.Card c) {
        for (Widget m : c.members) if (m instanceof Widgets.Heading) return m;
        return null;
    }

    // dragging: 1 a sidebar page, 2 a card, 3 a HUD tile
    private int drag;
    private boolean dragging;
    private double dragX0, dragY0;
    private int dragIndex;
    private MenuEdits.Run dragRun;
    private Widget dragWidget;
    private String dragLabel;

    private boolean startDrag(double mx, double my) {
        for (int i = 0; i < Math.min(pages.size(), navX.length); i++) {
            if (Theme.inside(mx, my, navX[i], barY(), navW[i], BAR_H)) {
                beginDrag(1, mx, my);
                dragIndex = i;
                dragLabel = MenuEdits.t(railName(pages.get(i)));
                return true;
            }
        }
        if (!Theme.inside(mx, my, cx - 2, cy, cw + 4, ch)) return false;
        double py = my + Math.round(scroll);
        for (MenuEdits.Run r : runs) {
            for (int i = 0; i < r.cards.size(); i++) {
                MenuEdits.Card c = r.cards.get(i);
                Widget h = c.title != null ? heading(c) : null;
                if (h != null && Theme.inside(mx, py, h.x, h.y, h.w, h.h)) {
                    beginDrag(2, mx, my);
                    dragRun = r;
                    dragIndex = i;
                    dragLabel = MenuEdits.t(c.title);
                    return true;
                }
            }
        }
        for (Widget w : widgets) {
            if (w instanceof Movable mv && Theme.inside(mx, py, w.x, w.y, w.w, w.h)) {
                beginDrag(3, mx, my);
                dragWidget = w;
                dragLabel = MenuEdits.t(mv.moveKey());
                return true;
            }
        }
        return false;
    }

    private void beginDrag(int kind, double mx, double my) {
        drag = kind;
        dragging = false;
        dragX0 = mx;
        dragY0 = my;
        confirmDone = false;
    }

    /** What the right-clicked text belongs to: what it was drawn with, else the setting row under the mouse. */
    private String editKeyAt(double mx, double my) {
        String k = MenuEdits.hoveredKey();
        if (k != null) return k;
        List<Widget> list = sw > 0 && Theme.inside(mx, my, sx, sy, sw, sh) ? side : widgets;
        double py = my + Math.round(list == side ? sideScroll : scroll);
        for (Widget w : list) if (w instanceof Widgets.LabelRow r && r.editKey != null && Theme.inside(mx, py, w.x, w.y, w.w, w.h)) return r.editKey;
        return null;
    }

    /** Where a dragged sidebar page or card would go: the index among the others. */
    private int dropIndex(int[] tops, int[] heights, int from, double y) {
        int j = 0;
        for (int i = 0; i < tops.length; i++) if (i != from && tops[i] + heights[i] / 2.0 < y) j++;
        return j;
    }

    private int[][] runBoxes(MenuEdits.Run r) {
        int[] t = new int[r.cards.size()], h = new int[r.cards.size()];
        for (int i = 0; i < t.length; i++) { t[i] = r.cards.get(i).bg.y; h[i] = r.cards.get(i).bg.h; }
        return new int[][]{t, h};
    }

    private Widget tileAt(double mx, double py) {
        for (Widget w : widgets)
            if (w != dragWidget && w instanceof Movable mv && ((Movable) dragWidget).moveGroup().equals(mv.moveGroup())
                    && Theme.inside(mx, py, w.x, w.y, w.w, w.h)) return w;
        return null;
    }

    private void drawDrag(Gfx g, int mx, int my) {
        int off = (int) Math.round(scroll);
        int lineColor = Theme.accent();
        if (drag == 1) {
            int n = Math.min(pages.size(), navX.length);
            int j = dropIndex(navX, navW, dragIndex, mx);
            List<Integer> others = new ArrayList<>();
            for (int i = 0; i < n; i++) if (i != dragIndex) others.add(i);
            int last = others.isEmpty() ? 0 : others.get(others.size() - 1);
            int lx = others.isEmpty() ? navX[0] : j < others.size() ? navX[others.get(j)] - 1 : navX[last] + navW[last] + 1;
            g.fill(lx - 1, barY(), lx + 1, barY() + BAR_H, lineColor);
        } else if (drag == 2 && dragRun != null) {
            int[][] b = runBoxes(dragRun);
            int j = dropIndex(b[0], b[1], dragIndex, my + off);
            List<Integer> others = new ArrayList<>();
            for (int i = 0; i < b[0].length; i++) if (i != dragIndex) others.add(i);
            Widgets.CardBg first = dragRun.cards.get(0).bg;
            int ly = others.isEmpty() ? first.y : j < others.size() ? b[0][others.get(j)] - Layout.CARD_GAP / 2
                    : b[0][others.get(others.size() - 1)] + b[1][others.get(others.size() - 1)] + Layout.CARD_GAP / 2;
            ly -= off;
            if (ly >= cy && ly <= cy + ch) g.fill(first.x, ly - 1, first.x + first.w, ly + 1, lineColor);
        } else if (drag == 3 && dragWidget != null) {
            Widget t = tileAt(mx, my + off);
            if (t != null && t.y - off >= cy - t.h && t.y - off <= cy + ch) {
                g.enableScissor(cx - 2, cy, cx + cw + 2, cy + ch);
                g.outline(t.x - 2, t.y - off - 2, t.w + 4, t.h + 4, lineColor);
                g.disableScissor();
            }
        }
        if (dragLabel != null) {
            String l = Theme.fit(font, dragLabel, 140);
            int w = Theme.width(font, l) + 12;
            Theme.frame(g, mx + 8, my - 7, w, 14, Theme.POPUP, Theme.alpha(lineColor, 0xC0));
            Theme.text(g, font, l, mx + 14, my - 4, Theme.TEXT);
        }
    }

    /** The mouse came up after pressing a page, card or tile while editing: drop it, or do the plain click. */
    private void endDrag(double mx, double my) {
        int kind = drag;
        drag = 0;
        if (!dragging) {
            if (kind == 1 && dragIndex < pages.size()) {
                Page p = pages.get(dragIndex);
                if (p != root || !stack.isEmpty() || !query.isBlank() || deeper(p)) { Widget.clickSound(); openHome(p); }
            } else if (kind == 3 && dragWidget != null) {
                pageCtx(mx, my);
                if (dragWidget.click(ctx, 0)) { pressed = null; }
            }
            dragWidget = null;
            return;
        }
        dragging = false;
        double off = Math.round(scroll);
        if (kind == 1) {
            int n = Math.min(pages.size(), navX.length);
            int j = dropIndex(navX, navW, dragIndex, mx);
            List<Page> order = new ArrayList<>(pages.subList(0, n));
            Page moved = order.remove(dragIndex);
            order.add(Math.min(j, order.size()), moved);
            // hidden pages aren't in the list unless editing, which this is: the order covers them all
            List<String> keys = new ArrayList<>();
            for (Page p : order) keys.add(p.key());
            MenuEdits.reorder("sidebar", keys);
        } else if (kind == 2 && dragRun != null) {
            int[][] b = runBoxes(dragRun);
            int j = dropIndex(b[0], b[1], dragIndex, my + off);
            List<MenuEdits.Card> order = new ArrayList<>(dragRun.cards);
            MenuEdits.Card moved = order.remove(dragIndex);
            order.add(Math.min(j, order.size()), moved);
            List<String> keys = new ArrayList<>();
            for (MenuEdits.Card c : order) if (c.title != null) keys.add(c.title);
            MenuEdits.reorder("cards:" + MenuEdits.page, keys);
        } else if (kind == 3 && dragWidget != null) {
            Widget t = tileAt(mx, my + off);
            if (t != null) {
                String group = ((Movable) dragWidget).moveGroup();
                List<String> keys = new ArrayList<>();
                for (Widget w : widgets) if (w instanceof Movable mv && mv.moveGroup().equals(group)) keys.add(mv.moveKey());
                String from = ((Movable) dragWidget).moveKey(), to = ((Movable) t).moveKey();
                int fi = keys.indexOf(from), ti = keys.indexOf(to);
                keys.remove(fi);
                keys.add(ti, from);
                MenuEdits.reorder(group, keys);
            }
        }
        dragWidget = null;
        dragRun = null;
    }

    private void drawTopBar(Gfx g, int mx, int my) {
        int y = barY();
        // the logo, VANTAGE and the version
        Logo.draw(g, wx + 11, wy + 9, 24, 1f);
        int bx = wx + 11 + Logo.widthFor(24) + 7;
        String name = alone != null ? alone.title() : Brand.NAME;
        float big = Math.min(alone != null ? 1.1f : 1.35f, (wx + SIDE_W - 8 - bx) / (float) Math.max(1, Theme.width(font, name)));
        g.push();
        g.translate(bx, wy + 21 - 4 * big);
        g.scale(big, big);
        Theme.text(g, font, name, 0, 0, Theme.TEXT);
        g.pop();
        if (Theme.inside(mx, my, wx + 8, wy + 6, SIDE_W - 16, TOP_H - 10)) chromeTip = Brand.NAME + " " + versionLabel().substring(1);
        layoutTop();
        if (alone != null) {
            g.push();
            g.translate(wx + SIDE_W + 14, wy + 21 - 6);
            g.scale(1.5f, 1.5f);
            Theme.text(g, font, alone.part(), 0, 0, Theme.TEXT);
            g.pop();
        } else drawPages(g, mx, my);
        if (tools() && MenuEdits.allowed() && !MenuEdits.editing()) {
            boolean eHot = Theme.inside(mx, my, editX(), y, BAR_H, BAR_H);
            Theme.frame(g, editX(), y, BAR_H, BAR_H, eHot ? Theme.ROW_HOVER : Theme.tint(Theme.accent(), 0x30), eHot ? Theme.BORDER_HOT : Theme.tint(Theme.accent(), 0x90));
            Theme.icon(g, Theme.Icon.BRUSH, editX() + 5, y + 5, eHot ? Theme.TEXT : Theme.accentSoft());
            if (eHot) chromeTip = "Edit the menu for every Overglow player: rename, move and hide things";
        }

        // Settings and Keybinds
        if (tools()) {
        boolean cogHot = Theme.inside(mx, my, cogX(), y, BAR_H, BAR_H), cogOn = root == Pages.SETTINGS && query.isBlank();
        Theme.frame(g, cogX(), y, BAR_H, BAR_H, cogHot || cogOn ? Theme.ROW_HOVER : Theme.ROW, cogHot || cogOn ? Theme.BORDER_HOT : Theme.BORDER);
        Theme.icon(g, Theme.Icon.GEAR, cogX() + 5, y + 5, cogHot || cogOn ? Theme.accentSoft() : Theme.LABEL);
        if (cogHot) chromeTip = "Settings";
        Widgets.button(g, font, keysX(), y, keyW, BAR_H, keyW == BAR_H ? "" : "Keybinds", Theme.Icon.KEYS, false, Theme.inside(mx, my, keysX(), y, keyW, BAR_H), true);
        if (keyW == BAR_H && Theme.inside(mx, my, keysX(), y, keyW, BAR_H)) chromeTip = "Keybinds";

        }

        // you: your face and name. Which account you play on is picked on the main menu
        int px = cardX(), pw = youW;
        boolean youHot = Theme.inside(mx, my, px, y, pw, BAR_H);
        You.face(g, font, px + 3, y + 3, 12);
        int flair = vantage.badge.Roles.flairColor(You.name());
        if (pw > BAR_H) Theme.text(g, font, Theme.fit(font, You.name(), pw - 24), px + 19, y + 5, flair >= 0 ? 0xFF000000 | flair : Theme.TEXT);
        else if (youHot) chromeTip = You.name();
        var fl = vantage.badge.Roles.flairOf(You.name());
        if (fl != null && !fl.banner().isEmpty() && youHot) chromeTip = fl.banner();

        // close
        int clx = closeX();
        boolean xHot = Theme.inside(mx, my, clx, y, BAR_H, BAR_H);
        Theme.frame(g, clx, y, BAR_H, BAR_H, xHot ? Theme.BAD : Theme.ROW, xHot ? Theme.BORDER_HOT : Theme.BORDER);
        Theme.icon(g, Theme.Icon.CLOSE, clx + 5, y + 5, Theme.TEXT);
    }

    // ------------------------------------------------------------------ tabs or the page title

    private int[] tabX = new int[0], tabW = new int[0];
    /** The Sort button at the end of the tabs; no width when the page has none. */
    private int sortX, sortW;

    private boolean overSort(double mx, double my) { return sortW > 0 && Theme.inside(mx, my, sortX, headY() + 2, sortW, HEAD_H - 11); }

    private void drawSort(Gfx g, String name, int right, int mx, int my) {
        int w = HEAD_H - 11;   // just the icon: the search box is beside it
        sortX = right - w;
        sortW = w;
        int y = headY() + 2, h = HEAD_H - 11;
        boolean hot = overSort(mx, my);
        Theme.frame(g, sortX, y, w, h, hot ? Theme.ROW_HOVER : Theme.ROW, hot ? Theme.BORDER_HOT : Theme.BORDER);
        Theme.icon(g, Theme.Icon.SORT, sortX + 5, y + (h - 8) / 2, hot ? Theme.accentSoft() : Theme.LABEL);
        if (hot) chromeTip = "Sort: " + name + ". Click for the next order, right-click to go back";
    }

    /** The page's own small buttons, left of the search box, and where the first one is. */
    private List<Page.Tool> tools = List.of();
    private int toolsX;

    /** Draws the page's buttons so they end at right; returns where they start. */
    private int drawTools(Gfx g, int right, int mx, int my) {
        tools = query.isBlank() ? current().tools(this) : List.of();
        keyOf = query.isBlank() && !MenuEdits.editing() ? vantage.ui.pages.ModKeys.of(current()) : null;
        keyButtonW = 0;
        if (keyOf != null) {   // the key that turns this mod on and off
            boolean waits = vantage.ui.pages.ModKeys.waiting(keyOf), hot;
            String k = Theme.fit(font, vantage.ui.pages.ModKeys.button(keyOf), 90);
            keyButtonW = Theme.width(font, k) + 34;
            keyButtonX = right - keyButtonW - 1;
            hot = overKey(mx, my);
            Theme.frame(g, keyButtonX, headY() + 2, keyButtonW, 19, waits ? Theme.tint(Theme.accent(), 0x40) : hot ? Theme.ROW_HOVER : Theme.ROW, waits || hot ? Theme.accent() : Theme.BORDER);
            Theme.icon(g, Theme.Icon.KEYS, keyButtonX + 9, headY() + 7, hot || waits ? Theme.accentSoft() : Theme.LABEL);
            Theme.text(g, font, k, keyButtonX + 23, headY() + 8, vantage.ui.pages.ModKeys.twice(keyOf) ? Theme.WARN : Theme.TEXT);
            if (hot) chromeTip = vantage.ui.pages.ModKeys.tip(keyOf);
            right -= keyButtonW + 4;
        }
        toolsX = right - tools.size() * 22;
        int at = toolAt(mx, my), y = headY() + 2;
        for (int i = 0; i < tools.size(); i++) {
            Page.Tool t = tools.get(i);
            Theme.box(g, toolsX + i * 22, y, 19, 19, i == at ? Theme.ROW_HOVER : Theme.ROW);
            Theme.icon(g, t.icon(), toolsX + i * 22 + 5, y + 5, t.warn() ? Theme.WARN : i == at ? Theme.TEXT : Theme.LABEL);
            if (i == at) chromeTip = t.tip();
        }
        return toolsX;
    }

    private vantage.ui.pages.ModsPage.Mod keyOf;
    private int keyButtonX, keyButtonW;

    private boolean overKey(double mx, double my) { return keyButtonW > 0 && Theme.inside(mx, my, keyButtonX, headY() + 2, keyButtonW, 19); }

    private int toolAt(double mx, double my) {
        for (int i = 0; i < tools.size(); i++) if (Theme.inside(mx, my, toolsX + i * 22, headY() + 2, 19, 19)) return i;
        return -1;
    }

    private int headY() { return wy + TOP_H + 6; }

    /** One step of the way to what's open, and how to go back to it. */
    private record Crumb(String name, Runnable go) {}

    private List<Crumb> crumbs = List.of();
    private int[] crumbX = new int[0];

    private List<Crumb> way() {
        List<Crumb> out = new ArrayList<>();
        List<Page> open = new ArrayList<>(stack);
        java.util.Collections.reverse(open);
        open.add(0, root);
        for (int i = 0; i < open.size(); i++) {
            Page p = open.get(i);
            int keep = i;
            out.add(new Crumb(p.title(), () -> { while (stack.size() > keep) stack.pop(); p.up(p.levels()); }));
            List<String> path = p.path();
            if (path != null) for (int j = p.levels(); j < path.size(); j++) {   // the rest you see as tabs
                int deep = j + 1;
                out.add(new Crumb(path.get(j), () -> { while (stack.size() > keep) stack.pop(); p.up(deep); }));
            }
        }
        return out;
    }

    private void drawHead(Gfx g, int mx, int my) {
        Page p = shownPage != null ? shownPage : current();
        int y = headY(), x = cx, line = sw > 0 ? cx + cw : wx + ww - 16, right = line;
        List<String> tabs = query.isBlank() && stack.isEmpty() && p.path() == null ? p.tabs() : null;
        crumbs = List.of();
        flips = List.of();
        sortW = 0;
        tools = List.of();
        keyButtonW = 0;
        // the search box on the right, as wide as the tabs leave it
        Widgets.TextBox find = box();
        boolean typing = find.on() || !(filtering() ? filter : query).isEmpty();
        if (tabs != null) {
            if (tabX.length != tabs.size()) { tabX = new int[tabs.size()]; tabW = new int[tabs.size()]; }
            boolean sort = p.sortName() != null && !MenuEdits.editing();   // editing drags cards around in their default order
            int own = p.tools(this).size() * 22 + (sort ? 24 : 0), pad = 6, gap = 4, need = own;
            for (String t : tabs) need += Theme.width(font, tabName(t)) + 2 * pad + gap;
            if (need + 80 > right - x) { pad = 4; gap = 3; need -= tabs.size() * 5; }
            if (need + 24 > right - x) tabs = tabs.stream().map(t -> t.replaceAll(" \\[\\d+]$", "").replace("Enabled", "On")).toList();   // smaller still: without the counts   // a small window: closer together
            int room = right - x - need - 6, w0 = room >= 60 ? Math.min(130, room) : typing ? 110 : 19;
            find(g, find, right - w0, w0, mx, my);
            right -= w0 + 5;
            int last = right - own, from = firstTab(tabs, p.selectedTab(), pad, gap, last - x);
            for (int i = 0; i < tabs.size(); i++) {
                String t = tabName(tabs.get(i));
                int w = Theme.width(font, t) + 2 * pad;
                if (i < from || x + w > last && i > from) {   // no room for it now
                    tabW[i] = 0;
                    if (i > from) last = 0;
                    continue;
                }
                tabX[i] = x;
                tabW[i] = w;
                boolean sel = p.selectedTab() == i, hot = Theme.inside(mx, my, x, y, w, HEAD_H - 9);
                int th = HEAD_H - 11;   // a button like Sort's; the open tab is filled with the accent colour
                if (sel) Theme.pill(g, x + pad, y + HEAD_H - 8, w - 2 * pad, 2, Theme.accent());
                Theme.text(g, font, t, x + pad, y + 2 + (th - 8) / 2, sel ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.LABEL);
                x += w + gap;
            }
            if (sort) {
                drawSort(g, p.sortName(), right, mx, my);
                drawTools(g, sortX - 3, mx, my);
            } else if (own > 0) drawTools(g, right, mx, my);
        } else if (alone != null && stack.isEmpty() && query.isBlank()) {   // its switches, then a wide search box
            tabX = new int[0];
            flips = p.flips(this);
            if (flipX.length != flips.size()) { flipX = new int[flips.size()]; flipW = new int[flips.size()]; flipAnim = new float[flips.size()]; for (int i = 0; i < flipAnim.length; i++) flipAnim[i] = flips.get(i).on().getAsBoolean() ? 1 : 0; }
            for (int i = 0; i < flips.size(); i++) {
                Page.Flip f = flips.get(i);
                int w = Theme.width(font, f.name()) + 45;
                boolean hot = Theme.inside(mx, my, x, y + 2, w, HEAD_H - 11), on = f.on().getAsBoolean();
                flipX[i] = x;
                flipW[i] = w;
                flipAnim[i] += ((on ? 1 : 0) - flipAnim[i]) * (Prefs.Appearance.ANIMATIONS.on() ? 0.35f : 1);
                Theme.frame(g, x, y + 2, w, HEAD_H - 11, hot ? Theme.ROW_HOVER : Theme.ROW, hot ? Theme.BORDER_HOT : Theme.BORDER);
                Widgets.switchKnob(g, x + 7, y + 6, flipAnim[i], true);
                Theme.text(g, font, f.name(), x + 37, y + 8, on ? Theme.TEXT : Theme.LABEL);
                if (hot) chromeTip = f.tip();
                x += w + 8;
            }
            if (flips.isEmpty()) {
                String t = "Your " + p.part().toLowerCase(java.util.Locale.ROOT);
                Theme.text(g, font, t, x, y + 8, Theme.TEXT);
                x = Math.max(cx + 131, x + Theme.width(font, t) + 8) + 8;
            }
            right = drawTools(g, right, mx, my) - (tools.isEmpty() ? 0 : 5);
            find(g, find, x, right - x, mx, my);
        } else if (sectionTabs != null) {
            tabX = new int[0];
            // the search box is only its icon when the tabs need the room
            int room = right - x - sectionTabs.least(font) - 8 - 22 * current().tools(this).size(), w0 = room >= 60 ? Math.min(110, room) : typing ? 110 : 19;
            find(g, find, right - w0, w0, mx, my);
            right = drawTools(g, right - w0 - 5, mx, my) - 3;
            sectionTabs.x = x;
            sectionTabs.y = y + 1;
            sectionTabs.w = right - x;
            sectionTabs.measure(font);
            sectionTabs.render(ctx);
        } else {
            tabX = new int[0];
            List<Crumb> way = query.isBlank() ? way() : List.of(new Crumb(p.title(), null));
            int ty = y + 7, names = way.size() > 1 ? 26 : 0;
            for (Crumb c : way) names += Theme.width(font, tabName(c.name)) + 19;
            // a long way here: the search box is only its icon until you click it
            int w0 = Math.min(130, (right - x) / 3);
            if (!typing && names > right - x - w0 - 5 - 22 * (query.isBlank() ? p.tools(this).size() : 0) - (vantage.ui.pages.ModKeys.of(p) != null ? 80 : 0)) w0 = 19;
            find(g, find, right - w0, w0, mx, my);
            right -= w0 + 5;
            right = drawTools(g, right, mx, my);
            if (way.size() > 1) {
                boolean hot = Theme.inside(mx, my, cx, ty - 5, 18, 18);
                Theme.card(g, cx, ty - 5, 18, 18, hot ? Theme.ROW_HOVER : Theme.ROW, hot);
                Theme.icon(g, Theme.Icon.BACK, cx + 5, ty, Theme.TEXT);
                x += 26;
            }
            // where you are, each part to click back on: STAFF > LOOKS > CAPES
            crumbs = way;
            if (crumbX.length != way.size() + 1) crumbX = new int[way.size() + 1];
            int most = right - 6;
            for (int i = 0; i < way.size(); i++) {
                boolean last = i == way.size() - 1, hot = !last && Theme.inside(mx, my, x - 2, ty - 5, Theme.width(font, tabName(way.get(i).name)) + 4, 18);
                String name = Theme.fit(font, tabName(way.get(i).name), Math.max(20, most - x));
                crumbX[i] = x;
                Theme.text(g, font, name, x, ty, last || hot ? Theme.TEXT : Theme.DIM);
                x += Theme.width(font, name) + 7;
                if (!last) {
                    Theme.text(g, font, ">", x, ty, Theme.DIM);
                    x += 12;
                }
            }
            crumbX[way.size()] = x;
        }
        g.fill(cx, y + HEAD_H - 3, line, y + HEAD_H - 2, Theme.LINE);
    }

    /** The switches in front of the search box, and where they are. */
    private List<Page.Flip> flips = List.of();
    private int[] flipX = new int[0], flipW = new int[0];
    private float[] flipAnim = new float[0];

    private boolean clickFlips(double mx, double my) {
        for (int i = 0; i < flips.size(); i++) if (Theme.inside(mx, my, flipX[i], headY() + 2, flipW[i], HEAD_H - 11)) {
            Widget.clickSound();
            Widgets.TextBox.focused = null;
            flips.get(i).flip().run();
            requestRebuild();
            return true;
        }
        return false;
    }

    /** Capitals only in Minecraft's letters, where small ones look thin. */
    private static String tabName(String t) { return Face.smooth() ? MenuEdits.t(t) : MenuEdits.upper(t); }

    /** The first tab to show when they don't all fit: as few as can be are left out, and never the one before the open one, so you can go both ways. */
    private int firstTab(List<String> tabs, int open, int pad, int gap, int room) {
        int from = 0, end = Math.min(tabs.size() - 1, Math.max(0, open) + 1);
        while (from < open - 1) {
            int need = 0;
            for (int i = from; i <= end; i++) need += Theme.width(font, tabName(tabs.get(i))) + 2 * pad + gap;
            if (need - gap <= room) break;
            from++;
        }
        return from;
    }

    private void find(Gfx g, Widgets.TextBox b, int x, int w, int mx, int my) {
        b.x = x;
        b.y = headY() + 2;
        b.w = w;
        b.h = HEAD_H - 11;
        setCtx(g, mx, my, 0);
        b.render(ctx);
    }

    /** The last tooltip's lines: the same tooltip stays up for many frames, so it's wrapped once. */
    private String tipText;
    private int tipW;
    private List<String> tipLines;

    private void drawTooltip(Gfx g, String tip, int mx, int my) {
        int w = 0;
        for (String line : tip.split("\n")) w = Math.max(w, Math.min(220, Theme.width(font, line) + 10));
        if (!tip.equals(tipText) || w != tipW) {
            tipText = tip;
            tipW = w;
            tipLines = new ArrayList<>();
            for (String line : tip.split("\n")) tipLines.addAll(wrap(line, w - 10));
        }
        List<String> lines = tipLines;
        int h = lines.size() * 10 + 6;
        int x = Math.min(mx + 10, vw - w - 4), y = Math.min(my + 12, vh - h - 4);
        Theme.frame(g, x, y, w, h, Theme.POPUP, Theme.LINE);
        for (int i = 0; i < lines.size(); i++) Theme.text(g, font, lines.get(i), x + 5, y + 4 + i * 10, Theme.LABEL);
    }

    private List<String> wrap(String s, int w) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            if (line.length() > 0 && Theme.width(font, line + " " + word) > w) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    // ------------------------------------------------------------------ input

    private void pageCtx(double mx, double my) {
        setCtx(null, (int) mx, (int) (my + Math.round(scroll)), 0);
    }

    private void sideCtx(double mx, double my) {
        setCtx(null, (int) mx, (int) (my + Math.round(sideScroll)), 0);
    }

    @Override
    protected boolean onClick(double evX, double evY, int evB, boolean doubled) {
        MenuEdits.scope(true);
        try {
            return onClickNow(evX, evY, evB);
        } finally {
            MenuEdits.scope(false);
        }
    }

    private boolean onClickNow(double evX, double evY, int evB) {
        double mx = evX / k, my = evY / k;
        int button = evB;
        if (popover != null) {
            setCtx(null, (int) mx, (int) my, 0);
            if (popover.over(ctx)) popoverPressed = popover.click(ctx, button);
            else popover = null;
            return true;
        }
        if (MenuEdits.editing()) {
            if (button == 1) {
                String hov = MenuEdits.hovered();
                if (hov != null) {
                    Widgets.TextBox.focused = null;
                    openPopover(new RenamePopover(hov, editKeyAt(mx, my), (int) mx + 4, (int) my + 4, MenuEdits.hoveredHud(), null));
                    return true;
                }
            }
            if (button == 0 && clickTools(mx, my)) return true;
            if (button == 0 && startDrag(mx, my)) return true;
        } else if (button == 0 && tools() && MenuEdits.allowed() && Theme.inside(mx, my, editX(), barY(), BAR_H, BAR_H)) {
            Widget.clickSound();
            query = "";
            MenuEdits.start();
            toast("Editing the menu. Right-click any text to rename it, drag pages, cards and HUD tiles to move them.");
            return true;
        }
        if (keyOf != null && (button == 0 || button == 1) && overKey(mx, my)) {
            Widget.clickSound();
            Widgets.TextBox.focused = null;
            vantage.ui.pages.ModKeys.click(this, keyOf, button == 1);
            return true;
        }
        int tool = button == 0 ? toolAt(mx, my) : -1;
        if (tool >= 0) {
            Widget.clickSound();
            Widgets.TextBox.focused = null;
            tools.get(tool).run().run();
            return true;
        }
        if ((button == 0 || button == 1) && overSort(mx, my)) {
            Widget.clickSound();
            Widgets.TextBox.focused = null;
            current().nextSort(button == 1);
            scroll = scrollTarget = 0;
            rebuild();
            return true;
        }
        if (button == 0) {
            int y = barY();
            if (Theme.inside(mx, my, closeX(), y, BAR_H, BAR_H)) { onClose(); return true; }
            Widgets.TextBox find = box();
            if (Theme.inside(mx, my, find.x, find.y, find.w, find.h)) {
                setCtx(null, (int) mx, (int) my, 0);
                find.click(ctx, button);
                return true;
            }
            if (tools() && Theme.inside(mx, my, cogX(), y, BAR_H, BAR_H)) { Widget.clickSound(); openHome(Pages.SETTINGS); return true; }
            if (clickFlips(mx, my)) return true;
            if (tools() && Theme.inside(mx, my, keysX(), y, keyW, BAR_H)) {
                Widget.clickSound();
                open(new vantage.ui.pages.KeybindsPage()); // 1.3.13: Vantage's own list, not the game's Controls
                return true;
            }
            if (!MenuEdits.editing() && Theme.inside(mx, my, wx, wy + TOP_H, SIDE_W, wh - TOP_H) && clickSidebar(mx, my)) return true;
            for (int i = 0; alone == null && i < Math.min(pages.size(), navX.length); i++) {
                Page p = pages.get(i);
                if (Theme.inside(mx, my, navX[i], y, navW[i], BAR_H)) {
                    if (p != root || !stack.isEmpty() || !query.isBlank() || deeper(p)) { Widget.clickSound(); openHome(p); }
                    return true;
                }
            }
            for (int i = 0; i < tabX.length; i++) {
                if (Theme.inside(mx, my, tabX[i], headY(), tabW[i], HEAD_H - 9)) {
                    Widget.clickSound();
                    query = "";
                    Pages.left();
                    Widgets.TextBox.focused = null;
                    current().selectTab(i);
                    scroll = scrollTarget = 0;
                    rebuild();
                    return true;
                }
            }
            if (sectionTabs != null) {
                setCtx(null, (int) mx, (int) my, 0);
                if (sectionTabs.over(ctx) && sectionTabs.click(ctx, button)) return true;
            }
            if (crumbs.size() > 1 && query.isBlank()) {
                if (Theme.inside(mx, my, cx, headY() + 1, 18, 18)) { Widget.clickSound(); Widgets.TextBox.focused = null; back(); return true; }
                for (int i = 0; i < crumbs.size() - 1; i++) if (Theme.inside(mx, my, crumbX[i] - 2, headY() + 1, crumbX[i + 1] - crumbX[i] - 10, 18)) {
                    Widget.clickSound();
                    crumbs.get(i).go.run();
                    fresh();
                    return true;
                }
            }
        }
        Widgets.TextBox.focused = null;   // clicking anywhere else stops typing; a text box's own click takes it back
        if (sw > 0 && Theme.inside(mx, my, sx, sy, sw, sh)) {
            sideCtx(mx, my);
            inSide = true;
            try {
                for (int i = side.size() - 1; i >= 0; i--) {
                    Widget w = side.get(i);
                    if (w.over(ctx) && w.click(ctx, button)) {
                        pressed = w;
                        pressedSide = true;
                        return true;
                    }
                }
            } finally {
                inSide = false;
            }
        }
        if (Theme.inside(mx, my, cx - 2, cy, cw + 4, ch)) {
            pageCtx(mx, my);
            for (int i = widgets.size() - 1; i >= 0; i--) {
                Widget w = widgets.get(i);
                if (w.over(ctx) && w.click(ctx, button)) {
                    pressed = w;
                    pressedSide = false;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected boolean onDrag(double evX, double evY, int evB, double dx, double dy) {
        if (drag != 0) {
            if (!dragging && Math.hypot(evX / k - dragX0, evY / k - dragY0) > 3) dragging = true;
            return true;
        }
        if (popoverPressed && popover != null) {
            setCtx(null, (int) (evX / k), (int) (evY / k), 0);
            popover.drag(ctx);
            return true;
        }
        if (pressed != null) {
            if (pressedSide) sideCtx(evX / k, evY / k);
            else pageCtx(evX / k, evY / k);
            pressed.drag(ctx);
            return true;
        }
        return false;
    }

    @Override
    protected boolean onRelease(double evX, double evY, int evB) {
        if (drag != 0) {
            MenuEdits.scope(true);
            try {
                endDrag(evX / k, evY / k);
            } finally {
                MenuEdits.scope(false);
            }
            return true;
        }
        if (popoverPressed) {
            popoverPressed = false;
            if (popover != null) {
                setCtx(null, (int) (evX / k), (int) (evY / k), 0);
                popover.release(ctx);
            }
        }
        if (pressed != null) {
            if (pressedSide) sideCtx(evX / k, evY / k);
            else pageCtx(evX / k, evY / k);
            pressed.release(ctx);
            pressed = null;
        }
        Settings.saveIfDirty();
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (popover != null) return true;
        if (sw > 0 && maxSideScroll() > 0 && Theme.inside(mx / k, my / k, sx, sy, sw, sh)) {
            sideScroll = Math.max(0, Math.min(maxSideScroll(), sideScroll - scrollY * 20));
            return true;
        }
        if (scrollY != 0 && Theme.inside(mx / k, my / k, cx - 2, cy, cw + 4, ch)) {
            pageCtx(mx / k, my / k);
            for (int i = widgets.size() - 1; i >= 0; i--) if (widgets.get(i).over(ctx) && widgets.get(i).wheel(ctx, scrollY)) return true;
        }
        if (maxScroll() > 0 && Theme.inside(mx / k, my / k, cx - 2, cy, cw + 4, ch)) {
            scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - scrollY * 28));
            return true;
        }
        if (maxNav() > 0 && Theme.inside(mx / k, my / k, wx, navTop(), SIDE_W, navBottom() - navTop())) {
            navScroll = Math.max(0, Math.min(maxNav(), navScroll - scrollY * 20));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    /** Files dropped on the game's window. */
    @Override
    public void onFilesDrop(List<java.nio.file.Path> files) { if (files.isEmpty() || !shownPage.dropped(this, files)) super.onFilesDrop(files); }

    @Override
    protected boolean onKey(int key) {
        if (popover != null && popover.key(ctx, key)) return true;
        if (vantage.ui.pages.ModKeys.pressed(this, key)) return true;
        if (key == 256 && Widgets.TextBox.focused != null) { leave(); return true; }
        // a focused text box takes the key first (Backspace, and letters that are keybinds)
        if (box().key(ctx, key)) { if (rebuildRequested) rebuild(); return true; }
        for (Widget w : widgets) if (w.key(ctx, key)) { if (rebuildRequested) rebuild(); return true; }
        for (Widget w : side) if (w.key(ctx, key)) { if (rebuildRequested) rebuild(); return true; }
        if (key == 256) { leave(); return true; }   // after the widgets: a keybind that's waiting for a key takes Esc itself
        if (armed && Widgets.TextBox.focused == null && vantage.Vantage.isOpenKey(key)) { onClose(); return true; }
        return false;
    }

    @Override
    protected boolean typesText() { return popover != null || super.typesText(); }

    @Override
    protected boolean onChar(int codepoint) {
        if (popover != null && popover.typed(ctx, codepoint)) return true;
        if (box().typed(ctx, codepoint)) { if (rebuildRequested) rebuild(); return true; }
        for (Widget w : widgets) if (w.typed(ctx, codepoint)) { if (rebuildRequested) rebuild(); return true; }
        for (Widget w : side) if (w.typed(ctx, codepoint)) { if (rebuildRequested) rebuild(); return true; }
        return false;
    }

    public static void openMenu() {
        Mc.setScreen(new MenuScreen());
    }
}
