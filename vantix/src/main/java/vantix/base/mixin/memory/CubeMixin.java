package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.core.Direction;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.memory.Cubes;

import java.util.Set;

/** Uses the same box for every model that has it. */
@Mixin(CubeDefinition.class)
abstract class CubeMixin {
    @Shadow @Final private Vector3fc origin;
    @Shadow @Final private Vector3fc dimensions;
    @Shadow @Final private CubeDeformation grow;
    @Shadow @Final private boolean mirror;
    @Shadow @Final private UVPair texCoord;
    @Shadow @Final private UVPair texScale;
    @Shadow @Final private Set<Direction> visibleFaces;

    @WrapMethod(method = "bake")
    private ModelPart.Cube vantix$bake(int width, int height, Operation<ModelPart.Cube> bake) {
        CubeGrowAccessor by = (CubeGrowAccessor) grow;
        return Cubes.of(new Cubes.Box((int) texCoord.u(), (int) texCoord.v(), origin.x(), origin.y(), origin.z(), dimensions.x(), dimensions.y(), dimensions.z(),
                by.vantix$x(), by.vantix$y(), by.vantix$z(), mirror, width * texScale.u(), height * texScale.v(), Cubes.faces(visibleFaces)), () -> bake.call(width, height));
    }
}
