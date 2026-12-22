package vantix.speed.mixin.blast;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Blast;
import vantix.speed.Peek;

import java.util.List;

@Mixin(ServerExplosion.class)
abstract class ExplosionMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private float radius;
    @Shadow @Final private ExplosionDamageCalculator damageCalculator;

    @WrapMethod(method = "calculateExplodedPositions")
    private List<BlockPos> vantix$find(Operation<List<BlockPos>> game) {
        return radius > 0 && radius <= Blast.BIGGEST && Peek.works(level) ? Blast.find((Explosion) this, level, damageCalculator, center, radius) : game.call();
    }
}
