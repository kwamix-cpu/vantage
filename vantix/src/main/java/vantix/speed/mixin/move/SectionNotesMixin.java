package vantix.speed.mixin.move;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.SectionNotes;
import vantix.speed.StateNotes;

import java.util.function.Predicate;

@Mixin(LevelChunkSection.class)
abstract class SectionNotesMixin implements SectionNotes {
    /** 0 before anyone asked, 1 when there's none, 2 when there may be one. */
    @Unique private byte vantix$reach;

    @Shadow public abstract boolean maybeHas(Predicate<BlockState> predicate);

    @Override
    public boolean vantix$reaching() {
        int r = vantix$reach;
        if (r == 0) vantix$reach = (byte) (r = maybeHas(StateNotes::reaching) ? 2 : 1);
        return r == 2;
    }

    @ModifyVariable(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("HEAD"), argsOnly = true)
    private BlockState vantix$placed(BlockState state) {
        if (vantix$reach == 1 && StateNotes.reaching(state)) vantix$reach = 2;
        return state;
    }

    @Inject(method = {"read", "recalcBlockCounts"}, at = @At("RETURN"))
    private void vantix$forget(CallbackInfo ci) { vantix$reach = 0; }
}
