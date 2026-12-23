package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.StartBeside;

/** Packs that miss textures fill the log with thousands of lines. The game waits until they're all written; here they're written beside it. */
@Mixin(ModelManager.class)
public abstract class MissingTexturesMixin {
    @WrapOperation(method = "lambda$loadModels$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/sprite/MaterialBaker;logMissingTextures()V"))
    private static void vantix$beside(MaterialBaker found, Operation<Void> write) {
        StartBeside.run("missing textures", () -> write.call(found));
    }
}
