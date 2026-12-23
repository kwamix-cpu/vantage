package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

/**
 * The graphics card finishes pictures in order: once one isn't done, the game needn't ask about the ones after it. The
 * last two were only just sent, so they aren't asked about at all.
 */
@Mixin(targets = "net.minecraft.client.renderer.StagedVertexBuffer$GpuBufferPool")
public abstract class RecycleMixin {
    @Unique private int vantix$waiting;
    @Unique private boolean vantix$added;

    @WrapOperation(method = "tryRecycleBuffers", at = @At(value = "INVOKE", target = "Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z"))
    private boolean vantix$inOrder(List<Object> waiting, Predicate<Object> done, Operation<Boolean> usual) {
        boolean added = waiting.size() > vantix$waiting;
        int n = 0, most = waiting.size() - (added ? 1 : 0) - (vantix$added ? 1 : 0);
        while (n < most && done.test(waiting.get(n))) n++;
        if (n > 0) waiting.subList(0, n).clear();
        vantix$waiting = waiting.size();
        vantix$added = added;
        return n > 0;
    }
}
