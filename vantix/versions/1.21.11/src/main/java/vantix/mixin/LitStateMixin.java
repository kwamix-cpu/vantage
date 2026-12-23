package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Lit;

/** See {@link Lit}. */
@Mixin(BlockEntityRenderState.class)
public abstract class LitStateMixin {
    @WrapOperation(method = "extractBase", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private static int vantix$light(BlockAndTintGetter level, BlockPos pos, Operation<Integer> look, @Local(argsOnly = true) BlockEntity of) {
        return ((Lit) of).vantix$light().get(() -> look.call(level, pos));
    }
}
