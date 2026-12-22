package vantix.speed.mixin.look;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import vantix.speed.ChunksAtHand;

import java.util.Arrays;

/** The game keeps the last four chunks someone asked for at hand; this keeps 256, and lets go of them at the same moments. */
@Mixin(ServerChunkCache.class)
abstract class ChunkCacheMixin implements ChunksAtHand {
    @Shadow @Final Thread mainThread;
    @Unique private final long[] vantix$keys = new long[256];
    @Unique private final LevelChunk[] vantix$kept = new LevelChunk[256];
    @Unique private boolean vantix$any;
    @Unique private long vantix$lastKey;
    @Unique private LevelChunk vantix$last;

    @Override
    public LevelChunk vantix$at(int x, int z) {
        if (Thread.currentThread() != mainThread) return null;
        long key = (long) x << 32 ^ z & 0xFFFFFFFFL;
        LevelChunk c = vantix$last;
        if (c != null && key == vantix$lastKey) return c;
        int i = vantix$spot(x, z);
        if (vantix$keys[i] != key || (c = vantix$kept[i]) == null) return null;
        vantix$lastKey = key;
        return vantix$last = c;
    }

    @Unique
    private static int vantix$spot(int x, int z) { return x & 15 | (z & 15) << 4; }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At("HEAD"), cancellable = true)
    private void vantix$atHand(int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> ci) {
        if (status != ChunkStatus.FULL) return;
        LevelChunk c = vantix$at(x, z);
        if (c != null) ci.setReturnValue(c);
    }

    @Inject(method = "getChunkNow", at = @At("HEAD"), cancellable = true)
    private void vantix$now(int x, int z, CallbackInfoReturnable<LevelChunk> ci) {
        LevelChunk c = vantix$at(x, z);
        if (c != null) ci.setReturnValue(c);
    }

    @Inject(method = "storeInCache", at = @At("HEAD"))
    private void vantix$keep(long pos, ChunkAccess chunk, ChunkStatus status, CallbackInfo ci) {
        if (status != ChunkStatus.FULL || !(chunk instanceof LevelChunk c)) return;
        int x = ChunkPos.getX(pos), z = ChunkPos.getZ(pos), i = vantix$spot(x, z);
        vantix$keys[i] = (long) x << 32 ^ z & 0xFFFFFFFFL;
        vantix$kept[i] = c;
        vantix$any = true;
    }

    @Inject(method = "clearCache", at = @At("HEAD"))
    private void vantix$forget(CallbackInfo ci) {
        if (!vantix$any) return;
        vantix$any = false;
        vantix$last = null;
        Arrays.fill(vantix$kept, null);
    }
}
