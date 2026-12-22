package vantix.base.mixin.memory;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.Strongholds;

/** Looks for the strongholds once the world has settled, so the first eye of ender has nothing to wait for. */
@Mixin(MinecraftServer.class)
abstract class StrongholdStartMixin {
    @Shadow private int tickCount;

    @Shadow public abstract Iterable<ServerLevel> getAllLevels();

    @Inject(method = "tickServer", at = @At("RETURN"))
    private void vantix$look(CallbackInfo ci) {
        if (tickCount != Strongholds.SETTLED) return;
        for (ServerLevel level : getAllLevels()) ((Strongholds.Finder) level.getChunkSource().getGeneratorState()).vantix$findAll();
    }
}
