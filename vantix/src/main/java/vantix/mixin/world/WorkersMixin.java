package vantix.mixin.world;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.gen.Workers;

@Mixin(ChunkMap.class)
public abstract class WorkersMixin {
    @Shadow @Final private ChunkTaskDispatcher worldgenTaskDispatcher;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$workers(CallbackInfo ci) { if (Workers.count() > 1) ((Workers) worldgenTaskDispatcher).vantix$workers(Workers.count()); }
}
