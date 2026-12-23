package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.device.GpuDevice;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Places on the graphics card that one frame doesn't need are thrown away by the game and made again a moment later. They stay for a second here. */
@Mixin(targets = "net.minecraft.client.renderer.StagedVertexBuffer$GpuBufferPool")
public abstract class SparePartsMixin {
    @Unique private static final long vantix$STAY = 1_000_000_000L;

    @Shadow @Final private List<GpuBuffer> available;

    /** When each was last used. */
    @Unique private final Reference2LongOpenHashMap<GpuBuffer> vantix$when = new Reference2LongOpenHashMap<>();

    @Inject(method = "acquire", at = @At("RETURN"))
    private void vantix$used(GpuDevice gpu, int size, CallbackInfoReturnable<GpuBuffer> cir) { vantix$when.put(cir.getReturnValue(), System.nanoTime()); }

    /** The second question is whether some are left over to throw away. */
    @WrapOperation(method = "endFrame", at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z", ordinal = 1))
    private boolean vantix$tidy(List<GpuBuffer> spare, Operation<Boolean> none) {
        if (spare != available) return none.call(spare);
        if (spare.isEmpty()) return true;
        long now = System.nanoTime();
        for (int i = spare.size(); i-- > 0; ) {
            GpuBuffer b = spare.get(i);
            if (now - vantix$when.getLong(b) < vantix$STAY) continue;
            vantix$when.removeLong(b);
            spare.remove(i);
            b.close();
        }
        return true;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$end(CallbackInfo ci) { vantix$when.clear(); }
}
