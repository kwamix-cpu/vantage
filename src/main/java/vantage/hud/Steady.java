package vantage.hud;

/**
 * 1.3.14-beta.29: how wide a number may get, so the box behind it stays the size it is while the number changes.
 * Every digit counts as an 8, and short numbers get the digits they're likely to need.
 */
final class Steady {
    private Steady() {}

    /** A number of only eights, with at least this many digits and never fewer than {@code v} has. */
    static int eights(int v, int digits) {
        int n = 0;
        for (long left = Math.abs((long) v); n < digits || left > 0; n++) left /= 10;
        int out = 0;
        for (int i = 0; i < Math.min(9, n); i++) out = out * 10 + 8;
        return out;
    }

    /** The text with room in every number: "5.61 b/s" is "88.88 b/s" with two digits. Decimals keep their number. */
    static String room(String s, int digits) {
        StringBuilder sb = new StringBuilder(s.length() + digits);
        for (int i = 0; i < s.length(); ) {
            if (!digit(s.charAt(i))) { sb.append(s.charAt(i++)); continue; }
            int from = i;
            while (i < s.length() && digit(s.charAt(i))) i++;
            boolean decimals = from > 1 && s.charAt(from - 1) == '.' && digit(s.charAt(from - 2));
            sb.repeat('8', decimals ? i - from : Math.max(digits, i - from));
        }
        return sb.toString();
    }

    private static boolean digit(char c) { return c >= '0' && c <= '9'; }
}
