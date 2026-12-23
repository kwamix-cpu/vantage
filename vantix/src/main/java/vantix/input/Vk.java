package vantix.input;

import java.nio.LongBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.KHRPresentId;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentIdKHR;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreTypeCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreWaitInfo;

/**
 * Small pieces of Vulkan. The Vulkan library that 1.21.11 has is older than NVIDIA's and AMD's calls for less delay, so
 * their structures are written by hand: the type at 0, the next structure at 8 and the values from 16 on.
 */
final class Vk {
    private Vk() {}

    static long struct(MemoryStack stack, int type, int size) {
        long s = stack.ncalloc(8, 1, size);
        MemoryUtil.memPutInt(s, type);
        return s;
    }

    /** Puts a structure in front of what the other one is already followed by. */
    static void chain(long owner, long struct) {
        MemoryUtil.memPutAddress(struct + 8, MemoryUtil.memGetAddress(owner + 8));
        MemoryUtil.memPutAddress(owner + 8, struct);
    }

    static long function(VkDevice device, String name) { return VK10.vkGetDeviceProcAddr(device, name); }

    static void presentId(VkPresentInfoKHR info, long id, MemoryStack stack) {
        VkPresentIdKHR ids = VkPresentIdKHR.calloc(stack).sType(KHRPresentId.VK_STRUCTURE_TYPE_PRESENT_ID_KHR);
        LongBuffer one = stack.longs(id);
        ids.swapchainCount(1).pPresentIds(one);
        chain(info.address(), ids.address());
    }

    /** A semaphore that counts up, or 0. */
    static long counter(VkDevice device) {
        if (device.getCapabilities().vkWaitSemaphores == 0) return 0;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSemaphoreTypeCreateInfo type = VkSemaphoreTypeCreateInfo.calloc(stack).sType$Default().semaphoreType(VK12.VK_SEMAPHORE_TYPE_TIMELINE);
            LongBuffer out = stack.callocLong(1);
            int r = VK10.vkCreateSemaphore(device, VkSemaphoreCreateInfo.calloc(stack).sType$Default().pNext(type.address()), null, out);
            return r == VK10.VK_SUCCESS ? out.get(0) : 0;
        }
    }

    static boolean await(VkDevice device, long counter, long value, long nanos) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSemaphoreWaitInfo wait = VkSemaphoreWaitInfo.calloc(stack).sType$Default()
                    .semaphoreCount(1).pSemaphores(stack.longs(counter)).pValues(stack.longs(value));
            return VK12.vkWaitSemaphores(device, wait, nanos) == VK10.VK_SUCCESS;
        }
    }

    static long value(VkDevice device, long counter) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.callocLong(1);
            return VK12.vkGetSemaphoreCounterValue(device, counter, out) == VK10.VK_SUCCESS ? out.get(0) : Long.MAX_VALUE;
        }
    }

    static int call(VkDevice device, long swapchain, long struct, long function) {
        return JNI.callPJPI(device.address(), swapchain, struct, function);
    }

    static void run(VkDevice device, long swapchain, long struct, long function) {
        JNI.callPJPV(device.address(), swapchain, struct, function);
    }

    static void run(VkDevice device, long struct, long function) { JNI.callPPV(device.address(), struct, function); }
}
