package vantix.speed.mixin.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Peek;
import vantix.speed.Signals;

@Mixin(Level.class)
abstract class SignalsMixin implements LevelAccessor {
    @Override
    public int getBestNeighborSignal(BlockPos at) {
        return Peek.works(this) ? Math.min(15, Signals.best((Level) (Object) this, at, 15)) : LevelAccessor.super.getBestNeighborSignal(at);
    }

    @Override
    public boolean hasNeighborSignal(BlockPos at) {
        return Peek.works(this) ? Signals.best((Level) (Object) this, at, 1) > 0 : LevelAccessor.super.hasNeighborSignal(at);
    }

    @Override
    public int getDirectSignalTo(BlockPos at) {
        if (!Peek.works(this)) return LevelAccessor.super.getDirectSignalTo(at);
        Level me = (Level) (Object) this;
        return Signals.through(new Peek(me), me, at.getX(), at.getY(), at.getZ());
    }
}
