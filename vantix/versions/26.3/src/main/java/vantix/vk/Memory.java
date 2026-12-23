package vantix.vk;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaBudget;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

import java.util.function.IntUnaryOperator;

/**
 * Where on the graphics card things are kept. The game takes memory in blocks of 256 MB and puts everything in them, so
 * a block with one small thing left in it stays taken. Here blocks are smaller, and big things get memory of their own
 * that is given back with them.
 */
public final class Memory {
    private Memory() {}

    public static final long BLOCK = 64L << 20;
    /** From this size on something is worth memory of its own. What the game writes to all the time gets a bit more slack. */
    private static final long BIG = 4L << 20, BIG_WRITTEN = 8L << 20;

    private static final int OWN = Vma.VMA_ALLOCATION_CREATE_DEDICATED_MEMORY_BIT, SPARE = Vma.VMA_ALLOCATION_CREATE_WITHIN_BUDGET_BIT;

    /** What's made on this thread right now comes and goes, and is better off in a block. */
    private static final ThreadLocal<Boolean> PASSING = new ThreadLocal<>();
    private static volatile long asked;
    private static volatile boolean shared;

    public static void passing(boolean on) {
        if (on) PASSING.set(true);
        else PASSING.remove();
    }

    /** Tries the best place first, then without each of the wishes. Below 0 is Vulkan's way to say that it failed. */
    public static int make(long allocator, long size, int flags, IntUnaryOperator make) {
        int wishes = 0;
        if (size >= ((flags & Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT) != 0 ? BIG_WRITTEN : BIG)
                && (flags & Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_RANDOM_BIT) == 0 && PASSING.get() == null && fewEnough(allocator)) wishes |= OWN;
        if (shares(allocator)) wishes |= SPARE;
        wishes &= ~flags;
        for (int wish = wishes; ; wish = wish - 1 & wishes) {
            int result = make.applyAsInt(flags | wish);
            if (result >= 0 || wish == 0) return result;
        }
    }

    /** A card inside the processor has little memory set aside for it, and the computer's own is about as fast once that's full. */
    private static boolean shares(long allocator) {
        if (asked == allocator) return shared;
        boolean both = false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer at = stack.mallocPointer(1);
            Vma.vmaGetPhysicalDeviceProperties(allocator, at);
            if (VkPhysicalDeviceProperties.create(at.get(0)).deviceType() == VK10.VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU) {
                Vma.vmaGetMemoryProperties(allocator, at);
                VkPhysicalDeviceMemoryProperties memory = VkPhysicalDeviceMemoryProperties.create(at.get(0));
                for (int i = 0; i < memory.memoryHeapCount(); i++) both |= (memory.memoryHeaps(i).flags() & VK10.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) == 0;
            }
        }
        shared = both;
        asked = allocator;
        return both;
    }

    /** Drivers only allow so many pieces of memory, some no more than 4096. */
    private static boolean fewEnough(long allocator) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer at = stack.mallocPointer(1);
            Vma.vmaGetPhysicalDeviceProperties(allocator, at);
            long most = Integer.toUnsignedLong(VkPhysicalDeviceProperties.create(at.get(0)).limits().maxMemoryAllocationCount()), taken = 0;
            VmaBudget.Buffer heaps = VmaBudget.calloc(VK10.VK_MAX_MEMORY_HEAPS, stack);
            Vma.vmaGetHeapBudgets(allocator, heaps);
            for (VmaBudget heap : heaps) taken += heap.statistics().blockCount();
            return taken < most / 4 * 3;
        }
    }
}
