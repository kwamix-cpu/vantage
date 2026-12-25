package vantage.ui;

/** Colours with everyday names, so nobody has to read or type a code like #22C3E6 (1.3.15-beta.6). */
public final class ColorNames {
    private ColorNames() {}

    /** The colours to click, in the order they're shown. */
    static final int[] QUICK = {
            0xEF4444, 0xF97316, 0xFFAA00, 0xFACC15, 0x84CC16, 0x22C55E, 0x14B8A6, 0x22C3E6, 0x3B82F6, 0x1D4ED8, 0x8B5CF6,
            0xD946EF, 0xEC4899, 0xF9A8D4, 0x7F1D1D, 0x8B5A2B, 0x14532D, 0x1E293B, 0x000000, 0x6B7280, 0xC0C7D1, 0xFFFFFF};

    private static final Object[][] NAMES = {
            {0xEF4444, "Red"}, {0xFF0000, "Red"}, {0xB91C1C, "Dark red"}, {0x7F1D1D, "Dark red"}, {0xFCA5A5, "Light red"}, {0xFF7F6B, "Coral"},
            {0xF97316, "Orange"}, {0xFF7F00, "Orange"}, {0xC2410C, "Dark orange"}, {0xFDBA74, "Peach"}, {0xFFAA00, "Gold"}, {0xB8860B, "Dark gold"},
            {0xFACC15, "Yellow"}, {0xFFFF00, "Yellow"}, {0xFEF08A, "Light yellow"}, {0xF5E6C8, "Cream"},
            {0x84CC16, "Lime"}, {0x00FF00, "Lime"}, {0x22C55E, "Green"}, {0x3DDC84, "Green"}, {0x86EFAC, "Light green"}, {0x15803D, "Dark green"}, {0x14532D, "Dark green"}, {0x6B7A2A, "Olive"},
            {0x14B8A6, "Teal"}, {0x0F766E, "Dark teal"}, {0x22C3E6, "Cyan"}, {0x00FFFF, "Cyan"}, {0x9BE7FF, "Ice blue"}, {0x0EA5E9, "Sky blue"},
            {0x3B82F6, "Blue"}, {0x0000FF, "Blue"}, {0x93C5FD, "Light blue"}, {0x1D4ED8, "Dark blue"}, {0x405DFF, "Blue"}, {0x172554, "Navy"}, {0x1E293B, "Navy"}, {0x6366F1, "Indigo"},
            {0x8B5CF6, "Purple"}, {0x5B21B6, "Dark purple"}, {0xC4B5FD, "Lavender"}, {0xD946EF, "Magenta"}, {0xFF00FF, "Magenta"}, {0x86198F, "Plum"},
            {0xEC4899, "Pink"}, {0xF9A8D4, "Light pink"}, {0x9D174D, "Dark pink"},
            {0x8B5A2B, "Brown"}, {0x4A2C17, "Dark brown"}, {0xD2B48C, "Tan"},
            {0x000000, "Black"}, {0x111418, "Black"}, {0x374151, "Dark grey"}, {0x6B7280, "Grey"}, {0x9CA3AF, "Grey"}, {0xC0C7D1, "Light grey"}, {0xFFFFFF, "White"}, {0xF5F7FA, "White"}};

    /** The everyday name nearest to a colour. */
    public static String of(int rgb) {
        String best = "";
        double near = Double.MAX_VALUE;
        for (Object[] n : NAMES) {
            int c = (Integer) n[0];
            double r = ((rgb >> 16 & 255) + (c >> 16 & 255)) / 2.0, dr = (rgb >> 16 & 255) - (c >> 16 & 255), dg = (rgb >> 8 & 255) - (c >> 8 & 255), db = (rgb & 255) - (c & 255);
            double d = (2 + r / 256) * dr * dr + 4 * dg * dg + (2 + (255 - r) / 256) * db * db;   // closer to how eyes see it than plain distance
            if (d < near) { near = d; best = (String) n[1]; }
        }
        return best;
    }
}
