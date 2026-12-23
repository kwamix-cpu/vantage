package vantix.vulkan;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What shaders read, put together for one load. Where in a buffer the numbers are isn't part of it, so that all things
 * with the same textures get along with one of these. Three numbers for each: the thing itself, and two about it.
 */
final class Sets {
    static final int EACH = 3;
    private static final int MANY = 512;
    private static final int[] KINDS = {VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER_DYNAMIC, VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER,
            VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER, VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER}, OF_EACH = {6, 1, 3, 1};

    private final Card card;
    private final List<Long> pools = new ArrayList<>();
    private int pool, left;
    private final Object2LongOpenHashMap<Key> made = new Object2LongOpenHashMap<>();
    private final Key look = new Key(null, null, 0);

    /** Only changed while it's just used to look something up. */
    private static final class Key {
        private Pipe.Shape shape;
        private long[] all;
        private int hash;

        Key(Pipe.Shape shape, long[] all, int hash) {
            this.shape = shape;
            this.all = all;
            this.hash = hash;
        }

        @Override public int hashCode() { return hash; }

        @Override public boolean equals(Object o) { return o instanceof Key k && k.hash == hash && k.shape == shape && Arrays.equals(k.all, 0, shape.size * EACH, all, 0, shape.size * EACH); }
    }

    Sets(Card card) { this.card = card; }

    /** One with these things in it. */
    long get(Pipe.Shape shape, long[] all) {
        int n = shape.size * EACH, hash = System.identityHashCode(shape);
        for (int i = 0; i < n; i++) hash = hash * 31 + Long.hashCode(all[i] * 0x9E3779B97F4A7C15L);
        look.shape = shape;
        look.all = all;
        look.hash = hash;
        long set = made.getLong(look);
        if (set == 0) made.put(new Key(shape, Arrays.copyOf(all, n), hash), set = make(shape, all));
        return set;
    }

    private long make(Pipe.Shape shape, long[] all) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer out = stack.mallocLong(1);
            while (true) {
                if (pool == pools.size()) pools.add(pool(stack));
                if (left > 0) {
                    int answer = VK10.vkAllocateDescriptorSets(card.device, VkDescriptorSetAllocateInfo.calloc(stack).sType$Default()
                            .descriptorPool(pools.get(pool)).pSetLayouts(stack.longs(shape.layout)), out);
                    left--;
                    if (answer >= 0) break;
                    if (answer == VK10.VK_ERROR_OUT_OF_HOST_MEMORY || answer == VK10.VK_ERROR_OUT_OF_DEVICE_MEMORY) Answer.check(answer, "What shaders read");
                }
                pool++;
                left = MANY;
            }
            long set = out.get(0);
            VkWriteDescriptorSet.Buffer put = VkWriteDescriptorSet.calloc(shape.size, stack);
            for (int i = 0; i < shape.size; i++) {
                long what = all[i * EACH], one = all[i * EACH + 1], two = all[i * EACH + 2];
                VkWriteDescriptorSet w = put.get(i).sType$Default().dstSet(set).dstBinding(i).descriptorCount(1).descriptorType(shape.kinds[i]);
                switch (shape.kinds[i]) {
                    case VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER -> w.pImageInfo(VkDescriptorImageInfo.calloc(1, stack).imageView(what).sampler(one).imageLayout((int) two));
                    case VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER -> w.pTexelBufferView(stack.longs(what));
                    default -> w.pBufferInfo(VkDescriptorBufferInfo.calloc(1, stack).buffer(what).range(one).offset(two));
                }
            }
            VK10.vkUpdateDescriptorSets(card.device, put, null);
            return set;
        }
    }

    private long pool(MemoryStack stack) {
        VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(KINDS.length, stack);
        for (int i = 0; i < KINDS.length; i++) sizes.get(i).type(KINDS[i]).descriptorCount(MANY * OF_EACH[i]);
        LongBuffer out = stack.mallocLong(1);
        Answer.check(VK10.vkCreateDescriptorPool(card.device, VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().maxSets(MANY).pPoolSizes(sizes), null, out), "What shaders read");
        left = MANY;
        return out.get(0);
    }

    void reset() {
        made.clear();
        for (int i = 0; i <= pool && i < pools.size(); i++) VK10.vkResetDescriptorPool(card.device, pools.get(i), 0);
        pool = 0;
        left = MANY;
    }

    void close() { for (long p : pools) VK10.vkDestroyDescriptorPool(card.device, p, null); }
}
