package vantix.mixin;

import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.perf.TwoKeys;

import java.util.function.BiFunction;

/** See {@link TwoKeys}. */
@Mixin(Util.class)
public abstract class TwoKeysMixin {
    @Inject(method = "memoize(Ljava/util/function/BiFunction;)Ljava/util/function/BiFunction;", at = @At("HEAD"), cancellable = true)
    private static void vantix$remember(BiFunction<Object, Object, Object> make, CallbackInfoReturnable<BiFunction<Object, Object, Object>> cir) {
        cir.setReturnValue(new TwoKeys<>(make));
    }
}
