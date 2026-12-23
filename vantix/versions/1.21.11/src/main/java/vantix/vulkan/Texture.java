package vantix.vulkan;

import com.mojang.blaze3d.GpuOutOfMemoryException;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkImageCreateInfo;

import java.nio.LongBuffer;

/**
 * A picture on the graphics card, or how far away everything in one is. It says it's one of OpenGL and has a number
 * like those, because that's what mods look for. See {@link Gl}.
 */
final class Texture extends GlTexture {
    /** Nothing in it that has to be kept. */
    static final int NEW = VK10.VK_IMAGE_LAYOUT_UNDEFINED;

    private final Work work;
    private final Card card;
    final long handle;
    private final long memory;
    final int kind;
    /** How many bytes each of its pixels has. */
    final int bytes;
    /** How many sizes there really are. The game may ask for more than fit into the biggest one. */
    final int sizes;
    /** How it's laid out in memory once the card has done all that's written so far. */
    int layout = NEW;
    /** The last load that used it, not counting data sent in the first part of it. */
    long used;
    /** Data for it is sent in the first part of this load, after which it's laid out as {@link #layout} says. */
    boolean early;
    int earlyTo;
    /** It's to be filled with one color or distance before anything else. That's free when it's drawn to next. */
    boolean clear;
    int clearColor;
    double clearDepth = 1;
    /** Something draws to it and reads it at the same time. */
    boolean both;
    /** All of it, for when only the texture is given to draw to. */
    @Nullable View whole;
    /** Its views and it itself. They keep it until all are closed. */
    private int users = 1;

    Texture(Card card, Work work, int usage, String label, TextureFormat format, int width, int height, int layers, int mips) {
        this(card, work, usage, label, format, kind(format), format.pixelSize(), width, height, layers, mips);
    }

    /** One of a kind that the game doesn't have. Its format is only the one that's most like it. */
    Texture(Card card, Work work, int usage, String label, TextureFormat format, int kind, int bytes, int width, int height, int layers, int mips) {
        super(usage, label, format, width, height, layers, mips, Gl.number());
        this.kind = kind;
        this.bytes = bytes;
        this.card = card;
        this.work = work;
        sizes = Math.min(mips, 32 - Integer.numberOfLeadingZeros(Math.max(width, height)));
        clear = format != TextureFormat.RED8I;
        int kinds = VK10.VK_IMAGE_USAGE_TRANSFER_SRC_BIT | VK10.VK_IMAGE_USAGE_TRANSFER_DST_BIT;
        if ((usage & USAGE_TEXTURE_BINDING) != 0) kinds |= VK10.VK_IMAGE_USAGE_SAMPLED_BIT;
        if ((usage & USAGE_RENDER_ATTACHMENT) != 0) kinds |= depth() ? VK10.VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT : VK10.VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo info = VkImageCreateInfo.calloc(stack).sType$Default().imageType(VK10.VK_IMAGE_TYPE_2D).format(kind).mipLevels(sizes).arrayLayers(layers)
                    .samples(VK10.VK_SAMPLE_COUNT_1_BIT).tiling(VK10.VK_IMAGE_TILING_OPTIMAL).usage(kinds).flags(cube() ? VK10.VK_IMAGE_CREATE_CUBE_COMPATIBLE_BIT : 0);
            info.extent().set(width, height, 1);
            VmaAllocationCreateInfo how = VmaAllocationCreateInfo.calloc(stack).usage(Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
            // drivers like to have what's drawn to on its own
            if ((usage & USAGE_RENDER_ATTACHMENT) != 0 && (long) width * height >= 512 * 512) how.flags(Vma.VMA_ALLOCATION_CREATE_DEDICATED_MEMORY_BIT);
            LongBuffer image = stack.mallocLong(1);
            PointerBuffer place = stack.mallocPointer(1);
            int answer = Vma.vmaCreateImage(card.memory, info, how, image, place, null);
            if (answer == VK10.VK_ERROR_OUT_OF_DEVICE_MEMORY || answer == VK10.VK_ERROR_OUT_OF_HOST_MEMORY) throw new GpuOutOfMemoryException("Could not allocate texture of " + width + "x" + height + " for " + label);
            Answer.check(answer, "A texture of " + width + "x" + height + " for " + label);
            handle = image.get(0);
            memory = place.get(0);
        }
    }

    static int kind(TextureFormat format) {
        return switch (format) {
            case RGBA8 -> VK10.VK_FORMAT_R8G8B8A8_UNORM;
            case RED8 -> VK10.VK_FORMAT_R8_UNORM;
            case RED8I -> VK10.VK_FORMAT_R8_SINT;
            case DEPTH32 -> VK10.VK_FORMAT_D32_SFLOAT;
        };
    }

    boolean depth() { return getFormat().hasDepthAspect(); }

    boolean cube() { return (usage() & USAGE_CUBEMAP_COMPATIBLE) != 0; }

    int aspect() { return depth() ? VK10.VK_IMAGE_ASPECT_DEPTH_BIT : VK10.VK_IMAGE_ASPECT_COLOR_BIT; }

    /** How it has to be laid out to draw to it. */
    int drawn() {
        return both ? VK10.VK_IMAGE_LAYOUT_GENERAL : depth() ? VK10.VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL : VK10.VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
    }

    /** How it has to be laid out for shaders. */
    int seen() { return both ? VK10.VK_IMAGE_LAYOUT_GENERAL : VK10.VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL; }

    void take() { users++; }

    void leave() {
        if (--users == 0) work.after(() -> Vma.vmaDestroyImage(card.memory, handle, memory));
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        Gl.gone(this);
        if (whole != null) whole.close();
        leave();
    }

    /** The views are counted above. */
    @Override public void addViews() {}

    @Override public void removeViews() {}
}
