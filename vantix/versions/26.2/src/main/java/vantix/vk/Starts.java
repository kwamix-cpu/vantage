package vantix.vk;

import org.lwjgl.vulkan.VkCommandBuffer;

/** Where new textures and buffers get their first contents, ahead of what's being drawn, so that drawing needn't stop for it. */
public interface Starts {
    VkCommandBuffer vantix$starts();
}
