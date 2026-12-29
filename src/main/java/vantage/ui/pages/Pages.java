package vantage.ui.pages;

import vantage.ui.Page;

import java.util.List;

/** The pages, and the side menu made of them. */
public final class Pages {
    // the HUD
    /** The HUD elements, the crosshair and the game tweaks as cards (1.3.4-beta.13). Crosshair opens from its card. */
    public static final Page HUD = new ModsPage();
    public static final Page CROSSHAIR = new CrosshairPage();
    // while you play
    public static final Page COACH = new CoachPage();
    // after the fight
    public static final Page OVERVIEW = new OverviewPage();
    public static final Page PROFILE = new ProfilePage();
    /** Points for wins this season, from every signed-in Vantage player (1.3.11). */
    public static final Page LEADERBOARD = new LeaderboardPage();
    /** Your replays. A lock on it also covers the fights, opponents and recordings. */
    public static final Page FIGHT_LOGS = new StatsPage.Replays();
    static final Page FIGHTS = new FightsPage(), OPPONENTS = new OpponentsPage(), RECORDINGS = new RecordingsPage();
    /** The pages above from Coach on, as one page with tabs. */
    static final StatsPage STATS = new StatsPage();
    /** The places you saved, as a page of its own (1.3.15-beta.9; a mod's settings before). */
    public static final WaypointsPage WAYPOINTS = new WaypointsPage();
    /** Capes, wings, skins, themes and sounds, with you wearing them; on a screen of its own since 2.0.1. */
    public static final LockerPage LOCKER = new LockerPage();
    /** The owner makes capes, themes, seasonal looks and sound packs here (1.3.15-beta.9; lists under Staff before). */
    static final StudioPage STUDIO = new StudioPage();
    /** Friends, clans, events, rewards, servers and help (1.3.15-beta.4). */
    public static final Page COMMUNITY = new CommunityPage();
    // the mod itself: profiles, look, optimizer, general
    public static final SettingsPage SETTINGS = new SettingsPage();

    /** Mod Mode, and for the owner live control of every client. Only in the sidebar for staff in roles.json. */
    public static final Page STAFF = new StaffPage();

    private Pages() {}

    /** Pages the Vantage team can lock: Staff is only there for staff anyway. */
    static final List<Page> LOCKABLE = List.of(HUD, COACH, OVERVIEW, PROFILE, LEADERBOARD, FIGHT_LOGS, COMMUNITY, LOCKER, SETTINGS);

    /** What's under Stats. */
    private static final List<Page> IN_STATS = List.of(OVERVIEW, COACH, PROFILE, LEADERBOARD, FIGHT_LOGS, FIGHTS, OPPONENTS, RECORDINGS);

    /** The side menu and Settings (the gear on top), without the pages locked for this client. Settings stays if everything is locked. */
    public static List<Page> main() {
        List<Page> out = new java.util.ArrayList<>();
        if (!gone(HUD)) out.add(HUD);
        for (Page p : IN_STATS) if (!gone(p)) { out.add(STATS); break; }
        if (!WAYPOINTS.gone()) out.add(WAYPOINTS);
        if (!gone(COMMUNITY)) out.add(COMMUNITY);
        if (!gone(SETTINGS)) out.add(SETTINGS);
        if (out.isEmpty()) out.add(SETTINGS);
        if (StaffPage.visible()) out.add(STAFF);
        return List.copyOf(out);
    }

    /** The same with Cosmetics, which has a screen of its own: for finding things. */
    public static List<Page> findable() {
        List<Page> out = new java.util.ArrayList<>(main());
        if (!gone(LOCKER)) out.add(LOCKER);
        return out;
    }

    /** You went somewhere else: a "Sure?" is asked again next time, and no keybind waits for a key any more. */
    public static void left() {
        KeybindsPage.KeyRow.listening = null;
        ModKeys.listening = null;
        KeybindsPage.sure = CommunityPage.sureOf = StaffMore.sureOf = SharePage.stopping = "";
        ProfilesPage.sureOf = StaffPage.histConfirm = null;
        FightsPage.confirmClear = ProfilesPage.sureReset = ProfilesPage.sure = StaffCreate.sure = false;
        OldAnimationsPage.sure = -1;
    }

    /** The side menu page to show for a page: Stats, turned to it, for the ones that are in there. */
    public static Page home(Page p) { return STATS.show(p) ? STATS : p; }

    /** Locked for you: no button, command or search result opens it. */
    public static boolean gone(Page p) {
        if (p == FIGHTS || p == OPPONENTS || p == RECORDINGS) p = FIGHT_LOGS;
        return LOCKABLE.contains(p) && vantage.remote.Locks.pageGone(p.key());
    }

    /**
     * Pages that open from a card on the HUD page (each HUD element, Nametags, Time & Weather and the rest), for search:
     * the name to show and how to make the page.
     */
    public static List<java.util.Map.Entry<String, java.util.function.Supplier<Page>>> cardPages() {
        List<java.util.Map.Entry<String, java.util.function.Supplier<Page>>> out = new java.util.ArrayList<>();
        for (ModsPage.Mod m : ModsPage.mods()) {
            if (m.page == null || !ModsPage.listed(m)) continue;
            out.add(java.util.Map.entry(m.name, m.page));
        }
        return out;
    }
}
