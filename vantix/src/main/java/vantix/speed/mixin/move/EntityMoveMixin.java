package vantix.speed.mixin.move;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.InsideNotes;
import vantix.speed.Moves;
import vantix.speed.Quiet;

import java.util.List;

@Mixin(Entity.class)
abstract class EntityMoveMixin {
    @Shadow private Level level;
    @Shadow public boolean noPhysics;

    @Shadow protected abstract AABB makeBoundingBox(Vec3 at);

    @Shadow public abstract Vec3 getEyePosition();

    @Shadow public abstract float getBbWidth();

    @WrapMethod(method = "collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;")
    private static Vec3 vantix$slide(@Nullable Entity who, Vec3 move, AABB box, Level level, List<VoxelShape> others, Operation<Vec3> game) {
        Vec3 r = Moves.slide(who, move, box, level, others);
        return r == null ? game.call(who, move, box, level, others) : r;
    }

    /** Most of the time there's only air and plain blocks where an entity is, and then nothing happens to it. */
    @WrapMethod(method = "checkInsideBlocks(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/InsideBlockEffectApplier$StepBasedCollector;Lit/unimi/dsi/fastutil/longs/LongSet;I)I")
    private int vantix$inside(Vec3 from, Vec3 to, InsideBlockEffectApplier.StepBasedCollector effects, LongSet seen, int most, Operation<Integer> game) {
        Entity me = (Entity) (Object) this;
        if (!(me instanceof Player) && !(me instanceof Projectile) && !((InsideNotes) effects).vantix$waiting()
                && from.distanceToSqr(to) < 4 && Quiet.between(level, makeBoundingBox(to), from.x - to.x, from.y - to.y, from.z - to.z)) return 1;
        return game.call(from, to, effects, seen, most);
    }

    @WrapMethod(method = "isInWall")
    private boolean vantix$inWall(Operation<Boolean> game) {
        if (noPhysics) return false;
        float w = getBbWidth() * 0.8F;
        AABB eyes = AABB.ofSize(getEyePosition(), w, 1.0E-6, w);
        int x1 = Mth.floor(eyes.maxX), y1 = Mth.floor(eyes.maxY), z1 = Mth.floor(eyes.maxZ);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int z = Mth.floor(eyes.minZ); z <= z1; z++) {
            for (int y = Mth.floor(eyes.minY); y <= y1; y++) {
                for (int x = Mth.floor(eyes.minX); x <= x1; x++) {
                    BlockState s = level.getBlockState(at.set(x, y, z));
                    if (s.isAir() || !s.isSuffocating(level, at)) continue;
                    VoxelShape shape = s.getCollisionShape(level, at);
                    if (shape == Shapes.block() ? eyes.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)
                            : Shapes.joinIsNotEmpty(shape.move(x, y, z), Shapes.create(eyes), BooleanOp.AND)) return true;
                }
            }
        }
        return false;
    }
}
