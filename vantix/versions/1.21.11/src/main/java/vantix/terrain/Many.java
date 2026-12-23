package vantix.terrain;

import org.lwjgl.PointerBuffer;

import java.nio.IntBuffer;

/** Something that can draw many parts of the same buffers at once, which the game only does in later versions. */
public interface Many {
    /**
     * OpenGL takes where each begins in the index buffer in bytes, then all lengths followed by all first corners. Vulkan
     * takes three numbers for each: the first index, the length and the first corner.
     */
    void vantix$many(PointerBuffer firsts, IntBuffer numbers, int count);

    /** Whether it takes them like Vulkan does. */
    default boolean vantix$threes() { return false; }
}
