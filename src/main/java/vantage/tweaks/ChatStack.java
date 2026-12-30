package vantage.tweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import vantage.config.Prefs;

/**
 * Stacks a chat message that repeats the one before it: the old line goes and the new one shows
 * "(x2)", "(x3)" and so on. Idea from Polyfrost's Chatting; written for Vantage.
 */
public final class ChatStack {
    private ChatStack() {}

    private static String lastText;
    private static Component lastShown;
    private static int count = 1;

    /**
     * Called as a message is added. newest is what's at the top of chat now (null when empty).
     * Returns the message to add, and whether the newest line should be removed first.
     */
    public static Component stack(Component incoming, Component newest, Runnable removeNewest) {
        if (incoming == null) return null;
        if (!Prefs.Tweaks.STACK_CHAT.on()) {
            lastText = null;
            return stamp(incoming);
        }
        String text = incoming.getString();
        if (text.isBlank()) {
            lastText = null;
            return incoming;
        }
        incoming = stamp(incoming);
        if (text.equals(lastText) && newest != null && newest == lastShown) {
            removeNewest.run();
            count++;
            String c = switch (Prefs.Tweaks.STACK_STYLE.i()) {
                case 1 -> " [x" + count + "]";
                case 2 -> " x" + count;
                case 3 -> " [" + count + "]";
                default -> " (x" + count + ")";
            };
            Component out = incoming.copy().append(Component.literal(c).withStyle(st -> st.withColor(SeeThrough.of(Prefs.Tweaks.STACK_COLOR.argb()))));
            lastShown = out;
            return out;
        }
        lastText = text;
        count = 1;
        lastShown = incoming;
        return incoming;
    }

    /** Puts the time in front of a message, when timestamps are on (1.3.13). */
    static Component stamp(Component msg) {
        if (!Prefs.Tweaks.CHAT_TIMESTAMPS.on() || msg.getString().isBlank()) return msg;
        java.time.LocalTime t = java.time.LocalTime.now();
        String s = switch (Prefs.Tweaks.CHAT_TIME_FORMAT.i()) {
            case 1 -> (t.getHour() % 12 == 0 ? 12 : t.getHour() % 12) + String.format(":%02d %s", t.getMinute(), t.getHour() < 12 ? "AM" : "PM");
            case 2 -> String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
            default -> String.format("%02d:%02d", t.getHour(), t.getMinute());
        };
        return Component.empty().append(Component.literal("[" + s + "] ").withStyle(st -> st.withColor(SeeThrough.of(Prefs.Tweaks.CHAT_TIME_COLOR.argb())))).append(msg);
    }
}
