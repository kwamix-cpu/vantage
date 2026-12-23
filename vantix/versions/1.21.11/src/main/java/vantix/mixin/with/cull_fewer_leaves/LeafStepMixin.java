package vantix.mixin.with.cull_fewer_leaves;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Cull Fewer Leaves makes two new places for every step behind every side of every leaf. Each thread that makes land has its own two instead. */
@Pseudo
@Mixin(targets = "dev.microcontrollers.cullfewerleaves.CullFewerLeaves", remap = false)
public abstract class LeafStepMixin {
    @Unique private static final ThreadLocal<BlockPos.MutableBlockPos[]> vantix$OWN = ThreadLocal.withInitial(() -> new BlockPos.MutableBlockPos[]{new BlockPos.MutableBlockPos(), new BlockPos.MutableBlockPos()});

    @WrapOperation(method = "shouldCullSide", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Vec3i;multiply(I)Lnet/minecraft/core/Vec3i;", remap = true), require = 0, remap = false)
    private static Vec3i vantix$steps(Vec3i way, int steps, Operation<Vec3i> make) { return vantix$OWN.get()[0].set(way.getX() * steps, way.getY() * steps, way.getZ() * steps); }

    @WrapOperation(method = "shouldCullSide", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;offset(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/core/BlockPos;", remap = true), require = 0, remap = false)
    private static BlockPos vantix$there(BlockPos from, Vec3i way, Operation<BlockPos> make) { return vantix$OWN.get()[1].setWithOffset(from, way); }
}
