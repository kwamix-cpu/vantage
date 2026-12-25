package vantage.combat;

import org.junit.jupiter.api.Test;
import vantage.combat.KillText.Says;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What server messages say about a fight between you (Kwami) and Steve. Bob and Alex are other players online. */
class KillTextTest {
    private static final Set<String> ONLINE = Set.of("kwami", "steve", "bob", "alex");

    private static void says(Says want, String... lines) {
        for (String l : lines) assertEquals(want, KillText.read(l, "Kwami", "Steve", ONLINE), l);
    }

    @Test
    void youKilledThem() {
        says(Says.YOU_KILLED_THEM, "Steve was slain by Kwami", "Kwami killed Steve", "You killed Steve!", "You have slain Steve",
                "Steve was slain by you", "[Duels] Steve was killed by Kwami", "§8[§cPvP§8] §7» §cSteve §7was eliminated by §aKwami",
                "Steve fell from a high place whilst trying to escape Kwami", "Steve was blown up by Kwami",
                "Steve was shot by Kwami using [Bow]", "Steve hit the ground too hard whilst trying to escape Kwami",
                "Kwami \uD83D\uDDE1 Steve", "Steve was killed by [VIP] Kwami", "KILL > You eliminated Steve (+10)",
                "Steve was slain by Kwami: 6.5 hearts left", "Steve died because of Kwami", "Steve was obliterated by a sonically-charged shriek whilst trying to escape Kwami");
    }

    @Test
    void theyKilledYou() {
        says(Says.THEY_KILLED_YOU, "Kwami was slain by Steve", "Steve killed Kwami", "You were slain by Steve", "You were killed by Steve!",
                "[Arena] Kwami was killed by Steve", "Kwami fell from a high place while fighting Steve", "Steve has slain you",
                "Steve \u2620 Kwami", "You died to an attack, killed by Steve");
    }

    /** Losses that were saved as wins before 1.3.14-beta.17. */
    @Test
    void lossesThatLookedLikeWins() {
        says(Says.THEY_KILLED_YOU, "Killed by Steve", "\u00a7cKilled by \u00a7fSteve", "Killed by: Steve", "\u2620 Slain by Steve", "Eliminated by [VIP] Steve!",
                "Defeated by Steve", "Killer: Steve", "Your killer: Steve (6.5 hearts)");
        says(Says.YOU_LOST, "Bobby123 won the duel against Kwami", "Kwami vs Steve - Steve won!", "Winner: [VIP] Steve",
                "Victory! Steve has won", "Steve is the winner", "Kwami lost to Bobby123");
        says(Says.YOU_WON, "Winner: [VIP] Kwami", "Bobby123 lost to Kwami", "Steve vs Kwami - Kwami won!", "Kwami is victorious over Steve", "Victory for Kwami");
        says(Says.NOTHING, "You have 5 wins", "Kwami now has 12 wins", "Winner of Kwami vs Steve soon");
    }

    @Test
    void someoneElseGotTheKill() {
        says(Says.THEY_DIED_TO_OTHER, "Steve was slain by Bob", "Bob killed Steve");
        says(Says.YOU_DIED_TO_OTHER, "Kwami was slain by Bob", "You were killed by Bob", "Bob killed you");
    }

    @Test
    void deathsNobodyIsNamedFor() {
        says(Says.THEY_DIED, "Steve died", "Steve fell from a high place", "Steve drowned", "Steve was slain by Zombie", "Steve blew up");
        says(Says.YOU_DIED, "You died!", "Kwami fell out of the world", "You died! Respawning in 3 seconds", "Kwami was slain by Zombie");
    }

    @Test
    void duelResults() {
        says(Says.YOU_WON, "VICTORY!", "§a§lVictory", "You won!", "You win!", "\u028F\u1D0F\u1D1C \u1D21\u1D0F\u0274", "Winner: Kwami", "Kwami won the duel against Steve",
                "Winner: Kwami Loser: Steve", "Loser: Steve Winner: Kwami", "[Duels] Kwami has won the match", "Steve lost the duel");
        says(Says.YOU_LOST, "DEFEAT", "Defeat!", "You lost!", "GAME OVER!", "Winner: Steve", "Steve won the duel against Kwami",
                "Loser: Kwami, winner: Steve", "Kwami lost against Steve");
    }

    @Test
    void leaving() {
        says(Says.THEY_LEFT, "Steve left the game", "[-] Steve disconnected", "Steve forfeited the match", "Steve surrendered!");
        says(Says.NOTHING, "Bob left the game");
    }

    @Test
    void notResults() {
        says(Says.NOTHING, "<Steve> I killed so many people today", "<Steve> you died lol", "Steve: was that a lag?", "Steve: gg i won",
                "[VIP] Steve: you died so fast", "Kwami: i killed Steve", "Bob: Kwami was killed by Steve", "[MVP++] Bob \u00BB Steve was slain by Kwami lol",
                "Someone: Kwami killed Steve", "You are now in combat with Steve", "Steve used a totem", "Alex was slain by Bob", "Welcome to the server!",
                "Steve was kicked by Bob", "Steve was invited by Kwami", "Kwami was teleported by Steve", "Steve has challenged Kwami to a duel",
                "You won 50 coins", "Bob won the tournament", "Vote now to win rewards", "Steve2 was slain by Kwami", "Alex killed Bob",
                "Steve joined the game", "");
    }
}
