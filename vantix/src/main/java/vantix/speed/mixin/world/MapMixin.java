package vantix.speed.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Loaded;

/** A map only draws chunks that are there, and the others once they are. */
@Mixin(MapItem.class)
abstract class MapMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getChunk(II)Lnet/minecraft/world/level/chunk/LevelChunk;"))
    private LevelChunk vantix$there(Level level, int x, int z, Operation<LevelChunk> game) {
        return Loaded.knows(level) ? Loaded.chunk(level, x, z) : game.call(level, x, z);
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;isEmpty()Z"))
    private boolean vantix$none(LevelChunk chunk, Operation<Boolean> game) { return chunk == null || game.call(chunk); }
}
