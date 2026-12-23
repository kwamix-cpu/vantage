package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.SharedModels;

/** See {@link SharedModels}. */
@Mixin(ItemFrameRenderer.class)
public abstract class FrameShowMixin {
    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;updateForItemFrame(Lnet/minecraft/client/renderer/block/BlockModelRenderState;ZZ)V"))
    private void vantix$shared(BlockModelResolver models, BlockModelRenderState own, boolean glowing, boolean map, Operation<Void> make, ItemFrame frame, ItemFrameRenderState state) {
        state.frameModel = SharedModels.frame(glowing, map, model -> make.call(models, model, glowing, map));
    }

    @WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelRenderState;clear()V"))
    private void vantix$none(BlockModelRenderState maybeShared, Operation<Void> clear, ItemFrame frame, ItemFrameRenderState state) {
        state.frameModel = new BlockModelRenderState();
    }
}
