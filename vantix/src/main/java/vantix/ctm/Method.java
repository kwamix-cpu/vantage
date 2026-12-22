package vantix.ctm;

/** The ways to pick a tile, with the names packs use for them and how many tiles each needs (at least, when negative). */
enum Method {
    CTM(47, "ctm", "glass"), COMPACT(-5, "ctm_compact"), HORIZONTAL(4, "horizontal", "bookshelf"), VERTICAL(4, "vertical"),
    HORIZONTAL_VERTICAL(7, "horizontal+vertical", "h+v"), VERTICAL_HORIZONTAL(7, "vertical+horizontal", "v+h"), TOP(1, "top", "sandstone"),
    RANDOM(-1, "random"), REPEAT(0, "repeat"), FIXED(1, "fixed"), OVERLAY(17, "overlay");

    final int tiles;
    final String[] names;

    Method(int tiles, String... names) {
        this.tiles = tiles;
        this.names = names;
    }

    static Method named(String name) {
        for (Method m : values()) for (String n : m.names) if (n.equals(name)) return m;
        return null;
    }
}
