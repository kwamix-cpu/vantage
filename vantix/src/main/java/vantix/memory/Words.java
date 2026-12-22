package vantix.memory;

import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Map;

/** The game's own English texts, and the chosen language's that are the same: those are only kept once. */
public final class Words {
    private Words() {}

    private static @Nullable WeakReference<Map<String, String>> english;

    public static Map<String, String> english(Map<String, String> texts) {
        english = new WeakReference<>(texts);
        return texts;
    }

    /** Swaps each name and text for the one English already has, if they're equal. */
    public static void share(Map<String, String> texts) {
        Map<String, String> known = english == null ? null : english.get();
        if (known == null) return;
        known.forEach((name, text) -> {
            String here = texts.remove(name);
            if (here != null) texts.put(name, here.equals(text) ? text : here);
        });
    }
}
