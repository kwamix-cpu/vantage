package vantix.speed.mixin.look;

import net.minecraft.server.level.SimulationChunkTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block and mob asks each tick whether its chunk is close enough to run. The last answers are kept until they change. */
@Mixin(SimulationChunkTracker.class)
abstract class TickRangeMixin {
    @Unique private final long[] vantix$keys = new long[256];
    /** The level plus one, so that 0 is a spot without an answer. */
    @Unique private final byte[] vantix$levels = new byte[256];

    @Unique
    private static int vantix$spot(long node) { return (int) node & 15 | (int) (node >>> 32) << 4 & 240; }

    @Inject(method = "getLevel(J)I", at = @At("HEAD"), cancellable = true)
    private void vantix$last(long node, CallbackInfoReturnable<Integer> ci) {
        int i = vantix$spot(node), n = vantix$levels[i];
        if (n != 0 && vantix$keys[i] == node) ci.setReturnValue(n - 1);
    }

    @Inject(method = "getLevel(J)I", at = @At("RETURN"))
    private void vantix$keep(long node, CallbackInfoReturnable<Integer> ci) {
        int i = vantix$spot(node);
        vantix$keys[i] = node;
        vantix$levels[i] = (byte) (ci.getReturnValueI() + 1);
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void vantix$changed(long node, int level, CallbackInfo ci) { vantix$levels[vantix$spot(node)] = 0; }
}
