package vantage.remote;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UpdateChoiceTest {
    private static Updater.Choice pick(String have, String release, String beta, String skipped, boolean back, boolean take) {
        return Updater.choose(have + "+26.2", release == null ? null : release + "+26.2", beta == null ? null : beta + "+26.2", skipped, back, take);
    }

    private static void is(String install, String offer, Updater.Choice c) {
        assertEquals(install == null ? null : install + "+26.2", c.install());
        assertEquals(offer == null ? null : offer + "+26.2", c.offer());
    }

    @Test void aNewBetaIsOfferedNotInstalled() { is(null, "1.3.17-beta.11", pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.11", "", false, false)); }

    @Test void skipHidesThatBetaUntilTheNext() {
        is(null, null, pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.11", "1.3.17-beta.11", false, false));
        is(null, "1.3.17-beta.12", pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.12", "1.3.17-beta.11", false, false));
    }

    @Test void pressingUpdateInstallsItEvenWhenItWasSkipped() { is("1.3.17-beta.11", null, pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.11", "1.3.17-beta.11", false, true)); }

    @Test void aFullReleaseStillInstallsItself() {
        is("1.3.17", null, pick("1.3.16", "1.3.17", null, "", false, false));
        is("1.3.17", null, pick("1.3.17-beta.10", "1.3.17", "1.3.17-beta.10", "", false, false));
        is("1.3.17", null, pick("1.3.16", "1.3.17", "1.3.18-beta.1", "1.3.18-beta.1", false, false));
    }

    @Test void nothingNewerMeansNothing() {
        is(null, null, pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.10", "", false, false));
        is(null, null, pick("1.3.17-beta.10", null, null, "", false, true));
    }

    @Test void aPulledBetaGoesBackByItself() {
        is("1.3.17-beta.9", null, pick("1.3.17-beta.10", "1.3.16", "1.3.17-beta.9", "", true, false));
        is("1.3.16", null, pick("1.3.17-beta.10", "1.3.16", null, "", true, false));
        is(null, null, pick("1.3.16", "1.3.16", null, "", true, false));
    }

    @Test void aFailedCheckIsTriedAgainSoonButNotForever() {
        assertEquals(600, Updater.nextCheck(0));
        assertEquals(90, Updater.nextCheck(1));
        assertEquals(180, Updater.nextCheck(2));
        assertEquals(600, Updater.nextCheck(5));
        assertEquals(600, Updater.nextCheck(500));
    }

    @Test void notesAreJustTheChanges() {
        assertEquals(java.util.List.of("First one", "Second"), Updater.lines("## Menu\n\n- First **one**\n- Second\n"));
    }

    @Test void saysHowLongAgoItChecked() {
        assertEquals("just now", Updater.ago(1000, 30_000));
        assertEquals("2 min ago", Updater.ago(0, 150_000));
    }
}
