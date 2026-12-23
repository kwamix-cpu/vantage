package vantix.input;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo2;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import org.polyfrost.polydium.api.PolydiumVulkanHooks;

/**
 * The Vulkan calls the engine makes itself: all of them on 1.21.11, where Vulkan comes from the engine, and on newer
 * versions the ones for frames that its own thread puts on the screen. Only the engine loads this class.
 */
public final class EngineLatency implements PolydiumVulkanHooks {
    private int presentMode;

    @Override public void beforeCreateDevice(VkPhysicalDevice card, VkDeviceCreateInfo info, MemoryStack stack) { VulkanSetup.device(card, info, stack); }

    @Override public void beforeCreateSwapchain(VkDevice device, VkSwapchainCreateInfoKHR info, MemoryStack stack) {
        presentMode = info.presentMode();
        VulkanSetup.beforeSwapchain(info, stack);
    }

    @Override public void afterCreateSwapchain(VkDevice device, long swapchain, MemoryStack stack) { VulkanSetup.afterSwapchain(device, swapchain, presentMode, stack); }

    @Override public void beforeDestroySwapchain(VkDevice device, long swapchain) { Latency.noSwapchain(); }

    @Override public void beforeQueueSubmit(VkQueue queue, VkSubmitInfo2.Buffer submits, MemoryStack stack) { Latency.submit(submits, stack); }

    @Override public void beforePresent(VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) { Latency.presenting(queue, info, stack); }

    @Override public void afterPresent(VkQueue queue, VkPresentInfoKHR info, int result, MemoryStack stack) { Latency.presented(stack); }

    @Override public void frameHandedOff() { Latency.handOver(); }

    @Override public void presentingHandedOffFrame() { Latency.takeOver(); }
}
