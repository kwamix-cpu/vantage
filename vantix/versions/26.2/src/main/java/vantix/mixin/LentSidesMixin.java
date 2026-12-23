package vantix.mixin;

import java.util.List;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.draw.LentSides;

/** The layer's own list is put back before anything can be added to it. */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class LentSidesMixin implements LentSides {
    @Shadow @Final @Mutable private List<BakedQuad> quads;

    @Unique private List<BakedQuad> vantix$own;

    @SuppressWarnings("unchecked")
    @Override public void vantix$lend(List<?> sides) {
        if (vantix$own == null) vantix$own = quads;
        quads = (List<BakedQuad>) sides;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void vantix$back(CallbackInfo ci) {
        if (vantix$own == null) return;
        quads = vantix$own;
        vantix$own = null;
    }

    @Inject(method = "prepareQuadList", at = @At("HEAD"))
    private void vantix$copy(CallbackInfoReturnable<List<BakedQuad>> cir) {
        if (vantix$own == null) return;
        List<BakedQuad> lent = quads;
        quads = vantix$own;
        vantix$own = null;
        quads.addAll(lent);
    }
}
