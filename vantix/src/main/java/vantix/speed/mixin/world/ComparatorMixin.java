package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Loaded;

/** A chest at the edge of what's loaded doesn't wait for the next chunk to tell a comparator there. */
@Mixin(Level.class)
abstract class ComparatorMixin {
    @WrapOperation(method = "updateNeighbourForOutputSignal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean vantix$there(Level level, BlockPos at, Operation<Boolean> game) { return game.call(level, at) && Loaded.at(level, at); }
}
