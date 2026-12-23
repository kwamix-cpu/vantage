package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.StartBeside;

/** Packs that miss textures fill the log with thousands of lines. The game waits until they're all written; here they're written beside it. */
@Mixin(ModelManager.class)
public abstract class MissingTexturesMixin {
    @WrapOperation(method = "method_68047", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private static void vantix$beside(Map<Object, Object> found, BiConsumer<Object, Object> line, Operation<Void> write) {
        StartBeside.run("missing textures", () -> write.call(found, line));
    }
}
