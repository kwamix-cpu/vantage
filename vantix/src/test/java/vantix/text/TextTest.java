package vantix.text;

import net.minecraft.client.resources.language.FormattedBidiReorder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Text comes out as the game makes it. Mixins don't run in tests, so the game's side here is the game's own. */
class TextTest {
    private static String seen(FormattedCharSequence line) {
        StringBuilder out = new StringBuilder();
        line.accept((at, style, letter) -> {
            out.appendCodePoint(letter).append('[').append(style.getColor()).append(style.isBold()).append(']');
            return true;
        });
        return out.toString();
    }

    @Test
    void straightLines() {
        Random random = new Random(7);
        String[] letters = {"a", "Z", "4", "0", " ", ".", "-", "(", ")", "<", "\u00BB", "\u00E9", "\u0416", "\u03A9", "\u0E01", "\u0915\u094D", "\u2022", "\u2026", "\u2192", "\u2764", "\u4E2D", "\u3042", "\uD55C",
                "\uE001", "$", "%", "+", ",", "/", ":", "\u20AC", "\u00B2", "\u0301"};
        String[] odd = {"\u05D0", "\u0627", "\u0661", "\u202E", "\u200F", "\u200B", "\uD83D\uDE00", "\n", "\t", "\u00A7c", "\u00A7l", "\u00A7", "\uFE0F"};
        int straight = 0;
        for (int i = 0; i < 20000; i++) {
            var text = Component.empty();
            boolean strange = i % 4 == 0;
            for (int part = random.nextInt(4); part >= 0; part--) {
                StringBuilder s = new StringBuilder();
                for (int n = random.nextInt(12); n > 0; n--) s.append(strange && random.nextInt(6) == 0 ? odd[random.nextInt(odd.length)] : letters[random.nextInt(letters.length)]);
                text.append(Component.literal(s.toString()).withStyle(Style.EMPTY.withColor(random.nextInt(3)).withBold(random.nextBoolean())));
            }
            FormattedCharSequence ours = Straight.of(text);
            if (ours == null) continue;
            straight++;
            assertEquals(seen(FormattedBidiReorder.reorder(text, false)), seen(ours), text.getString());
        }
        assertTrue(straight > 15000, "only " + straight);
    }

    /** After the game took the colour codes out, a line that counts as straight has all its letters in the order they were. */
    @Test
    void colouredLines() {
        for (String s : List.of("\u00A7aGreen \u00A7lbold\u00A7r (12) \u00BB", "a\u00A7", "\u00A7", "\u00A7x\u4E2D")) {
            assertNull(Straight.of(FormattedText.of(s)), s);
            var line = net.minecraft.network.chat.SubStringSource.create(FormattedText.of(s));
            String all = line.getPlainText();
            assertTrue(Straight.only(all, true));
            assertEquals(seen(FormattedBidiReorder.reorder(FormattedText.of(s), false)), seen(FormattedCharSequence.composite(line.substring(0, all.length(), false))));
        }
    }

    @Test
    void templates() {
        FormattedText percent = FormattedText.of("%");
        Object[] values = {"one", "two", "three"};
        int known = 0;
        Random random = new Random(3);
        String[] pieces = {"%s", "%s", "%1$s", "%3$s", "%2$s", "%%", "text ", "x", " 5", "$", "s", "%", "%d", "%0$s", "%4$s", "%1$%", "%12", "%99999999999$s"};
        for (int i = 0; i < 20000; i++) {
            StringBuilder line = new StringBuilder();
            for (int n = random.nextInt(6); n > 0; n--) line.append(pieces[random.nextInt(i % 2 == 0 ? 11 : pieces.length)]);
            String template = line.toString();
            Templates.Template ours = Templates.of(template, values.length, percent);
            if (ours == null) continue;
            known++;
            StringBuilder made = new StringBuilder(), games = new StringBuilder();
            for (Object part : ours.parts()) made.append(part instanceof Integer value ? values[value] : ((FormattedText) part).getString());
            // a line with a mistake is shown as it is written, so a mistake we didn't see would differ here
            new TranslatableContents("vantix.none", template, values).visit(part -> {
                games.append(part);
                return Optional.empty();
            });
            assertEquals(games.toString(), made.toString(), template);
        }
        assertTrue(known > 9000, "only " + known);
        assertNull(Templates.of("%s %s %s %s", 3, percent));
        assertNull(Templates.of("100%", 0, percent));
    }

    @Test
    void widths() {
        Widths widths = new Widths();
        int[] asked = {0};
        for (int round = 0; round < 3; round++) for (String s : List.of("a", "bb", "ccc", "")) assertEquals(s.length() * 6, widths.width(s, l -> { asked[0]++; return l.length() * 6; }));
        assertEquals(4, asked[0]);
        Widths.newFonts();
        assertEquals(7, widths.width("a", l -> 7));
    }
}
