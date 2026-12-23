package vantix.text;

/** The line under or through the letters so far. While the next letter's line carries on where it ends, one longer line does for both. */
public final class Stroke {
    /** Where it is in the text's list, or -1 before it's there. */
    public int at = -1;
    public float from;
    private float to, top, low, deep, shadow;
    private int color, dark;

    public boolean on(float x0, float y0, float x1, float y1, float z, int color, int dark, float shadow) {
        if (at >= 0 && to == x0 && top == y0 && low == y1 && deep == z && this.color == color && this.dark == dark && this.shadow == shadow) {
            to = x1;
            return true;
        }
        at = -1;
        from = x0;
        to = x1;
        top = y0;
        low = y1;
        deep = z;
        this.color = color;
        this.dark = dark;
        this.shadow = shadow;
        return false;
    }
}
