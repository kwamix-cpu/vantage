package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.SkyRenderer;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.draw.Behind;
import vantix.draw.LateSky;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/** A sky that's drawn late goes behind what is there. See {@link LateSky}. */
@Mixin(SkyRenderer.class)
public abstract class SkyBehindMixin {
    @ModifyArg(method = "*", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
    private RenderPipeline vantix$behind(RenderPipeline usual) { return LateSky.drawing() ? Behind.of(usual) : usual; }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
    private RenderPass vantix$into(CommandEncoder encoder, Supplier<String> name, GpuTextureView colour, Optional<Vector4fc> clear, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> open) {
        return LateSky.into instanceof RenderPass pass ? pass : open.call(encoder, name, colour, clear, depth, clearDepth);
    }

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;close()V"))
    private boolean vantix$stay(RenderPass pass) { return pass != LateSky.into; }
}
