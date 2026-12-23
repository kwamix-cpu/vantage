package vantix.world;

import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Making land takes big lists of numbers, and the ones that are written once more are kept to use again. But those holding
 * what's been worked out for one chunk were never given back, so each chunk left them for Java to clean up.
 */
public interface Notes {
    /** Someone holds lists out of this place. */
    void vantix$holds(SamplerContext who);

    /** The chunk is done, and all lists come back. */
    void vantix$back();
}
