package vantix.text;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The game puts every line through the rules for text that mixes left-to-right and right-to-left writing, letter by letter.
 * A line with nothing in it that is written from the right comes out as it went in.
 */
public final class Straight {
    private Straight() {}

    /** The line as it is, or null if the game's rules or its colour codes are needed. */
    public static @Nullable FormattedCharSequence of(FormattedText text) {
        List<FormattedCharSequence> parts = new ArrayList<>();
        Optional<Boolean> stopped = text.visit((style, part) -> {
            if (!only(part, false)) return Optional.of(true);
            if (!part.isEmpty()) parts.add(FormattedCharSequence.forward(part, style));
            return Optional.empty();
        }, Style.EMPTY);
        return stopped.isPresent() ? null : FormattedCharSequence.composite(parts);
    }

    /** Whether all of it is written from the left. Letters of two chars, such as emoji, and everything rare count as not. */
    public static boolean only(String text, boolean codes) {
        for (int i = 0, n = text.length(); i < n; i++) {
            char c = text.charAt(i);
            // Latin, Greek, Cyrillic; Indic to extended Greek; punctuation; symbols, Chinese, Japanese and Korean; icons of servers and packs
            if (c >= 0x20 && c < 0x590 ? c == '\u00A7' && !codes
                    : (c < 0x900 || c > 0x1FFF) && (c < 0x2010 || c > 0x2027) && (c < 0x2030 || c > 0x205E) && (c < 0x2070 || c > 0xD7FF) && (c < 0xE000 || c > 0xF8FF)) return false;
        }
        return true;
    }
}
