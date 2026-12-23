package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.SharedModels;

/** See {@link SharedModels}. */
@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
public abstract class BlockShowMixin {
    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;update(Lnet/minecraft/client/renderer/block/BlockModelRenderState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/model/BlockDisplayContext;)V"))
    private void vantix$shared(BlockModelResolver models, BlockModelRenderState own, BlockState block, BlockDisplayContext how, Operation<Void> make, Display.BlockDisplay display, BlockDisplayEntityRenderState state) {
        state.blockModel = SharedModels.block(block, model -> make.call(models, model, block, how));
    }

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelRenderState;clear()V"))
    private void vantix$none(BlockModelRenderState maybeShared, Operation<Void> clear, Display.BlockDisplay display, BlockDisplayEntityRenderState state) {
        state.blockModel = new BlockModelRenderState();
    }
}
