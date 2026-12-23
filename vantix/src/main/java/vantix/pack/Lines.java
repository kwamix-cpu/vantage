package vantix.pack;

/**
 * A line of a shader that ends in a backslash goes on in the next one. The compiler refuses that before version 4.20 of
 * the language, drivers never did, so there are packs with it.
 */
public final class Lines {
    private Lines() {}

    /** The same shader without them. As many lines as before, so that a mistake is still said to be where it is. */
    public static String join(String source) {
        if (source.indexOf('\\') < 0 || version(source) >= 420) return source;
        StringBuilder out = new StringBuilder(source.length());
        int owed = 0, n = source.length();
        boolean note = false, block = false;
        for (int i = 0; i < n; i++) {
            char c = source.charAt(i);
            if (c == '\\') {
                int end = i + 1 < n && source.charAt(i + 1) == '\r' ? i + 2 : i + 1;
                if (end < n && source.charAt(end) == '\n') {
                    // comments are left as they are but for the backslash
                    if (note || block) continue;
                    owed++;
                    i = end;
                    continue;
                }
            }
            if (c == '\n') {
                note = false;
                out.append(c);
                if (!block) for (; owed > 0; owed--) out.append('\n');
                continue;
            }
            char next = i + 1 < n ? source.charAt(i + 1) : 0;
            if (block) {
                if (c == '*' && next == '/') {
                    block = false;
                    out.append("*/");
                    i++;
                    continue;
                }
            } else if (!note && c == '/' && (next == '/' || next == '*')) {
                note = next == '/';
                block = !note;
                out.append(c).append(next);
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    /** The version in the first line that isn't empty or a comment, or 0. */
    private static int version(String s) {
        int i = 0, n = s.length();
        while (i < n) {
            if (Character.isWhitespace(s.charAt(i))) i++;
            else if (s.startsWith("//", i)) i = end(s, "\n", i);
            else if (s.startsWith("/*", i)) i = end(s, "*/", i);
            else break;
        }
        if (i >= n || s.charAt(i) != '#') return 0;
        String[] words = s.substring(i + 1, end(s, "\n", i)).strip().split("\\s+");
        if (words.length < 2 || !words[0].equals("version")) return 0;
        try {
            return Integer.parseInt(words[1]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int end(String s, String what, int from) {
        int at = s.indexOf(what, from);
        return at < 0 ? s.length() : at + what.length();
    }
}
