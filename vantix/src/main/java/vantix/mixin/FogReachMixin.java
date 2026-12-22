package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.look.Fogs;

/** Flat fog lets you see farther at the sides, so the world there can't be left out for being in fog. */
@Mixin(value = RenderSectionManager.class, remap = false)
public abstract class FogReachMixin {
    @Shadow private float getRenderDistance() { return 0; }

    @ModifyExpressionValue(method = "getSearchDistance", at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/RenderSectionManager;getEffectiveRenderDistance(Lnet/caffeinemc/mods/sodium/client/util/FogParameters;)F"))
    private float vantix$reach(float distance) { return Fogs.flat() ? getRenderDistance() : distance; }
}
