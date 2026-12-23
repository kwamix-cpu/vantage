package vantix.vulkan;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkImageViewCreateInfo;

import java.nio.LongBuffer;

/** A texture or some of its sizes, as shaders see it. */
final class View extends GpuTextureView {
    private final Card card;
    private final Work work;
    private final Targets targets;
    final Texture of;
    final long handle;
    /** Only its biggest size, to draw to. */
    private long target;
    private boolean closed;

    View(Card card, Work work, Targets targets, Texture of, int mip, int mips) { this(card, work, targets, of, of, mip, mips); }

    /** One for a texture that a mod made, which the game knows as something else. */
    View(Card card, Work work, Targets targets, GpuTexture as, Texture of, int mip, int mips) {
        super(as, mip, mips);
        this.card = card;
        this.work = work;
        this.targets = targets;
        this.of = of;
        handle = make(mips);
        of.take();
    }

    long target() {
        if (mipLevels() == 1) return handle;
        if (target == 0) target = make(1);
        return target;
    }

    private long make(int mips) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageViewCreateInfo info = VkImageViewCreateInfo.calloc(stack).sType$Default().image(of.handle).format(of.kind)
                    .viewType(of.cube() ? VK10.VK_IMAGE_VIEW_TYPE_CUBE : VK10.VK_IMAGE_VIEW_TYPE_2D);
            int from = Math.min(baseMipLevel(), of.sizes - 1);
            info.subresourceRange().set(of.aspect(), from, Math.min(mips, of.sizes - from), 0, of.getDepthOrLayers());
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateImageView(card.device, info, null, out), "A view of " + of.getLabel());
            return out.get(0);
        }
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        targets.forget(this);
        long one = handle, two = target;
        work.after(() -> {
            VK10.vkDestroyImageView(card.device, one, null);
            if (two != 0) VK10.vkDestroyImageView(card.device, two, null);
        });
        of.leave();
    }

    @Override public boolean isClosed() { return closed; }
}
