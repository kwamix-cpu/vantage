package vantix.mixin.with.lambdabettergrass;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;

/** LambdaBetterGrass counts the layers around a plant a second time for its other model, also when it has none. */
@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdabettergrass.metadata.layer.LBGCompiledLayerMetadata", remap = false)
public abstract class GrassCountMixin {
    @Shadow private BlockStateModel bakedAlternateModel;

    @WrapOperation(method = "emitBlockQuads", at = @At(value = "INVOKE", target = "Ldev/lambdaurora/lambdabettergrass/metadata/layer/LBGLayerType;getNearbyLayeredBlocks", ordinal = 1, remap = false), require = 0, remap = false)
    private int vantix$onlyIfAny(@Coerce Object type, @Coerce Object world, @Coerce Object pos, @Coerce Object block, boolean only, Operation<Integer> count) {
        return bakedAlternateModel == null ? 0 : count.call(type, world, pos, block, only);
    }
}
