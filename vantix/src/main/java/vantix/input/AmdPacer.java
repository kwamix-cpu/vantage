package vantix.input;

import java.util.Set;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;

/** AMD's driver does the waiting itself when it is told that a frame is about to look at the mouse and keyboard. */
final class AmdPacer extends Latency.Pacer {
    static final String EXTENSION = "VK_AMD_anti_lag";
    static final int FEATURES = 1000476000;
    private static final int DATA = 1000476001, STAGE = 1000476002;
    private static final int ON = 1, OFF = 2, INPUT = 0, PRESENT = 1;

    private final long update;
    private volatile int limit;
    private volatile boolean on;

    private AmdPacer(VkDevice device, Set<String> has, long update) {
        super(device, has);
        this.update = update;
    }

    static AmdPacer make(VkDevice device, Set<String> has) {
        long update = Vk.function(device, "vkAntiLagUpdateAMD");
        return update == 0 ? null : new AmdPacer(device, has, update);
    }

    @Override void frame(long id, int fpsLimit, boolean presented, boolean wanted) {
        if (swapchain == 0) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (wanted) {
                limit = fpsLimit;
                on = true;
                tell(id, ON, INPUT, stack);
            } else if (on) {
                on = false;
                tell(id, OFF, INPUT, stack);
            }
        }
    }

    @Override boolean keepsLimit() { return on && limit > 0; }

    @Override void presenting(long id, VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) {
        if (on) tell(id, ON, PRESENT, stack);
    }

    private void tell(long id, int mode, int stage, MemoryStack stack) {
        long s = Vk.struct(stack, STAGE, 32);
        MemoryUtil.memPutInt(s + 16, stage);
        MemoryUtil.memPutLong(s + 24, id);
        long data = Vk.struct(stack, DATA, 32);
        MemoryUtil.memPutInt(data + 16, mode);
        MemoryUtil.memPutInt(data + 20, limit);
        MemoryUtil.memPutAddress(data + 24, s);
        Vk.run(device, data, update);
    }
}
