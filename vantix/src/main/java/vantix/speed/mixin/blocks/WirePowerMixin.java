package vantix.speed.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.redstone.DefaultRedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Peek;
import vantix.speed.Signals;
import vantix.speed.Wire;

/** Both kinds of power a wire gets, worked out in one look around it. */
@Mixin(DefaultRedstoneWireEvaluator.class)
abstract class WirePowerMixin {
    @WrapMethod(method = "calculateTargetStrength")
    private int vantix$both(Level level, BlockPos at, Operation<Integer> game) {
        return ((Wire) this).vantix$wire() == Blocks.REDSTONE_WIRE && Peek.works(level) ? Signals.wire(level, at) : game.call(level, at);
    }
}
