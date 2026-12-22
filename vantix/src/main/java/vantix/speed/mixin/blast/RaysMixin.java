package vantix.speed.mixin.blast;

import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Peek;
import vantix.speed.Rays;

@Mixin(Level.class)
abstract class RaysMixin implements LevelAccessor {
    @Override
    public BlockHitResult clip(ClipContext c) {
        return Peek.works(this) ? Rays.clip((Level) (Object) this, c) : LevelAccessor.super.clip(c);
    }
}
