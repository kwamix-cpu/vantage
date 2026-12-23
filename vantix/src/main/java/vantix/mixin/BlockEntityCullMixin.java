package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.perf.Performance;

/** Skips far block entities (Performance page). The game already handles a null render state: nothing is drawn. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCullMixin {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantix$cull(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true) BlockEntity be) {
        // suspicious sand and gravel show their find only once it's brushed
        if (be instanceof BrushableBlockEntity && be.getBlockState().getOptionalValue(BlockStateProperties.DUSTED).orElse(1) == 0) cir.setReturnValue(null);
        else if (vantix.still.Still.covers(be) || !Performance.blockEntityInRange(be)) cir.setReturnValue(null);
    }

    @Inject(method = "tryExtractRenderState", at = @At("RETURN"), require = 0)
    private void vantix$still(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true) BlockEntity be) {
        if (cir.getReturnValue() instanceof net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState s) vantix.still.Still.drawnByGame(be, s);
    }

    @Inject(method = "onResourceManagerReload", at = @At("HEAD"), require = 0)
    private void vantix$reload(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) { vantix.still.Still.clear(); }

    /** Sign text you can't read (the far side, or far signs) is dropped (1.3.6-beta.22). */
    @Inject(method = "tryExtractRenderState", at = @At("RETURN"), require = 0)
    private void vantix$trimSign(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true) BlockEntity be) {
        if (cir.getReturnValue() instanceof net.minecraft.client.renderer.blockentity.state.SignRenderState s) Performance.trimSign(be, s);
    }
}
