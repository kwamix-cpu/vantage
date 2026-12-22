package vantix.input;

import java.util.Set;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo2;

/** NVIDIA's driver says when to start a frame. In return it is told when each part of the frame begins and ends. */
final class NvidiaPacer extends Latency.Pacer {
    static final String EXTENSION = "VK_NV_low_latency2";
    private static final int SLEEP_MODE = 1000505000, SLEEP = 1000505001, MARKER = 1000505002, SUBMIT_ID = 1000505005, SWAPCHAIN = 1000505007;
    private static final int CHANGES_BEGIN = 0, CHANGES_END = 1, DRAWING_BEGIN = 2, DRAWING_END = 3, PRESENT_BEGIN = 4, PRESENT_END = 5, INPUT = 6;

    private final long setMode, sleep, mark, counter;
    private long sleeps;
    private int interval = -1;
    private boolean on;
    private long modeFor;

    private NvidiaPacer(VkDevice device, Set<String> has, long counter) {
        super(device, has);
        this.counter = counter;
        setMode = Vk.function(device, "vkSetLatencySleepModeNV");
        sleep = Vk.function(device, "vkLatencySleepNV");
        mark = Vk.function(device, "vkSetLatencyMarkerNV");
    }

    static NvidiaPacer make(VkDevice device, Set<String> has) {
        long counter = Vk.counter(device);
        NvidiaPacer p = counter == 0 ? null : new NvidiaPacer(device, has, counter);
        return p == null || p.setMode == 0 || p.sleep == 0 || p.mark == 0 ? null : p;
    }

    /** What a swapchain needs before it can be paced. */
    static void prepare(long createInfo, MemoryStack stack) {
        long s = Vk.struct(stack, SWAPCHAIN, 24);
        MemoryUtil.memPutInt(s + 16, 1);
        Vk.chain(createInfo, s);
    }

    @Override void frame(long id, int fpsLimit, boolean presented, boolean wanted) {
        long chain = swapchain;
        if (chain == 0) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int micros = fpsLimit > 0 ? 1_000_000 / fpsLimit : 0;
            if (chain != modeFor || wanted != on || micros != interval) {
                long s = Vk.struct(stack, SLEEP_MODE, 32);
                MemoryUtil.memPutInt(s + 16, wanted ? 1 : 0);
                MemoryUtil.memPutInt(s + 24, wanted ? micros : 0);
                boolean set = Vk.call(device, chain, s, setMode) == 0;
                modeFor = chain;
                interval = micros;
                on = wanted && set;
                if (wanted && !set) {
                    // nothing more until there's a new swapchain
                    swapchain = 0;
                    return;
                }
            }
            if (on && presented) {
                long s = Vk.struct(stack, SLEEP, 32);
                MemoryUtil.memPutLong(s + 16, counter);
                MemoryUtil.memPutLong(s + 24, ++sleeps);
                if (Vk.call(device, chain, s, sleep) == 0) Vk.await(device, counter, sleeps, 500_000_000L);
            }
            mark(id, INPUT, stack);
            mark(id, CHANGES_BEGIN, stack);
        }
    }

    @Override void drawing(long id) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            mark(id, CHANGES_END, stack);
            mark(id, DRAWING_BEGIN, stack);
        }
    }

    @Override boolean keepsLimit() { return on && interval > 0; }

    @Override void submit(long id, VkSubmitInfo2.Buffer submits, MemoryStack stack) {
        for (int i = submits.position(); i < submits.limit(); i++) {
            long s = Vk.struct(stack, SUBMIT_ID, 24);
            MemoryUtil.memPutLong(s + 16, id);
            Vk.chain(submits.get(i).address(), s);
        }
    }

    @Override void presenting(long id, VkQueue queue, VkPresentInfoKHR info, MemoryStack stack) {
        Vk.presentId(info, id, stack);
        mark(id, DRAWING_END, stack);
        mark(id, PRESENT_BEGIN, stack);
    }

    @Override void presented(long id, MemoryStack stack) { mark(id, PRESENT_END, stack); }

    private void mark(long id, int what, MemoryStack stack) {
        long chain = swapchain;
        if (chain == 0) return;
        long s = Vk.struct(stack, MARKER, 32);
        MemoryUtil.memPutLong(s + 16, id);
        MemoryUtil.memPutInt(s + 24, what);
        Vk.run(device, chain, s, mark);
    }
}
