package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import vantix.draw.RenderStack;

/** See {@link RenderStack}. */
@Mixin(value = MemoryStack.class, remap = false)
public abstract class StackMixin {
    @WrapMethod(method = "stackGet")
    private static MemoryStack vantix$mine(Operation<MemoryStack> find) {
        MemoryStack s = RenderStack.mine();
        return s != null ? s : find.call();
    }
}
