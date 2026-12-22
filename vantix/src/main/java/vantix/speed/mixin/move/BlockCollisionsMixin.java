package vantix.speed.mixin.move;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Cells;

import java.util.function.BiFunction;

/** The blocks a box touches, found with {@link Cells}. */
@Mixin(BlockCollisions.class)
abstract class BlockCollisionsMixin<T> extends com.google.common.collect.AbstractIterator<T> {
    @Shadow @Final private AABB box;
    @Shadow @Final private CollisionContext context;
    @Shadow @Final private CollisionGetter collisionGetter;
    @Shadow @Final private boolean onlySuffocatingBlocks;
    @Shadow @Final private BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider;
    @Unique private @Nullable Cells vantix$cells;
    @Unique private boolean vantix$asked;

    @WrapMethod(method = "computeNext")
    private T vantix$next(Operation<T> game) {
        if (!vantix$asked) {
            vantix$asked = true;
            if (!onlySuffocatingBlocks) vantix$cells = Cells.of(collisionGetter, context, box);
        }
        Cells c = vantix$cells;
        if (c == null) return game.call();
        if (!c.next()) return endOfData();
        return resultProvider.apply(c.pos(), c.shape().move(c.x(), c.y(), c.z()));
    }
}
