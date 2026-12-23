package vantix.vulkan;

import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkSamplerCreateInfo;

import java.nio.LongBuffer;
import java.util.OptionalDouble;

/** How shaders look at a texture: smoothed or not, and what's past its edges. */
final class Look extends GpuSampler {
    private final Card card;
    private final Work work;
    private final AddressMode across, down;
    private final FilterMode min, mag;
    private final int anisotropy;
    private final OptionalDouble most;
    final long handle;
    private boolean closed;

    Look(Card card, Work work, AddressMode across, AddressMode down, FilterMode min, FilterMode mag, int anisotropy, OptionalDouble most) {
        this.card = card;
        this.work = work;
        this.across = across;
        this.down = down;
        this.min = min;
        this.mag = mag;
        this.anisotropy = anisotropy;
        this.most = most;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // OpenGL's samplers of the game always go smoothly from one size to the next
            VkSamplerCreateInfo info = VkSamplerCreateInfo.calloc(stack).sType$Default().minFilter(filter(min)).magFilter(filter(mag)).mipmapMode(VK10.VK_SAMPLER_MIPMAP_MODE_LINEAR)
                    .addressModeU(edge(across)).addressModeV(edge(down)).addressModeW(VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT)
                    .anisotropyEnable(anisotropy > 1).maxAnisotropy(anisotropy).minLod(0).maxLod((float) most.orElse(VK10.VK_LOD_CLAMP_NONE));
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateSampler(card.device, info, null, out), "A sampler");
            handle = out.get(0);
        }
    }

    private static int filter(FilterMode f) { return f == FilterMode.NEAREST ? VK10.VK_FILTER_NEAREST : VK10.VK_FILTER_LINEAR; }

    private static int edge(AddressMode a) { return a == AddressMode.REPEAT ? VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT : VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE; }

    @Override public AddressMode getAddressModeU() { return across; }

    @Override public AddressMode getAddressModeV() { return down; }

    @Override public FilterMode getMinFilter() { return min; }

    @Override public FilterMode getMagFilter() { return mag; }

    @Override public int getMaxAnisotropy() { return anisotropy; }

    @Override public OptionalDouble getMaxLod() { return most; }

    @Override public void close() {
        if (closed) return;
        closed = true;
        work.after(() -> VK10.vkDestroySampler(card.device, handle, null));
    }
}
