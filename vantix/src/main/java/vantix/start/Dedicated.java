package vantix.start;

import java.util.Locale;
import java.util.regex.Pattern;

/** Tells graphics cards from the graphics part of a processor, by their names. */
final class Dedicated {
    private Dedicated() {}

    private static final Pattern NAMES = Pattern.compile("nvidia|geforce"
            + "|radeont? rx(?! ?vega)|radeont? rx vega( 56| 64|$)|radeon vii|vega frontier|radeon (ai )?pro (wx? ?\\d{4}|r\\d{4})"
            + "|arc (pro )?(a\\d{2,3}|b[5-9]\\d{1,2})");

    static boolean is(String card) {
        return NAMES.matcher(card.toLowerCase(Locale.ROOT).replaceAll("\\((tm|r)\\)", " ").replaceAll("\\s+", " ").strip()).find();
    }
}
