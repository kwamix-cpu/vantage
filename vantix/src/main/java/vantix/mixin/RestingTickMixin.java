package vantix.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Resting;

/** Closed chests and spawners with nobody near have no tick on your side of the game. Other mods' own chests may do more in theirs, so they keep it. */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class RestingTickMixin {
    @Shadow @Final private BlockEntity blockEntity;
    @Unique private boolean vantix$known, vantix$rests;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void vantix$rest(CallbackInfo ci) {
        if (!vantix$known) {
            Level level = blockEntity.getLevel();
            if (level == null) return;
            Class<?> kind = blockEntity.getClass();
            vantix$known = true;
            vantix$rests = level.isClientSide() && (kind == ChestBlockEntity.class || kind == TrappedChestBlockEntity.class
                    || kind == EnderChestBlockEntity.class || kind == SpawnerBlockEntity.class);
        }
        if (vantix$rests && ((Resting) blockEntity).vantix$resting()) ci.cancel();
    }
}
