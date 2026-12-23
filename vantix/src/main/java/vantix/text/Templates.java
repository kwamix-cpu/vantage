package vantix.text;

import net.minecraft.network.chat.FormattedText;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Translated lines such as "%s joined the game", taken apart once. The game does that with a pattern search each time a line
 * is made.
 */
public final class Templates {
    private static final int MOST = 4096;
    private static final Map<String, Template> KNOWN = new ConcurrentHashMap<>();
    private static final Template ODD = new Template(List.of(), 0);

    /** Text, or an Integer for one of the values. */
    public record Template(List<Object> parts, int values) {}

    private Templates() {}

    /** The parts of a line, or null if the game has to do it: for a mistake in it, or too few values. */
    public static @Nullable Template of(String line, int values, FormattedText percent) {
        Template t = KNOWN.get(line);
        if (t == null) {
            if (KNOWN.size() >= MOST) KNOWN.clear();
            KNOWN.put(line, t = read(line, percent));
        }
        return t == ODD || t.values > values ? null : t;
    }

    static Template read(String line, FormattedText percent) {
        List<Object> parts = new ArrayList<>();
        int from = 0, next = 0, values = 0, length = line.length();
        for (int at; (at = line.indexOf('%', from)) >= 0; ) {
            if (at > from) parts.add(FormattedText.of(line.substring(from, at)));
            int end = at + 1, number = 0;
            while (end < length && end - at < 5 && line.charAt(end) >= '0' && line.charAt(end) <= '9') number = number * 10 + line.charAt(end++) - '0';
            boolean numbered = end > at + 1;
            if (numbered && (end >= length || line.charAt(end++) != '$')) return ODD;
            if (end >= length) return ODD;
            char kind = line.charAt(end);
            if (kind == '%' && !numbered) parts.add(percent);
            else if (kind == 's' && !(numbered && number == 0)) {
                int value = numbered ? number - 1 : next++;
                parts.add(value);
                values = Math.max(values, value + 1);
            } else return ODD;
            from = end + 1;
        }
        if (from < length) parts.add(FormattedText.of(line.substring(from)));
        return new Template(List.copyOf(parts), values);
    }
}
