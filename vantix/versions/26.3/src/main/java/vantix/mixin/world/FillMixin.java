package vantix.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A column is filled from the top down, so its height is known at the first block that counts and the rest can skip it. */
@Mixin(NoiseBasedChunkGenerator.class)
abstract class FillMixin {
    @WrapOperation(method = "doFill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Heightmap;update(IIILnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0))
    private boolean vantix$floor(Heightmap map, int x, int y, int z, BlockState state, Operation<Boolean> update, @Share("floor") LocalIntRef done) {
        // columns are counted from one, so the zero it starts as is none of them
        int column = (z << 4 | x) + 1;
        if (done.get() == column) return false;
        if (Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state)) done.set(column);
        return update.call(map, x, y, z, state);
    }

    @WrapOperation(method = "doFill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/Heightmap;update(IIILnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 1))
    private boolean vantix$surface(Heightmap map, int x, int y, int z, BlockState state, Operation<Boolean> update, @Share("surface") LocalIntRef done) {
        int column = (z << 4 | x) + 1;
        if (done.get() == column) return false;
        if (!state.isAir()) done.set(column);
        return update.call(map, x, y, z, state);
    }
}
