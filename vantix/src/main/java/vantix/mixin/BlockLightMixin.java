package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.model.light.smooth.SmoothLightPipeline;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.render.model.QuadViewImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.PathLight;
import vantix.world.BlockLight;

/** The game's shadows on path and other blocks that don't fill their space. Water and lava keep Sodium's light. */
@Mixin(value = SmoothLightPipeline.class, remap = false)
public abstract class BlockLightMixin {
    @Shadow @Final private LightDataAccess lightCache;
    @Unique private boolean vantix$block, vantix$path;
    /** The face in hand is lit from beside this much, worked out for its first number and used for the second. */
    @Unique private float vantix$beside;

    @Inject(method = "calculate", at = @At("HEAD"), cancellable = true)
    private void vantix$look(CallbackInfo ci, @Local(argsOnly = true) ModelQuadView quad, @Local(argsOnly = true) BlockPos pos,
                             @Local(argsOnly = true) QuadLightData out) {
        vantix$block = quad instanceof QuadViewImpl;
        vantix$path = false;
        if (!vantix$block || !BlockLight.needsState()) return;
        BlockState state = lightCache.getLevel().getBlockState(pos);
        vantix$path = BlockLight.path(state);
        if (vantix$path && BlockLight.exactPaths()) {
            PathLight.light((QuadViewImpl) quad, lightCache.getLevel(), state, pos, out.br, out.lm);
            ci.cancel();
        }
    }

    @ModifyVariable(method = "applyInsetPartialFaceVertex", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float vantix$beside(float depth) {
        return vantix$beside = vantix$block ? BlockLight.beside(depth, vantix$path) : depth;
    }

    @ModifyVariable(method = "applyInsetPartialFaceVertex", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float vantix$inFront(float rest) { return vantix$block ? 1 - vantix$beside : rest; }

    /** The same for slopes. A corner that's level with the block's side keeps the light in front of it. */
    @ModifyVariable(method = "gatherInsetFace", at = @At("STORE"), ordinal = 0)
    private float vantix$slope(float depth) {
        return vantix$block && depth > 1e-5f ? BlockLight.beside(depth, vantix$path) : depth;
    }
}
