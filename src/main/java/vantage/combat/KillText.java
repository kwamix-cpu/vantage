package vantage.combat;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads one line the server sent (chat, action bar, title, the death screen) and says what it means for the two
 * players in a fight. No Minecraft classes, so it's covered by plain tests (KillTextTest).
 */
final class KillText {
    private KillText() {}

    enum Says {
        NOTHING,
        /** Names both sides: these stand on their own. */
        YOU_KILLED_THEM, THEY_KILLED_YOU,
        /** Someone died, and the line doesn't say to whom. */
        THEY_DIED, YOU_DIED,
        /** Someone died, to a third player. */
        THEY_DIED_TO_OTHER, YOU_DIED_TO_OTHER,
        /** A duel or round result. */
        YOU_WON, YOU_LOST,
        /** The opponent left the server or gave up. */
        THEY_LEFT
    }

    private static final String NAME = "[a-z0-9_.*]{1,17}";
    /** Things that happen "by" someone but don't kill anyone. */
    private static final Pattern NOT_A_DEATH = Pattern.compile(
            "\\b(kicked|banned|muted|warned|invited|challenged|teleported|promoted|demoted|healed|revived|added|removed|"
            + "accepted|declined|reported|selected|voted|tagged|put in|in combat|combat tag|combat with|totem|frozen by staff)\\b");
    private static final Pattern PASSIVE = Pattern.compile("\\b(?:was|were|got|been) (?:[a-z'-]+ ){1,4}?by ");
    /** "... whilst fighting X", "... trying to escape X", "... due to X", "... because of X": X gets the kill. */
    private static final Pattern BLAME = Pattern.compile(
            "\\b(?:fighting|escape|escape from|due to|because of|thanks to|hurt|assistance of|help of|death by|shot by|slain by|killed by|by) (?=[a-z0-9_.*])");
    private static final Pattern CHASE = Pattern.compile("\\b(?:fighting|escape|escape from) (?=[a-z0-9_.*])");
    private static final Pattern ACTIVE = Pattern.compile(
            " (?:has |have |just |brutally |final |finally )?(?:killed|slain|slew|eliminated|murdered|destroyed|finished|defeated|obliterated|beat|sniped|smashed|annihilated|executed|crushed|rekt|clapped|demolished|slaughtered|knocked out|knocked) (?!by )");
    private static final Pattern DIED = Pattern.compile(
            "\\b(died|slain|killed|eliminated|fell|drowned|burned|burnt|blew up|blown up|was shot|was pummeled|was squashed|was squished|was impaled|was skewered|"
            + "was fireballed|was pricked|was stung|was struck|was roasted|was obliterated|was doomed|was finished|was defeated|was murdered|was destroyed|was crushed|"
            + "was knocked|perished|withered away|froze to death|starved|suffocated|hit the ground|went up in flames|walked into|tried to swim|"
            + "discovered the floor|experienced kinetic energy|went off with a bang|left the confines|into the void|didn't want to live|was killed)\\b");
    private static final Pattern WON = Pattern.compile("\\b(winner|winners|won|win|wins|victory|victorious)\\b");
    private static final Pattern LOST = Pattern.compile("\\b(loser|losers|lost|defeat|loses|game over)\\b");
    private static final Pattern LEFT = Pattern.compile(
            "\\b(left|disconnected|quit|logged out|logged off|surrendered|forfeited|forfeit|gave up|leaved|has fled)\\b");
    /** "Label: rest" lines that report a result instead of quoting a player. */
    private static final Set<String> LABELS = Set.of("winner", "winners", "loser", "losers", "victory", "defeat", "result", "results", "killed by",
            "slain by", "killer", "kill", "death", "duel", "duels", "match", "round", "game", "victim");

    static String plain(String raw) {
        StringBuilder b = new StringBuilder(raw.length() + 2).append(' ');
        String s = raw.toLowerCase(Locale.ROOT).replaceAll("\u00a7.", "").replace('\u2019', '\'').replace('\n', ' ');
        b.append(s.replaceAll("\\s+", " ").trim()).append(' ');
        return smallCaps(b.toString());
    }

    private static final String SMALL = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\ua7af\u0280\ua731\u1d1b\u1d1c\u1d20\u1d21x\u028f\u1d22";

    /** Many servers write "you won" in small capitals; read them as normal letters. */
    private static String smallCaps(String s) {
        StringBuilder b = null;
        for (int i = 0; i < s.length(); i++) {
            int at = s.charAt(i) < 128 ? -1 : SMALL.indexOf(s.charAt(i));
            if (at < 0) continue;
            if (b == null) b = new StringBuilder(s);
            b.setCharAt(i, (char) ('a' + at));
        }
        return b == null ? s : b.toString();
    }

    /** Where a whole name starts in t from a position on, or -1 ("Steve" isn't found in "Steve_2"). */
    static int find(String t, String name, int from) {
        for (int i = t.indexOf(name, from); i >= 0; i = t.indexOf(name, i + 1)) {
            boolean before = i == 0 || !nameChar(t.charAt(i - 1));
            int end = i + name.length();
            if (before && (end >= t.length() || !nameChar(t.charAt(end)))) return i;
        }
        return -1;
    }

    private static boolean nameChar(char c) { return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z'; }

    /**
     * Drops a "[Duels] \u00bb " style prefix. Returns null when the line is a player talking: "<Name> ...",
     * "[Rank] Name: ..." or "Name \u00bb ...".
     */
    private static String body(String t, String you, String them, Set<String> online) {
        if (t.startsWith(" <")) return null;
        for (int guard = 0; guard < 3; guard++) {
            int at = -1, len = 0;
            for (String sep : new String[]{": ", " \u00bb ", " > ", " \u203a ", " \u25b6 ", " | "}) {
                int i = t.indexOf(sep);
                if (i > 0 && i <= 40 && (at < 0 || i < at)) { at = i; len = sep.length(); }
            }
            if (at < 0) return t;
            String head = t.substring(0, at).trim();
            if (LABELS.contains(head.replaceAll("[^a-z ]", "").trim())) return t;
            boolean talk = false;
            String[] parts = head.split(" ");
            String last = parts[parts.length - 1].replaceAll("[^a-z0-9_]", "");
            if (parts.length <= 5 && (last.equals(you) || last.equals(them) || online.contains(last))) talk = true;
            // "Steve was slain by Kwami: 12 HP left": a sentence, not someone talking
            if (talk && (DIED.matcher(head).find() || PASSIVE.matcher(" " + head + " ").find() || ACTIVE.matcher(" " + head + " ").find())) return t;
            if (talk) return null;
            // a name nobody we know has, right before a colon, is still most likely a player talking
            if (t.startsWith(": ", at) && parts.length <= 3 && !head.startsWith("[") && last.length() >= 3 && !LABELS.contains(last)
                    && !DIED.matcher(head).find() && !WON.matcher(head).find()) return null;
            t = " " + t.substring(at + len).trim() + " ";
        }
        return t;
    }

    static Says read(String raw, String youName, String themName) { return read(raw, youName, themName, Set.of()); }

    /** @param online names of everyone on the server, in lower case (to tell chat from a prefix) */
    static Says read(String raw, String youName, String themName, Set<String> online) {
        if (raw == null || raw.isBlank() || raw.length() > 400) return Says.NOTHING;
        String you = youName.toLowerCase(Locale.ROOT), them = themName.toLowerCase(Locale.ROOT);
        String t = body(plain(raw), you, them, online);
        if (t == null || NOT_A_DEATH.matcher(t).find()) return Says.NOTHING;

        int yi = find(t, you, 0), oi = find(t, them, 0);
        if (yi < 0) yi = find(t, "you", 0);

        Says s = kill(t, yi, oi, you, them, online);
        if (s != Says.NOTHING) return s;
        s = result(t, yi, oi);
        if (s != Says.NOTHING) return s;
        if (oi >= 0 && yi < 0 && oi <= 40 && LEFT.matcher(t).find()) return Says.THEY_LEFT;
        return Says.NOTHING;
    }

    private static Says kill(String t, int yi, int oi, String you, String them, Set<String> online) {
        // "Winner: A" style lines aren't deaths even if they also say who was killed
        if (WON.matcher(t).find() && !ACTIVE.matcher(t).find() && !PASSIVE.matcher(t).find()) return Says.NOTHING;

        // passive or blamed: "B was slain by A", "B fell from a high place whilst fighting A"
        Matcher p = PASSIVE.matcher(t);
        boolean passive = p.find();
        if (passive || DIED.matcher(t).find()) {
            int split = -1;
            if (passive) split = p.end();
            else {
                Matcher b = BLAME.matcher(t);
                while (b.find()) if (b.end() > 0 && (yi >= 0 && yi < b.start() || oi >= 0 && oi < b.start())) { split = b.end(); break; }
            }
            // "was blown up by a creeper whilst trying to escape A": A gets it
            Matcher chase = CHASE.matcher(t);
            if (split > 0 && chase.find(split)) split = chase.end();
            if (split > 0) {
                String tail = t.substring(split);
                int yk = you(tail, you), ok = find(tail, them, 0);
                String killer = first(tail);
                boolean youVictim = yi >= 0 && yi < split, themVictim = oi >= 0 && oi < split;
                if (themVictim && youVictim) { if (oi < yi) youVictim = false; else themVictim = false; }
                if (themVictim) return yk >= 0 && yk < 24 ? Says.YOU_KILLED_THEM : player(killer, online) ? Says.THEY_DIED_TO_OTHER : Says.THEY_DIED;
                if (youVictim) return ok >= 0 && ok < 24 ? Says.THEY_KILLED_YOU : player(killer, online) ? Says.YOU_DIED_TO_OTHER : Says.YOU_DIED;
                if (passive) return Says.NOTHING;   // two other players
            }
        }

        // active: "A killed B"
        Matcher a = ACTIVE.matcher(t);
        if (a.find()) {
            int s = a.start(), e = a.end();
            boolean youActs = yi >= 0 && yi <= s, themActs = oi >= 0 && oi <= s;
            String rest = t.substring(e);
            int yv = you(rest, you), ov = find(rest, them, 0);
            if (youActs && ov >= 0 && ov < 20) return Says.YOU_KILLED_THEM;
            if (themActs && yv >= 0 && yv < 20) return Says.THEY_KILLED_YOU;
            if (!youActs && !themActs && s > 0 && first(t).matches(NAME)) {
                if (ov >= 0 && ov < 20) return Says.THEY_DIED_TO_OTHER;
                if (yv >= 0 && yv < 20) return Says.YOU_DIED_TO_OTHER;
            }
            if (youActs || themActs) return passive || !DIED_ALONE.matcher(t).find() ? Says.NOTHING : alone(t, yi, oi);
        }

        // "A \ud83d\udde1 B": a kill feed with a sword or skull between the names, killer first
        if (yi >= 0 && oi >= 0 && t.length() < 80) {
            int from = Math.min(yi, oi), first = from == yi ? 3 : them.length();
            if (from == yi && find(t, you, yi) == yi) first = you.length();
            String mid = t.substring(Math.min(from + first, Math.max(yi, oi)), Math.max(yi, oi));
            if (mid.matches("[^a-z0-9]*(\ud83d\udde1|\u2620|\ud83d\udc80)[^a-z0-9]*")) return yi < oi ? Says.YOU_KILLED_THEM : Says.THEY_KILLED_YOU;
        }
        return DIED.matcher(t).find() ? alone(t, yi, oi) : Says.NOTHING;
    }

    private static final Pattern DIED_ALONE = Pattern.compile("\\b(was|were|died|fell|drowned|blew up)\\b");

    /** "B died", "B was slain": nobody is blamed. */
    private static Says alone(String t, int yi, int oi) {
        if (oi >= 0 && oi <= 40 && (yi < 0 || oi < yi)) return Says.THEY_DIED;
        if (yi >= 0 && yi <= 40) return Says.YOU_DIED;
        return Says.NOTHING;
    }

    private static Says result(String t, int yi, int oi) {
        boolean won = WON.matcher(t).find(), lost = LOST.matcher(t).find();
        if (!won && !lost) return Says.NOTHING;
        // a title or short line with no names: "VICTORY!", "DEFEAT", "You won!"
        if (yi < 0 && oi < 0) {
            if (t.length() > 26) return Says.NOTHING;
            if (won != lost && t.trim().matches("[^a-z]*(victory|victorious|winner|defeat|game over|you win|round won|round lost)[^a-z]*"))
                return won ? Says.YOU_WON : Says.YOU_LOST;
            return Says.NOTHING;
        }
        // "Winner: A  Loser: B" in any order, or "A won against B"
        Matcher label = Pattern.compile("\\bwinners?\\b[^a-z0-9_]*(" + NAME + ")").matcher(t);
        if (label.find()) {
            int at = label.start(1);
            if (at == yi) return Says.YOU_WON;
            if (at == oi) return Says.YOU_LOST;
        }
        Matcher loser = Pattern.compile("\\blosers?\\b[^a-z0-9_]*(" + NAME + ")").matcher(t);
        if (loser.find()) {
            int at = loser.start(1);
            if (at == yi) return Says.YOU_LOST;
            if (at == oi) return Says.YOU_WON;
        }
        boolean youFirst = yi >= 0 && (oi < 0 || yi < oi);
        if (won == lost) return Says.NOTHING;
        // "Good game, you both won coins" style lines are longer; results are short
        if (t.length() > 90) return Says.NOTHING;
        if (t.contains("coins") || t.contains("points") || t.contains("reward") || t.contains("streak")) return Says.NOTHING;
        return won == youFirst ? Says.YOU_WON : Says.YOU_LOST;
    }

    /** Your name, or "you", in s. */
    private static int you(String s, String you) {
        int i = find(s, you, 0);
        return i >= 0 ? i : find(s, "you", 0);
    }

    private static String first(String s) {
        Matcher m = Pattern.compile(NAME).matcher(s);
        return m.find() ? m.group() : "";
    }

    /**
     * Is this word after "by" a player? With the player list: only someone on it. "slain by Zombie" isn't a player's kill,
     * so the death then goes to whoever hurt them last.
     */
    private static boolean player(String word, Set<String> online) {
        return !word.isEmpty() && (online.isEmpty() ? !MOBS.contains(word) : online.contains(word));
    }

    private static final Set<String> MOBS = Set.of("a", "an", "the", "zombie", "skeleton", "creeper", "spider", "enderman", "witch", "wither",
            "blaze", "ghast", "slime", "phantom", "drowned", "husk", "stray", "vindicator", "evoker", "ravager", "warden", "piglin", "fall",
            "falling", "lava", "fire", "magic", "intentional", "end", "explosion", "arrow", "trident", "iron", "wolf", "bee", "dragon", "ender");
}
