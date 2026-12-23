package vantix.ui.pages;

import vantix.ui.Page;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Vantix's pages, in the order of the sidebar. */
public final class Pages {
    /** The first page of video settings: what the game's Video Settings button opens. */
    public static final Page SCREEN = new VideoPage(VideoPage.Kind.GENERAL);

    private static final List<Page> MAIN = List.of(new BoostPage(), SCREEN, new VideoPage(VideoPage.Kind.QUALITY), new VideoPage(VideoPage.Kind.DETAILS),
            new VideoPage(VideoPage.Kind.PERFORMANCE), new CullingPage(), new AdvancedPage());

    private Pages() {}

    public static List<Page> main() { return MAIN; }

    public static List<Map.Entry<String, Supplier<Page>>> cardPages() { return List.of(); }

    public static boolean gone(Page p) { return false; }
}
