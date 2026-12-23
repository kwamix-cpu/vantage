package vantix.vulkan;

import com.mojang.blaze3d.GpuOutOfMemoryException;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.opengl.GlBuffer;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;

import java.nio.ByteBuffer;
import java.nio.LongBuffer;

/** Memory of the graphics card for points, numbers and so on. It says it's one of OpenGL like a {@link Texture} does. */
final class Buffer extends GlBuffer {
    /** Bigger ones don't go to the memory that's shared with the game, there may be little of that. */
    private static final long BIG = 16 << 20;
    private final Card card;
    private final Work work;
    final long place;
    private final long memory;
    /** Where the game can write to it, or 0. */
    final long at;
    /** The last loads that read it and that copied something into it. */
    long used, written;
    /** For shaders that read it like a texture, with this kind of number. */
    private long view;
    private int viewKind;
    /** What was read from a picture is still on its way here. */
    @Nullable Runnable coming;

    Buffer(Card card, Work work, int usage, long size, boolean filled) {
        super(null, null, usage, size, Gl.number(), null);
        this.card = card;
        this.work = work;
        int kinds = VK10.VK_BUFFER_USAGE_TRANSFER_SRC_BIT | VK10.VK_BUFFER_USAGE_TRANSFER_DST_BIT;
        if ((usage & USAGE_VERTEX) != 0) kinds |= VK10.VK_BUFFER_USAGE_VERTEX_BUFFER_BIT;
        if ((usage & USAGE_INDEX) != 0) kinds |= VK10.VK_BUFFER_USAGE_INDEX_BUFFER_BIT;
        if ((usage & USAGE_UNIFORM) != 0) kinds |= VK10.VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT;
        if ((usage & USAGE_UNIFORM_TEXEL_BUFFER) != 0) kinds |= VK10.VK_BUFFER_USAGE_UNIFORM_TEXEL_BUFFER_BIT;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VmaAllocationCreateInfo how = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO);
            if ((usage & USAGE_MAP_READ) != 0) {
                how.flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_RANDOM_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT).requiredFlags(VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            } else if ((usage & USAGE_MAP_WRITE) != 0 && (usage & ~(USAGE_MAP_WRITE | USAGE_COPY_SRC)) == 0) {
                // pictures of mods on their way to the card, which are read again if the card wants them in another order
                how.flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_RANDOM_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT).requiredFlags(VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
            } else if ((usage & USAGE_MAP_WRITE) != 0) {
                how.flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT).requiredFlags(VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT);
                if ((usage & USAGE_HINT_CLIENT_STORAGE) != 0) how.usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_HOST);
            } else {
                how.usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
                if (size <= BIG && (filled || (usage & USAGE_COPY_DST) != 0))
                    how.flags(Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT | Vma.VMA_ALLOCATION_CREATE_HOST_ACCESS_ALLOW_TRANSFER_INSTEAD_BIT | Vma.VMA_ALLOCATION_CREATE_MAPPED_BIT);
            }
            LongBuffer buffer = stack.mallocLong(1);
            PointerBuffer place = stack.mallocPointer(1);
            VmaAllocationInfo about = VmaAllocationInfo.calloc(stack);
            int answer = Vma.vmaCreateBuffer(card.memory, VkBufferCreateInfo.calloc(stack).sType$Default().size(size).usage(kinds), how, buffer, place, about);
            if (answer == VK10.VK_ERROR_OUT_OF_DEVICE_MEMORY || answer == VK10.VK_ERROR_OUT_OF_HOST_MEMORY) throw new GpuOutOfMemoryException("Could not allocate buffer of " + size);
            Answer.check(answer, "A buffer of " + size);
            this.place = buffer.get(0);
            memory = place.get(0);
            boolean coherent = (usage & (USAGE_MAP_READ | USAGE_MAP_WRITE)) != 0;
            if (!coherent && about.pMappedData() != 0) {
                java.nio.IntBuffer flags = stack.mallocInt(1);
                Vma.vmaGetMemoryTypeProperties(card.memory, about.memoryType(), flags);
                coherent = (flags.get(0) & VK10.VK_MEMORY_PROPERTY_HOST_COHERENT_BIT) != 0;
            }
            at = coherent ? about.pMappedData() : 0;
        }
    }

    /** Its number for OpenGL. */
    int id() { return handle; }

    /** Whether the game can write to it right now, because the card is done with it. */
    boolean idle() {
        if (at == 0) return false;
        long last = Math.max(used, written);
        if (last > work.done) {
            if (last == work.now) return false;
            work.look();
        }
        return last <= work.done;
    }

    /** Waits for what's on its way here. */
    void arrive() {
        Runnable r = coming;
        coming = null;
        if (r != null) r.run();
    }

    /** All of it, for a shader that reads numbers of this kind. */
    long view(int kind) {
        if (view != 0 && viewKind == kind) return view;
        dropView();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateBufferView(card.device, VkBufferViewCreateInfo.calloc(stack).sType$Default().buffer(place).format(kind).range(VK10.VK_WHOLE_SIZE), null, out), "Numbers for a shader");
            view = out.get(0);
            viewKind = kind;
        }
        return view;
    }

    private void dropView() {
        long old = view;
        if (old != 0) work.after(() -> VK10.vkDestroyBufferView(card.device, old, null));
        view = 0;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        coming = null;
        Gl.gone(this);
        MEMORY_POOl.free(handle);
        dropView();
        work.after(() -> Vma.vmaDestroyBuffer(card.memory, place, memory));
    }

    /** A part of it for the game to read or write. It's always there, so there's nothing to do when it's done. */
    MappedView part(long from, long length) {
        ByteBuffer data = MemoryUtil.memByteBuffer(at + from, (int) length);
        return new MappedView() {
            @Override public ByteBuffer data() { return data; }

            @Override public void close() {}
        };
    }
}
