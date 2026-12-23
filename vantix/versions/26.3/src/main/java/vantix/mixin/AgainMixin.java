package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.Again;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** See {@link Again}. */
@Mixin(ShaderManager.class)
public abstract class AgainMixin {
    @Inject(method = "reload", at = @At("HEAD"))
    private void vantix$remember(CallbackInfoReturnable<CompletableFuture<Void>> cir) { Again.remember(); }

    @ModifyExpressionValue(method = "lambda$reload$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderPipelines;optionalPipelines()Ljava/util/List;"))
    private static List<RenderPipeline> vantix$again(List<RenderPipeline> usual) {
        List<RenderPipeline> all = new ArrayList<>(usual);
        for (RenderPipeline way : Again.take()) if (!usual.contains(way)) all.add(way);
        return all;
    }
}
