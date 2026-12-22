package vantage.tweaks;

import net.minecraft.client.Minecraft;
import vantage.config.Extras.Stream;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hides names, server addresses and coordinates in everything the game writes on your screen (idea from StreamHider).
 * Only what you see changes. Works in the same place as the nick hider, and remembers its answers the same way.
 */
public final class StreamMode {
    private StreamMode() {}

    private static final Pattern WORD = Pattern.compile("(?<![A-Za-z0-9_\u00a7])(?:\u00a7.)?([A-Za-z0-9_]{3,16})(?![A-Za-z0-9_])");
    private static final Pattern ADDRESS = Pattern.compile(
            "(?i)\\b(?:\\d{1,3}(?:\\.\\d{1,3}){3}|(?:[a-z0-9-]+\\.)+(?:net|com|org|gg|me|io|xyz|fun|club|pro|eu|us|uk|de|fr|nl|co|dev|games?|network|club|live|online|host|gay|su|ru|br|pl|tk))(?::\\d{2,5})?\\b");
    private static final Pattern COORDS = Pattern.compile("^(XYZ|Block|Chunk|Chunk-relative|Section-relative|Region|Looking at block|Targeted Block|Targeted Fluid|Looking at fluid)(:? ).*");
    private static final Pattern TRIPLE = Pattern.compile("-?\\d+(?:\\.\\d+)?\\s*[,/ ]\\s*-?\\d+(?:\\.\\d+)?\\s*[,/ ]\\s*-?\\d+(?:\\.\\d+)?");

    private static final Map<String, String> DONE = new ConcurrentHashMap<>();
    /** Everyone seen since you joined, and the number they got. */
    private static final Map<String, String> NAMES = new ConcurrentHashMap<>();
    private static Object connection;

    /** Once a second or so: who's online, so their names can be told apart from other words. */
    static void tick(Minecraft mc) {
        if (!Stream.ENABLED.on()) return;
        var c = mc.getConnection();
        if (c != connection) {
            connection = c;
            NAMES.clear();
            DONE.clear();
        }
        if (c == null || mc.player == null || mc.player.tickCount % 20 != 0) return;
        String me = mc.getUser().getName();
        for (var p : c.getOnlinePlayers()) {
            String n = p.getProfile().name();
            if (n == null || n.equals(me) || NAMES.containsKey(n)) continue;
            NAMES.put(n, "Player " + (NAMES.size() + 1));
            DONE.clear();
        }
    }

    public static void changed() { DONE.clear(); }

    private static int settings = -1;

    public static String apply(String text) {
        if (!Stream.ENABLED.on() || text == null || text.length() < 3) return text;
        int now = (Stream.OWN.on() ? 1 : 0) | (Stream.OTHERS.on() ? 2 : 0) | (Stream.ADDRESSES.on() ? 4 : 0) | (Stream.COORDS.on() ? 8 : 0);
        if (now != settings) {
            settings = now;
            DONE.clear();
        }
        String out = DONE.get(text);
        if (out != null) return out;
        if (DONE.size() > 2048) DONE.clear();
        out = rewrite(text, Stream.OWN.on() ? Minecraft.getInstance().getUser().getName() : null, Stream.OTHERS.on() ? NAMES : Map.of(),
                Stream.ADDRESSES.on(), Stream.COORDS.on());
        DONE.put(text, out);
        return out;
    }

    static String rewrite(String text, String me, Map<String, String> names, boolean addresses, boolean coords) {
        if (coords) {
            Matcher m = COORDS.matcher(text);
            if (m.matches()) return m.group(1) + m.group(2) + "hidden";
            text = TRIPLE.matcher(text).replaceAll("hidden");
        }
        if (addresses) text = ADDRESS.matcher(text).replaceAll("hidden");
        if (me == null && names.isEmpty()) return text;
        Matcher m = WORD.matcher(text);
        StringBuilder b = null;
        int from = 0;
        while (m.find()) {
            String n = m.group(1), as = n.equalsIgnoreCase(me) ? "You" : names.get(n);
            if (as == null) continue;
            if (b == null) b = new StringBuilder();
            b.append(text, from, m.start(1)).append(as);
            from = m.end(1);
        }
        return b == null ? text : b.append(text, from, text.length()).toString();
    }
}
