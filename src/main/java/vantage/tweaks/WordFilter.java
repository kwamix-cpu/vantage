package vantage.tweaks;

import net.minecraft.network.chat.Component;
import vantage.config.Extras;

import java.util.Locale;

/** Hides chat messages with words you picked, and stops your own from being sent (idea from ChatBlock). */
public final class WordFilter {
    private WordFilter() {}

    private static String listFrom = "", sendFrom = "";
    private static String[] list = {}, send = {};

    static String[] words(String text) {
        return java.util.Arrays.stream(text.toLowerCase(Locale.ROOT).split(",")).map(String::trim).filter(w -> !w.isEmpty()).toArray(String[]::new);
    }

    static boolean has(String text, String[] words) {
        if (words.length == 0) return false;
        String t = text.toLowerCase(Locale.ROOT);
        for (String w : words) if (t.contains(w)) return true;
        return false;
    }

    public static boolean hides(Component message) {
        if (!Extras.Chat.FILTER.on() || message == null) return false;
        String now = Extras.Chat.WORDS.get();
        if (!now.equals(listFrom)) {
            listFrom = now;
            list = words(now);
        }
        return has(message.getString(), list);
    }

    public static boolean stops(String message) {
        if (!Extras.Chat.SEND_FILTER.on()) return false;
        String now = Extras.Chat.SEND_WORDS.get();
        if (!now.equals(sendFrom)) {
            sendFrom = now;
            send = words(now);
        }
        if (!has(message, send)) return false;
        vantage.compat.Mc.chat(Component.literal("\u00a75[Overglow] \u00a7fNot sent: it has one of the words you stopped."));
        return true;
    }
}
