package vantix.speed.mixin.move;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Overrides;
import vantix.speed.StateNotes;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class StateNotesMixin implements StateNotes {
    @Unique private byte vantix$noted;

    @Shadow protected abstract BlockState asState();

    @Inject(method = "initCache", at = @At("RETURN"))
    private void vantix$forget(CallbackInfo ci) { vantix$noted = 0; }

    @Override
    public int vantix$notes() {
        int n = vantix$noted;
        if (n == 0) {
            BlockState s = asState();
            n = KNOWN;
            if (s.hasLargeCollisionShape() || s.is(Blocks.MOVING_PISTON)) n |= REACHING;
            if (s.getFluidState().isEmpty() && !Overrides.reacts(s.getBlock())) n |= QUIET;
            vantix$noted = (byte) n;
        }
        return n;
    }
}
