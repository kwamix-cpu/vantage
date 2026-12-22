package vantix.speed.mixin.look;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.ChunksAtHand;

/** Most blocks asked for are in a chunk that is at hand, so that is looked at before anything else. */
@Mixin(ServerLevel.class)
abstract class LevelChunksMixin extends Level {
    @Shadow @Final private ServerChunkCache chunkSource;

    private LevelChunksMixin(WritableLevelData data, ResourceKey<Level> key, RegistryAccess all, Holder<DimensionType> type, boolean client, boolean debug, long seed, int chain) {
        super(data, key, all, type, client, debug, seed, chain);
    }

    @Override
    public LevelChunk getChunk(int x, int z) {
        LevelChunk c = ((ChunksAtHand) chunkSource).vantix$at(x, z);
        return c != null ? c : super.getChunk(x, z);
    }
}
