package vantix.speed.mixin.look;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.SimulationChunkTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every block and mob asks each tick whether its chunk is close enough to run. The last answers are kept until they change. */
@Mixin(SimulationChunkTracker.class)
abstract class TickRangeMixin {
    @Unique private final long[] vantix$keys = new long[256];
    /** The level plus one, so that 0 is a spot without an answer. */
    @Unique private final byte[] vantix$levels = new byte[256];

    @Unique
    private static int vantix$spot(long node) { return (int) node & 15 | (int) (node >>> 32) << 4 & 240; }

    @WrapMethod(method = "getLevel(J)I")
    private int vantix$last(long node, Operation<Integer> game) {
        int i = vantix$spot(node), n = vantix$levels[i];
        if (n != 0 && vantix$keys[i] == node) return n - 1;
        n = game.call(node);
        vantix$keys[i] = node;
        vantix$levels[i] = (byte) (n + 1);
        return n;
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void vantix$changed(long node, int level, CallbackInfo ci) { vantix$levels[vantix$spot(node)] = 0; }
}
