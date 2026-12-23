package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Carry;
import vantix.vk.Show;
import vantix.vk.Waits;

import java.nio.LongBuffer;

/** Sends the picture off, and keeps track of how far the graphics card is, so that the game needn't ask it each time. */
@Mixin(VulkanCommandEncoder.class)
public abstract class ProgressMixin {
    /** How long an answer counts, in billionths of a second. */
    @Unique private static final long vantix$FRESH = 50_000L;

    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private long submitSemaphore;
    @Shadow private long currentSubmitIndex;
    @Shadow private long completedSubmitIndex;

    @Shadow public abstract void submit();

    @Unique private long vantix$asked;

    @Inject(method = "submit", at = @At("HEAD"))
    private void vantix$carried(CallbackInfo ci) { Carry.finishAll(); }

    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanQueue$Submission;close()V"))
    private void vantix$send(VulkanQueue.Submission commands, Operation<Void> send) {
        if (Show.away()) Show.give(commands::close);
        else send.call(commands);
        vantix$asked = 0L;
    }

    @WrapMethod(method = "awaitSubmitCompletion")
    private boolean vantix$done(long which, long wait, Operation<Boolean> usual) {
        if (which <= completedSubmitIndex) return true;
        if (wait != 0L) {
            // what isn't sent yet is never done
            if (which == currentSubmitIndex) submit();
            Waits.begin();
            boolean done = usual.call(which, wait);
            Waits.end();
            return done;
        }
        if (which >= currentSubmitIndex) return false;
        long now = System.nanoTime();
        if (vantix$asked != 0L && now - vantix$asked < vantix$FRESH) return false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer at = stack.mallocLong(1);
            VulkanUtils.crashIfFailure(device, VK12.vkGetSemaphoreCounterValue(device.vkDevice(), submitSemaphore, at), "Failed to read semaphore");
            completedSubmitIndex = Math.max(completedSubmitIndex, at.get(0));
        }
        vantix$asked = now;
        return which <= completedSubmitIndex;
    }
}
