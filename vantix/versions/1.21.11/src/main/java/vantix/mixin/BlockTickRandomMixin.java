package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The random numbers for smoke and drips around you are only used by one thread, so they don't need the slower kind that several can share. */
@Mixin(ClientLevel.class)
public abstract class BlockTickRandomMixin {
    @WrapOperation(method = "animateTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;create()Lnet/minecraft/util/RandomSource;"))
    private RandomSource vantix$own(Operation<RandomSource> shared) { return RandomSource.createNewThreadLocalInstance(); }
}
