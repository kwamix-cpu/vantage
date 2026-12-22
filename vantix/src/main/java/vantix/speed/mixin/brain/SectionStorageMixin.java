package vantix.speed.mixin.brain;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.level.chunk.storage.SectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.PoiColumns;

import java.util.Optional;

@Mixin(SectionStorage.class)
abstract class SectionStorageMixin<R> {
    @Shadow @Final @Mutable Long2ObjectMap<Optional<R>> storage;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$columns(CallbackInfo ci) { storage = new PoiColumns<>(); }
}
