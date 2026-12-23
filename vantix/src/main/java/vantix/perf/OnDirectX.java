package vantix.perf;

import java.util.Locale;

/** OpenGL can be made out of DirectX, on Windows computers with an ARM chip for example. */
public final class OnDirectX {
    private OnDirectX() {}

    private static final boolean ARM = System.getProperty("os.name").startsWith("Windows") && System.getProperty("os.arch").toLowerCase(Locale.ROOT).equals("aarch64");
    private static int known;

    /** It then hands out memory that's still in use when it's asked not to wait. */
    public static boolean is(java.util.function.Supplier<String> card) {
        if (known == 0) known = ARM || card.get().startsWith("D3D12") ? 1 : -1;
        return known > 0;
    }
}
