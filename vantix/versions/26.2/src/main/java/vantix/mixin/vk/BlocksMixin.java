package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.util.TransientBlockAllocator;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game gives one piece of memory back each picture and takes a new one for the next. That's only done now and then
 * here, so that one that ended up in a slow place doesn't stay forever.
 */
@Mixin(TransientBlockAllocator.class)
public abstract class BlocksMixin {
    @Unique private int vantix$times;

    @WrapOperation(method = "lambda$rotate$1", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ReferenceArrayList;isEmpty()Z", ordinal = 0))
    private boolean vantix$keep(ReferenceArrayList<?> used, Operation<Boolean> none) { return (++vantix$times & 511) != 0 || none.call(used); }
}
