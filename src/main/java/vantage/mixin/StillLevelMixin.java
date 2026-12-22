package vantage.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.vantix.Still;

/** Tells still blocks which sections changed, where the game tells its own renderer. */
@Mixin(ClientLevel.class)
public abstract class StillLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"), require = 0)
    private void vantage$updated(BlockPos pos, BlockState from, BlockState to, int flags, CallbackInfo ci) { Still.changedAt(pos); }

    @Inject(method = "setBlocksDirty", at = @At("HEAD"), require = 0)
    private void vantage$dirty(BlockPos pos, BlockState from, BlockState to, CallbackInfo ci) { Still.changedAt(pos); }

    @Inject(method = "setSectionDirtyWithNeighbors", at = @At("HEAD"), require = 0)
    private void vantage$section(int x, int y, int z, CallbackInfo ci) {
        for (int i = 0; i < 27; i++) Still.changed(x - 1 + i % 3, y - 1 + i / 3 % 3, z - 1 + i / 9);
    }

    @Inject(method = "setSectionRangeDirty", at = @At("HEAD"), require = 0)
    private void vantage$range(int x1, int y1, int z1, int x2, int y2, int z2, CallbackInfo ci) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) Still.changed(x, y, z);
    }
}
