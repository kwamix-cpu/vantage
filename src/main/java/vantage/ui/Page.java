package vantage.ui;

/** One page of the menu. Pages describe their content with a {@link Layout}; the screen draws it. */
public abstract class Page {
    /** On while pages are built to be searched: a page that shows a part at a time adds all of it. */
    protected static boolean searching;

    public abstract String title();

    /** What locks, hidden pages and the owner's order know this page by. It stays when the title changes. */
    public String key() { return title(); }

    public abstract Theme.Icon icon();

    /** A short line under the title, or null. */
    public String subtitle() { return null; }

    /** Taken away by the Vantage team (a lock): the menu doesn't open it. */
    public boolean gone() { return vantage.ui.pages.Pages.gone(this); }


    public abstract void build(MenuScreen screen, Layout l);

    /** The menu size, before it is fitted to the screen. Every page uses the same size so the window never jumps. */
    public final int preferredWidth() { return 860; }

    public final int preferredHeight() { return 470; }

    /** One section of a page: its name, its picture, what the owner hides it by (or null), whether it's open, and how to open it. */
    public record Section(String name, Theme.Icon icon, String key, boolean on, Runnable go) {}

    /** The sections, as tabs at the top of the page (1.3.17-beta.10; tiles before). Null for a page without any. */
    public java.util.List<Section> sections() { return null; }

    /**
     * For a page with {@link #sections}: the names of what's open in it, outermost first ("Players", "Find a player", "Alex").
     * Null for any other page.
     */
    public java.util.List<String> path() { return null; }

    /** How many of {@link #path} you see as tabs already. What's deeper shows behind the page's name at the top, to click back on. */
    public int levels() { return 0; }

    /** Goes back, keeping the first {@code keep} of {@link #path}. */
    public void up(int keep) {}

    /** Tabs across the top of the page (the Mods page's categories), or null for the page's title instead. For a page with a {@link #path}, what can be opened in it. */
    public java.util.List<String> tabs() { return null; }

    public int selectedTab() { return 0; }

    public void selectTab(int i) {}

    /** How the page's cards are sorted, for the Sort button at the end of the tabs; null for no button. */
    public String sortName() { return null; }

    /** The Sort button was clicked: the next way to sort, or the one before it. */
    public void nextSort(boolean back) {}

    /** One line of the list on the left. */
    public record Nav(String name, String count, Theme.Icon icon, boolean on, Runnable go) {}

    /** A small button beside the search box: its picture, what it says when you point at it, and what it does. */
    public record Tool(Theme.Icon icon, String tip, boolean warn, Runnable run) {}

    /** What the left column lists while this page is open, or null for your profiles. */
    public java.util.List<Nav> nav(MenuScreen screen) { return null; }

    /** The button under that list, or null. */
    public Tool navButton() { return null; }

    /** A switch in front of the search box: its name, whether it's on, and flipping it. */
    public record Flip(String name, String tip, java.util.function.BooleanSupplier on, Runnable flip) {}

    /** The switches in front of the search box (Cosmetics). */
    public java.util.List<Flip> flips(MenuScreen screen) { return java.util.List.of(); }

    /** What a screen of its own calls the open part of this page, in big letters on top (Cosmetics). */
    public String part() { return title(); }

    /** The page's own buttons beside the search box. */
    public java.util.List<Tool> tools(MenuScreen screen) { return java.util.List.of(); }

    /** The search box looks through this page's settings instead of all of Vantage. */
    public boolean searchable() { return false; }

    /** The pages behind the tabs (Settings, Replays), for search; null when the tabs aren't separate pages. */
    public java.util.List<Page> tabPages() { return null; }

    /** Width of a panel fixed on the right of the page (the Mods page's config panel), 0 for none. */
    public int sideWidth() { return 0; }

    /** The least room the page itself needs beside that panel; with less, there is no panel. */
    public int leastWidth() { return 240; }

    /** Whether the panel goes under the page when there's no room beside it. */
    public boolean sideBelow() { return true; }

    /** Files dropped on the game while this page is open. True when it used them. */
    public boolean dropped(MenuScreen screen, java.util.List<java.nio.file.Path> files) { return false; }

    /** Builds the fixed right-hand panel; called when sideWidth() is above 0. */
    public void buildSide(MenuScreen screen, Layout l) {}

    /** Changes when the page should show other rows than it does now (a switch that brings up more settings); the menu then rebuilds it. */
    public int shape() { return 0; }

    /** Pages built from the saved fights (tiers, records) rebuild by themselves when a fight is saved while they're open. */
    public boolean showsFights() { return false; }
}
