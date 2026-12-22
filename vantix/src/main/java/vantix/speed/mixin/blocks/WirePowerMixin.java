package vantix.speed.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.redstone.DefaultRedstoneWireEvaluator;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Peek;
import vantix.speed.Signals;

/** Both kinds of power a wire gets, worked out in one look around it. */
@Mixin(DefaultRedstoneWireEvaluator.class)
abstract class WirePowerMixin extends RedstoneWireEvaluator {
    private WirePowerMixin(RedstoneWireBlock wire) { super(wire); }

    @WrapMethod(method = "calculateTargetStrength")
    private int vantix$both(Level level, BlockPos at, Operation<Integer> game) {
        return wireBlock == Blocks.REDSTONE_WIRE && Peek.works(level) ? Signals.wire(level, at) : game.call(level, at);
    }
}
