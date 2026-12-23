package vantix.vulkan;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkCommandBufferAllocateInfo;
import org.lwjgl.vulkan.VkCommandBufferBeginInfo;
import org.lwjgl.vulkan.VkCommandBufferSubmitInfo;
import org.lwjgl.vulkan.VkCommandPoolCreateInfo;
import org.lwjgl.vulkan.VkFenceCreateInfo;
import org.lwjgl.vulkan.VkMemoryBarrier;
import org.lwjgl.vulkan.VkSemaphoreCreateInfo;
import org.lwjgl.vulkan.VkSemaphoreSubmitInfo;
import org.lwjgl.vulkan.VkSubmitInfo;
import org.lwjgl.vulkan.VkSubmitInfo2;
import vantix.input.Latency;
import vantix.vk.Show;
import vantix.vk.Waits;

import java.nio.LongBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * What the graphics card is given to do, in numbered loads: one is written while the card works on those before it.
 * Each has two parts. The first is for data that goes to places nothing in this load has read yet, so that sending it
 * doesn't get in between things that are drawn.
 */
final class Work {
    /** How many frames may wait for the card. */
    static final int AHEAD = 2;
    int ahead = AHEAD;
    private static final int PIECE = 4 << 20;
    /** This much data for one load is enough, the card may as well start. */
    static final long PLENTY = 64 << 20;

    private final Card card;
    /** The number of the load that's written now, and of the last one that's done. */
    long now, done;
    /** How much data this load sends. */
    long sent;
    /** Something in this load is to be read by the game. */
    boolean read;
    private Load load;
    private final ArrayDeque<Load> given = new ArrayDeque<>();
    private final ArrayDeque<Load> free = new ArrayDeque<>();
    private final ArrayDeque<Piece> pieces = new ArrayDeque<>();
    private final ArrayDeque<Long> frames = new ArrayDeque<>();

    /** Memory data goes through on its way to the card. */
    record Piece(long buffer, long memory, long at, int size) {}

    static final class Load {
        long number, pool, fence, shown;
        VkCommandBuffer first, main;
        boolean firstUsed;
        /** The card has it. Until then its fence is only for the thread that gives it. */
        volatile boolean sent;
        final List<Runnable> after = new ArrayList<>();
        final List<Piece> used = new ArrayList<>();
        int filled;
        Sets sets;
    }

    Work(Card card) {
        this.card = card;
        begin();
    }

    Sets sets() { return load.sets; }

    VkCommandBuffer main() { return load.main; }

    VkCommandBuffer first() {
        if (!load.firstUsed) {
            load.firstUsed = true;
            start(load.first);
            // the loads before may still be reading what's written now
            barrier(load.first, VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT, VK10.VK_ACCESS_MEMORY_WRITE_BIT,
                    VK10.VK_PIPELINE_STAGE_TRANSFER_BIT, VK10.VK_ACCESS_TRANSFER_READ_BIT | VK10.VK_ACCESS_TRANSFER_WRITE_BIT);
        }
        return load.first;
    }

    /** A signal for this load that there's a picture of the screen to draw to. */
    long shown() {
        if (load.shown == 0) load.shown = signal();
        return load.shown;
    }

    long signal() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateSemaphore(card.device, VkSemaphoreCreateInfo.calloc(stack).sType$Default(), null, out), "A signal");
            return out.get(0);
        }
    }

    /** Runs this when the card is done with everything it was given up to now. */
    void after(Runnable what) { load.after.add(what); }

    private void begin() {
        Load l = free.poll();
        if (l == null) l = make();
        load = l;
        l.number = ++now;
        sent = 0;
        read = false;
        start(l.main);
    }

    private Load make() {
        Load l = new Load();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateCommandPool(card.device, VkCommandPoolCreateInfo.calloc(stack).sType$Default()
                    .flags(VK10.VK_COMMAND_POOL_CREATE_TRANSIENT_BIT).queueFamilyIndex(card.family), null, out), "Memory for commands");
            l.pool = out.get(0);
            PointerBuffer two = stack.mallocPointer(2);
            Answer.check(VK10.vkAllocateCommandBuffers(card.device, VkCommandBufferAllocateInfo.calloc(stack).sType$Default().commandPool(l.pool)
                    .level(VK10.VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(2), two), "Memory for commands");
            l.first = new VkCommandBuffer(two.get(0), card.device);
            l.main = new VkCommandBuffer(two.get(1), card.device);
            Answer.check(VK10.vkCreateFence(card.device, VkFenceCreateInfo.calloc(stack).sType$Default(), null, out), "A fence");
            l.fence = out.get(0);
        }
        l.sets = new Sets(card);
        return l;
    }

    private static void start(VkCommandBuffer commands) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Answer.check(VK10.vkBeginCommandBuffer(commands, VkCommandBufferBeginInfo.calloc(stack).sType$Default()
                    .flags(VK10.VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT)), "Writing commands");
        }
    }

    static void barrier(VkCommandBuffer commands, int from, int written, int to, int used) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK10.vkCmdPipelineBarrier(commands, from, to, 0, VkMemoryBarrier.calloc(1, stack).sType$Default().srcAccessMask(written).dstAccessMask(used), null, null);
        }
    }

    /** Gives the card what was written, and starts the next load. */
    void give(long waitFor, int stage, long signal) {
        Load l = load;
        if (l.firstUsed) {
            barrier(l.first, VK10.VK_PIPELINE_STAGE_TRANSFER_BIT, VK10.VK_ACCESS_TRANSFER_WRITE_BIT, VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT, VK10.VK_ACCESS_MEMORY_READ_BIT | VK10.VK_ACCESS_MEMORY_WRITE_BIT);
            Answer.check(VK10.vkEndCommandBuffer(l.first), "Writing commands");
        }
        if (read) barrier(l.main, VK10.VK_PIPELINE_STAGE_TRANSFER_BIT, VK10.VK_ACCESS_TRANSFER_WRITE_BIT, VK10.VK_PIPELINE_STAGE_HOST_BIT, VK10.VK_ACCESS_HOST_READ_BIT);
        Answer.check(VK10.vkEndCommandBuffer(l.main), "Writing commands");
        given.add(l);
        if (Show.away()) Show.give(() -> submit(l, waitFor, stage, signal));
        else {
            Show.settle();
            submit(l, waitFor, stage, signal);
        }
        begin();
    }

    private void submit(Load l, long waitFor, int stage, long signal) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int answer;
            if (card.sync2) {
                VkCommandBufferSubmitInfo.Buffer all = VkCommandBufferSubmitInfo.calloc(l.firstUsed ? 2 : 1, stack);
                int i = 0;
                if (l.firstUsed) all.get(i++).sType$Default().commandBuffer(l.first);
                all.get(i).sType$Default().commandBuffer(l.main);
                VkSubmitInfo2.Buffer info = VkSubmitInfo2.calloc(1, stack).sType$Default().pCommandBufferInfos(all);
                if (waitFor != 0) info.pWaitSemaphoreInfos(VkSemaphoreSubmitInfo.calloc(1, stack).sType$Default().semaphore(waitFor).stageMask(stage));
                if (signal != 0) info.pSignalSemaphoreInfos(VkSemaphoreSubmitInfo.calloc(1, stack).sType$Default().semaphore(signal).stageMask(VK10.VK_PIPELINE_STAGE_ALL_COMMANDS_BIT));
                Latency.submit(info, stack);
                answer = KHRSynchronization2.vkQueueSubmit2KHR(card.queue, info, l.fence);
            } else {
                PointerBuffer all = l.firstUsed ? stack.pointers(l.first, l.main) : stack.pointers(l.main);
                VkSubmitInfo info = VkSubmitInfo.calloc(stack).sType$Default().pCommandBuffers(all);
                if (waitFor != 0) info.waitSemaphoreCount(1).pWaitSemaphores(stack.longs(waitFor)).pWaitDstStageMask(stack.ints(stage));
                if (signal != 0) info.pSignalSemaphores(stack.longs(signal));
                answer = VK10.vkQueueSubmit(card.queue, info, l.fence);
            }
            Answer.check(answer, "Giving the graphics card work");
        }
        l.sent = true;
    }

    /** The frame is over. When the card is behind this waits, so that what's seen isn't older than it has to be. */
    void frame() {
        frames.add(now - 1);
        look();
        while (frames.size() > ahead) until(frames.poll(), Long.MAX_VALUE);
    }

    /** Looks what's done. */
    void look() {
        for (Load l; (l = given.peek()) != null && l.sent && VK10.vkGetFenceStatus(card.device, l.fence) == VK10.VK_SUCCESS; ) finished(given.poll());
    }

    /** Waits for a load that was given to the card. False when the time is up. */
    boolean until(long number, long time) {
        if (number <= done) return true;
        look();
        if (number <= done) return true;
        if (time == 0) return false;
        Waits.begin();
        try {
            while (number > done) {
                Load l = given.peek();
                if (!l.sent) Show.settle();
                int answer = VK10.vkWaitForFences(card.device, l.fence, true, time);
                if (answer == VK10.VK_TIMEOUT) return false;
                Answer.check(answer, "Waiting for the graphics card");
                finished(given.poll());
            }
        } finally {
            Waits.end();
        }
        return true;
    }

    private void finished(Load l) {
        done = l.number;
        Answer.check(VK10.vkResetFences(card.device, l.fence), "A fence");
        Answer.check(VK10.vkResetCommandPool(card.device, l.pool, 0), "Memory for commands");
        l.sets.reset();
        l.firstUsed = l.sent = false;
        for (Piece p : l.used) {
            if (p.size == PIECE && pieces.size() < 8) pieces.add(p);
            else drop(p);
        }
        l.used.clear();
        l.filled = 0;
        for (Runnable r : l.after) r.run();
        l.after.clear();
        free.add(l);
    }

    // data on its way

    /** Where the last {@link #room} is. */
    long roomBuffer;
    int roomAt;

    /** Memory for this much data, which the card can copy from {@link #roomBuffer} at {@link #roomAt}. */
    long room(int size) {
        sent += size;
        Load l = load;
        Piece p = l.used.isEmpty() ? null : l.used.getLast();
        int at = -Math.floorDiv(-l.filled, card.copyStep) * card.copyStep;
        if (p == null || p.size != PIECE || at + size > p.size) {
            boolean big = size > PIECE / 2;
            Piece next = big ? null : pieces.poll();
            if (next == null) next = piece(big ? size : PIECE);
            if (big && p != null) {
                // the one before still has room
                l.used.addFirst(next);
                roomBuffer = next.buffer;
                roomAt = 0;
                return next.at;
            }
            l.used.add(next);
            p = next;
            at = 0;
        }
        l.filled = at + size;
        roomBuffer = p.buffer;
        roomAt = at;
        return p.at + at;
    }

    private Piece piece(int size) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferCreateInfo info = VkBufferCreateInfo.calloc(stack).sType$Default().size(size).usage(VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT);
            VmaAllocationCreateInfo how = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST)
                    .flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT).requiredFlags(VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            LongBuffer buffer = stack.mallocLong(1);
            PointerBuffer memory = stack.mallocPointer(1);
            VmaAllocationInfo about = VmaAllocationInfo.calloc(stack);
            Answer.check(Vma.vmaCreateBuffer(card.memory, info, how, buffer, memory, about), "Memory for data");
            return new Piece(buffer.get(0), memory.get(0), about.pMappedData(), size);
        }
    }

    private void drop(Piece p) { Vma.vmaDestroyBuffer(card.memory, p.buffer, p.memory); }

    /** Waits until the card has nothing left to do. */
    void idle() {
        Show.settle();
        VK10.vkDeviceWaitIdle(card.device);
        while (!given.isEmpty()) finished(given.poll());
    }

    void close() {
        idle();
        // what was written last never gets to the card
        VK10.vkEndCommandBuffer(load.main);
        if (load.firstUsed) VK10.vkEndCommandBuffer(load.first);
        for (Runnable r : new ArrayList<>(load.after)) r.run();
        for (Piece p : load.used) drop(p);
        free.add(load);
        for (Load l : free) {
            VK10.vkDestroyCommandPool(card.device, l.pool, null);
            VK10.vkDestroyFence(card.device, l.fence, null);
            if (l.shown != 0) VK10.vkDestroySemaphore(card.device, l.shown, null);
            l.sets.close();
        }
        for (Piece p : pieces) drop(p);
    }
}
