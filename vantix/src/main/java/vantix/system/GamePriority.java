package vantix.system;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.IntByReference;
import vantix.Vantix;

/** Tells Windows that the thread that draws is a game's, so other programs get in its way less. */
public final class GamePriority {
    private GamePriority() {}

    private interface Avrt extends Library {
        Pointer AvSetMmThreadCharacteristicsW(WString task, IntByReference index);
    }

    private static boolean done;

    /** From the thread that draws. Only the first call does anything. */
    public static void ask() {
        if (done) return;
        done = true;
        if (!Platform.isWindows()) return;
        try {
            Pointer task = Native.load("avrt", Avrt.class).AvSetMmThreadCharacteristicsW(new WString("Games"), new IntByReference());
            if (task == null) Vantix.LOG.info("Windows didn't give the game a higher priority");
        } catch (Throwable t) {
            Vantix.LOG.info("Couldn't ask Windows for a higher priority: {}", t.toString());
        }
    }
}
