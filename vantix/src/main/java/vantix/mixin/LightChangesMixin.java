package vantix.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

/** Light changes off leaves the light you see as it came with the chunk. The world itself, and what's saved, still gets the right light. */
@Mixin(LevelLightEngine.class)
public abstract class LightChangesMixin {
    @Unique private boolean vantix$seen;

    @Inject(method = "<init>(Lnet/minecraft/world/level/chunk/LightChunkGetter;ZZ)V", at = @At("TAIL"))
    private void vantix$whose(LightChunkGetter chunks, boolean block, boolean sky, CallbackInfo ci) { vantix$seen = chunks.getLevel() instanceof ClientLevel; }

    @Inject(method = "checkBlock", at = @At("HEAD"), cancellable = true)
    private void vantix$leave(CallbackInfo ci) { if (vantix$seen && !Looks.Things.LIGHT.on()) ci.cancel(); }
}
