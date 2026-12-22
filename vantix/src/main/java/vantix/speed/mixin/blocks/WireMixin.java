package vantix.speed.mixin.blocks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.RedstoneWireEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Peek;
import vantix.speed.Signals;
import vantix.speed.Wire;

/** The power a wire gets from the wires next to it, one block up and one block down. */
@Mixin(RedstoneWireEvaluator.class)
abstract class WireMixin {
    @Shadow protected abstract int getWireSignal(BlockPos pos, BlockState state);

    @WrapMethod(method = "getIncomingWireSignal")
    private int vantix$incoming(Level level, BlockPos at, Operation<Integer> game) {
        if (!Peek.works(level)) return game.call(level, at);
        Block wire = ((Wire) this).vantix$wire();
        Peek peek = new Peek(level);
        int x = at.getX(), y = at.getY(), z = at.getZ(), best = 0;
        // whether the block above is solid: 0 not looked yet, 1 no, 2 yes
        int roof = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int nx = x + d.getStepX(), nz = z + d.getStepZ();
            BlockState s = peek.at(nx, y, nz);
            boolean solid = false;
            if (!s.isAir()) {
                BlockPos p = new BlockPos(nx, y, nz);
                best = Math.max(best, vantix$power(wire, p, s));
                solid = s.isRedstoneConductor(level, p);
            }
            int ny = y - 1;
            if (solid) {
                if (roof == 0) {
                    BlockState up = peek.at(x, y + 1, z);
                    roof = !up.isAir() && up.isRedstoneConductor(level, at.above()) ? 2 : 1;
                }
                if (roof == 2) continue;
                ny = y + 1;
            }
            s = peek.at(nx, ny, nz);
            if (s.getBlock() == wire) best = Math.max(best, vantix$power(wire, new BlockPos(nx, ny, nz), s));
        }
        return Math.max(0, best - 1);
    }

    @Unique
    private int vantix$power(Block wire, BlockPos at, BlockState s) {
        if (s.getBlock() != wire) return 0;
        return wire == Blocks.REDSTONE_WIRE ? Signals.power(s) : getWireSignal(at, s);
    }
}
