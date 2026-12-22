package vantix.ui;

import vantix.compat.Gfx;

import java.util.Locale;

/** What the widgets shared with Vantage ask about editing the menu. Vantix's menu can't be edited, so text stays as it is. */
final class MenuEdits {
    static final String page = null;

    private MenuEdits() {}

    static String t(String s) { return s; }

    static String upper(String s) { return s.toUpperCase(Locale.ROOT); }

    static void from(String shown, String s) {}

    static void key(String k) {}

    static boolean probing() { return false; }

    static void probe(Gfx g, String shown, float x, float y, float w, float h) {}
}
