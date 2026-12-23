package vantix.perf;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Other mods that may stop a part of a mob from being drawn are handed a new note for every single part, to say so on.
 * These are used again. Parts are drawn from within others, so there's one for each step down.
 */
public final class Call extends CallbackInfo {
    private static final Call[] SPARE = new Call[48];
    private static int deep;

    private final String who;
    private boolean stopped;

    private Call(String who) {
        super(who, true);
        this.who = who;
    }

    /** Not in the note itself, where it couldn't be taken back. */
    @Override public void cancel() { stopped = true; }

    /** Stands where the note was made. */
    public static CallbackInfo take(String who) {
        if (deep >= SPARE.length || !RenderSystem.isOnRenderThread()) return new CallbackInfo(who, true);
        Call call = SPARE[deep];
        if (call == null || !call.who.equals(who)) SPARE[deep] = call = new Call(who);
        call.stopped = false;
        deep++;
        return call;
    }

    /** Stands where the note is read, after which nobody has it anymore. */
    public static boolean read(CallbackInfo info) {
        if (!(info instanceof Call call)) return info.isCancelled();
        // one that failed on the way leaves its step behind, which goes with the next one below it
        for (int i = deep - 1; i >= 0; i--) if (SPARE[i] == call) {
            deep = i;
            break;
        }
        return call.stopped;
    }
}
