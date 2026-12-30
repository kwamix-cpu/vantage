package vantage.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A colour (ARGB). A value of {@link #ACCENT} means "follow the accent colour", so modules stay in
 * step when the accent changes, until the player picks a colour of their own.
 *
 * Every colour has an opacity (2.0.2-beta.5). A colour of your own keeps it in its top byte, which is never 0: a top byte
 * of 0 is the accent, with its opacity in the lowest byte (0 there is solid). So 0% is kept as 1/255, which shows nothing.
 */
public final class ColorOption extends Option<Integer> {
    public static final int ACCENT = 0;
    public final boolean allowAccent;

    public ColorOption(String id, String label, String description, int def, boolean allowAccent) {
        super(id, label, description, def != ACCENT && def >>> 24 == 0 ? def | 0xFF000000 : def);
        this.allowAccent = allowAccent;
    }

    private static boolean accent(int v) { return v >>> 24 == 0; }

    /** 1..255. */
    private static int alpha(int v) { return !accent(v) ? v >>> 24 : v == ACCENT ? 255 : v; }

    private static int with(int v, int alpha) {
        alpha = Math.max(1, Math.min(255, alpha));
        return !accent(v) ? alpha << 24 | v & 0xFFFFFF : alpha == 255 ? ACCENT : alpha;
    }

    /** A see-through colour to start with: its 0xRRGGBB and how solid it is, 0 to 100. */
    static int of(int rgb, int percent) { return with(rgb | 0xFF000000, toAlpha(percent)); }

    static int toAlpha(int percent) { return Math.round(percent * 2.55f); }

    /** Whether it follows the accent colour. */
    public boolean isAccent() { return accent(get()); }

    /** The colour to draw with, its opacity included. */
    public int argb() {
        int v = get();
        return accent(v) ? vantage.ui.Theme.tint(vantage.ui.Theme.accent(), alpha(v)) : v;
    }

    /** How solid it is, 0 to 100. */
    public int opacity() { return Math.round(alpha(get()) / 2.55f); }

    public void opacity(int percent) { set(with(get(), toAlpha(percent))); }

    /** Another colour, or {@link #ACCENT}, as solid as the one before. */
    public void pick(int argb) { set(with(argb == ACCENT ? ACCENT : argb | 0xFF000000, alpha(get()))); }

    @Override protected Integer sanitize(Integer v) {
        if (v == null) return defaultValue;
        if (!accent(v)) return v;
        if (v > 255) return v | 0xFF000000;
        return allowAccent || accent(defaultValue) ? with(ACCENT, alpha(v)) : defaultValue;
    }

    /** "#RRGGBB" when it's solid, else "#AARRGGBB"; "accent" or "accent 50%". A colour that starts see-through always has both. */
    @Override public JsonElement toJson() {
        int a = alpha(value);
        if (accent(value)) return new JsonPrimitive(a == 255 ? "accent" : "accent " + Math.round(a / 2.55f) + "%");
        return new JsonPrimitive(a == 255 && alpha(defaultValue) == 255 ? String.format("#%06X", value & 0xFFFFFF) : String.format("#%08X", value));
    }

    /** Whether a typed colour is one this setting can take. */
    public boolean takes(String s) { return allowAccent && s.matches(FOLLOWS) || s.matches("#?([0-9A-Fa-f]{2})?[0-9A-Fa-f]{6}"); }

    private static final String FOLLOWS = "(?i)accent( (100|\\d{1,2})%)?";

    @Override public void fromJson(JsonElement e) {
        if (e == null || !e.isJsonPrimitive()) return;
        String s = e.getAsString().trim();
        if (s.matches(FOLLOWS)) {
            String p = s.replaceAll("\\D", "");
            value = sanitize(with(ACCENT, p.isEmpty() ? 255 : toAlpha(Integer.parseInt(p))));
            return;
        }
        try {
            String hex = s.replace("#", "");
            int v = Integer.parseUnsignedInt(hex, 16);
            value = with(v | 0xFF000000, hex.length() > 6 ? v >>> 24 : 255);
        } catch (NumberFormatException ignored) {
        }
    }
}
