package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

@Mixin(BeaconRenderer.class)
public abstract class ShortBeamMixin {
    @ModifyExpressionValue(method = "submit", at = @At(value = "CONSTANT", args = "intValue=2048"))
    private int vantix$end(int height, @Local(argsOnly = true) BeaconRenderState state, @Local(ordinal = 0) int from) {
        var level = Minecraft.getInstance().level;
        return Looks.Things.SHORT_BEAMS.on() && level != null ? Math.max(0, level.getMaxY() + 1 - state.blockPos.getY() - from) : height;
    }
}
