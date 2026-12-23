package vantix.mixin.with.cwb;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.perf.Cubes;

@Mixin(Options.class)
public abstract class CubesOptionsMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$read(CallbackInfo ci) { Cubes.start((Options) (Object) this); }

    @WrapMethod(method = "save")
    private void vantix$save(Operation<Void> game) { Cubes.save((Options) (Object) this, game::call); }
}
