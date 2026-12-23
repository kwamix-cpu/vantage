package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.device.SurfaceException;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSurface;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSurfaceCapabilitiesKHR;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;
import vantix.vk.Show;

/** See {@link Show}. */
@Mixin(VulkanGpuSurface.class)
public abstract class ShowMixin implements Show.Screen {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private VkQueue presentQueue;
    @Shadow private long swapchain;
    @Shadow private long[] presentSemaphores;
    @Shadow private int currentImageIndex;
    @Shadow private SurfaceException eatenException;
    @Shadow private boolean swapchainSuboptimal;
    @Shadow private boolean swapchainOutOfDate;

    @Shadow protected abstract void destroySwapchain();

    @Inject(method = "configure", at = @At("HEAD"))
    private void vantix$setUp(GpuSurface.Configuration how, CallbackInfo ci) {
        Show.settle();
        Show.limit(vantix$free(how));
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$close(CallbackInfo ci) {
        Show.settle();
        Show.limit(false);
    }

    @Inject(method = "acquireNextTexture", at = @At("HEAD"))
    private void vantix$next(CallbackInfo ci) { Show.settle(); }

    @Unique
    private static boolean vantix$free(GpuSurface.Configuration how) {
        return how.presentMode() == GpuSurface.PresentMode.IMMEDIATE || how.presentMode() == GpuSurface.PresentMode.MAILBOX;
    }

    /** One place more to draw to means less waiting for one. */
    @ModifyArg(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;minImageCount(I)Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;"))
    private int vantix$oneMore(int places, @Local(argsOnly = true) GpuSurface.Configuration how, @Local VkSurfaceCapabilitiesKHR can) {
        return vantix$free(how) && (can.maxImageCount() == 0 || places < can.maxImageCount()) ? places + 1 : places;
    }

    @WrapMethod(method = "present")
    private void vantix$present(Operation<Void> present) {
        if (!Show.away() || swapchainOutOfDate) {
            Show.settle();
            present.call();
            return;
        }
        long after = presentSemaphores[currentImageIndex], onto = swapchain;
        int at = currentImageIndex;
        currentImageIndex = -1;
        long picture = Latency.show();
        Show.send(() -> {
            Latency.take(picture);
            vantix$put(after, onto, at);
        });
    }

    @Unique
    private void vantix$put(long after, long onto, int at) {
        int result;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPresentInfoKHR what = VkPresentInfoKHR.calloc(stack).sType$Default()
                    .pWaitSemaphores(stack.longs(after)).swapchainCount(1).pSwapchains(stack.longs(onto)).pImageIndices(stack.ints(at));
            Latency.presenting(presentQueue, what, stack);
            result = KHRSwapchain.vkQueuePresentKHR(presentQueue, what);
            Latency.presented(stack);
        }
        if (result == KHRSwapchain.VK_ERROR_OUT_OF_DATE_KHR || result == KHRSurface.VK_ERROR_SURFACE_LOST_KHR) {
            swapchainSuboptimal = swapchainOutOfDate = true;
            eatenException = new SurfaceException("The window changed while a picture was put on it");
        } else if (result == KHRSwapchain.VK_SUBOPTIMAL_KHR) {
            swapchainSuboptimal = true;
        } else {
            VulkanUtils.crashIfFailure(device, result, "Failed to present image");
        }
    }

    @Override
    public void vantix$release() {
        if (swapchain == 0L || currentImageIndex != -1) return;
        Show.settle();
        destroySwapchain();
        swapchainSuboptimal = swapchainOutOfDate = true;
    }
}
