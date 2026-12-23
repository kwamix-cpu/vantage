package vantix.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Again;

/** See {@link Again}. */
@Mixin(ShaderManager.class)
public abstract class AgainMixin {
    @Shadow private ShaderManager.CompilationCache compilationCache;

    @Inject(method = "apply(Lnet/minecraft/client/renderer/ShaderManager$Configs;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void vantix$remember(CallbackInfo ci) { Again.remember(); }

    /** After the game's own, which have to work. */
    @Inject(method = "apply(Lnet/minecraft/client/renderer/ShaderManager$Configs;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("RETURN"))
    private void vantix$again(CallbackInfo ci) {
        for (RenderPipeline way : Again.take()) RenderSystem.getDevice().precompilePipeline(way, compilationCache::getShaderSource);
    }
}
