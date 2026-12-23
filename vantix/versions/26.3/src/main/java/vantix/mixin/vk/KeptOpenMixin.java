package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.vulkan.VK10;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What the game writes to once, it writes to again. The memory stays open from the first time on. */
@Mixin(VulkanGpuBuffer.Direct.class)
public abstract class KeptOpenMixin extends VulkanGpuBuffer {
    @Unique private static final Runnable vantix$NOTHING = () -> {};

    @Shadow @Final protected VulkanDevice device;
    @Shadow @Final private long vmaAllocation;
    @Shadow private boolean closed;

    @Unique private long vantix$open;

    private KeptOpenMixin() { super(0L, 0, 0L); }

    /** Vulkan's memory helper counts how often it's opened, so once more keeps it that way. */
    @WrapOperation(method = "map", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaMapMemory(JJLorg/lwjgl/PointerBuffer;)I"))
    private int vantix$first(long allocator, long allocation, PointerBuffer at, Operation<Integer> open) {
        int result = open.call(allocator, allocation, at);
        if (result == VK10.VK_SUCCESS && vantix$open == 0L && Vma.vmaMapMemory(allocator, allocation, at) == VK10.VK_SUCCESS) vantix$open = at.get(0);
        return result;
    }

    @Inject(method = "map", at = @At("HEAD"), cancellable = true)
    private void vantix$again(long at, long size, boolean read, boolean write, CallbackInfoReturnable<GpuBufferSlice.MappedView> cir) {
        if (vantix$open == 0L || closed || at < 0L || size < 0L || size > Integer.MAX_VALUE || at + size > size()) return;
        if (!write && !read || read && (usage() & 1) == 0 || write && (usage() & 2) == 0) return;
        cir.setReturnValue(new GpuBufferSlice.MappedView(slice(at, size), MemoryUtil.memByteBuffer(vantix$open + at, (int) size), vantix$NOTHING));
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void vantix$gone(CallbackInfo ci) {
        if (vantix$open == 0L) return;
        Vma.vmaUnmapMemory(device.vma(), vmaAllocation);
        vantix$open = 0L;
    }
}
