package vantix.vulkan;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageBlit;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.lwjgl.vulkan.VkSurfaceFormatKHR;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import vantix.input.Latency;
import vantix.input.VulkanSetup;
import vantix.vk.Show;

import java.nio.IntBuffer;
import java.nio.LongBuffer;

/** The window, and the pictures that go to it. */
final class Screen {
    private static final long PATIENCE = 500_000_000;

    private final Card card;
    private final Work work;
    private final long window;
    final long surface;
    private boolean vsync = true;
    /** The pictures of the window, 0 while it has none, and a signal for each that it's drawn. */
    private long chain;
    private long[] pictures = {}, drawn = {};
    private int width, height;
    /** How big the game thought the window was then, which isn't always the same. */
    private long asked;
    private volatile boolean old = true;
    /** The picture that's drawn to in this frame, or -1, and if the card was told to wait for it. */
    private int picture = -1;
    private boolean told;

    Screen(Card card, Work work, long window, long surface) {
        this.card = card;
        this.work = work;
        this.window = window;
        this.surface = surface;
    }

    void vsync(boolean on) {
        old |= vsync != on;
        vsync = on;
    }

    /** Copies this to the window. */
    void show(Commands commands, View from) {
        if (picture < 0 && !next()) return;
        commands.source(from.of);
        VkCommandBuffer to = work.main();
        int all = VK10.VK_IMAGE_ASPECT_COLOR_BIT, transfer = VK10.VK_PIPELINE_STAGE_TRANSFER_BIT, write = VK10.VK_ACCESS_TRANSFER_WRITE_BIT;
        Commands.change(to, pictures[picture], all, VK10.VK_IMAGE_LAYOUT_UNDEFINED, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, transfer, 0, transfer, write);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageBlit.Buffer area = VkImageBlit.calloc(1, stack);
            area.srcSubresource().set(all, from.baseMipLevel(), 0, 1);
            area.dstSubresource().set(all, 0, 0, 1);
            int w = from.getWidth(0), h = from.getHeight(0);
            area.srcOffsets(1).set(w, h, 1);
            // the game's pictures start at the bottom like those of OpenGL, the window's at the top
            area.dstOffsets(0).set(0, height, 0);
            area.dstOffsets(1).set(width, 0, 1);
            VK10.vkCmdBlitImage(to, from.of.handle, VK10.VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, pictures[picture], VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, area,
                    w == width && h == height ? VK10.VK_FILTER_NEAREST : VK10.VK_FILTER_LINEAR);
        }
        Commands.change(to, pictures[picture], all, VK10.VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, KHRSwapchain.VK_IMAGE_LAYOUT_PRESENT_SRC_KHR, transfer, write, VK10.VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, 0);
    }

    /** What the card has to wait for before it draws to the window, or 0 when it doesn't in this load. */
    long wait(Work work) {
        if (picture < 0 || told) return 0;
        told = true;
        return work.shown();
    }

    long done() { return drawn[picture]; }

    /** The frame is over. */
    void flip(Commands commands) {
        commands.show();
        commands.give();
        if (picture >= 0) {
            long after = drawn[picture], onto = chain;
            int which = picture;
            picture = -1;
            told = false;
            if (Show.away()) {
                long number = Latency.show();
                Show.send(() -> {
                    Latency.take(number);
                    put(after, onto, which);
                });
            } else {
                Show.settle();
                put(after, onto, which);
            }
        }
        work.frame();
        Show.frame();
    }

    private void put(long after, long onto, int which) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPresentInfoKHR info = VkPresentInfoKHR.calloc(stack).sType$Default().pWaitSemaphores(stack.longs(after)).swapchainCount(1).pSwapchains(stack.longs(onto)).pImageIndices(stack.ints(which));
            Latency.presenting(card.queue, info, stack);
            int answer = KHRSwapchain.vkQueuePresentKHR(card.queue, info);
            Latency.presented(stack);
            if (lost(answer)) old = true;
            else Answer.check(answer, "Showing the picture");
        }
    }

    private static boolean lost(int answer) { return answer == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR || answer == KHRSurface.VK_ERROR_SURFACE_LOST_KHR; }

    /** Gets the next picture of the window. There's none while it's minimized. */
    private boolean next() {
        Show.settle();
        var is = Minecraft.getInstance().getWindow();
        if (size(is.getWidth(), is.getHeight()) != asked) old = true;
        for (int i = 0; i < 3; i++) {
            if (old && !make()) return false;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer out = stack.mallocInt(1);
                int answer = KHRSwapchain.vkAcquireNextImageKHR(card.device, chain, PATIENCE, work.shown(), 0, out);
                if (answer == VK10.VK_TIMEOUT || answer == VK10.VK_NOT_READY) return false;
                if (lost(answer)) {
                    old = true;
                    continue;
                }
                Answer.check(answer, "The next picture");
                picture = out.get(0);
                return true;
            }
        }
        return false;
    }

    private static long size(int w, int h) { return (long) w << 32 | h; }

    private boolean make() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSurfaceCapabilitiesKHR can = VkSurfaceCapabilitiesKHR.calloc(stack);
            Answer.check(KHRSurface.vkGetPhysicalDeviceSurfaceCapabilitiesKHR(card.physical, surface, can), "What the window can show");
            int w = can.currentExtent().width(), h = can.currentExtent().height();
            if (w == -1) {
                // the window is as big as what's shown in it
                IntBuffer a = stack.mallocInt(1), b = stack.mallocInt(1);
                GLFW.glfwGetFramebufferSize(window, a, b);
                w = Math.clamp(a.get(0), can.minImageExtent().width(), can.maxImageExtent().width());
                h = Math.clamp(b.get(0), can.minImageExtent().height(), can.maxImageExtent().height());
            }
            if (w <= 0 || h <= 0) return false;
            if (chain != 0) work.idle();
            VkSurfaceFormatKHR format = format(stack);
            int mode = mode(stack), count = Math.max(can.minImageCount() + 1, 3);
            boolean free = mode != KHRSurface.VK_PRESENT_MODE_FIFO_KHR;
            Show.limit(free);
            // one more to draw to means less waiting for one
            if (free) count++;
            if (can.maxImageCount() > 0) count = Math.min(count, can.maxImageCount());
            VkSwapchainCreateInfoKHR info = VkSwapchainCreateInfoKHR.calloc(stack).sType$Default().surface(surface).minImageCount(count).imageFormat(format.format()).imageColorSpace(format.colorSpace())
                    .imageArrayLayers(1).imageUsage(VK10.VK_IMAGE_USAGE_TRANSFER_DST_BIT).imageSharingMode(VK10.VK_SHARING_MODE_EXCLUSIVE).preTransform(can.currentTransform())
                    .compositeAlpha((can.supportedCompositeAlpha() & KHRSurface.VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR) != 0 ? KHRSurface.VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR : Integer.lowestOneBit(can.supportedCompositeAlpha()))
                    .presentMode(mode).clipped(true).oldSwapchain(chain);
            info.imageExtent().set(w, h);
            VulkanSetup.beforeSwapchain(info, stack);
            LongBuffer out = stack.mallocLong(1);
            long before = chain;
            int answer = KHRSwapchain.vkCreateSwapchainKHR(card.device, info, null, out);
            drop(before);
            Answer.check(answer, "The pictures of the window");
            chain = out.get(0);
            VulkanSetup.afterSwapchain(card.device, chain, mode, stack);
            IntBuffer n = stack.callocInt(1);
            Answer.check(KHRSwapchain.vkGetSwapchainImagesKHR(card.device, chain, n, null), "The pictures of the window");
            LongBuffer all = stack.mallocLong(n.get(0));
            Answer.check(KHRSwapchain.vkGetSwapchainImagesKHR(card.device, chain, n, all), "The pictures of the window");
            pictures = new long[n.get(0)];
            all.get(pictures);
            drawn = new long[pictures.length];
            for (int i = 0; i < drawn.length; i++) drawn[i] = work.signal();
            width = w;
            height = h;
            var is = Minecraft.getInstance().getWindow();
            asked = size(is.getWidth(), is.getHeight());
            old = false;
            return true;
        }
    }

    private void drop(long before) {
        if (before == 0) return;
        Latency.noSwapchain();
        KHRSwapchain.vkDestroySwapchainKHR(card.device, before, null);
        for (long s : drawn) VK10.vkDestroySemaphore(card.device, s, null);
        chain = 0;
        drawn = pictures = new long[0];
    }

    private VkSurfaceFormatKHR format(MemoryStack stack) {
        IntBuffer n = stack.callocInt(1);
        Answer.check(KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(card.physical, surface, n, null), "The colors of the window");
        VkSurfaceFormatKHR.Buffer all = VkSurfaceFormatKHR.calloc(n.get(0), stack);
        Answer.check(KHRSurface.vkGetPhysicalDeviceSurfaceFormatsKHR(card.physical, surface, n, all), "The colors of the window");
        for (VkSurfaceFormatKHR f : all)
            if (f.colorSpace() == KHRSurface.VK_COLOR_SPACE_SRGB_NONLINEAR_KHR && (f.format() == VK10.VK_FORMAT_B8G8R8A8_UNORM || f.format() == VK10.VK_FORMAT_R8G8B8A8_UNORM)) return f;
        return all.get(0);
    }

    private int mode(MemoryStack stack) {
        if (vsync) return KHRSurface.VK_PRESENT_MODE_FIFO_KHR;
        IntBuffer n = stack.callocInt(1);
        Answer.check(KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(card.physical, surface, n, null), "How the window shows pictures");
        IntBuffer all = stack.mallocInt(n.get(0));
        Answer.check(KHRSurface.vkGetPhysicalDeviceSurfacePresentModesKHR(card.physical, surface, n, all), "How the window shows pictures");
        int best = KHRSurface.VK_PRESENT_MODE_FIFO_KHR;
        for (int i = 0; i < n.get(0); i++) {
            int m = all.get(i);
            if (m == KHRSurface.VK_PRESENT_MODE_IMMEDIATE_KHR) return m;
            if (m == KHRSurface.VK_PRESENT_MODE_MAILBOX_KHR) best = m;
        }
        return best;
    }

    void close() {
        Show.settle();
        Show.limit(false);
        drop(chain);
        KHRSurface.vkDestroySurfaceKHR(card.instance, surface, null);
    }
}
