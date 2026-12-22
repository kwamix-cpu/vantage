package vantix.mixin.world;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chunks need the server's main thread for a moment now and then before they're done, and it only has that between ticks.
 * When ticks take long, chunks stop coming in just when the player needs them. Here a long tick gives them a part of its time.
 */
@Mixin(ServerLevel.class)
abstract class LongTickMixin {
    /** In nanoseconds: how often in a tick, and for how long each time. */
    @Unique private static final long EVERY = 2_000_000, FOR = 400_000;

    @Shadow @Final private ServerChunkCache chunkSource;

    @Unique private long vantix$last;

    @Inject(method = "tick", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { vantix$last = System.nanoTime(); }

    /** After an entity, a block or a fluid had its turn, which is also when the game itself may wait for a chunk. */
    @Inject(method = {"tickNonPassenger", "tickBlock", "tickFluid"}, at = @At("RETURN"))
    private void vantix$chunks(CallbackInfo ci) {
        long now = System.nanoTime();
        if (now - vantix$last < EVERY) return;
        while (chunkSource.pollTask()) if (System.nanoTime() - now > FOR) break;
        vantix$last = System.nanoTime();
    }
}
