package vantix.look;

import net.minecraft.client.Minecraft;
import vantix.compat.Gfx;
import vantix.config.Looks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Your frame rate and where you are, in a corner of the screen. */
public final class Corner {
    private Corner() {}

    /** How long the last frames took, in nanoseconds, as a ring. */
    private static final long[] TOOK = new long[4096];
    private static int at, have;
    private static long last, counted;
    private static String fps = "";

    private static boolean wanted() { return Looks.Screen.FPS.on(); }

    /** Once a frame. */
    public static void frame() {
        long now = System.nanoTime();
        if (wanted() && last != 0) {
            TOOK[at] = now - last;
            at = (at + 1) % TOOK.length;
            have = Math.min(have + 1, TOOK.length);
        } else if (!wanted()) have = 0;
        last = now;
    }

    private static String rate() {
        long now = System.nanoTime();
        if (now - counted < 500_000_000L && !fps.isEmpty()) return fps;
        counted = now;
        fps = Minecraft.getInstance().getFps() + " FPS";
        if (!Looks.Screen.FPS_MORE.on() || have < 2) return fps;
        // the last ten seconds, or as many frames as are kept
        long[] took = new long[have];
        long all = 0;
        int n = 0;
        while (n < have && all < 10_000_000_000L) all += took[n] = TOOK[Math.floorMod(at - ++n, TOOK.length)];
        Arrays.sort(took, 0, n);
        return fps += " (avg. " + 1_000_000_000L * n / all + " / 1% low " + low(took, n, 100) + " / 0.1% low " + low(took, n, 1000) + ")";
    }

    /** The frame rate of the slowest of every so many frames. */
    private static long low(long[] sorted, int n, int of) {
        int slowest = Math.max(1, n / of);
        long all = 0;
        for (int i = n - slowest; i < n; i++) all += sorted[i];
        return 1_000_000_000L * slowest / all;
    }

    public static void draw(Gfx g) {
        boolean lightOff = !Looks.Things.LIGHT.on();
        if (!Looks.Screen.FPS.on() && !Looks.Screen.COORDS.on() && !lightOff) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.debugEntries.isOverlayVisible()) return;
        List<String> lines = new ArrayList<>(3);
        if (Looks.Screen.FPS.on()) lines.add(rate());
        if (Looks.Screen.COORDS.on()) lines.add(mc.showOnlyReducedInfo() ? "Coordinates are hidden here"
                : String.format(java.util.Locale.ROOT, "X: %.2f, Y: %.2f, Z: %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        if (lightOff) lines.add("Light changes are off");
        int corner = Looks.Screen.CORNER.i(), style = Looks.Screen.TEXT.i(), high = mc.font.lineHeight + 2;
        boolean right = (corner & 1) != 0;
        int y = corner < 2 ? 3 : mc.getWindow().getGuiScaledHeight() - 1 - high * lines.size();
        for (String line : lines) {
            int w = mc.font.width(line), x = right ? mc.getWindow().getGuiScaledWidth() - 3 - w : 3;
            if (style == 1) g.fill(x - 1, y - 1, x + w + 1, y + high - 1, 0x90505050);
            g.text(mc.font, line, x, y, 0xFFFFFFFF, style == 2);
            y += high;
        }
    }
}
