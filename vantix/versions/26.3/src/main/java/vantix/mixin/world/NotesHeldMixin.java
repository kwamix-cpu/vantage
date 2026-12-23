package vantix.mixin.world;

import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.levelgen.densityfunction.DensityBufferArena;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.world.Notes;

/** See {@link Notes}. */
@Mixin(SamplerContext.class)
public abstract class NotesHeldMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$holds(ContextMap fields, DensityBufferArena from, boolean notes, CallbackInfo ci) {
        if (notes && from instanceof Notes place) place.vantix$holds((SamplerContext) (Object) this);
    }
}
