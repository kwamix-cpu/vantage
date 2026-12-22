package vantix.terrain;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.polyfrost.polydium.vulkan.VulkanDevice;
import org.polyfrost.polydium.vulkan.VulkanRenderPass;

import java.nio.IntBuffer;

/** Something that can draw many parts of the same buffers at once, which the game only does in later versions. */
public interface Many {
    /**
     * OpenGL takes where each begins in the index buffer in bytes, then all lengths followed by all first corners. Vulkan
     * takes three numbers for each: the first index, the length and the first corner.
     */
    void vantix$many(PointerBuffer firsts, IntBuffer numbers, int count);

    /** Null when it isn't drawn with Vulkan, or the graphics card can't do it. */
    static @Nullable Many vulkan(RenderPass pass) {
        if (!(pass instanceof VulkanRenderPass to) || !(RenderSystem.getDevice() instanceof VulkanDevice device)) return null;
        var info = device.getDeviceInfo();
        if (!info.features().multiDrawDirectInterleaved()) return null;
        int limit = Math.max(1, info.limits().maxMultiDrawDirectInterleavedDrawCount());
        return (firsts, numbers, count) -> {
            for (int i = 0; i < count; i += limit) {
                int some = Math.min(limit, count - i);
                to.multiDrawIndexed(numbers.slice(i * 3, some * 3), 1, 0, some);
            }
        };
    }
}
